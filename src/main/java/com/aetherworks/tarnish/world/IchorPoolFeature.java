package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.HashSet;
import java.util.Set;

/** A small pool of ichor, one block deep, in a hollow that is closed on every side. */
public final class IchorPoolFeature extends Feature<NoneFeatureConfiguration> {
    public static final int SMALLEST = 5;

    public IchorPoolFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos middle = context.origin().atY(level.getHeight(Heightmap.Types.WORLD_SURFACE, context.origin().getX(), context.origin().getZ()) - 1);
        double radius = 1.6 + random.nextDouble() * 1.6;
        Set<BlockPos> pool = new HashSet<>();
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            BlockPos at = middle.offset(x, 0, z);
            if (x * x + z * z <= radius * radius && isGround(level, at) && isGround(level, at.below()) && level.isEmptyBlock(at.above())) pool.add(at);
        }
        // Takes away every place with an open side, until none is left.
        while (pool.removeIf(at -> {
            for (Direction side : Direction.Plane.HORIZONTAL) if (!pool.contains(at.relative(side)) && !isGround(level, at.relative(side))) return true;
            return false;
        }));
        if (pool.size() < SMALLEST) return false;
        for (BlockPos at : pool) level.setBlock(at, TarnishContent.ICHOR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        return true;
    }

    private static boolean isGround(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(TarnishContent.TARNISH_GROUND);
    }
}
