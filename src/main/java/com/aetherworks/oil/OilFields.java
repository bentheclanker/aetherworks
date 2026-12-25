package com.aetherworks.oil;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.oil.OilField.Kind;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Works out where oil is, from nothing but the world seed and the biomes. So land that was made before there was oil has it
 * too, and no chunk is ever loaded to find out. The level is divided into square cells with at most one field in each.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class OilFields {
    /** Side of a cell in chunks. */
    public static final int CELL = 12;
    /** Share of cells with a field, and how much more often rich biomes have one. */
    public static final double CHANCE = 0.3, RICH = 1.8;
    private static final int REMEMBERED = 512;

    /** How likely oil is at a block position: 0 for never, 1 as usual. */
    @FunctionalInterface
    public interface Richness {
        double at(int x, int z);
    }

    /** Cells that were worked out lately. World generation asks from other threads, so only use it while holding its lock. */
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Optional<OilField>>> CACHE = new IdentityHashMap<>();

    /** The field under a chunk. One that was surveyed or drilled comes from the saved list, whatever the settings say now. Server thread only. */
    @Nullable
    public static OilField at(ServerLevel level, ChunkPos chunk) {
        OilFieldData.Stock kept = OilFieldData.of(level).at(chunk);
        if (kept != null) return kept.field;
        OilField field = rolled(level, Math.floorDiv(chunk.x, CELL), Math.floorDiv(chunk.z, CELL));
        return field != null && field.contains(chunk.x, chunk.z) ? field : null;
    }

    /** Every field with a chunk no more than range away on both axes, nearest first. Server thread only. */
    public static List<OilField> near(ServerLevel level, ChunkPos from, int range) {
        Set<Long> known = new HashSet<>();
        List<OilField> found = new ArrayList<>();
        for (OilFieldData.Stock kept : OilFieldData.of(level).all()) if (known.add(kept.field.key())) found.add(kept.field);
        for (int x = Math.floorDiv(from.x - range, CELL); x <= Math.floorDiv(from.x + range, CELL); x++)
            for (int z = Math.floorDiv(from.z - range, CELL); z <= Math.floorDiv(from.z + range, CELL); z++) {
                OilField field = rolled(level, x, z);
                if (field != null && known.add(field.key())) found.add(field);
            }
        found.removeIf(f -> f.chunks().noneMatch(c -> c.getChessboardDistance(from) <= range));
        found.sort(Comparator.comparingLong(f -> distance(f, from)));
        return found;
    }

    private static long distance(OilField field, ChunkPos from) {
        long dx = field.x() - from.x, dz = field.z() - from.z;
        return dx * dx + dz * dz;
    }

    /** The field that the seed gives a cell, or null. May be called from any thread. */
    @Nullable
    static OilField rolled(ServerLevel level, int cellX, int cellZ) {
        long key = ChunkPos.asLong(cellX, cellZ);
        synchronized (CACHE) {
            var cells = CACHE.get(level);
            Optional<OilField> known = cells == null ? null : cells.get(key);
            if (known != null) return known.orElse(null);
        }
        OilField field = roll(level.getSeed(), level.dimension().location().toString(), cellX, cellZ, Knob.OIL_FREQUENCY.get(), (x, z) -> richness(level, x, z));
        synchronized (CACHE) {
            var cells = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
            if (cells.size() >= REMEMBERED) cells.clear();
            cells.put(key, Optional.ofNullable(field));
        }
        return field;
    }

    private static double richness(ServerLevel level, int x, int z) {
        Holder<Biome> biome = level.getUncachedNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(level.getSeaLevel()), QuartPos.fromBlock(z));
        return !biome.is(OilContent.HAS_OIL) ? 0 : biome.is(OilContent.OIL_RICH) ? RICH : 1;
    }

    /** Values are always drawn in this order, so a changed frequency only adds or removes fields and never moves one. */
    @Nullable
    public static OilField roll(long seed, String dimension, int cellX, int cellZ, double frequency, Richness richness) {
        RandomSource random = RandomSource.create(mix(mix(mix(seed ^ dimension.hashCode()) + cellX) + cellZ));
        double luck = random.nextDouble();
        int x = cellX * CELL + 3 + random.nextInt(6), z = cellZ * CELL + 3 + random.nextInt(6);
        int radius = 1 + random.nextInt(2);
        float sort = random.nextFloat();
        Kind kind = sort < 0.6f ? Kind.PLAIN : sort < 0.85f ? Kind.GASSY : Kind.BRINY;
        long buckets = Math.round((2000 + 6000 * random.nextDouble()) * (radius == 1 ? 0.7 : 1.3));
        // Whole tenths, so that the number on the map is the exact one.
        float flow = (30 + random.nextInt(71)) / 10f;
        int depth = 40 + random.nextInt(51);
        // Asking for the biome costs more than all of the above.
        if (luck >= CHANCE * frequency * RICH) return null;
        if (luck >= CHANCE * frequency * richness.at(SectionPos.sectionToBlockCoord(x, 8), SectionPos.sectionToBlockCoord(z, 8))) return null;
        return new OilField(x, z, radius, kind, buckets * 1000, flow, depth);
    }

    /** Spreads numbers that differ by one far apart. */
    private static long mix(long value) {
        value = (value ^ value >>> 30) * 0xBF58476D1CE4E5B9L;
        value = (value ^ value >>> 27) * 0x94D049BB133111EBL;
        return (value ^ value >>> 31) + 0x9E3779B97F4A7C15L;
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) synchronized (CACHE) {
            CACHE.remove(level);
        }
    }

    private OilFields() {}
}
