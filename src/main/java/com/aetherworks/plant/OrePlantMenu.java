package com.aetherworks.plant;

import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.node.Essence;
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
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class OrePlantMenu extends AbstractContainerMenu {
    public static final int WIDTH = 214, INVENTORY_X = 27, OUTPUT_Y = 84, INVENTORY_Y = 147;
    /** Slot of the first lane, and the distance to the next. */
    public static final int LANE_X = 98, LANE_Y = 17, LANE_STEP = 22;
    /** The upgrade slots are in a tab that sticks out on the right. */
    public static final int TAB_SLOT = 5, UPGRADE_Y = 17, ESSENCE_Y = 59;
    /** Button N below this empties tank N. */
    public static final int TANKS = 5, NEXT_STAGE = TANKS, PREVIOUS_STAGE = TANKS + 1, WAIT = TANKS + 2;

    // Menu data is sent as 16-bit values, so large numbers are split in two.
    private static final int ENERGY = 0, ESSENCE = 2, USES = 3, ALL_USES = 4, FORMED = 5, CHOSEN = 6, WAITING = 7, FLUIDS = 8, LANES = FLUIDS + TANKS * 3, LANE_SIZE = 6,
            SIZE = LANES + OrePlantBlockEntity.LANES * LANE_SIZE;
    private static final int STATUS = 0, STAGE = 1, ITEM = 2, COUNT = 3, TICK = 4, TIME = 5;

    public final OrePlantBlockEntity plant;
    private final ContainerData data;

    public static OrePlantMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof OrePlantBlockEntity plant) return new OrePlantMenu(id, inventory, plant);
        throw new IllegalStateException("No ore plant at " + pos);
    }

    public OrePlantMenu(int id, Inventory inventory, OrePlantBlockEntity plant) {
        super(PlantContent.ORE_PLANT_MENU.get(), id);
        this.plant = plant;
        data = plant.getLevel().isClientSide ? new SimpleContainerData(SIZE) : new ContainerData() {
            @Override public int get(int i) { return value(plant, i); }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return SIZE; }
        };
        for (int i = 0; i < OrePlantBlockEntity.LANES; i++) addSlot(new PlantSlot(i, LANE_X, LANE_Y + i * LANE_STEP));
        for (int i = 0; i < OrePlantBlockEntity.OUTPUTS; i++) addSlot(new PlantSlot(OrePlantBlockEntity.LANES + i, INVENTORY_X + i % 9 * 18, OUTPUT_Y + i / 9 * 18));
        for (int i = 0; i < MachineType.UPGRADES; i++) addSlot(new PlantSlot(plant.firstUpgrade() + i, WIDTH + TAB_SLOT, UPGRADE_Y + i * 18) {
            @Override public int getMaxStackSize() { return Upgrades.PER_SLOT; }
            @Override public int getMaxStackSize(ItemStack stack) { return Upgrades.PER_SLOT; }
        });
        addSlot(new PlantSlot(plant.essenceSlot(), WIDTH + TAB_SLOT, ESSENCE_Y));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    private static int value(OrePlantBlockEntity plant, int i) {
        if (i >= LANES) {
            Lane lane = plant.lane((i - LANES) / LANE_SIZE);
            return switch ((i - LANES) % LANE_SIZE) {
                case STATUS -> lane.status().ordinal();
                case STAGE -> lane.stage().ordinal();
                case ITEM -> lane.running() ? BuiltInRegistries.ITEM.getId(lane.held().getItem()) : 0;
                case COUNT -> lane.held().getCount();
                case TICK -> Math.min(lane.tick(), 0xFFFF);
                default -> Math.min(lane.time(), 0xFFFF);
            };
        }
        if (i >= FLUIDS) {
            FluidStack fluid = plant.tanks().get((i - FLUIDS) / 3).getFluid();
            return switch ((i - FLUIDS) % 3) {
                case 0 -> fluid.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fluid.getFluid());
                case 1 -> fluid.getAmount() & 0xFFFF;
                default -> fluid.getAmount() >>> 16;
            };
        }
        return switch (i) {
            case ENERGY -> plant.energy.stored() & 0xFFFF;
            case ENERGY + 1 -> plant.energy.stored() >>> 16;
            case ESSENCE -> plant.essence.essence() == null ? 0 : plant.essence.essence().ordinal() + 1;
            case USES -> Math.min(plant.essence.uses(), Short.MAX_VALUE);
            case ALL_USES -> Math.min(plant.plant.uses(), Short.MAX_VALUE);
            case FORMED -> plant.formed() ? 1 : 0;
            case CHOSEN -> plant.chosenStage() == null ? 0 : plant.chosenStage().ordinal() + 1;
            default -> plant.waitsForFull() ? 1 : 0;
        };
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

    private int number(int index) {
        return data.get(index) & 0xFFFF;
    }

    private int large(int index) {
        return number(index) | number(index + 1) << 16;
    }

    public int energy() { return large(ENERGY); }
    public boolean formed() { return number(FORMED) != 0; }
    public boolean waitsForFull() { return number(WAITING) != 0; }
    public int essenceUses() { return number(USES); }
    public int usesPerShard() { return number(ALL_USES); }

    /** The essence in use, or null. */
    @Nullable
    public Essence essence() {
        int id = number(ESSENCE);
        return id <= 0 || id > Essence.values().length ? null : Essence.values()[id - 1];
    }

    /** Null if each lane does as much as it can. */
    @Nullable
    public Stage chosenStage() {
        return stageAt(number(CHOSEN) - 1);
    }

    @Nullable
    private static Stage stageAt(int index) {
        return index < 0 || index >= Stage.values().length ? null : Stage.values()[index];
    }

    public FluidStack fluid(int tank) {
        int at = FLUIDS + tank * 3, amount = large(at + 1);
        return amount == 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(number(at)), amount);
    }

    private int lane(int lane, int value) {
        return number(LANES + lane * LANE_SIZE + value);
    }

    public Lane.Status status(int lane) {
        return Lane.Status.values()[Math.min(lane(lane, STATUS), Lane.Status.values().length - 1)];
    }

    /** Only means something while the lane has a batch. */
    public Stage stage(int lane) {
        Stage stage = stageAt(lane(lane, STAGE));
        return stage == null ? Stage.CRUSH : stage;
    }

    /** The ore being worked up. */
    public ItemStack held(int lane) {
        int count = lane(lane, COUNT);
        return count == 0 ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.byId(lane(lane, ITEM)), count);
    }

    public float progress(int lane) {
        int time = lane(lane, TIME);
        return time == 0 ? 0 : (float) lane(lane, TICK) / time;
    }

    public int ticksLeft(int lane) {
        return Math.max(0, lane(lane, TIME) - lane(lane, TICK));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int stages = Stage.values().length + 1, now = plant.chosenStage() == null ? 0 : plant.chosenStage().ordinal() + 1;
        switch (id) {
            case NEXT_STAGE -> plant.chooseStage(stageAt((now + 1) % stages - 1));
            case PREVIOUS_STAGE -> plant.chooseStage(stageAt((now + stages - 1) % stages - 1));
            case WAIT -> plant.setWaitForFull(!plant.waitsForFull());
            default -> {
                if (id < 0 || id >= TANKS) return false;
                plant.emptyTank(plant.tanks().get(id));
            }
        }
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
        } else if (!moveItemStackTo(stack, plant.firstUpgrade(), own, false) && !moveItemStackTo(stack, 0, OrePlantBlockEntity.LANES, false)) {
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
