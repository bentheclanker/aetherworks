package com.aetherworks.chamber;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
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
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

import static com.aetherworks.chamber.NodeChamberBlockEntity.*;

public class NodeChamberMenu extends AbstractContainerMenu {
    public static final int WIDTH = 230, INVENTORY_X = 35, INVENTORY_Y = 137, SLOTS_Y = 57;
    /** Where the plant's own slots are: two jars, three reagents and the result. */
    private static final int[] SLOT_X = {82, 100, 124, 142, 160, 207};
    /** The upgrade slots are in a tab that sticks out on the right. */
    public static final int TAB_SLOT = 5, UPGRADE_Y = 17, ESSENCE_Y = 59;
    public static final int TANKS = 3;
    /** Buttons: one for each operation, type and essence, then these. Button EMPTY + N empties tank N. */
    public static final int OPERATIONS = 0, TYPES = 10, ESSENCES = 20, START = 30, STOP = 31, EMPTY = 40;

    // Menu data is sent as 16-bit values, so large numbers are split in two.
    private static final int STORED = 0, STATUS = 2, OPERATION = 3, TYPE = 4, TARGET = 5, RUNNING = 6, TICK = 7, TIME = 8, RISK = 9, USE = 10, USE_LIQUID = 12, USE_COOLANT = 13, USE_RADIANCE = 14,
            SHARD = 15, USES = 16, ALL_USES = 17, CORRUPTION = 18, FLUIDS = 19, SIZE = FLUIDS + TANKS;

    public final NodeChamberBlockEntity chamber;
    private final ContainerData data;

