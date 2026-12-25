package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Decides from the blocks around a belt whether it is a corner. */
final class BeltLinks {
    /** Bends or straightens the belts around a block that has just changed, and the block itself. */
    static void refresh(Level level, BlockPos pos) {
        for (int y = -1; y <= 1; y++) {
            refreshOne(level, pos.above(y));
            for (Direction side : Direction.Plane.HORIZONTAL) refreshOne(level, pos.relative(side).above(y));
        }
    }

    private static void refreshOne(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BeltBlock) || state.getValue(BeltBlock.SHAPE).isSlope()) return;
        BlockState now = state.setValue(BeltBlock.SHAPE, flatShape(level, pos, state.getValue(BeltBase.FACING)));
        if (now != state) level.setBlock(pos, now, Block.UPDATE_CLIENTS);
    }

    /** A corner is fed from exactly one side and not from behind. */
    static BeltShape flatShape(Level level, BlockPos pos, Direction facing) {
        if (isFed(level, pos, facing)) return BeltShape.STRAIGHT;
        boolean left = isFed(level, pos, facing.getClockWise()), right = isFed(level, pos, facing.getCounterClockWise());
        return left == right ? BeltShape.STRAIGHT : left ? BeltShape.LEFT : BeltShape.RIGHT;
    }

    /** Whether something brings items onto a level belt at pos, moving in that direction. */
    private static boolean isFed(Level level, BlockPos pos, Direction dir) {
        BlockPos from = pos.relative(dir.getOpposite());
        if (!level.isLoaded(from)) return false;
        BlockState beside = level.getBlockState(from), below = level.getBlockState(from.below());
        return gives(beside, dir) && !leadsUp(beside) || leadsUp(below) && gives(below, dir);
    }

    static boolean leadsUp(BlockState state) {
        return state.getBlock() instanceof BeltBlock && state.getValue(BeltBlock.SHAPE) == BeltShape.UP;
    }

    /** Whether the block hands on items in that direction. */
    static boolean gives(BlockState state, Direction dir) {
        if (state.getBlock() instanceof BeltDeviceBlock) return state.getValue(BeltBase.FACING) != dir.getOpposite();
        return (state.getBlock() instanceof BeltBlock || state.getBlock() instanceof LoaderBlock) && state.getValue(BeltBase.FACING) == dir;
    }

    private BeltLinks() {}
}
