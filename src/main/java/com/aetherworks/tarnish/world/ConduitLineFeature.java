package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A straight line of dead conduits on the ground, with pieces missing. */
public final class ConduitLineFeature extends Feature<NoneFeatureConfiguration> {
    public ConduitLineFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Direction way = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        var conduit = TarnishContent.DEAD_CONDUIT.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, way.getAxis());
        int length = 5 + random.nextInt(9), height = context.origin().getY();
        boolean any = false;
        for (int i = 0; i < length; i++) {
            BlockPos at = context.origin().relative(way, i);
            int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX(), at.getZ());
            // The line stays level. It ends at a slope that is too steep.
            if (Math.abs(ground - height) > 2) break;
            at = at.atY(height);
            if (random.nextInt(5) == 0 || !level.getBlockState(at).isAir() || !level.getBlockState(at.below()).is(TarnishContent.TARNISH_GROUND) && random.nextInt(3) != 0) continue;
            level.setBlock(at, conduit, Block.UPDATE_CLIENTS);
            any = true;
        }
        return any;
    }
}
