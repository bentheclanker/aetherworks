package com.aetherworks.oil;

import com.aetherworks.fluid.ModFluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.function.Predicate;

/** A tank that may become too small for what is in it. It then keeps everything, but takes no more until there is room again. */
public class OilTank extends FluidTank {
    private final Runnable changed;

    public OilTank(int capacity, Predicate<FluidStack> validator, Runnable changed) {
        super(capacity, validator);
        this.changed = changed;
    }

    /** For one fluid only. */
    public OilTank(int capacity, ModFluids.Entry fluid, Runnable changed) {
        this(capacity, stack -> stack.is(fluid.source().get()), changed);
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        return getSpace() <= 0 ? 0 : super.fill(resource, action);
    }

    @Override
    protected void onContentsChanged() {
        changed.run();
    }
}
