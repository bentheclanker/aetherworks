package com.aetherworks.guide;

import com.aetherworks.config.Knob;
import com.aetherworks.machine.EngineFuel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Comparator;
import java.util.List;

/** What the Fuel Engine burns, at this world's settings, for the guide and JEI. */
public final class EngineFuels {
    public record Fuel(FluidStack bucket, EngineFuel data) {
        /** Aether for each tick. */
        public int output() {
            return Knob.GENERATOR_OUTPUT.scale(data.output());
        }

        /** Ticks that a bucket lasts. */
        public int ticks() {
            return data.ticks() * 1000 / EngineFuel.UNIT;
        }

        public int aether() {
            return output() * ticks();
        }

        public double corruption() {
            return data.corruption() * Knob.CORRUPTION_GAIN.get();
        }
    }

    /** Read from the data map, so it includes fuels that data packs add. The richest comes first. */
    public static List<Fuel> all() {
        return BuiltInRegistries.FLUID.stream().filter(EngineFuels::isSource).map(fluid -> new FluidStack(fluid, 1000)).filter(stack -> EngineFuel.of(stack) != null)
                .map(stack -> new Fuel(stack, EngineFuel.of(stack))).sorted(Comparator.comparingInt(Fuel::aether).reversed()).toList();
    }

    private static boolean isSource(Fluid fluid) {
        return fluid.isSource(fluid.defaultFluidState());
    }

    private EngineFuels() {}
}
