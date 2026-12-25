package com.aetherworks.network;

import net.neoforged.neoforge.fluids.FluidType;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import com.aetherworks.multiblock.ForgePartBlockEntity;
import com.aetherworks.config.Knob;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PipeBlockEntity extends BlockEntity {
    public enum Mode { INSERT, EXTRACT, OFF }

    public static final int CONDUIT_LIMIT = 8000;
    private static final int INTERVAL = 10;
    private static final int ITEMS_PER_MOVE = 8;
    private static final int FLUID_PER_MOVE = 500;

    public final PipeKind kind;
    private final Mode[] modes = new Mode[6];
    private final int[] priorities = new int[6];
    private final ItemStack[] filters = new ItemStack[6];
    /** Hears about neighbours that start or stop accepting things. Kept in a field because the level only holds it weakly. */
    private final ICapabilityInvalidationListener neighbourListener = this::neighbourChanged;

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.PIPE_BE.get(), pos, state);
        kind = ((PipeBlock) state.getBlock()).kind;
        Arrays.fill(modes, Mode.INSERT);
        Arrays.fill(filters, ItemStack.EMPTY);
    }

    public Mode mode(Direction side) {
        return modes[side.ordinal()];
    }

    public int priority(Direction side) {
        return priorities[side.ordinal()];
    }

    /** Conduits have nothing to extract, so they only switch between on and off. */
    public Mode cycleMode(Direction side) {
        Mode next = switch (mode(side)) {
            case INSERT -> kind == PipeKind.AETHER ? Mode.OFF : Mode.EXTRACT;
            case EXTRACT -> Mode.OFF;
            case OFF -> Mode.INSERT;
        };
        setMode(side, next);
        return next;
    }

    public void setMode(Direction side, Mode mode) {
        modes[side.ordinal()] = mode;
        changed();
    }

    public int cyclePriority(Direction side) {
        priorities[side.ordinal()] = (priorities[side.ordinal()] + 1) % 5;
        changed();
        return priorities[side.ordinal()];
    }

    public void setFilter(Direction side, ItemStack sample) {
        filters[side.ordinal()] = sample;
        changed();
    }

    private void changed() {
        setChanged();
        if (level == null) return;
        PipeNetworks.invalidate(level, worldPosition);
        level.invalidateCapabilities(worldPosition);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private boolean allows(Direction side, ItemStack stack) {
        ItemStack filter = filters[side.ordinal()];
        return filter.isEmpty() || ItemStack.isSameItem(filter, stack);
    }

    private boolean allows(Direction side, FluidStack stack) {
        ItemStack filter = filters[side.ordinal()];
        return filter.isEmpty() || FluidUtil.getFluidContained(filter).filter(f -> FluidStack.isSameFluid(f, stack)).isPresent();
    }

    // ---- Moving things out of inventories and tanks ----

    public static void serverTick(Level level, BlockPos pos, BlockState state, PipeBlockEntity pipe) {
        if ((level.getGameTime() + pos.asLong()) % INTERVAL != 0) return;
        for (Direction side : Direction.values()) {
            if (pipe.mode(side) != Mode.EXTRACT) continue;
            if (pipe.kind == PipeKind.ITEM) pipe.extractItems(side);
            else pipe.extractFluid(side);
        }
    }

    private void extractItems(Direction side) {
        BlockPos from = worldPosition.relative(side);
        IItemHandler source = PipeNetworks.isReady(level, from) ? level.getCapability(Capabilities.ItemHandler.BLOCK, from, side.getOpposite()) : null;
        if (source == null) return;
        int budget = Knob.PIPE_RATE.scale(ITEMS_PER_MOVE);
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            ItemStack offered = source.extractItem(slot, budget, true);
            if (offered.isEmpty() || !allows(side, offered)) continue;
            int room = offered.getCount() - insertItem(offered.copy(), from, true).getCount();
            if (room <= 0) continue;
            // Ask again for exactly that much, because some inventories only give all or nothing.
            offered = source.extractItem(slot, room, true);
            if (offered.isEmpty()) continue;
            // Insert first, then remove exactly what was accepted, so nothing is lost or copied.
            int moved = offered.getCount() - insertItem(offered.copy(), from, false).getCount();
            if (moved > 0) {
                source.extractItem(slot, moved, false);
                budget -= moved;
            }
        }
    }

    private void extractFluid(Direction side) {
        BlockPos from = worldPosition.relative(side);
        IFluidHandler source = PipeNetworks.isReady(level, from) ? level.getCapability(Capabilities.FluidHandler.BLOCK, from, side.getOpposite()) : null;
        if (source == null) return;
        int budget = Knob.PIPE_RATE.scale(FLUID_PER_MOVE);
        if (moveFluid(side, from, source, budget) || budget >= FluidType.BUCKET_VOLUME) return;
        // Cauldrons only move whole buckets, so try one as often as the normal rate would add up to it.
        int every = Math.ceilDiv(FluidType.BUCKET_VOLUME, budget);
        if ((level.getGameTime() + worldPosition.asLong()) / INTERVAL % every == 0) moveFluid(side, from, source, FluidType.BUCKET_VOLUME);
    }

    /** Moves up to budget from one of the source's tanks. Returns whether anything moved. */
    private boolean moveFluid(Direction side, BlockPos from, IFluidHandler source, int budget) {
        for (int tank = 0; tank < source.getTanks(); tank++) {
            FluidStack held = source.getFluidInTank(tank);
            if (held.isEmpty() || !allows(side, held)) continue;
            FluidStack offered = source.drain(held.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int room = insertFluid(offered, from, IFluidHandler.FluidAction.SIMULATE);
            if (room <= 0) continue;
            // As with items: a cauldron, for example, refuses to give part of its contents.
            offered = source.drain(offered.copyWithAmount(room), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int moved = insertFluid(offered, from, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                source.drain(offered.copyWithAmount(moved), IFluidHandler.FluidAction.EXECUTE);
                return true;
            }
        }
        return false;
    }

    // ---- Delivering to the network ----

    /** The network to deliver to, or null if this pipe is gone or the network is already delivering something. */
    @Nullable
    private PipeNetworks.Network idleNetwork() {
        if (isRemoved() || !(level instanceof ServerLevel)) return null;
        var network = PipeNetworks.get(this);
        return network.busy ? null : network;
    }

    /** One position for all blocks that share an inventory: both halves of a chest, or a forge and its ports. */
    @Nullable
    private BlockPos owner(@Nullable BlockPos pos) {
        if (pos == null || !PipeNetworks.isReady(level, pos)) return pos;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            return pos.compareTo(other) <= 0 ? pos : other;
        }
        if (level.getBlockEntity(pos) instanceof ForgePartBlockEntity part && part.controller() != null) return part.controller();
        return pos;
    }

    /** What an endpoint delivers into, or null if it cannot be used now. The except owner is where the goods came from. */
    @Nullable
    private <H> H handler(PipeNetworks.Endpoint end, BlockCapability<H, Direction> capability, @Nullable BlockPos except) {
        if (end.pipe().isRemoved() || end.pipe().mode(end.side()) != Mode.INSERT || !PipeNetworks.isReady(level, end.target())
                || owner(end.target()).equals(except)) return null;
        return level.getCapability(capability, end.target(), end.side().getOpposite());
    }

    private ItemStack insertItem(ItemStack stack, @Nullable BlockPos except, boolean simulate) {
        var network = idleNetwork();
        if (network == null) return stack;
        network.busy = true;
        BlockPos from = owner(except);
        // A block touched by two pipes must not have its space counted twice in a simulation.
        Set<BlockPos> counted = new HashSet<>();
        try {
            for (var end : network.endpoints) {
                if (stack.isEmpty()) break;
                BlockPos owner = owner(end.target());
                if (!end.pipe().allows(end.side(), stack) || counted.contains(owner)) continue;
                IItemHandler target = handler(end, Capabilities.ItemHandler.BLOCK, from);
                if (target == null) continue;
                int before = stack.getCount();
                stack = ItemHandlerHelper.insertItemStacked(target, stack, simulate);
                if (simulate && stack.getCount() < before) counted.add(owner);
            }
            return stack;
        } finally {
            network.busy = false;
        }
    }

    private int insertFluid(FluidStack stack, @Nullable BlockPos except, IFluidHandler.FluidAction action) {
        var network = idleNetwork();
        if (network == null) return 0;
        network.busy = true;
        BlockPos from = owner(except);
        Set<BlockPos> counted = new HashSet<>();
        int left = stack.getAmount();
        try {
            for (var end : network.endpoints) {
                if (left <= 0) break;
                BlockPos owner = owner(end.target());
                if (!end.pipe().allows(end.side(), stack) || counted.contains(owner)) continue;
                IFluidHandler target = handler(end, Capabilities.FluidHandler.BLOCK, from);
                if (target == null) continue;
                int filled = target.fill(stack.copyWithAmount(left), action);
                left -= filled;
                if (action.simulate() && filled > 0) counted.add(owner);
            }
            return stack.getAmount() - left;
        } finally {
            network.busy = false;
        }
    }

    /** Shares aether between everything that wants it, starting with a different machine each time. */
    private int insertEnergy(int amount, @Nullable BlockPos except, boolean simulate) {
        var network = idleNetwork();
        if (network == null || amount <= 0) return 0;
        network.busy = true;
        BlockPos from = owner(except);
        int offered = Math.min(amount, CONDUIT_LIMIT), left = offered;
        try {
            // One entry for each block, so touching a machine twice does not give it two shares.
            Map<BlockPos, IEnergyStorage> found = new LinkedHashMap<>();
            for (var end : network.endpoints) {
                BlockPos owner = owner(end.target());
                if (found.containsKey(owner)) continue;
                IEnergyStorage target = handler(end, Capabilities.EnergyStorage.BLOCK, from);
                if (target != null && target.canReceive()) found.put(owner, target);
            }
            if (found.isEmpty()) return 0;
            List<IEnergyStorage> targets = List.copyOf(found.values());
            int count = targets.size(), start = network.next % count;
            // First pass gives everyone an equal share; second pass hands out what is left.
            // A simulation only needs the second, and running both would count the same space twice.
            for (int pass = simulate ? 1 : 0; pass < 2; pass++) {
                int share = pass == 0 ? Math.max(1, left / count) : left;
                for (int i = 0; i < count && left > 0; i++)
                    left -= targets.get((start + i) % count).receiveEnergy(Math.min(share, left), simulate);
            }
            if (!simulate) network.next = start + 1;
            return offered - left;
        } finally {
            network.busy = false;
        }
    }

    // ---- Capabilities ----

    @Nullable
    private BlockPos origin(@Nullable Direction side) {
        return side == null ? null : worldPosition.relative(side);
    }

    private boolean open(@Nullable Direction side) {
        return side == null || mode(side) != Mode.OFF;
    }

    @Nullable
    public IEnergyStorage energyView(@Nullable Direction side) {
        if (kind != PipeKind.AETHER || !open(side)) return null;
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return insertEnergy(max, origin(side), simulate); }
            @Override public int extractEnergy(int max, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return 0; }
            @Override public int getMaxEnergyStored() { return CONDUIT_LIMIT; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
    }

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        if (kind != PipeKind.ITEM || !open(side)) return null;
        return new IItemHandler() {
            @Override public int getSlots() { return 1; }
            @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return PipeBlockEntity.this.insertItem(stack.copy(), origin(side), simulate); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
        };
    }

    @Nullable
    public IFluidHandler fluidView(@Nullable Direction side) {
        if (kind != PipeKind.FLUID || !open(side)) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
            // Pipes hold nothing: the only limit is what the far ends accept.
            @Override public int getTankCapacity(int tank) { return Integer.MAX_VALUE; }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return true; }
            @Override public int fill(FluidStack resource, FluidAction action) { return resource.isEmpty() ? 0 : insertFluid(resource, origin(side), action); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int max, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    // ---- Lifecycle and saving ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server)) return;
        PipeNetworks.invalidate(level, worldPosition);
        for (Direction side : Direction.values()) server.registerCapabilityListener(worldPosition.relative(side), neighbourListener);
        // Neighbours in other chunks may have changed while this one was unloaded.
        server.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    private boolean neighbourChanged() {
        if (isRemoved()) return false;
        if (PipeNetworks.isReady(level, worldPosition)) level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        return true;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) PipeNetworks.invalidate(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        int[] m = new int[6];
        ListTag f = new ListTag();
        for (int i = 0; i < 6; i++) {
            m[i] = modes[i].ordinal();
            f.add(filters[i].saveOptional(registries));
        }
        tag.putIntArray("Modes", m);
        tag.putIntArray("Priorities", priorities.clone());
        tag.put("Filters", f);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] m = tag.getIntArray("Modes"), p = tag.getIntArray("Priorities");
        ListTag f = tag.getList("Filters", Tag.TAG_COMPOUND);
        for (int i = 0; i < 6; i++) {
            if (i < m.length) modes[i] = Mode.values()[Math.floorMod(m[i], 3)];
            if (i < p.length) priorities[i] = p[i];
            if (i < f.size()) filters[i] = ItemStack.parseOptional(registries, f.getCompound(i));
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
