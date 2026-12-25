package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** A block entity whose samples and switches are set in a {@link GhostMenu}. */
interface GhostHolder {
    GhostSlots samples();
    /** Saves the settings, sends them to clients and lets waiting items try again. */
    void settingsChanged();
    Level getLevel();
    BlockPos getBlockPos();
    boolean isRemoved();
}
