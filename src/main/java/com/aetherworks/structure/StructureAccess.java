package com.aetherworks.structure;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;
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
    public static IEnergyStorage energy(StructureController controller, @Nullable IEnergyStorage to) {
        if (to == null) return null;
        BooleanSupplier open = open(controller);
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return open.getAsBoolean() ? to.receiveEnergy(max, simulate) : 0; }
            @Override public int extractEnergy(int max, boolean simulate) { return open.getAsBoolean() ? to.extractEnergy(max, simulate) : 0; }
            @Override public int getEnergyStored() { return open.getAsBoolean() ? to.getEnergyStored() : 0; }
            @Override public int getMaxEnergyStored() { return to.getMaxEnergyStored(); }
            @Override public boolean canExtract() { return open.getAsBoolean() && to.canExtract(); }
            @Override public boolean canReceive() { return open.getAsBoolean() && to.canReceive(); }
        };
    }

    private StructureAccess() {}
}
