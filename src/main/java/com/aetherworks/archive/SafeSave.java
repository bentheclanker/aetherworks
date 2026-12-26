package com.aetherworks.archive;

import com.aetherworks.Aetherworks;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.common.IOUtilities;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Writes saved data as the game does, but does not forget it when that fails. The game takes it for saved as soon as the
 * writing begins, so after a full disk or a locked file it would never try again.
 */
public final class SafeSave {
    /** Tries at once, which is enough for a file that something else holds for a moment, and all there is while the server stops. */
    private static final int TRIES = 3, PAUSE_MILLIS = 200;

    /** Call from {@link SavedData#save(java.io.File, HolderLookup.Provider)}. If every try fails, failed is run on the server thread. It should mark the data as not saved. */
    public static void write(SavedData data, Path file, HolderLookup.Provider registries, MinecraftServer server, Runnable failed) {
        if (!data.isDirty()) return;
        CompoundTag root = new CompoundTag();
        // A copy, because the data may put parts of itself into the tag, and it is written on another thread.
        root.put("data", data.save(new CompoundTag(), registries).copy());
        NbtUtils.addCurrentDataVersion(root);
        data.setDirty(false);
        IOUtilities.withIOWorker(() -> {
            if (!write(root, file, data)) server.execute(failed);
        });
    }

    /** Must not throw, or nothing at all would be written after it. */
    private static boolean write(CompoundTag root, Path file, SavedData data) {
        for (int attempt = 1; ; attempt++) try {
            IOUtilities.writeNbtCompressed(root, file);
            return true;
        } catch (IOException | RuntimeException e) {
            if (attempt == TRIES) {
                Aetherworks.LOGGER.error("Cannot save {} to {}. It is tried again later, unless the server stops.", data, file, e);
                return false;
            }
            try {
                Thread.sleep(PAUSE_MILLIS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
    }

    private SafeSave() {}
}
