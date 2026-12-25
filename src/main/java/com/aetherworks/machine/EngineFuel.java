package com.aetherworks.machine;

import com.aetherworks.Aetherworks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;
import org.jetbrains.annotations.Nullable;

/**
 * What a fluid does in the Fuel Engine. The list is data/aetherworks/data_maps/fluid/engine_fuel.json, so data packs can add to it.
 *
 * @param unitEnergy aether from one unit of {@link #UNIT} mB. A multiple of output, so that nothing is lost to rounding.
 * @param output     aether for each tick
 * @param corruption corruption for a whole bucket
 */
public record EngineFuel(int unitEnergy, int output, float corruption) {
    /** The engine burns this many mB at a time. */
    public static final int UNIT = 10;

    public static final Codec<EngineFuel> CODEC = RecordCodecBuilder.<EngineFuel>create(i -> i.group(
            Codec.intRange(1, 1_000_000).fieldOf("unit_energy").forGetter(EngineFuel::unitEnergy),
            Codec.intRange(1, 10_000).fieldOf("output").forGetter(EngineFuel::output),
            Codec.floatRange(0, 1000).optionalFieldOf("corruption", 0f).forGetter(EngineFuel::corruption)
    ).apply(i, EngineFuel::new)).validate(fuel -> fuel.unitEnergy % fuel.output == 0 ? DataResult.success(fuel)
            : DataResult.error(() -> "unit_energy " + fuel.unitEnergy + " is not a multiple of output " + fuel.output));

    public static final DataMapType<Fluid, EngineFuel> DATA_MAP = DataMapType.builder(Aetherworks.id("engine_fuel"), Registries.FLUID, CODEC).synced(CODEC, true).build();

    /** Null if the engine cannot burn it. */
    @Nullable
    public static EngineFuel of(FluidStack fluid) {
        return fluid.isEmpty() ? null : fluid.getFluidHolder().getData(DATA_MAP);
    }

    /** How long one unit burns. */
    public int ticks() {
        return unitEnergy / output;
    }

    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class Registration {
        @SubscribeEvent
        static void register(RegisterDataMapTypesEvent event) {
            event.register(DATA_MAP);
        }

        private Registration() {}
    }
}
