package com.aetherworks.reactor;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.SlotItemHandler;

import static com.aetherworks.reactor.ReactorBlockEntity.*;

public class ReactorMenu extends AbstractContainerMenu {
    public static final int WIDTH = 240, INVENTORY_X = 39, INVENTORY_Y = 149, CELLS_X = 100, SPENT_X = 159, SLOTS_Y = 18;
    public static final int TANKS = 4, TARGET_STEP = 100;
    /** Buttons: RODS + percent, TARGET + heat in steps, the three switches, and EMPTY + number of the tank. */
    public static final int RODS = 0, TARGET = 1000, AUTO = 2000, THROTTLE = 2001, BOOST = 2002, EMPTY = 2100;

    // Menu data is sent as 16-bit values, so large numbers are split in two.
    private static final int STORED = 0, STATUS = 2, SETTING = 3, ROD = 4, HEAT = 5, AIM = 6, FLAGS = 7, COUNT = 8, POWER = 9, GAIN = 11, COOLING = 12, WORKING = 13, FLUIDS = 14, SIZE = FLUIDS + TANKS;
    private static final int FLAG_AUTO = 1, FLAG_THROTTLE = 2, FLAG_BOOST = 4, FLAG_REMOTE = 8;

    public final ReactorBlockEntity reactor;
    private final ContainerData data;

    public static ReactorMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof ReactorBlockEntity reactor) return new ReactorMenu(id, inventory, reactor);
        throw new IllegalStateException("No reactor at " + pos);
    }

    public ReactorMenu(int id, Inventory inventory, ReactorBlockEntity reactor) {
        super(ReactorContent.REACTOR_MENU.get(), id);
        this.reactor = reactor;
        data = reactor.getLevel().isClientSide ? new SimpleContainerData(SIZE) : new ContainerData() {
            @Override public int get(int i) { return value(reactor, i); }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return SIZE; }
        };
        for (int i = 0; i < OWN_SLOTS; i++) addSlot(new ReactorSlot(i, (i < SPENT ? CELLS_X : SPENT_X) + i % 3 * 18, SLOTS_Y + i % SPENT / 3 * 18));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    private static int value(ReactorBlockEntity reactor, int i) {
        ReactorModel model = reactor.model;
        return switch (i) {
            case STORED -> reactor.energy.stored() & 0xFFFF;
            case STORED + 1 -> reactor.energy.stored() >>> 16;
            case STATUS -> reactor.status().ordinal();
            case SETTING -> model.setting();
            case ROD -> model.rod();
            case HEAT -> (int) model.heat();
            case AIM -> model.target();
            case FLAGS -> (model.autoShutdown() ? FLAG_AUTO : 0) | (model.throttleWhenFull() ? FLAG_THROTTLE : 0) | (model.boost() ? FLAG_BOOST : 0) | (reactor.isRemote() ? FLAG_REMOTE : 0);
            case COUNT -> model.countdown();
            case POWER -> (int) Math.round(model.lastEnergy()) & 0xFFFF;
            case POWER + 1 -> (int) Math.round(model.lastEnergy()) >>> 16;
            case GAIN -> (int) Math.min(0xFFFF, Math.round(model.lastGain() * 10));
            case COOLING -> (int) Math.min(0xFFFF, Math.round((model.lastCooling() + ReactorModel.PASSIVE_LOSS * model.heat() / ReactorModel.MAX_HEAT) * 10));
            case WORKING -> reactor.workingCells();
            default -> reactor.tanks().get(i - FLUIDS).getFluidAmount();
        };
    }

    /** Shift-click edits stacks in place, which the item handler cannot see, so the slot reports it. */
    private class ReactorSlot extends SlotItemHandler {
        ReactorSlot(int index, int x, int y) {
            super(reactor.items, index, x, y);
        }

        @Override
        public void setChanged() {
            reactor.setChanged();
        }
    }

    // ---- What the screen asks for ----

    private int number(int index) {
        return data.get(index) & 0xFFFF;
    }

    private int large(int index) {
        return number(index) | number(index + 1) << 16;
    }

    private boolean flag(int flag) {
        return (number(FLAGS) & flag) != 0;
    }

    public int energy() { return large(STORED); }
    public ReactorStatus status() { return ReactorStatus.values()[Math.min(number(STATUS), ReactorStatus.values().length - 1)]; }
    public int setting() { return number(SETTING); }
    public int rod() { return number(ROD); }
    public int heat() { return number(HEAT); }
    public int target() { return number(AIM); }
    public boolean autoShutdown() { return flag(FLAG_AUTO); }
    public boolean throttleWhenFull() { return flag(FLAG_THROTTLE); }
    public boolean boost() { return flag(FLAG_BOOST); }
    /** Whether a port moves the rods. */
    public boolean remote() { return flag(FLAG_REMOTE); }
    public int countdown() { return number(COUNT); }
    /** Aether made in the last tick. */
    public int power() { return large(POWER); }
    public double gain() { return number(GAIN) / 10.0; }
    /** With what is lost without coolant. */
    public double cooling() { return number(COOLING) / 10.0; }
    public int workingCells() { return number(WORKING); }

    public FluidStack fluid(int tank) {
        int amount = number(FLUIDS + tank);
        return amount == 0 ? FluidStack.EMPTY : switch (tank) {
            case 0 -> new FluidStack(Fluids.WATER, amount);
            case 1 -> ModFluids.of(AetherMaterial.WINTERBREATH).stack(amount);
            case 2 -> ModFluids.of(AetherMaterial.DEUTERIUM).stack(amount);
            default -> ModFluids.of(AetherMaterial.AETHER_PLASMA).stack(amount);
        };
    }

    // ---- Clicks ----

    @Override
    public boolean clickMenuButton(Player player, int id) {
        ReactorModel model = reactor.model;
        if (id >= RODS && id <= RODS + ReactorModel.MAX_ROD) model.setSetting(id - RODS);
        else if (id >= TARGET && id <= TARGET + ReactorModel.MAX_TARGET / TARGET_STEP) model.setTarget((id - TARGET) * TARGET_STEP);
        else if (id == AUTO) model.setAutoShutdown(!model.autoShutdown());
        else if (id == THROTTLE) model.setThrottleWhenFull(!model.throttleWhenFull());
        else if (id == BOOST) model.setBoost(!model.boost());
        else if (id >= EMPTY && id < EMPTY + TANKS) reactor.emptyTank(reactor.tanks().get(id - EMPTY));
        else return false;
        reactor.setChanged();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), original = stack.copy();
        if (index < OWN_SLOTS) {
            if (!moveItemStackTo(stack, OWN_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!FuelCells.isCell(stack) || !moveItemStackTo(stack, 0, SPENT, false)) {
            int hotbar = slots.size() - 9;
            if (index < hotbar ? !moveItemStackTo(stack, hotbar, slots.size(), false) : !moveItemStackTo(stack, OWN_SLOTS, hotbar, false)) return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return !reactor.isRemoved() && stillValid(ContainerLevelAccess.create(reactor.getLevel(), reactor.getBlockPos()), player, ReactorContent.REACTOR.get());
    }
}
