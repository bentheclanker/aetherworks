package com.aetherworks.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * A block entity that runs a structure and holds everything in it. It must call {@link StructureIndex#add} in onLoad and
 * {@link StructureIndex#remove} in setRemoved, and {@link StructureIndex#changed(StructureController, BoundingBox)} when it
 * forms, breaks or changes its size. {@link PlantBlockEntity} does all of that.
 */
public interface StructureController {
    // These four are already there in every BlockEntity.
    @Nullable Level getLevel();
    BlockPos getBlockPos();
    BlockState getBlockState();
    boolean isRemoved();

    /** Whether the structure was complete when it was last looked at. */
    boolean formed();

    /** Whether the block at pos is part of the structure. Only asked while it is formed. */
    boolean contains(BlockPos pos);

    /** While formed, the structure. Otherwise every place where a block could still matter. */
    BoundingBox area();

    /** Looks at the blocks again. Called by {@link StructureIndex}, at most twice in a tick for all structures together. */
    void check();

    /** Ticks between checks that nothing asked for. They notice blocks that do not report themselves, such as stone in the core. */
    default int checkInterval() {
        return 100;
    }

    /** Every position that does not fit yet, with the block that belongs there. Air means that something is in the way. Also called on clients. */
    Map<BlockPos, BlockState> missing();

    /** Something else that keeps the structure from forming, such as two different fluids. Shown with what is missing. */
    @Nullable
    default Component problem() {
        return null;
    }

    default List<PortMode> portModes() {
        return List.of(PortMode.ALL);
    }

    // What a port gives access to. Never asked while the structure is not formed. A null side is open.
    // Pipes may hold on to a handler for a moment, so ports put it behind a StructureAccess, which closes when the structure does.

    @Nullable
    default IItemHandler items(PortMode mode, @Nullable Direction side) {
        return null;
    }

    @Nullable
    default IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        return null;
    }

    @Nullable
    default IEnergyStorage energy(PortMode mode, @Nullable Direction side) {
        return null;
    }
}
