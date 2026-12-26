package com.aetherworks.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Looks for safe ground at the far side of a rift, a few columns each tick. The land is made in the background: a chunk
 * is only asked for, and looked at once it is there. If there is no safe ground anywhere near, a platform is built.
 */
public final class RiftSearch {
    static final int RADIUS = 64;
    private static final int COLUMNS = 24, RENEW = 20;
    /** Lets go of the chunks by itself, even if the rift is gone. */
    private static final TicketType<ChunkPos> TICKET = TicketType.create("aetherworks_rift", Comparator.comparingLong(ChunkPos::toLong), 100);
    private static final int PLATFORM = 2;

    private final ServerLevel level;
    private final BlockPos centre;
    private final List<ChunkPos> chunks = new ArrayList<>();
    /** Columns of the chunk that is being looked at, nearest first. */
    @Nullable private List<BlockPos> columns;
    private int chunk, column, age;

    /** Only x and z of the target count. */
    public RiftSearch(ServerLevel level, BlockPos target, int radius) {
        this.level = level;
        this.centre = level.getWorldBorder().clampToBounds(target).atY(0);
        int cx = SectionPos.blockToSectionCoord(centre.getX()), cz = SectionPos.blockToSectionCoord(centre.getZ()), reach = radius >> 4;
        for (int x = -reach; x <= reach; x++) for (int z = -reach; z <= reach; z++) if (x * x + z * z <= reach * reach) chunks.add(new ChunkPos(cx + x, cz + z));
        chunks.sort(Comparator.comparingDouble(c -> c.getMiddleBlockPosition(0).distSqr(centre)));
    }

    /** One tick of work. Returns the place for the lower half of the rift once it is known; a platform is then already there. */
    @Nullable
    public BlockPos step() {
        age++;
        return chunk < chunks.size() ? look() : platform();
    }

    @Nullable
    private BlockPos look() {
        ChunkPos at = chunks.get(chunk);
        LevelChunk loaded = request(at);
        if (loaded == null) return null;
        if (columns == null) {
            columns = new ArrayList<>();
            column = 0;
            // The outermost columns are left out, because their neighbours may lie in chunks that do not exist yet.
            for (int x = 1; x < 15; x++) for (int z = 1; z < 15; z++) columns.add(at.getBlockAt(x, 0, z));
            columns.sort(Comparator.comparingDouble(c -> c.distSqr(centre)));
        }
        for (int i = 0; i < COLUMNS && column < columns.size(); i++) {
            BlockPos spot = columns.get(column++);
            spot = spot.atY(loaded.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spot.getX(), spot.getZ()) + 1);
            if (level.getWorldBorder().isWithinBounds(spot) && spot.getY() + 2 < level.getMaxBuildHeight() && RiftGround.isSafe(loaded, spot)) return spot;
        }
        if (column >= columns.size()) {
            columns = null;
            chunk++;
        }
        return null;
    }

    /** The chunk if it is complete. Otherwise it is made in the background. */
    @Nullable
    private LevelChunk request(ChunkPos at) {
        if (age % RENEW == 1) level.getChunkSource().addRegionTicket(TICKET, at, 0, at);
        LevelChunk loaded = level.getChunkSource().getChunkNow(at.x, at.z);
        if (loaded == null && age % RENEW != 1) level.getChunkSource().addRegionTicket(TICKET, at, 0, at);
        return loaded;
    }

    /** Five by five blocks above everything that is there. */
    @Nullable
    private BlockPos platform() {
        ChunkPos from = new ChunkPos(centre.offset(-PLATFORM, 0, -PLATFORM)), to = new ChunkPos(centre.offset(PLATFORM, 0, PLATFORM));
        boolean ready = true;
        for (int x = from.x; x <= to.x; x++) for (int z = from.z; z <= to.z; z++) ready &= request(new ChunkPos(x, z)) != null;
        if (!ready) return null;
        int top = level.getMinBuildHeight();
        for (int x = -PLATFORM; x <= PLATFORM; x++) for (int z = -PLATFORM; z <= PLATFORM; z++)
            top = Math.max(top, level.getHeight(Heightmap.Types.WORLD_SURFACE, centre.getX() + x, centre.getZ() + z));
        BlockPos middle = centre.atY(Math.min(top, level.getMaxBuildHeight() - 5));
        BlockState stone = TarnishContent.TARNSTONE_BRICKS.get().defaultBlockState();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-PLATFORM, 0, -PLATFORM), middle.offset(PLATFORM, 0, PLATFORM)))
            if (RiftGround.gives(level.getBlockState(at))) level.setBlock(at, stone, Block.UPDATE_ALL);
        return middle.above();
    }
}
