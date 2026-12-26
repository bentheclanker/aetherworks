package com.aetherworks.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Rules about where a rift may stand and where a traveller may be put down. */
public final class RiftGround {
    /** Only air, plants and thin fluids give way to a rift. Anything that holds something or was built stays. */
    static boolean gives(BlockState state) {
        return state.isAir() || state.canBeReplaced() && !state.hasBlockEntity();
    }

    private static boolean isOpen(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return gives(state) && state.getFluidState().isEmpty() && !state.is(BlockTags.FIRE);
    }

    private static boolean holds(BlockGetter level, BlockPos ground) {
        BlockState state = level.getBlockState(ground);
        return state.isFaceSturdy(level, ground, Direction.UP) && state.getFluidState().isEmpty() && !state.is(BlockTags.LEAVES)
                && !state.is(BlockTags.CAMPFIRES) && !state.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }

    /** Whether someone can stand with their feet at pos without harm. */
    public static boolean canStand(BlockGetter level, BlockPos pos) {
        return holds(level, pos.below()) && isOpen(level, pos) && isOpen(level, pos.above());
    }

    /** Whether a rift can stand at pos with room to step out on every side. The ground around it may be one block higher or lower. */
    public static boolean isSafe(BlockGetter level, BlockPos pos) {
        if (!canStand(level, pos)) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x == 0 && z == 0) continue;
            BlockPos side = pos.offset(x, 0, z);
            if (!canStand(level, side) && !canStand(level, side.above()) && !canStand(level, side.below())) return false;
        }
        return true;
    }

    /** The nearest place to stand around pos, or null. Pos itself is left out. The chunks are loaded if they are not, so only ask on arrival. */
    @Nullable
    static BlockPos beside(BlockGetter level, BlockPos pos, int range) {
        BlockPos best = null;
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-range, -range, -range), pos.offset(range, range, range))) {
            if (at.getX() == pos.getX() && at.getZ() == pos.getZ() || best != null && best.distSqr(pos) <= at.distSqr(pos)) continue;
            if (canStand(level, at)) best = at.immutable();
        }
        return best;
    }

    private RiftGround() {}
}
