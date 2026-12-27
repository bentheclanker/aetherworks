package com.aetherworks.machine;

import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class MachineMenu extends AbstractContainerMenu {
    /** Progress is sent in this many steps. */
    private static final int STEPS = 1000;
    // Menu data is sent as 16-bit values, so energy is split in two.
    private static final int ENERGY_LOW = 0, ENERGY_HIGH = 1, PROGRESS = 2, MAX_PROGRESS = 3, FORMED = 4, ESSENCE = 5, USES = 6, ALL_USES = 7, TANKS = 8;

    public final MachineBlockEntity machine;
    public final MachineType type;
    private final ContainerData data;

    public static MachineMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof MachineBlockEntity be) return new MachineMenu(id, inventory, be);
        throw new IllegalStateException("No machine at " + pos);
    }

    public MachineMenu(int id, Inventory inventory, MachineBlockEntity machine) {
        super(ModContent.MACHINE_MENU.get(), id);
        this.machine = machine;
        this.type = machine.type;
        int size = TANKS + type.tanks() * 2;
        this.data = machine.getLevel().isClientSide ? new SimpleContainerData(size) : new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case ENERGY_LOW -> machine.energy.stored() & 0xFFFF;
                    case ENERGY_HIGH -> machine.energy.stored() >>> 16;
                    case PROGRESS -> machine.maxProgress() <= 0 ? 0 : (int) ((long) STEPS * machine.progress() / machine.maxProgress());
                    case MAX_PROGRESS -> Math.min(machine.maxProgress(), Short.MAX_VALUE);
                    case FORMED -> machine.formed ? 1 : 0;
                    case ESSENCE -> machine.essence() == null ? 0 : machine.essence().ordinal() + 1;
                    case USES -> Math.min(machine.essenceUses(), Short.MAX_VALUE);
                    case ALL_USES -> Math.min(EssenceBonus.uses(type), Short.MAX_VALUE);
                    default -> {
                        FluidStack fluid = machine.tanks[(i - TANKS) / 2].getFluid();
                        yield (i - TANKS) % 2 == 0 ? (fluid.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluid.getFluid())) : fluid.getAmount();
                    }
                };
            }

            @Override public void set(int i, int value) {}
            @Override public int getCount() { return size; }
        };

        for (int i = 0; i < type.itemsIn; i++) addSlot(new MachineSlot(machine.items, i, 60, slotY(type.itemsIn, i)));
        for (int i = 0; i < type.itemsOut; i++) addSlot(new MachineSlot(machine.items, type.itemsIn + i, 112, slotY(type.itemsOut, i)));
        for (int i = 0; i < MachineType.UPGRADES; i++) addSlot(new MachineSlot(machine.items, type.firstUpgrade() + i, 181, 17 + i * 18) {
            @Override public int getMaxStackSize() { return Upgrades.PER_SLOT; }
            @Override public int getMaxStackSize(ItemStack stack) { return Upgrades.PER_SLOT; }
        });
        addSlot(new MachineSlot(machine.items, type.essenceSlot(), 181, 59));
        // The slots of higher levels, in a second column. They only show once the machine has them.
        for (int i = 0; i < MachineType.MAX_LEVEL; i++) addSlot(new MachineSlot(machine.items, type.essenceSlot() + 1 + i, 199, 17 + i * 18) {
            @Override public int getMaxStackSize() { return Upgrades.PER_SLOT; }
            @Override public int getMaxStackSize(ItemStack stack) { return Upgrades.PER_SLOT; }
            @Override public boolean isActive() { return machine.hasSlot(getSlotIndex()); }
        });
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        addDataSlots(data);
    }

    /** Shift-click edits stacks in place, which the item handler cannot see, so the slot reports it. */
    private class MachineSlot extends SlotItemHandler {
        MachineSlot(IItemHandler items, int index, int x, int y) {
            super(items, index, x, y);
        }

        @Override
        public void setChanged() {
            machine.contentsChanged();
        }
    }

    private static int slotY(int count, int index) {
        return 35 - (count - 1) * 9 + index * 18;
    }

    public int energy() {
        return (data.get(ENERGY_LOW) & 0xFFFF) | data.get(ENERGY_HIGH) << 16;
    }

    public float progress() {
        return Math.min(1f, data.get(PROGRESS) / (float) STEPS);
    }

    /** Length of the current job in ticks, or 0 when there is none. */
    public int duration() {
        return data.get(MAX_PROGRESS);
    }

    /** The essence in use, or null. */
    @Nullable
    public Essence essence() {
        int id = data.get(ESSENCE);
        return id <= 0 || id > Essence.values().length ? null : Essence.values()[id - 1];
    }

    public int essenceUses() {
        return data.get(USES);
    }

    /** How often a new shard can be used. */
    public int usesPerShard() {
        return data.get(ALL_USES);
    }

    public boolean formed() {
        return data.get(FORMED) != 0;
    }

    public FluidStack fluid(int tank) {
        int amount = data.get(TANKS + tank * 2 + 1);
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(data.get(TANKS + tank * 2) & 0xFFFF), amount);
    }

    /** The screen's button N empties tank N. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= machine.tanks.length) return false;
        machine.emptyTank(id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int own = type.slots();
        if (index < own) {
            if (!moveItemStackTo(stack, own, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, type.firstUpgrade(), type.essenceSlot(), false) && !moveItemStackTo(stack, type.essenceSlot() + 1, own, false)
                && !moveItemStackTo(stack, 0, type.itemsIn, false) && !moveItemStackTo(stack, type.essenceSlot(), type.essenceSlot() + 1, false)) {
            int hotbar = slots.size() - 9;
            if (index < hotbar ? !moveItemStackTo(stack, hotbar, slots.size(), false) : !moveItemStackTo(stack, own, hotbar, false))
                return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !machine.isRemoved() && stillValid(ContainerLevelAccess.create(machine.getLevel(), machine.getBlockPos()), player, machine.getBlockState().getBlock());
    }
}
