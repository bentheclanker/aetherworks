package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Vexalite clusters on the rock faces around a point in the air. */
public final class ClusterFeature extends Feature<NoneFeatureConfiguration> {
    private static final int TRIES = 24;

    public ClusterFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        if (!level.isEmptyBlock(context.origin())) return false;
        boolean any = false;
        for (int i = 0; i < TRIES; i++) {
            BlockPos at = context.origin().offset(random.nextInt(7) - 3, random.nextInt(5) - 2, random.nextInt(7) - 3);
            Direction side = Direction.getRandom(random);
            BlockPos rock = at.relative(side.getOpposite());
            if (!level.isEmptyBlock(at) || !level.getBlockState(rock).is(TarnishKeys.ORE_REPLACEABLES)) continue;
            level.setBlock(at, TarnishContent.VEXALITE_CLUSTER.get().defaultBlockState().setValue(AmethystClusterBlock.FACING, side), Block.UPDATE_CLIENTS);
            any = true;
        }
        return any;
    }
}
