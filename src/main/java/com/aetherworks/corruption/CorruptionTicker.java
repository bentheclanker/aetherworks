package com.aetherworks.corruption;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2FloatOpenHashMap;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Fades and spreads corruption. Only chunks that are loaded and differ from their base are visited. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class CorruptionTicker {
    private static final int INTERVAL = 100;
    /** Share of the difference between two neighbours that moves each interval. */
    private static final float SPREAD_RATE = 0.01f;
    /** Below this a chunk keeps its corruption, so that small amounts fade instead of creeping forever. */
    private static final float SPREAD_FROM = 50f;
    private static final float DECAY_FLAT = 0.1f, DECAY_SHARE = 0.0004f;

    /** Touched only by the server thread. */
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<LevelChunk>> TRACKED = new HashMap<>();

    static void track(ServerLevel level, LevelChunk chunk) {
        long key = chunk.getPos().toLong();
        if (Corruption.isChanged(chunk)) TRACKED.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>()).put(key, chunk);
        else untrack(level, key);
    }

    private static void untrack(ServerLevel level, long key) {
        var chunks = TRACKED.get(level);
        if (chunks != null) chunks.remove(key);
    }

    /** A copy, because storing a value changes the tracked chunks. */
    private static List<LevelChunk> corrupted(ServerLevel level) {
        var chunks = TRACKED.get(level);
        return chunks == null ? List.of() : List.copyOf(chunks.values());
    }

    /** Sum over every loaded chunk that is not at its base. */
    public static double total(ServerLevel level) {
        return corrupted(level).stream().mapToDouble(Corruption::stored).sum();
    }

    public static void step(ServerLevel level) {
        if (!Corruption.enabled()) return;
        spread(level);
        decay(level);
    }

    /** Moves corruption from worse chunks to better loaded neighbours without creating or losing any. Only what is above the base of a chunk moves. */
    public static void spread(ServerLevel level) {
        // The cap keeps extreme settings from pushing out more than a chunk holds.
        float rate = Math.min(0.2f, SPREAD_RATE * (float) Knob.CORRUPTION_SPREAD.get());
        var change = new Reference2FloatOpenHashMap<LevelChunk>();
        for (LevelChunk chunk : corrupted(level)) {
            float value = excess(chunk);
            if (value < SPREAD_FROM) continue;
            ChunkPos pos = chunk.getPos();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                LevelChunk next = level.getChunkSource().getChunkNow(pos.x + side.getStepX(), pos.z + side.getStepZ());
                if (next == null) continue;
                // Land cleansed below its base pulls no harder than clean land, or a chunk could push out more than its excess.
                float flow = (value - Math.max(0, excess(next))) * rate;
                // A neighbour with a high base may have little room left, and up to four chunks push at once.
                flow = Math.min(flow, (Corruption.MAX - Corruption.stored(next)) / 4);
                if (flow <= 0) continue;
                change.addTo(chunk, -flow);
                change.addTo(next, flow);
            }
        }
        change.reference2FloatEntrySet().forEach(e -> Corruption.store(level, e.getKey(), Corruption.stored(e.getKey()) + e.getFloatValue()));
    }

    private static float excess(LevelChunk chunk) {
        return Corruption.stored(chunk) - Corruption.base(chunk);
    }

    /** Every chunk returns to its base, from above or from below. */
    public static void decay(ServerLevel level) {
        float scale = (float) Knob.CORRUPTION_DECAY.get();
        for (LevelChunk chunk : corrupted(level)) {
            float base = Corruption.base(chunk), excess = Corruption.stored(chunk) - base;
            float left = Math.max(0, Math.abs(excess) - (DECAY_FLAT + Math.abs(excess) * DECAY_SHARE) * scale);
            Corruption.store(level, chunk, base + Math.signum(excess) * left);
        }
    }

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        // Game time stands still while the game is frozen, so the interval check alone would run every tick.
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % INTERVAL == 0 && level.tickRateManager().runsNormally()) step(level);
    }

    @SubscribeEvent
    static void chunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) track(level, chunk);
    }

    @SubscribeEvent
    static void chunkUnloaded(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) untrack(level, event.getChunk().getPos().toLong());
    }

    @SubscribeEvent
    static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) TRACKED.remove(level);
    }

    private CorruptionTicker() {}
}
