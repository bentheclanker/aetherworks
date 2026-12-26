package com.aetherworks.archive;

import com.mojang.serialization.Codec;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Where each Heart stands, loaded or not. Its jobs belong to its id, so a copy of a Heart must not get the same one. */
public final class HeartData extends SavedData {
    private static final String NAME = "aetherworks_hearts";
    private static final Codec<Map<UUID, GlobalPos>> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, GlobalPos.CODEC);

    private final Map<UUID, GlobalPos> places = new HashMap<>();

    private final MinecraftServer server;

    private HeartData(MinecraftServer server) {
        this.server = server;
    }

    public static HeartData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(() -> new HeartData(server), (tag, registries) -> load(server, tag)), NAME);
    }

    private static HeartData load(MinecraftServer server, CompoundTag tag) {
        HeartData data = new HeartData(server);
        CODEC.parse(NbtOps.INSTANCE, tag.get("Hearts")).result().ifPresent(data.places::putAll);
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("Hearts", CODEC.encodeStart(NbtOps.INSTANCE, places).getOrThrow());
        return tag;
    }

    @Override
    public void save(File file, HolderLookup.Provider registries) {
        SafeSave.write(this, file.toPath(), registries, server, this::setDirty);
    }

    @Nullable
    public GlobalPos place(UUID id) {
        return places.get(id);
    }

    public void put(UUID id, GlobalPos pos) {
        if (!pos.equals(places.put(id, pos))) setDirty();
    }

    /** For a Heart that was taken from there. */
    public void remove(UUID id, GlobalPos pos) {
        if (places.remove(id, pos)) setDirty();
    }
}
