package com.aetherworks.archive.block;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.Cell;
import com.aetherworks.archive.CellItem;
import com.aetherworks.archive.CellStore;
import com.aetherworks.archive.KeyFilter;
import com.aetherworks.archive.Store;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Keeps memory crystals in use while it is loaded, on an archive or not. */
public class ShelfBlockEntity extends ArchiveBlockEntity implements Store.Holder, FilterMenu.Owner, Clearable {
    public static final int SLOTS = 8, MAX_PRIORITY = 9, UPKEEP = 1;

    private final Crystals crystals = new Crystals();
    /** On the server, while it is loaded. */
    private final Cell[] cells = new Cell[SLOTS];
    private boolean mounted;
    private final KeyFilter filter = new KeyFilter();
    private int priority;

    public ShelfBlockEntity(BlockPos pos, BlockState state) {
        super(ArchiveContent.SHELF_BE.get(), pos, state);
    }

    /** The slots. Every way to an item brings its summary up to date first. */
    private final class Crystals extends ItemStackHandler {
        Crystals() {
            super(SLOTS);
        }

        private void describe(int slot) {
            if (cells[slot] != null) cells[slot].describe();
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            validateSlotIndex(slot);
            describe(slot);
            return super.getStackInSlot(slot);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            validateSlotIndex(slot);
            describe(slot);
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        public CompoundTag serializeNBT(HolderLookup.Provider registries) {
            for (int i = 0; i < SLOTS; i++) describe(i);
            return super.serializeNBT(registries);
        }

        @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.getItem() instanceof CellItem; }
        @Override public int getSlotLimit(int slot) { return 1; }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (mounted) {
                unmount(slot);
                mount(slot);
            }
            if (level != null && !level.isClientSide) showCount();
        }

        /** The item itself, with whatever summary it has. */
        ItemStack raw(int slot) {
            return stacks.get(slot);
        }
    }

    public ItemStackHandler crystals() {
        return crystals;
    }

    // ---- Crystals ----

    private void mount(int slot) {
        ItemStack stack = crystals.raw(slot);
        if (!(stack.getItem() instanceof CellItem type)) return;
        cells[slot] = new Cell(this, type);
        cells[slot].mount(stack);
        mounted(cells[slot]);
    }

    private void mounted(Cell cell) {
        if (cell.state() == Cell.State.WORKING) {
            if (heart() != null) heart().storesChanged();
        } else if (cell.state() != Cell.State.UNKNOWN) CellStore.of(((ServerLevel) level).getServer()).waitFor(this);
    }

    private void unmount(int slot) {
        Cell cell = cells[slot];
        if (cell == null) return;
        if (heart() != null) heart().detach(cell);
        cells[slot] = null;
        cell.unmount();
    }

    private void mountAll() {
        unmountAll();
        mounted = true;
        for (int i = 0; i < SLOTS; i++) mount(i);
    }

    private void unmountAll() {
        for (int i = 0; i < SLOTS; i++) unmount(i);
        mounted = false;
    }

    /** Tries those that were being read, and copies if asked to. Returns whether there is nothing left to wait for. */
    public boolean mountAgain(boolean copies) {
        boolean done = true;
        for (int i = 0; i < SLOTS; i++) {
            Cell cell = cells[i];
            if (cell == null || cell.state() != Cell.State.LOADING && cell.state() != Cell.State.COPY) continue;
            if (cell.state() == Cell.State.LOADING || copies) {
                cell.mount(crystals.raw(i));
                if (cell.state() == Cell.State.WORKING && heart() != null) heart().storesChanged();
            }
            done &= cell.state() != Cell.State.LOADING && cell.state() != Cell.State.COPY;
        }
        return done;
    }

    /** A new crystal got its contents. The item has to be saved with their id. */
    public void linked(Cell cell) {
        cell.describe();
        setChanged();
    }

    public Cell.State state(int slot) {
        return cells[slot] == null ? Cell.State.NONE : cells[slot].state();
    }

    @Override
    public List<Store> stores() {
        List<Store> stores = new ArrayList<>(SLOTS);
        for (Cell cell : cells) if (cell != null && cell.state() == Cell.State.WORKING) stores.add(cell);
        return stores;
    }

    @Override
    public boolean loading() {
        for (Cell cell : cells) if (cell != null && cell.state() == Cell.State.LOADING) return true;
        return false;
    }

    private void showCount() {
        int count = 0;
        for (int i = 0; i < SLOTS; i++) if (!crystals.raw(i).isEmpty()) count++;
        BlockState state = level.getBlockState(worldPosition);
        // While the block is being removed there is already another one.
        if (state.is(getBlockState().getBlock()) && state.getValue(ShelfBlock.CRYSTALS) != count)
            level.setBlock(worldPosition, state.setValue(ShelfBlock.CRYSTALS, count), Block.UPDATE_CLIENTS);
    }

    @Override
    public int upkeep() {
        int sum = UPKEEP;
        for (Cell cell : cells) if (cell != null) sum += cell.type.upkeep;
        return sum;
    }

    @Override
    protected void connected(@Nullable Archive before, @Nullable Archive now) {
        // At once, so that two archives never count the same crystal.
        if (before instanceof HeartBlockEntity heart) for (Cell cell : cells) if (cell != null) heart.detach(cell);
        if (now instanceof HeartBlockEntity heart) heart.storesChanged();
    }

    // ---- Settings ----

    public int priority() {
        return priority;
    }

    void setPriority(int value) {
        priority = Math.clamp(value, -MAX_PRIORITY, MAX_PRIORITY);
        if (heart() != null) heart().index().sort();
    }

    @Override
    public KeyFilter filter() {
        return filter;
    }

    @Override
    public void settingsChanged() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- Lifecycle and saving ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) mountAll();
    }

    @Override
    public void setRemoved() {
        unmountAll();
        super.setRemoved();
    }

    void dropContents() {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = crystals.extractItem(i, 1, false);
            if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
        }
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < SLOTS; i++) crystals.setStackInSlot(i, ItemStack.EMPTY);
    }

    private void saveSettings(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putByte("Priority", (byte) priority);
        CompoundTag samples = new CompoundTag();
        filter.save(samples, registries);
        tag.put("Filter", samples);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveSettings(tag, registries);
        tag.put("Crystals", crystals.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        priority = Math.clamp(tag.getByte("Priority"), -MAX_PRIORITY, MAX_PRIORITY);
        filter.load(tag.getCompound("Filter"), registries);
        if (level != null && level.isClientSide) return;
        // Commands also load into a block that is already in use.
        boolean again = mounted;
        if (again) unmountAll();
        CompoundTag saved = tag.getCompound("Crystals").copy();
        saved.putInt("Size", SLOTS);
        crystals.deserializeNBT(registries, saved);
        if (again) mountAll();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveSettings(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
