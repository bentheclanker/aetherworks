package com.aetherworks.network;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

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
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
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
        IItemHandler source = level.getCapability(Capabilities.ItemHandler.BLOCK, from, side.getOpposite());
        if (source == null) return;
        int budget = Knob.PIPE_RATE.scale(ITEMS_PER_MOVE);
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            ItemStack offered = source.extractItem(slot, budget, true);
            if (offered.isEmpty() || !allows(side, offered)) continue;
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
        IFluidHandler source = level.getCapability(Capabilities.FluidHandler.BLOCK, from, side.getOpposite());
        if (source == null) return;
        int budget = Knob.PIPE_RATE.scale(FLUID_PER_MOVE);
        for (int tank = 0; tank < source.getTanks(); tank++) {
            FluidStack held = source.getFluidInTank(tank);
            if (held.isEmpty() || !allows(side, held)) continue;
            FluidStack offered = source.drain(held.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int moved = insertFluid(offered, from, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                source.drain(offered.copyWithAmount(moved), IFluidHandler.FluidAction.EXECUTE);
                return;
            }
        }
    }

    // ---- Delivering to the network ----

    private ItemStack insertItem(ItemStack stack, @Nullable BlockPos except, boolean simulate) {
        var network = PipeNetworks.get(this);
        if (network.busy) return stack;
        network.busy = true;
        try {
            for (var end : network.endpoints) {
                if (stack.isEmpty()) break;
                if (end.pipe().isRemoved() || end.pipe().mode(end.side()) != Mode.INSERT || end.target().equals(except) || !end.pipe().allows(end.side(), stack)) continue;
                IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, end.target(), end.side().getOpposite());
                if (target != null) stack = ItemHandlerHelper.insertItemStacked(target, stack, simulate);
            }
            return stack;
        } finally {
            network.busy = false;
        }
    }

    private int insertFluid(FluidStack stack, @Nullable BlockPos except, IFluidHandler.FluidAction action) {
        var network = PipeNetworks.get(this);
        if (network.busy) return 0;
        network.busy = true;
        int left = stack.getAmount();
        try {
            for (var end : network.endpoints) {
                if (left <= 0) break;
                if (end.pipe().isRemoved() || end.pipe().mode(end.side()) != Mode.INSERT || end.target().equals(except) || !end.pipe().allows(end.side(), stack)) continue;
                IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, end.target(), end.side().getOpposite());
                if (target != null) left -= target.fill(stack.copyWithAmount(left), action);
            }
            return stack.getAmount() - left;
        } finally {
            network.busy = false;
        }
    }

    /** Shares aether between everything that wants it, starting with a different machine each time. */
    private int insertEnergy(int amount, @Nullable BlockPos except, boolean simulate) {
        var network = PipeNetworks.get(this);
        int count = network.endpoints.size();
        if (network.busy || count == 0) return 0;
        network.busy = true;
        int left = Math.min(amount, CONDUIT_LIMIT);
        int offered = left;
        try {
            int start = network.next % count;
            // First pass gives everyone an equal share; second pass hands out what is left.
            for (int pass = 0; pass < 2 && left > 0; pass++) {
                int share = pass == 0 ? Math.max(1, left / count) : left;
                for (int i = 0; i < count && left > 0; i++) {
                    var end = network.endpoints.get((start + i) % count);
                    if (end.pipe().isRemoved() || end.pipe().mode(end.side()) != Mode.INSERT || end.target().equals(except)) continue;
                    IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, end.target(), end.side().getOpposite());
                    if (target != null && target.canReceive()) left -= target.receiveEnergy(Math.min(share, left), simulate);
                }
                if (simulate) break; // a second simulated pass would count the same space twice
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
            @Override public int getTankCapacity(int tank) { return FLUID_PER_MOVE; }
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
        PipeNetworks.invalidate(level, worldPosition);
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