    public static NodeChamberMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof NodeChamberBlockEntity chamber) return new NodeChamberMenu(id, inventory, chamber);
        throw new IllegalStateException("No node chamber at " + pos);
    }

    public NodeChamberMenu(int id, Inventory inventory, NodeChamberBlockEntity chamber) {
        super(ChamberContent.CHAMBER_MENU.get(), id);
        this.chamber = chamber;
        data = chamber.getLevel().isClientSide ? new SimpleContainerData(SIZE) : new ContainerData() {
            @Override public int get(int i) { return value(chamber, i); }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return SIZE; }
        };
        for (int i = 0; i < OWN_SLOTS; i++) addSlot(new ChamberSlot(i, SLOT_X[i], SLOTS_Y, i < REAGENTS ? 1 : 64));
        for (int i = 0; i < MachineType.UPGRADES; i++) addSlot(new ChamberSlot(chamber.firstUpgrade() + i, WIDTH + TAB_SLOT, UPGRADE_Y + i * 18, Upgrades.PER_SLOT));
        addSlot(new ChamberSlot(chamber.essenceSlot(), WIDTH + TAB_SLOT, ESSENCE_Y, 64));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    private static int value(NodeChamberBlockEntity chamber, int i) {
        return switch (i) {
            case STORED -> chamber.energy.stored() & 0xFFFF;
            case STORED + 1 -> chamber.energy.stored() >>> 16;
            case STATUS -> chamber.status().ordinal();
            case OPERATION -> chamber.order().operation().ordinal();
            case TYPE -> chamber.order().type().ordinal();
            case TARGET -> chamber.order().essence().ordinal();
            case RUNNING -> chamber.running() ? 1 : 0;
            case TICK -> Math.min(chamber.tick(), 0xFFFF);
            case TIME -> Math.min(chamber.cost().time(), 0xFFFF);
            case RISK -> (int) Math.round(chamber.cost().risk() * 10);
            case USE -> chamber.cost().energy() & 0xFFFF;
            case USE + 1 -> chamber.cost().energy() >>> 16;
            case USE_LIQUID -> chamber.cost().liquidAether();
            case USE_COOLANT -> chamber.cost().stillwater();
            case USE_RADIANCE -> chamber.cost().radiance();
            case SHARD -> chamber.essence.essence() == null ? 0 : chamber.essence.essence().ordinal() + 1;
            case USES -> Math.min(chamber.essence.uses(), 0xFFFF);
            case ALL_USES -> Math.min(chamber.plant.uses(), 0xFFFF);
            case CORRUPTION -> (int) Math.min(Math.round(chamber.corruption() * 10), 0xFFFF);
            default -> chamber.tanks().get(i - FLUIDS).getFluidAmount();
        };
    }

    /** Shift-click edits stacks in place, which the item handler cannot see, so the slot reports it. A jar that is worked on cannot be taken. */
    private class ChamberSlot extends SlotItemHandler {
        private final int most;

        ChamberSlot(int index, int x, int y, int most) {
            super(chamber.items, index, x, y);
            this.most = most;
        }

        @Override
        public int getMaxStackSize() {
            return most;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(most, stack.getMaxStackSize());
        }

        @Override
        public boolean mayPickup(Player player) {
            return !isLocked(getSlotIndex()) && super.mayPickup(player);
        }

        @Override
        public void setChanged() {
            chamber.contentsChanged();
        }
    }

    // ---- What the screen asks for ----

    private int number(int index) {
        return data.get(index) & 0xFFFF;
    }

    private int large(int index) {
        return number(index) | number(index + 1) << 16;
    }

    private static <T> T pick(T[] values, int index) {
        return values[Math.min(index, values.length - 1)];
    }

    public int energy() { return large(STORED); }
    public Status status() { return pick(Status.values(), number(STATUS)); }
    public boolean running() { return number(RUNNING) != 0; }
    public int ticksLeft() { return Math.max(0, number(TIME) - number(TICK)); }
    public float progress() { return running() ? (float) number(TICK) / Math.max(1, number(TIME)) : 0; }
    public int essenceUses() { return number(USES); }
    public int usesPerShard() { return number(ALL_USES); }

    public Order order() {
        return new Order(pick(Operation.values(), number(OPERATION)), pick(NodeType.values(), number(TYPE)), pick(Essence.values(), number(TARGET)));
    }

    public Cost cost() {
        return new Cost(number(TIME), large(USE), number(USE_LIQUID), number(USE_RADIANCE), number(USE_COOLANT), number(RISK) / 10.0);
    }

    /** What a mishap would add to the land. */
    public double corruption() {
        return number(CORRUPTION) / 10.0;
    }

    /** The essence in use, or null. */
    @Nullable
    public Essence essence() {
        int id = number(SHARD);
        return id <= 0 || id > Essence.values().length ? null : Essence.values()[id - 1];
    }

    public FluidStack fluid(int tank) {
        int amount = number(FLUIDS + tank);
        return amount == 0 ? FluidStack.EMPTY : switch (tank) {
            case 0 -> ModFluids.LIQUID_AETHER.stack(amount);
            case 1 -> ModFluids.of(AetherMaterial.STILLWATER).stack(amount);
            default -> ModFluids.of(AetherMaterial.RADIANCE).stack(amount);
        };
    }

    public boolean isLocked(int slot) {
        // The chamber itself only knows on the server.
        return chamber.getLevel().isClientSide ? running() && (slot == FIRST || slot == SECOND && order().operation() == Operation.MERGE) : chamber.isLocked(slot);
    }

    @Nullable
    public NodeContents node(int slot) {
        ItemStack stack = slots.get(slot).getItem();
        return stack.getCount() == 1 ? NodeJarItem.contents(stack) : null;
    }

    /** What the node will be if all goes well. Null while the order does not fit the nodes. */
    @Nullable
    public NodeContents preview() {
        NodeContents a = node(FIRST), b = node(SECOND);
        return order().problem(a, b) != null ? null : order().result(a, b);
    }

    // ---- Clicks ----

    @Override
    public boolean clickMenuButton(Player player, int id) {
        Order order = chamber.order();
        if (id >= OPERATIONS && id < OPERATIONS + Operation.values().length) chamber.setOrder(new Order(Operation.values()[id - OPERATIONS], order.type(), order.essence()));
        else if (id >= TYPES && id < TYPES + NodeType.values().length) chamber.setOrder(new Order(order.operation(), NodeType.values()[id - TYPES], order.essence()));
        else if (id >= ESSENCES && id < ESSENCES + Essence.values().length) chamber.setOrder(new Order(order.operation(), order.type(), Essence.values()[id - ESSENCES]));
        else if (id >= EMPTY && id < EMPTY + TANKS) chamber.emptyTank(chamber.tanks().get(id - EMPTY));
        else if (id == START) return chamber.start(player);
        else if (id == STOP) chamber.stop();
        else return false;
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        int own = chamber.essenceSlot() + 1;
        if (index < own) {
            if (!moveItemStackTo(stack, own, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(stack, chamber.firstUpgrade(), own, false) && !moveItemStackTo(stack, 0, RESULT, false)) {
            int hotbar = slots.size() - 9;
            if (index < hotbar ? !moveItemStackTo(stack, hotbar, slots.size(), false) : !moveItemStackTo(stack, own, hotbar, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !chamber.isRemoved() && stillValid(ContainerLevelAccess.create(chamber.getLevel(), chamber.getBlockPos()), player, chamber.getBlockState().getBlock());
    }
}
