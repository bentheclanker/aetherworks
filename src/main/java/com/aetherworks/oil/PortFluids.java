package com.aetherworks.oil;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.List;
import java.util.stream.Stream;

/** What a port shows of a plant's tanks: some that can only be filled and some that can only be emptied. */
public record PortFluids(List<? extends FluidTank> in, List<? extends FluidTank> out, List<FluidTank> all) implements IFluidHandler {
    public PortFluids(List<? extends FluidTank> in, List<? extends FluidTank> out) {
        this(in, out, Stream.<FluidTank>concat(in.stream(), out.stream()).toList());
    }

    @Override public int getTanks() { return all.size(); }
    @Override public FluidStack getFluidInTank(int tank) { return all.get(tank).getFluid(); }
    @Override public int getTankCapacity(int tank) { return all.get(tank).getCapacity(); }
    @Override public boolean isFluidValid(int tank, FluidStack stack) { return tank < in.size() && in.get(tank).isFluidValid(stack); }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        for (FluidTank tank : in) if (tank.isFluidValid(resource)) return tank.fill(resource, action);
        return 0;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        for (FluidTank tank : out) if (FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)) return tank.drain(resource, action);
        return FluidStack.EMPTY;
    }

    @Override
    public FluidStack drain(int most, FluidAction action) {
        for (FluidTank tank : out) if (!tank.isEmpty()) return tank.drain(most, action);
        return FluidStack.EMPTY;
    }
}
