package com.aetherworks.network;

import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A member of a network: every conduit, and a machine with a Conduit Upgrade. */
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

    /** False while a side is switched off by redstone. Unlike the others this may change without rebuilding the network. */
    default boolean active(Direction side) {
        return true;
    }

    /** Where it takes aether for itself, or null if it only passes it on. */
    @Nullable
    default EnergyPort wants() {
        return null;
    }

    default int priority(Direction side) {
        return 0;
    }

    default int channel(Direction side) {
        return 0;
    }
}
