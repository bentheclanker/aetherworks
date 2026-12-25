package com.aetherworks.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * A structure of a fixed shape, drawn in layers from the bottom up. A layer is drawn as seen from above by someone in
 * front of the controller: the last row is the front, and the first letter of a row is on the left. '.' is a place that must stay
 * empty, a space is one that does not matter. One layer or group of layers may be repeated.
 * <p>
 * The controller faces outward, and the shape turns with it. Blocks are read through a function that returns null for a
 * position that is not loaded, which never fits.
 */
public final class FixedPattern {
    /** What a letter stands for: which blocks fit, and the one that is shown and asked for. */
    private record Key(Predicate<BlockState> fits, Supplier<BlockState> example) {}

    private record Limit(Predicate<BlockState> counted, IntUnaryOperator most) {}

    private static final Key EMPTY = new Key(BlockState::isAir, Blocks.AIR::defaultBlockState);

    private final List<String[]> below, repeated, above;
    private final int min, max;
    private final char repeatKey;
    private final Map<Character, Key> keys;
    @Nullable private final Limit limit;
    private final int width, depth;
    /** Where the controller is: column, layer and row. The layer is always one below the repeated ones. */
    private final int cx, cy, cz;

    private FixedPattern(Builder b) {
        below = b.below;
        repeated = b.repeated;
        above = b.above;
        min = b.min;
        max = b.max;
        repeatKey = b.repeatKey;
        keys = Map.copyOf(b.keys);
        limit = b.limit;
        depth = below.getFirst().length;
        width = below.getFirst()[0].length();
        int x = -1, y = -1, z = -1;
        for (var layers : List.of(below, repeated, above)) for (String[] layer : layers) {
            if (layer.length != depth) throw new IllegalArgumentException("Layers differ in depth");
            for (String row : layer) {
                if (row.length() != width) throw new IllegalArgumentException("Rows differ in width");
                for (char c : row.toCharArray()) if (c != '.' && c != ' ' && c != b.controller && !keys.containsKey(c)) throw new IllegalArgumentException("No key for " + c);
            }
        }
        for (int layer = 0; layer < below.size(); layer++) for (int row = 0; row < depth; row++) {
            int column = below.get(layer)[row].indexOf(b.controller);
            if (column < 0) continue;
            if (x >= 0) throw new IllegalArgumentException("Two controllers");
            x = column;
            y = layer;
            z = row;
        }
        if (x < 0) throw new IllegalArgumentException("No controller below the repeated layers");
        cx = x;
        cy = y;
        cz = z;
    }

    public static Builder builder(char controller) {
        return new Builder(controller);
    }

    /** Layers are added from the bottom up. The controller must be in one of those below the repeated ones. */
    public static final class Builder {
        private final char controller;
        private final List<String[]> below = new ArrayList<>(), repeated = new ArrayList<>(), above = new ArrayList<>();
        private final Map<Character, Key> keys = new HashMap<>();
        private int min, max;
        private char repeatKey;
        @Nullable private Limit limit;

        private Builder(char controller) {
            this.controller = controller;
        }

        public Builder layer(String... rows) {
            (max == 0 ? below : above).add(rows);
            return this;
        }

        /**
         * A layer that is there min to max times. Another one is expected for as long as a block that fits the letter key is
         * found in its place. So key must be in the layer once, and must not fit what the layer above has in that place.
         */
        public Builder repeat(int min, int max, char key, String... rows) {
            if (this.max != 0 || min < 0 || max < Math.max(1, min)) throw new IllegalArgumentException("Bad repeat");
            this.min = min;
            this.max = max;
            repeatKey = key;
            repeated.add(rows);
            return this;
        }

        /** Any block that passes the test fits. The example is the one that is asked for when none is there. */
        public Builder key(char letter, Predicate<BlockState> fits, Supplier<? extends Block> example) {
            keys.put(letter, new Key(fits, () -> example.get().defaultBlockState()));
            return this;
        }

        public Builder key(char letter, Supplier<? extends Block> block) {
            return key(letter, state -> state.is(block.get()), block);
        }

        /** Allows only so many of some blocks, such as ports. The number may depend on how often the layer is repeated. */
        public Builder limit(Predicate<BlockState> counted, IntUnaryOperator most) {
            limit = new Limit(counted, most);
            return this;
        }

        public FixedPattern build() {
            return new FixedPattern(this);
        }
    }

    // ---- Shape ----

    public int minRepeats() {
        return min;
    }

    public int maxRepeats() {
        return max;
    }

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public int height(int repeats) {
        return below.size() + repeats + above.size();
    }

    private String[] layer(int y, int repeats) {
        if (y < below.size()) return below.get(y);
        return y < below.size() + repeats ? repeated.getFirst() : above.get(y - below.size() - repeats);
    }

    private BlockPos at(BlockPos controller, Direction facing, int x, int y, int z) {
        Direction right = facing.getCounterClockWise();
        return controller.offset(right.getStepX() * (x - cx) + facing.getStepX() * (z - cz), y - cy, right.getStepZ() * (x - cx) + facing.getStepZ() * (z - cz));
    }

