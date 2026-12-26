package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** What is left of a hall: two rows of pillars that rise from the sludge, and some of the beams on them. */
public final class HallFeature extends Feature<NoneFeatureConfiguration> {
    private static final int SPACING = 4, WIDTH = 6;

    public HallFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        int pillars = 3 + random.nextInt(2), top = TarnishWorld.SLUDGE_LEVEL + 4 + random.nextInt(4);
        boolean alongX = random.nextBoolean();
        boolean[][] whole = new boolean[2][pillars];
        for (int row = 0; row < 2; row++) for (int i = 0; i < pillars; i++) {
            BlockPos at = spot(context.origin(), alongX, i * SPACING, row * WIDTH);
            int ground = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, at.getX(), at.getZ());
            if (ground >= top - 2 || ground < TarnishWorld.SLUDGE_LEVEL - 14) continue;
            whole[row][i] = random.nextInt(3) != 0;
            int end = whole[row][i] ? top : ground + random.nextInt(top - ground);
            for (int y = ground - 1; y < end; y++) set(level, random, at.atY(y));
        }
        boolean any = false;
        for (int row = 0; row < 2; row++) for (int i = 0; i < pillars; i++) {
            any |= whole[row][i];
            if (i + 1 < pillars && whole[row][i] && whole[row][i + 1]) for (int step = 0; step <= SPACING; step++) set(level, random, spot(context.origin(), alongX, i * SPACING + step, row * WIDTH).atY(top));
            if (row == 0 && whole[0][i] && whole[1][i]) for (int step = 0; step <= WIDTH; step++) set(level, random, spot(context.origin(), alongX, i * SPACING, step).atY(top));
        }
        return any;
    }

    private static BlockPos spot(BlockPos origin, boolean alongX, int along, int across) {
        return alongX ? origin.offset(along, 0, across) : origin.offset(across, 0, along);
    }

    private static void set(WorldGenLevel level, RandomSource random, BlockPos pos) {
        BlockState there = level.getBlockState(pos);
        if (there.isAir() || there.is(TarnishContent.TARN_SLUDGE.get()) || there.is(TarnishContent.SLUDGE_ICE.get()) || there.is(TarnishContent.TARNISH_GROUND))
            level.setBlock(pos, (random.nextInt(4) == 0 ? TarnishContent.POLISHED_TARNSTONE : TarnishContent.TARNSTONE_BRICKS).get().defaultBlockState(), Block.UPDATE_CLIENTS);
    }
}
