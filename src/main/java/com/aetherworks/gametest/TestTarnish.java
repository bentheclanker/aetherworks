package com.aetherworks.gametest;

import com.aetherworks.tarnish.TarnishKeys;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.storage.DerivedLevelData;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.io.Reader;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.Executor;

/** The Tarnish for tests. A game test server leaves out all dimensions of data packs, so this builds the level from the real file. */
final class TestTarnish {
    private static final ChunkProgressListener SILENT = new ChunkProgressListener() {
        @Override public void updateSpawnPos(ChunkPos center) {}
        @Override public void onStatusChange(ChunkPos pos, ChunkStatus status) {}
        @Override public void start() {}
        @Override public void stop() {}
    };

    static ServerLevel open(MinecraftServer server) {
        ServerLevel level = server.getLevel(TarnishKeys.LEVEL);
        if (level != null) return level;
        try {
            level = new ServerLevel(server, (Executor) field("executor").get(server), (LevelStorageSource.LevelStorageAccess) field("storageSource").get(server),
                    new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()), TarnishKeys.LEVEL, stem(server), SILENT, false,
                    BiomeManager.obfuscateSeed(server.overworld().getSeed()), List.of(), false, server.overworld().getRandomSequences());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        server.forgeGetWorldMap().put(TarnishKeys.LEVEL, level);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        return level;
    }

    static LevelStem stem(MinecraftServer server) {
        ResourceLocation file = TarnishKeys.TARNISH.withPath(path -> "dimension/" + path + ".json");
        try (Reader reader = server.getResourceManager().getResourceOrThrow(file).openAsReader()) {
            return LevelStem.CODEC.parse(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseReader(reader)).getOrThrow();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(Registries.LEVEL_STEM + " " + file, e);
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = MinecraftServer.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private TestTarnish() {}
}
