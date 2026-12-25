package com.aetherworks.corruption;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * Corruption is a value from 0 to MAX held by each chunk. Only loaded chunks are read or changed, and only from
 * the server thread. While corruption is switched off, stored values are kept but frozen, and everything reads as 0.
 */
public final class Corruption {
    public static final float MAX = 1000f;
    /** At or above these, the matching effect begins. */
    public static final float HAZE = 150f, CROPS = 300f, MUTATION = 450f, DAMAGE = 750f;
    public static final float PER_SLUDGE_BUCKET = 40f;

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

    /** Removes amount from every chunk within chunkRadius of pos. Not scaled. */
    public static void cleanse(ServerLevel level, BlockPos pos, int chunkRadius, float amount) {
        if (!enabled() || amount <= 0) return;
        int cx = SectionPos.blockToSectionCoord(pos.getX()), cz = SectionPos.blockToSectionCoord(pos.getZ());
        for (int x = cx - chunkRadius; x <= cx + chunkRadius; x++) {
            for (int z = cz - chunkRadius; z <= cz + chunkRadius; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null && stored(chunk) > 0) store(level, chunk, stored(chunk) - amount);
            }
        }
    }

    public static boolean enabled() {
        return AetherConfig.SERVER_SPEC.isLoaded() && AetherConfig.CORRUPTION.get();
    }

    /** The saved value, even while corruption is switched off. */
    public static float stored(LevelChunk chunk) {
        Float value = chunk.getExistingDataOrNull(CorruptionContent.ATTACHMENT.get());
        return value == null ? 0 : value;
    }

    /** Clean chunks hold no data at all, so they cost nothing to save or tick. */
    static void store(ServerLevel level, LevelChunk chunk, float value) {
        float clamped = Mth.clamp(value, 0, MAX);
        if (clamped == stored(chunk)) return;
        if (clamped > 0) chunk.setData(CorruptionContent.ATTACHMENT.get(), clamped);
        else chunk.removeData(CorruptionContent.ATTACHMENT.get());
        CorruptionTicker.track(level, chunk);
    }

    @Nullable
    private static LevelChunk loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ()));
    }

    private Corruption() {}
}
