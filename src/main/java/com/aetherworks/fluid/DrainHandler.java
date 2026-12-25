package com.aetherworks.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Destroys any fluid sent to it. Those that corrupt the land are refused unless it is powered by redstone. */
public record DrainHandler(Level level, BlockPos pos) implements IFluidHandler {
    @Override public int getTanks() { return 1; }
    @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
    @Override public int getTankCapacity(int tank) { return 1000; }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !Hazards.blocked(stack.getFluid()) || level.hasNeighborSignal(pos);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isFluidValid(0, resource)) return 0;
        int amount = Math.min(1000, resource.getAmount());
        if (action.execute() && level instanceof ServerLevel server) Hazards.spill(server, pos, resource.copyWithAmount(amount));
        return amount;
    }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
    @Override public FluidStack drain(int max, FluidAction action) { return FluidStack.EMPTY; }
}
