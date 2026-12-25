package com.aetherworks.multiblock;

import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * The shape of an Aether Forge: 3 by 3 and 4 high, with the controller in the middle of the front face on the second
 * layer. The two blocks in the core stay empty, a vent caps it, and everything else is casing or up to four ports.
 */
public final class ForgePattern {
    public static final int MAX_PORTS = 4;
    /** Lowest and highest layer, counted from the controller. */
    private static final int BOTTOM = -1, TOP = 2;

    /** Whether a complete Aether Forge stands behind the controller at pos, which faces outward towards facing. */
    public static boolean matches(Level level, BlockPos pos, Direction facing) {
        return check(level, pos, facing, (at, expected) -> false);
    }

    /** Every position that does not fit yet, bottom layer first, with the block that belongs there. */
    public static Map<BlockPos, BlockState> mismatches(Level level, BlockPos pos, Direction facing) {
        Map<BlockPos, BlockState> wrong = new LinkedHashMap<>();
        check(level, pos, facing, (at, expected) -> {
            wrong.put(at, expected);
            return true;
        });
        return wrong;
    }

    /** Calls onWrong for each misfit and stops as soon as it returns false. Returns whether there were none. */
    private static boolean check(Level level, BlockPos pos, Direction facing, BiPredicate<BlockPos, BlockState> onWrong) {
        BlockPos centre = pos.relative(facing.getOpposite());
        boolean complete = true;
        int ports = 0;
        for (int y = BOTTOM; y <= TOP; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos at = centre.offset(x, y, z);
                    if (at.equals(pos)) continue;
                    BlockState expected = expected(x, y, z);
                    // Reading an unloaded position would load its chunk, so a forge that is only half loaded waits.
                    if (level.isLoaded(at)) {
                        BlockState found = level.getBlockState(at);
                        if (expected.isAir() ? found.isAir() : found.is(expected.getBlock())) continue;
                        if (expected.is(ForgeContent.CASING.get()) && found.is(ForgeContent.PORT.get()) && ++ports <= MAX_PORTS) continue;
                    }
                    complete = false;
                    if (!onWrong.test(at, expected)) return false;
                }
            }
        }
        return complete;
    }

    private static BlockState expected(int x, int y, int z) {
        boolean middle = x == 0 && z == 0;
        if (middle && y == TOP) return ForgeContent.VENT.get().defaultBlockState();
        if (middle && y != BOTTOM) return Blocks.AIR.defaultBlockState();
        return ForgeContent.CASING.get().defaultBlockState();
    }

    /** The controller of the complete forge that part belongs to, or null. */
    @Nullable
    public static BlockPos findController(Level level, BlockPos part) {
        for (BlockPos at : BlockPos.betweenClosed(part.offset(-2, -TOP, -2), part.offset(2, -BOTTOM, 2)))
            if (isPartOf(level, part, at)) return at.immutable();
        return null;
    }

    /** Whether a complete forge is run by the block at controller and includes part. */
    public static boolean isPartOf(Level level, BlockPos part, BlockPos controller) {
        if (!level.isLoaded(controller)) return false;
        BlockState state = level.getBlockState(controller);
        if (!isController(state)) return false;
        Direction facing = state.getValue(MachineBlock.FACING);
        BlockPos offset = part.subtract(controller.relative(facing.getOpposite()));
        return Math.abs(offset.getX()) <= 1 && Math.abs(offset.getZ()) <= 1 && offset.getY() >= BOTTOM && offset.getY() <= TOP
                && matches(level, controller, facing);
    }

    public static boolean isController(BlockState state) {
        return state.getBlock() instanceof MachineBlock machine && machine.type == MachineType.AETHER_FORGE;
    }

    private ForgePattern() {}
}
