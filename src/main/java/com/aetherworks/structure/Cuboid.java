package com.aetherworks.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A hollow box of any size: one kind of block along its edges, more kinds in its faces, and an inside that is empty or
 * holds certain blocks. The controller is in a face and looks outward, in any of the six directions.
 */
public final class Cuboid {
    public static final int MIN = 3;

    /** Tests a block in a face. Outward is the direction that face looks in, so that controllers can be made to do the same. */
    public interface Face {
        boolean test(BlockState state, Direction outward);
    }

    /** Hears of every block that fits, so that parts can be counted in the same pass. Only count on it if the box turns out whole. */
    public interface Visitor {
        /** pos changes after the call. Outward is null along the edges and inside. */
        void visit(BlockPos pos, BlockState state, @Nullable Direction outward);
    }

    /**
     * Either the whole box, or the first thing wrong with it: at wrong, expected belongs, and air means that something is in
     * the way. If a wall cannot be found at all, wrong is null and open is the direction in which it was looked for. All are
     * null if part of the box is not loaded.
     */
    public record Result(@Nullable BoundingBox box, @Nullable BlockPos wrong, @Nullable BlockState expected, @Nullable Direction open) {
        public boolean complete() {
            return box != null;
        }

        /** The room within the walls. Only for a whole box. */
        public BoundingBox inside() {
            return box.inflatedBy(-1);
        }
    }

    private static final Result NOT_LOADED = new Result(null, null, null, null);

    private final Predicate<BlockState> edge, inside;
    private final Face face;
    private final Supplier<? extends Block> example;

    /** @param example the block that is asked for wherever the shell has a hole */
    public Cuboid(Predicate<BlockState> edge, Face face, Predicate<BlockState> inside, Supplier<? extends Block> example) {
        this.edge = edge;
        this.face = face;
        this.inside = inside;
        this.example = example;
    }

    /**
     * Looks for the box behind a controller. Reads each block about once, so call it only when something changed.
     *
     * @param blocks  returns null for a position that is not loaded, as {@link FixedPattern#blocks} does
     * @param max     longest side allowed, walls included
     */
    public Result find(Function<BlockPos, BlockState> blocks, BlockPos controller, Direction facing, int max, Visitor visitor) {
        BlockPos start = controller.relative(facing.getOpposite());
        BlockState first = blocks.apply(start);
        if (first == null) return NOT_LOADED;
        // The walk below needs somewhere to stand.
        if (isShell(first)) return wrong(start, Blocks.AIR.defaultBlockState());

        int[] reach = new int[6];
        for (Direction way : Direction.values()) {
            BlockPos hole = null;
            for (int n = 1; ; n++) {
                BlockPos at = start.relative(way, n);
                // Together with the way back the room may be max - 2 long.
                if (n + reach[way.getOpposite().ordinal()] > max - 1) return hole == null ? new Result(null, null, null, way) : wrong(hole, example.get().defaultBlockState());
                BlockState state = blocks.apply(at);
                if (state == null) return NOT_LOADED;
                if (isShell(state)) {
                    reach[way.ordinal()] = n;
                    break;
                }
                if (walls(blocks, at, way) >= 3) hole = at;
            }
        }
        // Reach counts the wall itself, so this is the outside.
        BoundingBox box = new BoundingBox(start.getX() - reach[Direction.WEST.ordinal()], start.getY() - reach[Direction.DOWN.ordinal()], start.getZ() - reach[Direction.NORTH.ordinal()],
                start.getX() + reach[Direction.EAST.ordinal()], start.getY() + reach[Direction.UP.ordinal()], start.getZ() + reach[Direction.SOUTH.ordinal()]);
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int y = box.minY(); y <= box.maxY(); y++) for (int z = box.minZ(); z <= box.maxZ(); z++) for (int x = box.minX(); x <= box.maxX(); x++) {
            BlockState state = blocks.apply(at.set(x, y, z));
            if (state == null) return NOT_LOADED;
            Direction outward = null;
            int walls = 0;
            if (x == box.minX() || x == box.maxX()) {
                outward = x == box.minX() ? Direction.WEST : Direction.EAST;
                walls++;
            }
            if (y == box.minY() || y == box.maxY()) {
                outward = y == box.minY() ? Direction.DOWN : Direction.UP;
                walls++;
            }
            if (z == box.minZ() || z == box.maxZ()) {
                outward = z == box.minZ() ? Direction.NORTH : Direction.SOUTH;
                walls++;
            }
            if (walls != 1) outward = null;
            if (walls == 0 ? !inside.test(state) : walls == 1 ? !face.test(state, outward) : !edge.test(state))
                return wrong(at.immutable(), walls == 0 ? Blocks.AIR.defaultBlockState() : example.get().defaultBlockState());
            visitor.visit(at, state, outward);
        }
        return new Result(box, null, null, null);
    }

    private static Result wrong(BlockPos pos, BlockState expected) {
        return new Result(null, pos, expected, null);
    }

    private boolean isShell(BlockState state) {
        if (edge.test(state)) return true;
        for (Direction outward : Direction.values()) if (face.test(state, outward)) return true;
        return false;
    }

    /** How many of the four neighbours across the way are shell. In a hole in a wall that is most of them, and in a room few. */
    private int walls(Function<BlockPos, BlockState> blocks, BlockPos pos, Direction way) {
        int count = 0;
        for (Direction side : Direction.values()) {
            if (side.getAxis() == way.getAxis()) continue;
            BlockState state = blocks.apply(pos.relative(side));
            if (state != null && isShell(state)) count++;
        }
        return count;
    }
}