    public BoundingBox area(BlockPos controller, Direction facing, int repeats) {
        return BoundingBox.fromCorners(at(controller, facing, 0, 0, 0), at(controller, facing, width - 1, height(repeats) - 1, depth - 1));
    }

    /** The letter that the drawing has for a position. A space if it is outside. */
    public char letter(BlockPos controller, Direction facing, int repeats, BlockPos pos) {
        Direction right = facing.getCounterClockWise();
        BlockPos d = pos.subtract(controller);
        int x = d.getX() * right.getStepX() + d.getZ() * right.getStepZ() + cx, z = d.getX() * facing.getStepX() + d.getZ() * facing.getStepZ() + cz, y = d.getY() + cy;
        return x < 0 || x >= width || z < 0 || z >= depth || y < 0 || y >= height(repeats) ? ' ' : layer(y, repeats)[z].charAt(x);
    }

    /** Every position with that letter, bottom layer first, then from back to front and from left to right. */
    public List<BlockPos> positions(BlockPos controller, Direction facing, int repeats, char letter) {
        List<BlockPos> found = new ArrayList<>();
        for (int y = 0; y < height(repeats); y++) for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++)
            if (layer(y, repeats)[z].charAt(x) == letter) found.add(at(controller, facing, x, y, z));
        return found;
    }

    /** The block shown for each cell, by layer from the bottom up, then row by row from the back. Null where the controller goes, air where nothing does. For the guide and tests. */
    public List<List<BlockState>> drawing(int repeats) {
        List<List<BlockState>> layers = new ArrayList<>();
        for (int y = 0; y < height(repeats); y++) {
            List<BlockState> cells = new ArrayList<>();
            for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) cells.add(x == cx && y == cy && z == cz ? null : example(layer(y, repeats)[z].charAt(x)));
            layers.add(cells);
        }
        return layers;
    }

    private BlockState example(char letter) {
        return letter == ' ' ? Blocks.AIR.defaultBlockState() : key(letter).example.get();
    }

    private Key key(char letter) {
        return letter == '.' ? EMPTY : keys.get(letter);
    }

    // ---- Looking at the world ----

    /** Reads only loaded positions. Level.isLoaded would not do: it is also true for a chunk that is still loading, and reading that one waits for it. */
    public static Function<BlockPos, BlockState> blocks(Level level) {
        return pos -> {
            if (level.isOutsideBuildHeight(pos)) return null;
            var chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
            return chunk == null ? null : chunk.getBlockState(pos);
        };
    }

    /** How often the repeated layer is there, at least {@link #minRepeats} and at most {@link #maxRepeats}. */
    public int repeats(Function<BlockPos, BlockState> blocks, BlockPos controller, Direction facing) {
        if (max == 0) return 0;
        String[] rows = repeated.getFirst();
        for (int z = 0; z < depth; z++) {
            int x = rows[z].indexOf(repeatKey);
            if (x < 0) continue;
            int count = 0;
            while (count < max) {
                BlockState state = blocks.apply(at(controller, facing, x, below.size() + count, z));
                if (state == null || !keys.get(repeatKey).fits.test(state)) break;
                count++;
            }
            return Math.max(min, count);
        }
        throw new IllegalStateException("The repeated layer has no " + repeatKey);
    }

    public boolean matches(Function<BlockPos, BlockState> blocks, BlockPos controller, Direction facing, int repeats) {
        return check(blocks, controller, facing, repeats, (at, expected) -> false);
    }

    /** Every position that does not fit, bottom layer first, with the block that belongs there. */
    public Map<BlockPos, BlockState> missing(Function<BlockPos, BlockState> blocks, BlockPos controller, Direction facing) {
        Map<BlockPos, BlockState> wrong = new LinkedHashMap<>();
        check(blocks, controller, facing, repeats(blocks, controller, facing), (at, expected) -> {
            wrong.put(at, expected);
            return true;
        });
        return wrong;
    }

    /** Calls onWrong for each misfit and stops as soon as it returns false. Returns whether there were none. */
    private boolean check(Function<BlockPos, BlockState> blocks, BlockPos controller, Direction facing, int repeats, BiPredicate<BlockPos, BlockState> onWrong) {
        boolean complete = true;
        int counted = 0, most = limit == null ? 0 : limit.most.applyAsInt(repeats);
        for (int y = 0; y < height(repeats); y++) {
            String[] rows = layer(y, repeats);
            for (int z = 0; z < depth; z++) for (int x = 0; x < width; x++) {
                char letter = rows[z].charAt(x);
                if (letter == ' ' || x == cx && y == cy && z == cz) continue;
                Key key = key(letter);
                BlockPos at = at(controller, facing, x, y, z);
                BlockState found = blocks.apply(at);
                if (found != null && key.fits.test(found) && (limit == null || !limit.counted.test(found) || ++counted <= most)) continue;
                complete = false;
                if (!onWrong.test(at, key.example.get())) return false;
            }
        }
        return complete;
    }
}
