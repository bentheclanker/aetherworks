package com.aetherworks.corruption;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Corruption is a value from 0 to MAX held by each chunk. Only loaded chunks are read or changed, and only from
 * the server thread. While corruption is switched off, stored values are kept but frozen, and everything reads as 0.
 */
public final class Corruption {
    /** The natural level of a chunk, from 0 to MAX. It must depend on nothing but the place, and is asked for loaded chunks only. */
    public interface Base {
        float at(ServerLevel level, LevelChunk chunk);
    }

    /** Dimensions whose land is corrupted by nature. Everywhere else the base is 0. */
    private static final Map<ResourceKey<Level>, Base> BASES = new ConcurrentHashMap<>();
    /** How far below its base cleansing can bring a chunk. The land slowly returns to the base. */
    public static final float BELOW_BASE = 150f;

    public static final float MAX = 1000f;
    /** At or above these, the matching effect begins. */
    public static final float HAZE = 150f, CROPS = 300f, MUTATION = 450f, DAMAGE = 750f;
    public static final float PER_SLUDGE_BUCKET = 40f;

    /** Gives a dimension a natural level. Call it while the mod is made. */
    public static void setBase(ResourceKey<Level> dimension, Base base) {
        BASES.put(dimension, base);
    }

    /** For tests only. */
    public static void removeBase(ResourceKey<Level> dimension) {
        BASES.remove(dimension);
    }

    /** The natural level at pos, or 0 if the chunk is not loaded. The same whether corruption is switched on or not. */
    public static float base(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = loaded(level, pos);
        return chunk == null ? 0 : base(chunk);
    }

    static float base(LevelChunk chunk) {
        if (BASES.isEmpty() || !(chunk.getLevel() instanceof ServerLevel level)) return 0;
        Base base = BASES.get(level.dimension());
        return base == null ? 0 : Mth.clamp(base.at(level, chunk), 0, MAX);
    }

    /** The lowest level that cleansing can reach here. */
    static float floor(LevelChunk chunk) {
        return Math.max(0, base(chunk) - BELOW_BASE);
    }

    /** Whether cleansing would change anything at pos. */
    public static boolean canCleanse(ServerLevel level, BlockPos pos) {
        LevelChunk chunk = enabled() ? loaded(level, pos) : null;
        return chunk != null && stored(chunk) > floor(chunk);
    }

    /** Adds corruption to the chunk at pos, scaled by Knob.CORRUPTION_GAIN. Does nothing when corruption is switched off. */
    public static void add(ServerLevel level, BlockPos pos, float amount) {
        if (!enabled() || amount <= 0) return;
        LevelChunk chunk = loaded(level, pos);
        if (chunk != null) store(level, chunk, stored(chunk) + amount * (float) Knob.CORRUPTION_GAIN.get());
    }

    public static float get(ServerLevel level, BlockPos pos) {
        if (!enabled()) return 0;
        LevelChunk chunk = loaded(level, pos);
        return chunk == null ? 0 : stored(chunk);
    }

    /** Sets the exact value, ignoring the difficulty settings. Returns false if the chunk is not loaded. */
    public static boolean set(ServerLevel level, BlockPos pos, float value) {
        LevelChunk chunk = loaded(level, pos);
        if (chunk == null) return false;
        store(level, chunk, value);
        return true;
    }

    /** Removes amount from every chunk within chunkRadius of pos, but only down to {@link #BELOW_BASE} below its base. Not scaled. */
    public static void cleanse(ServerLevel level, BlockPos pos, int chunkRadius, float amount) {
        if (!enabled() || amount <= 0) return;
        int cx = SectionPos.blockToSectionCoord(pos.getX()), cz = SectionPos.blockToSectionCoord(pos.getZ());
        for (int x = cx - chunkRadius; x <= cx + chunkRadius; x++) {
            for (int z = cz - chunkRadius; z <= cz + chunkRadius; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                float value = stored(chunk), floor = floor(chunk);
                if (value > floor) store(level, chunk, Math.max(floor, value - amount));
            }
        }
    }

    public static boolean enabled() {
        return AetherConfig.SERVER_SPEC.isLoaded() && AetherConfig.CORRUPTION.get();
    }

    /** The saved value, even while corruption is switched off. Without one, a chunk is at its base. */
    public static float stored(LevelChunk chunk) {
        Float value = chunk.getExistingDataOrNull(CorruptionContent.ATTACHMENT.get());
        return value == null ? base(chunk) : value;
    }

    /** Whether the level was ever changed and has not returned to its base. */
    public static boolean isChanged(LevelChunk chunk) {
        return chunk.hasData(CorruptionContent.ATTACHMENT.get());
    }

    /** Chunks at their base hold no data at all, so they cost nothing to save or tick. */
    static void store(ServerLevel level, LevelChunk chunk, float value) {
        float clamped = Mth.clamp(value, 0, MAX);
        if (clamped == stored(chunk)) return;
        if (clamped != base(chunk)) chunk.setData(CorruptionContent.ATTACHMENT.get(), clamped);
        else chunk.removeData(CorruptionContent.ATTACHMENT.get());
        CorruptionTicker.track(level, chunk);
    }

    @Nullable
    private static LevelChunk loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private Corruption() {}
}
