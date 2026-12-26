package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** A huge cogwheel of rust that sticks out of the ground, more or less upright. */
public final class GearFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SMALLEST = 4, LARGEST = 8, TEETH = 8;

    public GearFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        int radius = SMALLEST + random.nextInt(LARGEST - SMALLEST + 1), reach = radius + 2;
        BlockPos centre = context.origin().above(random.nextInt(radius) - radius / 4);
        if (!level.getBlockState(context.origin().below()).is(TarnishContent.TARNISH_GROUND)) return false;
        // It leans to one side, by up to one block in two.
        double lean = (random.nextDouble() - 0.5), turn = random.nextDouble() * Math.PI;
        boolean alongX = random.nextBoolean();
        BlockState rust = TarnishContent.RUST_PLATE.get().defaultBlockState();
        for (int u = -reach; u <= reach; u++) for (int v = -reach; v <= reach; v++) {
            double r = Math.sqrt(u * u + v * v), angle = Math.atan2(v, u) + turn;
            boolean tooth = r <= radius + 1.6 && Math.floorMod((int) Math.floor(angle / Math.PI * TEETH), 2) == 0;
            boolean rim = r <= radius + 0.4 && r > radius - 1.8, hub = r <= 1.6 && r > 0.5, spoke = r <= radius && r > 0.5 && (Math.abs(Math.sin(angle * 2)) * r < 0.8);
            if (!(tooth && r > radius - 1 || rim || hub || spoke)) continue;
            int side = (int) Math.round(v * lean);
            for (int thick = 0; thick < (radius > 5 ? 2 : 1); thick++) {
                BlockPos at = alongX ? centre.offset(u, v, side + thick) : centre.offset(side + thick, v, u);
                if (level.isOutsideBuildHeight(at)) continue;
                BlockState there = level.getBlockState(at);
                // Ragged with age: some blocks are missing.
                if ((there.isAir() || there.is(TarnishContent.TARNISH_GROUND)) && random.nextInt(12) != 0) level.setBlock(at, rust, Block.UPDATE_CLIENTS);
            }
        }
        return true;
    }
}
