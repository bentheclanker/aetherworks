package com.aetherworks.worldgen;

import com.aetherworks.config.Knob;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;

/** Average number of veins per chunk, multiplied by the ore frequency setting when the chunk generates. */
public final class VeinFrequency extends RepeatingPlacement {
    public static final MapCodec<VeinFrequency> CODEC = Codec.floatRange(0, 16).fieldOf("per_chunk").xmap(VeinFrequency::new, f -> f.perChunk);

    private final float perChunk;

    public VeinFrequency(float perChunk) {
        this.perChunk = perChunk;
    }

    /** Rounds up or down at random so that the average is exact. */
    public static int roll(RandomSource random, double average) {
        int whole = Mth.floor(average);
        return random.nextDouble() < average - whole ? whole + 1 : whole;
    }

    @Override
    protected int count(RandomSource random, BlockPos pos) {
        return roll(random, perChunk * Knob.ORE_FREQUENCY.get());
    }

    @Override
    public PlacementModifierType<?> type() {
        return WorldgenContent.VEIN_FREQUENCY.get();
    }
}
