package com.aetherworks.oil;

import com.aetherworks.machine.MachineType;
import com.aetherworks.node.Essence;
import com.aetherworks.oil.OilPlantBlockEntity.Status;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Slots, tanks and numbers of the pumpjack or the refinery. */
public abstract class OilMenu<P extends OilPlantBlockEntity> extends AbstractContainerMenu {
    /** Where the player's own slots begin, from the top of the window. */
    public static final int INVENTORY_Y = 103;
    /** The upgrade slots are in a tab that sticks out on the right. */
    public static final int TAB_SLOT = 5, UPGRADE_Y = 17, ESSENCE_Y = 59;
    // Menu data is sent as 16-bit values, so energy is split in two.
    private static final int ENERGY_LOW = 0, ENERGY_HIGH = 1, STATUS = 2, ESSENCE = 3, USES = 4, ALL_USES = 5, TANKS = 6;

    public final P plant;
    private final int tanks;
    private final ContainerData data;

    protected OilMenu(MenuType<?> type, int id, Inventory inventory, P plant, int width, int[][] slots) {
        super(type, id);
        this.plant = plant;
        tanks = plant.tanks().size();
        int size = TANKS + tanks * 2 + plant.menuDataCount();
        data = plant.getLevel().isClientSide ? new SimpleContainerData(size) : new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case ENERGY_LOW -> plant.energy.stored() & 0xFFFF;
                    case ENERGY_HIGH -> plant.energy.stored() >>> 16;
                    case STATUS -> plant.status().ordinal();
                    case ESSENCE -> plant.essence.essence() == null ? 0 : plant.essence.essence().ordinal() + 1;
                    case USES -> Math.min(plant.essence.uses(), Short.MAX_VALUE);
                    case ALL_USES -> Math.min(plant.plant.uses(), Short.MAX_VALUE);
                    default -> {
                        if (i >= TANKS + tanks * 2) yield plant.menuData(i - TANKS - tanks * 2);
                        FluidStack fluid = plant.tanks().get((i - TANKS) / 2).getFluid();
                        yield (i - TANKS) % 2 == 0 ? (fluid.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluid.getFluid())) : fluid.getAmount();
                    }
                };
            }

            @Override public void set(int i, int value) {}
            @Override public int getCount() { return size; }
        };

        for (int i = 0; i < plant.ownSlots; i++) addSlot(new PlantSlot(i, slots[i][0], slots[i][1]));
        for (int i = 0; i < MachineType.UPGRADES; i++) addSlot(new PlantSlot(plant.firstUpgrade() + i, width + TAB_SLOT, UPGRADE_Y + i * 18) {
            @Override public int getMaxStackSize() { return 2; }
            @Override public int getMaxStackSize(ItemStack stack) { return 2; }
        });
        addSlot(new PlantSlot(plant.essenceSlot(), width + TAB_SLOT, ESSENCE_Y));
        int left = (width - 9 * 18) / 2 + 1;
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, left + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, left + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    /** The plant that the client was told to open. */
    protected static <P extends OilPlantBlockEntity> P plantAt(Inventory inventory, FriendlyByteBuf buf, Class<P> type) {
        var pos = buf.readBlockPos();
        var found = inventory.player.level().getBlockEntity(pos);
        if (type.isInstance(found)) return type.cast(found);
        throw new IllegalStateException("No plant at " + pos);
    }

    /** Shift-click edits stacks in place, which the item handler cannot see, so the slot reports it. */
    private class PlantSlot extends SlotItemHandler {
        PlantSlot(int index, int x, int y) {
            super(plant.items, index, x, y);
        }

        @Override
        public void setChanged() {
            plant.setChanged();
        }
    }

    public int energy() {
        return (data.get(ENERGY_LOW) & 0xFFFF) | data.get(ENERGY_HIGH) << 16;
    }

    public Status status() {
        return Status.values()[Math.floorMod(data.get(STATUS), Status.values().length)];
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

    public int usesPerShard() {
        return data.get(ALL_USES);
    }

    public int tanks() {
        return tanks;
    }

    public FluidStack fluid(int tank) {
        int amount = data.get(TANKS + tank * 2 + 1) & 0xFFFF;
        return amount == 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(data.get(TANKS + tank * 2) & 0xFFFF), amount);
    }

    /** See {@link OilPlantBlockEntity#menuData}. */
    protected int number(int index) {
        return data.get(TANKS + tanks * 2 + index) & 0xFFFF;
    }

    /** The screen's button N empties tank N. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= tanks) return false;
        plant.emptyTank(plant.tanks().get(id));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        int own = plant.essenceSlot() + 1;
        if (index < own) {
            if (!moveItemStackTo(stack, own, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, plant.firstUpgrade(), plant.essenceSlot(), false) && !moveItemStackTo(stack, 0, plant.ownSlots, false)
                && !moveItemStackTo(stack, plant.essenceSlot(), own, false)) {
            int hotbar = slots.size() - 9;
            if (index < hotbar ? !moveItemStackTo(stack, hotbar, slots.size(), false) : !moveItemStackTo(stack, own, hotbar, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !plant.isRemoved() && stillValid(ContainerLevelAccess.create(plant.getLevel(), plant.getBlockPos()), player, plant.getBlockState().getBlock());
    }
}
