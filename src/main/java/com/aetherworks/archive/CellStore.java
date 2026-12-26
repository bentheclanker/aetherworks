package com.aetherworks.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.block.ShelfBlockEntity;
import net.minecraft.Util;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Loads and saves the contents of memory crystals, and sees to it that each is used in one place only. The files are in the
 * data folder of the world. They are read and written on another thread, so that a wall of shelves does not stop the game.
 * Everything else belongs on the server thread.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class CellStore {
    private static final String PREFIX = "aetherworks_cell_", SUFFIX = ".dat";
    /** The game saves every few minutes. Chunks are written earlier than that, so crystals are too, and a crash leaves less difference between them. */
    private static final int SAVE_AFTER = 200, SAVES_PER_TICK = 4;
    /** Ticks between looks whether the original of a copy is gone. */
    private static final int COPY_CHECK = 20;

    @Nullable private static CellStore current;

    private final MinecraftServer server;
    private final Path folder;
    private final Map<UUID, CellData> loaded = new HashMap<>();
    private final Map<UUID, CompletableFuture<Optional<CompoundTag>>> reading = new HashMap<>();
    private final Map<UUID, Cell> mounted = new HashMap<>();
    /** Shelves with a crystal that cannot be used yet. */
    private final Set<ShelfBlockEntity> waiting = new LinkedHashSet<>();
    /** What has to be saved, oldest first. */
    private final Set<CellData> changed = new LinkedHashSet<>();

    private CellStore(MinecraftServer server) {
        this.server = server;
        folder = server.getWorldPath(LevelResource.ROOT).resolve("data");
        if (Files.isDirectory(folder)) IOUtilities.withIOWorker(() -> IOUtilities.tryCleanupTempFiles(folder, PREFIX));
    }

    public static CellStore of(MinecraftServer server) {
        if (current == null || current.server != server) current = new CellStore(server);
        return current;
    }

    private Path file(UUID id) {
        return folder.resolve(PREFIX + id + SUFFIX);
    }

    /** Hands the data to the game, which from then on saves it together with the world. */
    private void keep(CellData data) {
        loaded.put(data.id, data);
        server.overworld().getDataStorage().set(PREFIX + data.id, data);
    }

    // ---- Used by crystals ----

    /** Lets a crystal use the contents with that id, if nothing else does. */
    Cell.State mount(Cell cell, UUID id) {
        Cell other = mounted.get(id);
        if (other != null && other != cell) return Cell.State.COPY;
        CellData data = loaded.get(id);
        if (data == null) {
            var file = reading.computeIfAbsent(id, i -> CompletableFuture.supplyAsync(() -> read(file(i)), Util.ioPool()));
            if (!file.isDone()) return Cell.State.LOADING;
            reading.remove(id);
            try {
                CompoundTag tag = file.join().orElse(null);
                if (tag == null) {
                    Aetherworks.LOGGER.warn("There are no contents for memory crystal {} in this world", id);
                    return Cell.State.UNKNOWN;
                }
                data = CellData.load(id, tag, server.registryAccess(), this);
            } catch (RuntimeException e) {
                // It is never written again, so whatever is in the file can still be saved by hand.
                Aetherworks.LOGGER.error("Cannot read the contents of memory crystal {}", id, e instanceof CompletionException ? e.getCause() : e);
                return Cell.State.UNKNOWN;
            }
            keep(data);
        }
        mounted.put(id, cell);
        cell.data = data;
        return Cell.State.WORKING;
    }

    private static Optional<CompoundTag> read(Path file) {
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Contents for a crystal that was never used. */
    void create(Cell cell) {
        CellData data = new CellData(UUID.randomUUID(), BuiltInRegistries.ITEM.getKey(cell.type), this);
        keep(data);
        mounted.put(data.id, cell);
        cell.data = data;
        // Saved at the end of this tick, so that the item is never in the world without a file.
        changed(data);
        data.changedAt -= SAVE_AFTER;
    }

    void unmount(Cell cell) {
        if (cell.data == null || !mounted.remove(cell.data.id, cell)) return;
        // It may go into a chest and stay there, so nothing is left for later.
        if (cell.data.isDirty()) cell.data.changedAt -= SAVE_AFTER;
    }

    void changed(CellData data) {
        if (!data.isDirty() || !changed.contains(data)) {
            data.changedAt = server.getTickCount();
            changed.add(data);
        }
        data.setDirty();
    }

    /** The shelf is asked again when a file is read or the original of a copy may be gone. */
    public void waitFor(ShelfBlockEntity shelf) {
        waiting.add(shelf);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (current != null && current.server == event.getServer()) current.tick();
    }

    private void tick() {
        int now = server.getTickCount();
        boolean copies = now % COPY_CHECK == 0;
        if (!waiting.isEmpty()) for (ShelfBlockEntity shelf : List.copyOf(waiting)) if (shelf.isRemoved() || shelf.mountAgain(copies)) waiting.remove(shelf);
        // While saving is switched off, a backup may be copying the world. What waits here is saved afterwards.
        if (server.overworld().noSave) return;
        int saved = 0;
        for (Iterator<CellData> i = changed.iterator(); i.hasNext() && saved < SAVES_PER_TICK; ) {
            CellData data = i.next();
            if (data.isDirty() && now - data.changedAt < SAVE_AFTER) continue;
            i.remove();
            if (!data.isDirty()) continue;
            save(data);
            saved++;
        }
    }

    private void save(CellData data) {
        data.save(file(data.id).toFile(), server.registryAccess());
    }

    void write(CellData data, Path file, HolderLookup.Provider registries) {
        SafeSave.write(data, file, registries, server, () -> {
            if (current == this && loaded.get(data.id) == data) changed(data);
        });
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        current = null;
    }

    // ---- Used by commands ----

    /** Ids of everything that was ever stored in a crystal in this world, in order. */
    List<UUID> all() {
        List<UUID> ids = new ArrayList<>(loaded.keySet());
        if (Files.isDirectory(folder)) try (var files = Files.newDirectoryStream(folder, PREFIX + "*" + SUFFIX)) {
            for (Path file : files) {
                String name = file.getFileName().toString();
                try {
                    UUID id = UUID.fromString(name.substring(PREFIX.length(), name.length() - SUFFIX.length()));
                    if (!loaded.containsKey(id)) ids.add(id);
                } catch (IllegalArgumentException ignored) {
                    // Not one of ours.
                }
            }
        } catch (IOException e) {
            Aetherworks.LOGGER.error("Cannot list the memory crystals in {}", folder, e);
        }
        ids.sort(null);
        return ids;
    }

    /** Only to look at. Null if there is no such file, or it cannot be read. */
    @Nullable
    CellData look(UUID id) {
        CellData data = loaded.get(id);
        if (data != null) return data;
        try {
            CompoundTag tag = read(file(id)).orElse(null);
            return tag == null ? null : CellData.load(id, tag, server.registryAccess(), null);
        } catch (RuntimeException e) {
            Aetherworks.LOGGER.error("Cannot read the contents of memory crystal {}", id, e);
            return null;
        }
    }

    /** The shelf that uses it now, or null. */
    @Nullable
    ShelfBlockEntity user(UUID id) {
        Cell cell = mounted.get(id);
        return cell == null ? null : cell.shelf;
    }

    /** For tests: writes everything now, forgets it, and so makes the next shelf read the files again. Nothing may be mounted. */
    public void reload(UUID id) {
        CellData data = loaded.remove(id);
        if (data == null || mounted.containsKey(id)) throw new IllegalStateException(id + " is not loaded, or in use");
        save(data);
        changed.remove(data);
        server.overworld().getDataStorage().set(PREFIX + id, null);
        IOUtilities.waitUntilIOWorkerComplete();
    }

    /** For tests: where the contents are saved. */
    public Path path(UUID id) {
        return file(id);
    }
}
