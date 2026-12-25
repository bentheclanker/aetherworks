package com.aetherworks.node;

import com.aetherworks.config.Knob;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

/** Passes once in a number of chunks on average, adjusted by the node frequency setting. */
public final class NodeFrequencyFilter extends PlacementFilter {
    public static final MapCodec<NodeFrequencyFilter> CODEC = ExtraCodecs.POSITIVE_INT.fieldOf("chunks")
            .xmap(NodeFrequencyFilter::new, f -> f.chunks);
    private final int chunks;

    public NodeFrequencyFilter(int chunks) {
        this.chunks = chunks;
    }

    @Override
    protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
        return random.nextFloat() < Knob.NODE_FREQUENCY.get() / chunks;
    }

    @Override
    public PlacementModifierType<?> type() {
        return NodeFeatureContent.FREQUENCY_FILTER.get();
    }
}
