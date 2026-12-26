package com.aetherworks.research;

import com.mojang.logging.LogUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The books of all players who were ever here. Saved with the overworld. Server thread only. */
public final class ResearchData extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String NAME = "aetherworks_research";
    private static final int VERSION = 1;

    private final Map<UUID, PlayerBook> books = new LinkedHashMap<>();

    public static ResearchData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(ResearchData::new, ResearchData::load), NAME);
    }

    @Nullable
    public PlayerBook get(UUID player) {
        return books.get(player);
    }

    /** Makes an empty book if there is none. */
    public PlayerBook getOrCreate(UUID player) {
        PlayerBook book = books.get(player);
        if (book == null) {
            books.put(player, book = new PlayerBook(player));
            setDirty();
        }
        return book;
    }

    public Collection<PlayerBook> all() {
        return books.values();
    }

    // ---- Saving ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Version", VERSION);
        ListTag list = new ListTag();
        for (PlayerBook book : books.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Id", book.id);
            entry.putString("Name", book.name);
            entry.putString("Team", book.team);
            entry.putBoolean("Credited", book.credited);
            entry.put("Facts", write(book.facts));
            entry.put("Done", write(book.done));
            entry.put("Claimed", write(book.claimed));
            entry.put("Old", write(book.old));
            list.add(entry);
        }
        tag.put("Players", list);
        return tag;
    }

    public static ResearchData load(CompoundTag tag, HolderLookup.Provider registries) {
        return load(tag, Journal.RENAMED);
    }

    /** @param renamed old entry id to new entry id */
    public static ResearchData load(CompoundTag tag, Map<String, String> renamed) {
        if (tag.getInt("Version") > VERSION) LOGGER.warn("The research of this world was saved by a later version of Aetherworks. What this version does not know may be lost.");
        ResearchData data = new ResearchData();
        for (Tag t : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            if (!entry.hasUUID("Id") || data.books.containsKey(entry.getUUID("Id"))) {
                LOGGER.error("Skipped a broken record in the research of this world: {}", entry.getString("Name"));
                continue;
            }
            PlayerBook book = new PlayerBook(entry.getUUID("Id"));
            book.name = entry.getString("Name");
            book.team = entry.getString("Team");
            book.credited = entry.getBoolean("Credited");
            read(entry, "Facts", Map.of(), book.facts);
            read(entry, "Done", renamed, book.done);
            read(entry, "Claimed", renamed, book.claimed);
            read(entry, "Old", renamed, book.old);
            data.books.put(book.id, book);
        }
        return data;
    }

    private static ListTag write(Set<String> strings) {
        ListTag list = new ListTag();
        for (String string : strings) list.add(StringTag.valueOf(string));
        return list;
    }

    private static void read(CompoundTag from, String key, Map<String, String> renamed, Set<String> into) {
        for (Tag string : from.getList(key, Tag.TAG_STRING)) into.add(renamed.getOrDefault(string.getAsString(), string.getAsString()));
    }
}
