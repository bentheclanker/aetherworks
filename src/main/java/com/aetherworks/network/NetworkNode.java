package com.aetherworks.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A block entity that can be part of a pipe network: every pipe, and a Node Tap with a Conduit Upgrade. */
public interface NetworkNode {
    Level getLevel();

    BlockPos getBlockPos();

    boolean isRemoved();

    /** What it carries now, or null if it carries nothing. */
    @Nullable
    PipeKind carries();

    /** Whether it becomes one network with a node on that side, if that node agrees. */
    boolean joins(Direction side);

    /** Whether it takes things from a block on that side. */
    boolean accepts(Direction side);

    /** Whether it hands things to a block on that side. */
    boolean delivers(Direction side);

    default int priority(Direction side) {
        return 0;
    }
}
