package com.aetherworks.archive;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A block entity that belongs to an archive when a conduit or another device joins it to a Heart. Most extend
 * {@link com.aetherworks.archive.block.ArchiveBlockEntity}. All packages use this, so that the network knows every device
 * without knowing its class.
 */
public interface ArchiveDevice {
    Level getLevel();

    BlockPos getBlockPos();

    boolean isRemoved();

    /** Called when it becomes part of an archive, and with null when it no longer is. The archive may still be offline. */
    void connect(@Nullable Archive archive);

    /** Aether that the Heart uses for it in each tick, before the difficulty setting. */
    int upkeep();

    /** What it can make, or null for a device that makes nothing. Asked when the network is built. */
    @Nullable
    default Provider provider() {
        return null;
    }
}
