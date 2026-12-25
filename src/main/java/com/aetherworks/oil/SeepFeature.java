package com.aetherworks.oil;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Tar sand on the ground, or on the sea floor, above the middle of an oil field. Tried once in every new chunk. */
public final class SeepFeature extends Feature<NoneFeatureConfiguration> {
    static final int RANGE = 5, FEWEST = 12, MOST = 24;

    public SeepFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        ChunkPos chunk = new ChunkPos(context.origin());
        // The saved list belongs to the server thread, so this only asks the seed.
        OilField field = OilFields.rolled(context.level().getLevel(), Math.floorDiv(chunk.x, OilFields.CELL), Math.floorDiv(chunk.z, OilFields.CELL));
        return field != null && field.x() == chunk.x && field.z() == chunk.z && seep(context.level(), chunk.getMiddleBlockPosition(0), context.random());
    }

    /** Lays a patch around a column. It stays within the chunk if that is in the middle of one. */
    static boolean seep(WorldGenLevel level, BlockPos middle, RandomSource random) {
        record Spot(BlockPos pos, double distance) {}
        List<Spot> spots = new ArrayList<>();
        for (int x = -RANGE; x <= RANGE; x++) for (int z = -RANGE; z <= RANGE; z++) {
            double distance = Math.sqrt(x * x + z * z);
            // The uneven edge makes it look spilled rather than drawn with a compass.
            if (distance <= RANGE) spots.add(new Spot(middle.offset(x, 0, z), distance + random.nextDouble() * 2));
        }
        spots.sort(Comparator.comparingDouble(Spot::distance));
        int left = FEWEST + random.nextInt(MOST - FEWEST + 1);
        boolean placed = false;
        for (Spot spot : spots) {
            if (left == 0) break;
            BlockPos ground = spot.pos.atY(level.getHeight(Heightmap.Types.OCEAN_FLOOR, spot.pos.getX(), spot.pos.getZ()) - 1);
            if (!soaks(level.getBlockState(ground))) continue;
            level.setBlock(ground, OilContent.TAR_SAND.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            left--;
            placed = true;
        }
        return placed;
    }

    private static boolean soaks(BlockState ground) {
        return ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND) || ground.is(BlockTags.BASE_STONE_OVERWORLD) || ground.is(Blocks.GRAVEL)
                || ground.is(Blocks.CLAY) || ground.is(Blocks.SANDSTONE) || ground.is(BlockTags.TERRACOTTA);
    }
}
