package com.aetherworks.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Which rift leads where, and where each traveller came from. Saved with the overworld. Server thread only. */
public final class RiftData extends SavedData {
    private static final String NAME = "aetherworks_rifts";

    /** Two ends that belong together. Positions are those of the lower halves. */
    public static final class Pair {
        public final int id;
        public final GlobalPos entrance;
        /** In the Tarnish. Null until a place was found. */
        @Nullable private BlockPos exit;
        private boolean closed;

        private Pair(int id, GlobalPos entrance) {
            this.id = id;
            this.entrance = entrance;
        }

        @Nullable
        public BlockPos exit() {
            return exit;
        }

        /** The entrance was closed on purpose. The other end lasts a little longer, so that nobody is left behind. */
        public boolean closed() {
            return closed;
        }
    }

    private final Map<Integer, Pair> pairs = new LinkedHashMap<>();
    private final Map<UUID, GlobalPos> homes = new HashMap<>();
    private int next;

    public static RiftData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(RiftData::new, RiftData::load), NAME);
    }

    public Pair create(GlobalPos entrance) {
        Pair pair = new Pair(next++, entrance);
        pairs.put(pair.id, pair);
        setDirty();
        return pair;
    }

    @Nullable
    public Pair get(int id) {
        return pairs.get(id);
    }

    public Collection<Pair> all() {
        return pairs.values();
    }

    public void setExit(Pair pair, @Nullable BlockPos exit) {
        pair.exit = exit;
        setDirty();
    }

    /** Forgets a pair that has no far end yet, and marks any other as closed. */
    public void close(Pair pair) {
        if (pair.exit == null) pairs.remove(pair.id);
        pair.closed = true;
        setDirty();
    }

    public void remove(Pair pair) {
        pairs.remove(pair.id);
        setDirty();
    }

    /** The entrance that a traveller last went in by. It is remembered even after that rift is gone. */
    @Nullable
    public GlobalPos home(UUID traveller) {
        return homes.get(traveller);
    }

    public void setHome(UUID traveller, GlobalPos entrance) {
        if (!entrance.equals(homes.put(traveller, entrance))) setDirty();
    }

    // ---- Saving ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Next", next);
        ListTag list = new ListTag();
        for (Pair pair : pairs.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Id", pair.id);
            entry.put("Entrance", write(pair.entrance));
            if (pair.exit != null) entry.put("Exit", NbtUtils.writeBlockPos(pair.exit));
            entry.putBoolean("Closed", pair.closed);
            list.add(entry);
        }
        tag.put("Pairs", list);
        ListTag travellers = new ListTag();
        homes.forEach((id, home) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.put("Home", write(home));
            travellers.add(entry);
        });
        tag.put("Homes", travellers);
        return tag;
    }

    public static RiftData load(CompoundTag tag, HolderLookup.Provider registries) {
        RiftData data = new RiftData();
        data.next = tag.getInt("Next");
        for (Tag t : tag.getList("Pairs", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            GlobalPos entrance = read(entry.get("Entrance"));
            if (entrance == null) continue;
            Pair pair = new Pair(entry.getInt("Id"), entrance);
            pair.exit = NbtUtils.readBlockPos(entry, "Exit").orElse(null);
            pair.closed = entry.getBoolean("Closed");
            data.pairs.put(pair.id, pair);
            // Even if the counter was lost, no number may be given out twice.
            data.next = Math.max(data.next, pair.id + 1);
        }
        for (Tag t : tag.getList("Homes", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            GlobalPos home = read(entry.get("Home"));
            if (home != null && entry.hasUUID("Player")) data.homes.put(entry.getUUID("Player"), home);
        }
        return data;
    }

    private static Tag write(GlobalPos pos) {
        return GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).getOrThrow();
    }

    @Nullable
    private static GlobalPos read(@Nullable Tag tag) {
        return tag == null ? null : GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag).result().orElse(null);
    }

    private RiftData() {}
}
