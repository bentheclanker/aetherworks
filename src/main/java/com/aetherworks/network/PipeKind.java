package com.aetherworks.network;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;

public enum PipeKind {
    AETHER, ITEM, FLUID;

    /** Whether a non-pipe block on that side can use this kind of pipe. */
    public boolean canServe(Level level, BlockPos pos, Direction side) {
        return switch (this) {
            case AETHER -> level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, side) != null;
            case ITEM -> level.getCapability(Capabilities.ItemHandler.BLOCK, pos, side) != null;
            case FLUID -> level.getCapability(Capabilities.FluidHandler.BLOCK, pos, side) != null;
        };
    }
}
