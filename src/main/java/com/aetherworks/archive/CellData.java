package com.aetherworks.archive;

import com.aetherworks.Aetherworks;
import it.unimi.dsi.fastutil.objects.Object2LongMaps;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.ObjLongConsumer;

/** The contents of one memory crystal, in a file of their own. {@link CellStore} loads and saves them. */
public final class CellData extends SavedData {
    private static final int VERSION = 1;

    /** Something from a mod that is not installed now. It is kept as it was saved. */
    private record Unknown(Tag key, long amount) {}

    public final UUID id;
    /** The item that it belongs to, so that a lost one can be replaced. */
    public final ResourceLocation item;
    private final Object2LongOpenHashMap<ArchiveKey> contents = new Object2LongOpenHashMap<>();
    private final List<Unknown> unknown = new ArrayList<>();
    private long used;
    /** Grows with each change. */
    private int revision;
    /** Told when there is something to save. Null while it is only looked at. */
    @Nullable private final CellStore store;
    /** Tick of the first change that is not saved yet. */
    int changedAt;

    CellData(UUID id, ResourceLocation item, @Nullable CellStore store) {
        this.id = id;
        this.item = item;
        this.store = store;
    }

    /** Throws if this is not something that this version can read, so that it is left alone. */
    static CellData load(UUID id, CompoundTag tag, HolderLookup.Provider registries, @Nullable CellStore store) {
        if (!tag.contains("Item") || tag.getInt("Version") > VERSION) throw new IllegalArgumentException("Not the contents of a memory crystal, or from a later version");
        CellData data = new CellData(id, ResourceLocation.parse(tag.getString("Item")), store);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Tag each : tag.getList("Contents", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            long amount = entry.getLong("Amount");
            Tag saved = entry.get("Key");
            if (amount <= 0 || saved == null) continue;
            ArchiveKey.CODEC.parse(ops, saved).result().ifPresentOrElse(key -> data.contents.addTo(key, amount), () -> data.unknown.add(new Unknown(saved, amount)));
            data.used += amount;
        }
        if (!data.unknown.isEmpty()) Aetherworks.LOGGER.warn("Memory crystal {} holds {} kinds that no installed mod knows. They are kept.", id, data.unknown.size());
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Version", VERSION);
        tag.putString("Item", item.toString());
        ListTag list = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (var entry : Object2LongMaps.fastIterable(contents))
            ArchiveKey.CODEC.encodeStart(ops, entry.getKey()).ifSuccess(key -> list.add(entry(key, entry.getLongValue())))
                    .ifError(error -> Aetherworks.LOGGER.error("Cannot save {} of {} in memory crystal {}: {}", entry.getLongValue(), entry.getKey(), id, error.message()));
        for (Unknown each : unknown) list.add(entry(each.key, each.amount));
        tag.put("Contents", list);
        return tag;
    }

    @Override
    public void save(File file, HolderLookup.Provider registries) {
        if (store != null) store.write(this, file.toPath(), registries);
    }

    private static CompoundTag entry(Tag key, long amount) {
        CompoundTag entry = new CompoundTag();
        entry.put("Key", key);
        entry.putLong("Amount", amount);
        return entry;
    }

    /** With what nobody knows. */
    public long used() {
        return used;
    }

    public int kinds() {
        return contents.size() + unknown.size();
    }

    public long amount(ArchiveKey key) {
        return contents.getLong(key);
    }

    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        for (var entry : Object2LongMaps.fastIterable(contents)) visitor.accept(entry.getKey(), entry.getLongValue());
    }

    void set(ArchiveKey key, long amount) {
        used += amount - (amount == 0 ? contents.removeLong(key) : contents.put(key, amount));
        revision++;
        if (store != null) store.changed(this);
        else setDirty();
    }

    int revision() {
        return revision;
    }

    public CellLink summary() {
        return new CellLink(id, kinds(), used, unknown.size());
    }

    @Override
    public String toString() {
        return "memory crystal " + id;
    }
}
