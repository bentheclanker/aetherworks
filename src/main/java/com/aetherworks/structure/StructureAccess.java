package com.aetherworks.structure;

import com.coreenergy.EnergyPort;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.BooleanSupplier;

/** Puts a handler behind a door that shuts when its structure breaks or unloads. Whoever still holds the handler then finds it empty. */
public final class StructureAccess {
    private static BooleanSupplier open(StructureController controller) {
        return () -> !controller.isRemoved() && controller.formed();
    }

    @Nullable
    public static IItemHandler items(StructureController controller, @Nullable IItemHandler to) {
        if (to == null) return null;
        BooleanSupplier open = open(controller);
        return new IItemHandler() {
            @Override public int getSlots() { return to.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return open.getAsBoolean() ? to.getStackInSlot(slot) : ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return open.getAsBoolean() ? to.insertItem(slot, stack, simulate) : stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return open.getAsBoolean() ? to.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return to.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return open.getAsBoolean() && to.isItemValid(slot, stack); }
        };
    }

    @Nullable
    public static IFluidHandler fluids(StructureController controller, @Nullable IFluidHandler to) {
        if (to == null) return null;
        BooleanSupplier open = open(controller);
        return new IFluidHandler() {
            @Override public int getTanks() { return to.getTanks(); }
            @Override public FluidStack getFluidInTank(int tank) { return open.getAsBoolean() ? to.getFluidInTank(tank) : FluidStack.EMPTY; }
            @Override public int getTankCapacity(int tank) { return to.getTankCapacity(tank); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return open.getAsBoolean() && to.isFluidValid(tank, stack); }
            @Override public int fill(FluidStack resource, FluidAction action) { return open.getAsBoolean() ? to.fill(resource, action) : 0; }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return open.getAsBoolean() ? to.drain(resource, action) : FluidStack.EMPTY; }
            @Override public FluidStack drain(int max, FluidAction action) { return open.getAsBoolean() ? to.drain(max, action) : FluidStack.EMPTY; }
        };
    }

    @Nullable
    public static EnergyPort energy(StructureController controller, @Nullable EnergyPort to) {
        if (to == null) return null;
        BooleanSupplier open = open(controller);
        return new EnergyPort() {
            @Override public long insert(long amount, boolean simulate) { return open.getAsBoolean() ? to.insert(amount, simulate) : 0; }
            @Override public long extract(long amount, boolean simulate) { return open.getAsBoolean() ? to.extract(amount, simulate) : 0; }
            @Override public long stored() { return open.getAsBoolean() ? to.stored() : 0; }
            @Override public long capacity() { return to.capacity(); }
            @Override public boolean canInsert() { return open.getAsBoolean() && to.canInsert(); }
            @Override public boolean canExtract() { return open.getAsBoolean() && to.canExtract(); }
        };
    }

    private StructureAccess() {}
}
