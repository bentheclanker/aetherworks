package com.aetherworks.oil;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** The fields of one level that were surveyed or drilled, and how much was taken from each. Server thread only. */
public final class OilFieldData extends SavedData {
    private static final String NAME = "aetherworks_oil_fields";
    /** A well that has not pumped for this long no longer shares the flow. */
    private static final int WELL_TICKS = 40;

    /** A field with what is left in it. */
    public final class Stock {
        public final OilField field;
        private long extracted;
        /** When each well last pumped. Not saved: after loading they are back within a tick. */
        private final Map<BlockPos, Long> wells = new HashMap<>();

        private Stock(OilField field, long extracted) {
            this.field = field;
            this.extracted = extracted;
        }

        /** In mB, with the world's settings. */
        public long reserve() {
            return Math.round(field.reserve() * Knob.OIL_RESERVE.get());
        }

        public long left() {
            return Math.max(0, reserve() - extracted);
        }

        /** From 1 for an untouched field down to 0. */
        public double pressure() {
            if (!AetherConfig.OIL_DEPLETES.get()) return 1;
            long reserve = reserve();
            return reserve <= 0 ? 0 : (double) left() / reserve;
        }

        /** Takes oil and returns how much was there to take. Two wells in one tick can never take the same oil. */
        public int take(int wanted) {
            if (!AetherConfig.OIL_DEPLETES.get()) return wanted;
            int got = (int) Math.min(wanted, left());
            if (got > 0) {
                extracted += got;
                setDirty();
            }
            return got;
        }

        /** Never more than the field can hold. */
        public void setLeft(long left) {
            extracted = Math.max(0, reserve() - left);
            setDirty();
        }

        /** A well's share of the flow if it pumps now. More wells give more together, but less each. */
        double share(BlockPos well, long time) {
            int count = wells(time) + (wells.containsKey(well) ? 0 : 1);
            return (count == 1 ? 1 : count == 2 ? 1.5 : 1.75) / count;
        }

        /** Says that a well pumps now. */
        void pumped(BlockPos well, long time) {
            wells.put(well, time);
        }

        /** Wells that are drawing from the field. */
        public int wells(long time) {
            wells.values().removeIf(last -> last > time || time - last > WELL_TICKS);
            return wells.size();
        }
    }

    private record Saved(OilField field, long extracted) {
        static final Codec<List<Saved>> CODEC = RecordCodecBuilder.<Saved>create(i -> i.group(
                OilField.CODEC.fieldOf("field").forGetter(Saved::field),
                Codec.LONG.optionalFieldOf("extracted", 0L).forGetter(Saved::extracted)
        ).apply(i, Saved::new)).listOf();
    }

    private final Map<Long, Stock> fields = new LinkedHashMap<>();
    /** The same, by every chunk they cover. */
    private final Map<Long, Stock> chunks = new HashMap<>();

    public static OilFieldData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(OilFieldData::new, OilFieldData::load), NAME);
    }

    public Collection<Stock> all() {
        return fields.values();
    }

    @Nullable
    public Stock at(ChunkPos chunk) {
        return chunks.get(chunk.toLong());
    }

    /** Writes a field down, so that nothing removes it any more. */
    public Stock keep(OilField field) {
        Stock known = fields.get(field.key());
        if (known != null) return known;
        setDirty();
        return add(new Saved(field, 0));
    }

    /** Writes a field down in place of whatever is known in its chunks. Only for tests. */
    public Stock replace(OilField field) {
        field.chunks().map(this::at).filter(Objects::nonNull).distinct().toList().forEach(old -> {
            fields.remove(old.field.key());
            old.field.chunks().forEach(c -> chunks.remove(c.toLong(), old));
        });
        setDirty();
        return add(new Saved(field, 0));
    }

    private Stock add(Saved saved) {
        Stock stock = new Stock(saved.field, saved.extracted);
        fields.put(saved.field.key(), stock);
        saved.field.chunks().forEach(c -> chunks.putIfAbsent(c.toLong(), stock));
        return stock;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Fields", Saved.CODEC.encodeStart(NbtOps.INSTANCE, fields.values().stream().map(s -> new Saved(s.field, s.extracted)).toList()).getOrThrow());
        return tag;
    }

    public static OilFieldData load(CompoundTag tag, HolderLookup.Provider registries) {
        OilFieldData data = new OilFieldData();
        Saved.CODEC.parse(NbtOps.INSTANCE, tag.get("Fields")).resultOrPartial(Aetherworks.LOGGER::error).ifPresent(list -> list.forEach(data::add));
        return data;
    }
}
