package com.aetherworks.structure;

import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SharedBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Hands out what its structure's controller holds. Which controller that is gets worked out again after loading; only the mode is saved. */
public class PortBlockEntity extends BlockEntity implements SharedBlock {
    @Nullable private StructureController controller;
    /** The {@link StructureIndex#version} that controller was looked up at. */
    private int foundAt = -1;
    private String mode = PortMode.ALL.id();

    public PortBlockEntity(BlockPos pos, BlockState state) {
        this(StructureContent.PORT_BE.get(), pos, state);
    }

    /** For ports that need a block entity of their own, to do something each tick. */
    protected PortBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** The structure this port is part of, or null. Always null on clients. */
    @Nullable
    public StructureController controller() {
        if (!(level instanceof ServerLevel server) || isRemoved()) return null;
        if (foundAt != StructureIndex.version()) {
            foundAt = StructureIndex.version();
            controller = StructureIndex.find(server, worldPosition);
        }
        return controller;
    }

    @Nullable
    @Override
    public BlockPos owner() {
        StructureController controller = controller();
        return controller == null ? null : controller.getBlockPos();
    }

    /** What this port lets through. Falls back to everything if its structure does not know the saved mode. */
    public PortMode mode() {
        StructureController controller = controller();
        if (controller == null) return PortMode.ALL;
        List<PortMode> modes = controller.portModes();
        for (PortMode m : modes) if (m.id().equals(mode)) return m;
        return modes.getFirst();
    }

    /** Null if the port is not part of a structure. */
    @Nullable
    public PortMode nextMode() {
        StructureController controller = controller();
        if (controller == null) return null;
        List<PortMode> modes = controller.portModes();
        setMode(modes.get((modes.indexOf(mode()) + 1) % modes.size()));
        return mode();
    }

    public void setMode(PortMode mode) {
        this.mode = mode.id();
        setChanged();
        if (level instanceof ServerLevel) reconnect();
    }

    /** The port may now belong to another structure, or to none. */
    void refresh() {
        if (isRemoved() || !(level instanceof ServerLevel)) return;
        // Invalidate first: the block updates below make pipes look at this port again.
        reconnect();
        BlockState state = getBlockState();
        boolean lit = controller() != null;
        if (state.getValue(PortBlock.LIT) != lit) level.setBlock(worldPosition, state.setValue(PortBlock.LIT, lit), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /**
     * Makes the blocks around look at this port again. Only those that are loaded: a port at the edge of the loaded world
     * hears of its structure too, and an ordinary block update would load the chunk next to it.
     */
    private void reconnect() {
        level.invalidateCapabilities(worldPosition);
        PipeNetworks.invalidate(level, worldPosition);
        for (Direction side : Direction.values()) {
            BlockPos next = worldPosition.relative(side);
            if (PipeNetworks.isReady(level, next)) level.neighborChanged(next, getBlockState().getBlock(), worldPosition);
        }
    }

    @Nullable
    public IItemHandler items(@Nullable Direction side) {
        PortMode mode = mode();
        StructureController controller = controller();
        return controller == null || !mode.items() ? null : StructureAccess.items(controller, controller.items(mode, side));
    }

    @Nullable
    public IFluidHandler fluids(@Nullable Direction side) {
        PortMode mode = mode();
        StructureController controller = controller();
        return controller == null || !mode.fluids() ? null : StructureAccess.fluids(controller, controller.fluids(mode, side));
    }

    @Nullable
    public IEnergyStorage energy(@Nullable Direction side) {
        PortMode mode = mode();
        StructureController controller = controller();
        return controller == null || !mode.energy() ? null : StructureAccess.energy(controller, controller.energy(mode, side));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        StructureIndex.loaded(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("Mode", mode);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        mode = tag.contains("Mode") ? tag.getString("Mode") : PortMode.ALL.id();
    }
}
