package com.aetherworks.gametest;

import com.aetherworks.finale.CrucibleBorder;
import com.aetherworks.finale.CrucibleKeys;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.border.BorderChangeListener;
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

/** The Crucible for tests, built from the real file as {@link TestTarnish} does it. */
final class TestCrucible {
    private static final ChunkProgressListener SILENT = new ChunkProgressListener() {
        @Override public void updateSpawnPos(ChunkPos center) {}
        @Override public void onStatusChange(ChunkPos pos, ChunkStatus status) {}
        @Override public void start() {}
        @Override public void stop() {}
    };

    static ServerLevel open(MinecraftServer server) {
        ServerLevel level = server.getLevel(CrucibleKeys.LEVEL);
        if (level != null) return level;
        try {
            level = new ServerLevel(server, (Executor) field("executor").get(server), (LevelStorageSource.LevelStorageAccess) field("storageSource").get(server),
                    new DerivedLevelData(server.getWorldData(), server.getWorldData().overworldData()), CrucibleKeys.LEVEL, stem(server), SILENT, false,
                    BiomeManager.obfuscateSeed(server.overworld().getSeed()), List.of(), false, server.overworld().getRandomSequences());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        server.forgeGetWorldMap().put(CrucibleKeys.LEVEL, level);
        server.markWorldsDirty();
        NeoForge.EVENT_BUS.post(new LevelEvent.Load(level));
        // As the game links the borders of all dimensions when it starts.
        server.overworld().getWorldBorder().addListener(new BorderChangeListener.DelegateBorderChangeListener(level.getWorldBorder()));
        CrucibleBorder.keep(level);
        return level;
    }

    private static LevelStem stem(MinecraftServer server) {
        ResourceLocation file = CrucibleKeys.CRUCIBLE.withPath(path -> "dimension/" + path + ".json");
        try (Reader reader = server.getResourceManager().getResourceOrThrow(file).openAsReader()) {
            return LevelStem.CODEC.parse(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), JsonParser.parseReader(reader)).getOrThrow();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(file.toString(), e);
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        Field field = MinecraftServer.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private TestCrucible() {}
}
