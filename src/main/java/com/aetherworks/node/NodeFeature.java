package com.aetherworks.node;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.jetbrains.annotations.Nullable;

/** Places one node in the column it is given: floating just above the ground, or in a cave. */
public final class NodeFeature extends Feature<NoneFeatureConfiguration> {
    private static final float CAVE_CHANCE = 0.35f;
    private static final int FLOOR_REACH = 5;

    public NodeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos column = context.origin();
        BlockPos pos = null;
        if (level.dimensionType().hasCeiling()) {
            pos = findCave(level, random, column, level.getMinBuildHeight() + level.dimensionType().logicalHeight() - 8);
        } else {
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            // Nothing below: the void between End islands.
            if (ground <= level.getMinBuildHeight()) return false;
            if (random.nextFloat() < CAVE_CHANCE) pos = findCave(level, random, column, ground - 10);
            if (pos == null) pos = findSurface(level, random, column.atY(ground));
        }
        if (pos == null) return false;

        BlockState state = NodeFeatureContent.NODE.get().defaultBlockState()
                .setValue(AetherNodeBlock.WATERLOGGED, level.getBlockState(pos).is(Blocks.WATER));
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(pos) instanceof NodeBlockEntity node) node.setContents(NodeGenerator.roll(level, pos, random));
        return true;
    }

    @Nullable
    private static BlockPos findSurface(WorldGenLevel level, RandomSource random, BlockPos ground) {
        if (level.getBlockState(ground.below()).is(Blocks.WATER) && random.nextBoolean()) {
            BlockPos seabed = ground.atY(level.getHeight(Heightmap.Types.OCEAN_FLOOR, ground.getX(), ground.getZ()) + 1 + random.nextInt(2));
            if (level.getBlockState(seabed).is(Blocks.WATER)) return seabed;
        }
        // Leaves can hang over the spot, so look a little higher until there is room.
        BlockPos.MutableBlockPos pos = ground.above(1 + random.nextInt(2)).mutable();
        for (int i = 0; i < 12; i++, pos.move(0, 1, 0)) if (level.isEmptyBlock(pos)) return pos.immutable();
        return null;
    }

    /** Tries random heights for an open spot with a floor close below it. */
    @Nullable
    private static BlockPos findCave(WorldGenLevel level, RandomSource random, BlockPos column, int top) {
        int bottom = level.getMinBuildHeight() + 6;
        if (top <= bottom) return null;
        for (int attempt = 0; attempt < 32; attempt++) {
            BlockPos pos = column.atY(bottom + random.nextInt(top - bottom));
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) continue;
            for (int depth = 1; depth <= FLOOR_REACH; depth++) {
                BlockPos below = pos.below(depth);
                if (level.isEmptyBlock(below)) continue;
                if (!level.getFluidState(below).isEmpty()) break;
                // Hover one block clear of the floor where there is room.
                return depth > 2 ? pos.below(depth - 2) : pos;
            }
        }
        return null;
    }
}
