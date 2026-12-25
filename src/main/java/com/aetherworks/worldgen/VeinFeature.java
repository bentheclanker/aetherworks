package com.aetherworks.worldgen;

import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration.TargetBlockState;

/** A large flattened ellipsoid of ore: rich and patchy in the middle, thin at the edges. */
public final class VeinFeature extends Feature<VeinConfig> {
    /** A feature may only write 16 blocks from its own chunk, so veins stay safely inside that. */
    public static final int MAX_RADIUS = 14;
    /** How much of the centre's density is lost by the edge. */
    private static final double FALLOFF = 0.8;

    public VeinFeature() {
        super(VeinConfig.CODEC);
    }

    /** The size setting changes the amount of ore, so each radius grows by its cube root. */
    public static double radius(double base, double sizeSetting) {
        return Mth.clamp(base * Math.cbrt(sizeSetting), 1, MAX_RADIUS);
    }

    @Override
    public boolean place(FeaturePlaceContext<VeinConfig> context) {
        VeinConfig config = context.config();
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();

        double size = Knob.VEIN_SIZE.get();
        double along = radius(config.radius() * Mth.lerp(random.nextDouble(), 0.75, 1.15), size);
        double across = radius(config.radius() * Mth.lerp(random.nextDouble(), 0.6, 0.9), size);
        double up = radius(config.height() * Mth.lerp(random.nextDouble(), 0.75, 1.05), size);
        double angle = random.nextDouble() * Math.PI, cos = Math.cos(angle), sin = Math.sin(angle);
        double phaseX = random.nextDouble() * Mth.TWO_PI, phaseY = random.nextDouble() * Mth.TWO_PI, phaseZ = random.nextDouble() * Mth.TWO_PI;

        int reach = Mth.floor(Math.max(along, across)), reachUp = Mth.floor(up), placed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double a = (dx * cos + dz * sin) / along, b = (dz * cos - dx * sin) / across, flat = a * a + b * b;
                if (flat > 1) continue;
                for (int dy = -reachUp; dy <= reachUp; dy++) {
                    double distance = flat + dy * dy / (up * up);
                    if (distance > 1) continue;
                    // Slow waves through the rock leave rich and poor patches.
                    double patch = 1 + 0.6 * Math.sin(dx * 0.9 + phaseX) * Math.sin(dy * 0.8 + phaseY) + 0.3 * Math.sin(dz * 1.1 + phaseZ);
                    if (random.nextDouble() >= config.density() * (1 - FALLOFF * distance) * patch) continue;
                    pos.setWithOffset(origin, dx, dy, dz);
                    if (!level.isOutsideBuildHeight(pos) && level.ensureCanWrite(pos) && replace(level, pos, config, random)) placed++;
                }
            }
        }
        return placed > 0;
    }

    private static boolean replace(WorldGenLevel level, BlockPos pos, VeinConfig config, RandomSource random) {
        BlockState current = level.getBlockState(pos);
        for (TargetBlockState target : config.targets())
            if (target.target.test(current, random)) return level.setBlock(pos, target.state, Block.UPDATE_CLIENTS);
        return false;
    }
}
