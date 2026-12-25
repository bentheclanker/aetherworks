package com.aetherworks.guide;

import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.recipe.MachineRecipe;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** What a recipe really takes and makes at this world's settings, for the guide and JEI. Upgrades are not counted. */
public final class MachineFigures {
    public static int ticks(MachineRecipe recipe) {
        return Math.max(1, (int) Math.round(recipe.time() / Knob.MACHINE_SPEED.get()));
    }

    /** Aether for the whole job. */
    public static int aether(MachineRecipe recipe) {
        return Knob.ENERGY_USE.scale(recipe.energy()) * ticks(recipe);
    }

    public static List<FluidStack> fluidOutputs(MachineRecipe recipe) {
        if (!recipe.machine().equals(MachineType.SLURRY_WASHER.id)) return recipe.fluidOutputs();
        return recipe.fluidOutputs().stream().map(fluid -> fluid.copyWithAmount(
                (fluid.is(ModFluids.SLUDGE.source().get()) ? Knob.SLUDGE_AMOUNT : Knob.SLURRY_YIELD).scale(fluid.getAmount()))).toList();
    }

    /** For example "6 s, 2,400 aether". */
    public static Component cost(MachineRecipe recipe) {
        return Component.translatable("guide.aetherworks.job", decimal(ticks(recipe) / 20.0), "%,d".formatted(aether(recipe)));
    }

    /** At most one decimal place, and none when it would be 0. */
    public static String decimal(double value) {
        long tenths = Math.round(value * 10);
        return tenths % 10 == 0 ? Long.toString(tenths / 10) : tenths / 10 + "." + tenths % 10;
    }

    private MachineFigures() {}
}
