package com.aetherworks.archive.block;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveIndex;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.Store;
import com.aetherworks.network.PipeNetworks;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.ObjLongConsumer;

/**
 * Makes the inventory or tanks of the block in front a store of the archive. Others use that block too, so it is looked
 * through again and again, and only what really comes out of it counts.
 */
public class AnnexBlockEntity extends ConnectorBlockEntity implements Store, Store.Holder {
    public static final int UPKEEP = 2;
    /** Slots that are looked at in one tick. */
    private static final int SLOTS_PER_TICK = 128;
    /** Ticks between two looks while something changes, and the most when nothing does. */
    private static final int FAST = 20, SLOW = 200;
    /** A change that the block tells about is looked at no sooner than this many ticks after the last look. */
    private static final int SOON = 5;

    private int priority;

    /** What was in each slot, and after the slots in each tank, when it was last looked at. Null for nothing. */
    private ArchiveKey[] keys = {};
    private long[] counts = {};
    private int slots;
    private final Object2LongOpenHashMap<ArchiveKey> totals = new Object2LongOpenHashMap<>();
    @Nullable private ArchiveIndex index;

    /** The next slot to look at, or -1 between two looks. */
    private int cursor = -1;
    private int interval = FAST, sinceLook = SLOW;
    private boolean changed, nudged = true;
    /** Set while it calls the other block, which might call back. */
    private boolean busy;

    public AnnexBlockEntity(BlockPos pos, BlockState state) {
        super(ArchiveContent.ANNEX_BE.get(), pos, state);
        status = Status.NO_TARGET;
    }

    @Override
    public boolean hasUpgrades() {
        return false;
    }

    // ---- Looking at the block ----

    @Override
    boolean isUsable(Place target) {
        return super.isUsable(target) && !isPipe(target);
    }

    /** Whether it may use the block now. If not, everything in it is gone from the archive at once. */
    private boolean check(Place target) {
        if (!isUsable(target)) status = Status.NO_TARGET;
        else if (!ArchiveNet.annex(PipeNetworks.owner(target), this)) status = Status.SHARED;
        else if (items(target) == null && fluids(target) == null) status = Status.NO_TARGET;
        else {
            status = Status.WORKING;
            return true;
        }
        // Also a block that it used before it was turned to one that another Annex uses.
        ArchiveNet.release(this);
        clear();
        return false;
    }

    private void clear() {
        for (int i = 0; i < keys.length; i++) set(i, null, 0);
        slots = 0;
        keys = new ArchiveKey[0];
        counts = new long[0];
        cursor = -1;
    }

    @Override
    void wake() {
        nudged = true;
    }

    @Override
    void serverTick() {
        if (!rest().isEmpty() && archive() != null) returnRest(archive());
        sinceLook++;
        if (cursor < 0) {
            if (sinceLook < (nudged ? SOON : interval)) return;
            nudged = false;
            cursor = 0;
            changed = false;
        }
        Place target = target();
        if (!check(target)) {
            sinceLook = 0;
            interval = FAST;
            return;
        }
        look(items(target), fluids(target));
    }

    /** Begins anew if the inventory has another size. A big one takes several ticks. */
    private void look(@Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        if (!isSize(items, fluids)) resize(items == null ? 0 : Transfer.slots(items), fluids == null ? 0 : Transfer.tanks(fluids));
        for (int i = 0; i < SLOTS_PER_TICK && cursor < keys.length; i++) read(cursor++, items, fluids);
        if (cursor < keys.length) return;
        cursor = -1;
        sinceLook = 0;
        interval = changed ? FAST : Math.min(SLOW, interval * 2);
    }

    private void resize(int itemSlots, int tanks) {
        clear();
        cursor = 0;
        slots = itemSlots;
        keys = new ArchiveKey[itemSlots + tanks];
        counts = new long[itemSlots + tanks];
    }

    /** Inventories can grow and shrink, and it can be turned to another one. Then what it knows is about slots that may not exist. */
    private boolean isSize(@Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        return slots == (items == null ? 0 : Transfer.slots(items)) && keys.length - slots == (fluids == null ? 0 : Transfer.tanks(fluids));
    }

    /** Things that cannot be taken out, such as those a machine is about to use, do not count. */
    private void read(int slot, @Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        if (slot < slots) {
            ItemStack stack = items == null || slot >= items.getSlots() ? ItemStack.EMPTY : items.getStackInSlot(slot);
            if (stack.isEmpty()) {
                set(slot, null, 0);
                return;
            }
            ArchiveKey key = keys[slot] instanceof ItemKey before && before.matches(stack) ? before : ArchiveKey.of(stack);
            boolean free = ((ItemKey) key).matches(items.extractItem(slot, stack.getCount(), true));
            set(slot, free ? key : null, free ? stack.getCount() : 0);
        } else {
            FluidStack stack = fluids == null || slot - slots >= fluids.getTanks() ? FluidStack.EMPTY : fluids.getFluidInTank(slot - slots);
            if (stack.isEmpty()) {
                set(slot, null, 0);
                return;
            }
            ArchiveKey key = keys[slot] instanceof FluidKey before && before.matches(stack) ? before : ArchiveKey.of(stack);
            boolean free = !fluids.drain(stack.copy(), FluidAction.SIMULATE).isEmpty();
            set(slot, free ? key : null, free ? stack.getAmount() : 0);
        }
    }

    private void set(int slot, @Nullable ArchiveKey key, long count) {
        ArchiveKey old = keys[slot];
        long before = counts[slot];
        keys[slot] = key;
        counts[slot] = count;
        if (old != null && old.equals(key)) add(key, count - before);
        else {
            if (old != null) add(old, -before);
            if (key != null) add(key, count);
        }
    }

    private void add(ArchiveKey key, long by) {
        if (by == 0) return;
        changed = true;
        long before = totals.getLong(key), now = before + by;
        if (now == 0) totals.removeLong(key);
        else totals.put(key, now);
        if (index != null) index.adjust(this, key, before, now);
    }

    // ---- Store ----

    @Override
    public long insert(ArchiveKey key, long amount, boolean simulate) {
        if (busy || status != Status.WORKING || !filter().allows(key)) return 0;
        Place target = target();
        if (!check(target)) return 0;
        IItemHandler items = items(target);
        IFluidHandler fluids = fluids(target);
        if (key.isFluid() ? fluids == null : items == null) return 0;
        busy = true;
        try {
            if (!isSize(items, fluids)) look(items, fluids);
            if (key instanceof ItemKey item) return Transfer.insert(items, item, amount, simulate, simulate ? null : slot -> {
                if (slot < slots) read(slot, items, fluids);
            });
            long moved = Transfer.insert(fluids, (FluidKey) key, amount, simulate);
            if (!simulate) readTanks(items, fluids);
            return moved;
        } finally {
            busy = false;
        }
    }

    private void readTanks(@Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        for (int slot = slots; slot < keys.length; slot++) read(slot, items, fluids);
    }

    @Override
    public long extract(ArchiveKey key, long amount, boolean simulate) {
        if (busy || status != Status.WORKING || amount <= 0) return 0;
        Place target = target();
        if (!check(target)) return 0;
        IItemHandler items = items(target);
        IFluidHandler fluids = fluids(target);
        if (key.isFluid() ? fluids == null : items == null) return 0;
        busy = true;
        try {
            if (!isSize(items, fluids)) look(items, fluids);
            return key instanceof ItemKey item ? extract(items, fluids, item, amount, simulate) : extract(items, fluids, (FluidKey) key, amount, simulate);
        } finally {
            busy = false;
        }
    }

    private long extract(IItemHandler items, @Nullable IFluidHandler fluids, ItemKey key, long amount, boolean simulate) {
        long left = amount;
        // Some have fewer slots after something was taken out.
        for (int slot = 0; slot < Math.min(slots, items.getSlots()) && left > 0; slot++) {
            if (!key.equals(keys[slot])) continue;
            if (simulate) {
                ItemStack offered = items.extractItem(slot, (int) Math.min(Integer.MAX_VALUE, left), true);
                if (!key.matches(offered)) continue;
                // A large slot gives a stack at a time, but it can be asked again.
                left -= Math.min(left, offered.getCount() >= key.maxStackSize() ? Math.max(offered.getCount(), counts[slot]) : offered.getCount());
                continue;
            }
            while (left > 0) {
                ItemStack taken = items.extractItem(slot, (int) Math.min(Integer.MAX_VALUE, left), false);
                if (taken.isEmpty()) break;
                if (key.matches(taken)) {
                    left -= taken.getCount();
                    continue;
                }
                // Someone has put something else there since.
                ItemStack back = items.insertItem(slot, taken, false);
                if (!back.isEmpty()) keepRest(ArchiveKey.of(back), back.getCount());
                break;
            }
            read(slot, items, fluids);
        }
        return amount - left;
    }

    private long extract(@Nullable IItemHandler items, IFluidHandler fluids, FluidKey key, long amount, boolean simulate) {
        FluidStack taken = fluids.drain(key.stack((int) Math.min(Integer.MAX_VALUE, amount)), simulate ? FluidAction.SIMULATE : FluidAction.EXECUTE);
        if (!simulate) readTanks(items, fluids);
        return key.matches(taken) ? taken.getAmount() : 0;
    }

    @Override
    public long amount(ArchiveKey key) {
        return totals.getLong(key);
    }

    @Override
    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        for (Object2LongMap.Entry<ArchiveKey> entry : List.copyOf(totals.object2LongEntrySet())) visitor.accept(entry.getKey(), entry.getLongValue());
    }

    @Override
    public int kinds() {
        return totals.size();
    }

    @Override
    public void attach(@Nullable ArchiveIndex index) {
        this.index = index;
    }

    @Override
    public List<Store> stores() {
        return List.of(this);
    }

    // ---- Device ----

    @Override
    protected void connected(@Nullable Archive before, @Nullable Archive now) {
        if (before instanceof HeartBlockEntity heart) heart.detach(this);
        if (now instanceof HeartBlockEntity heart) heart.storesChanged();
    }

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    @Override
    boolean move(Archive archive, @Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        return false;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        ArchiveNet.release(this);
        // It is no longer counted, so this only forgets. When it is put back it looks again.
        clear();
        nudged = true;
    }

    // ---- Settings ----

    @Override
    public int priority() {
        return priority;
    }

    void setPriority(int value) {
        priority = Math.clamp(value, -ShelfBlockEntity.MAX_PRIORITY, ShelfBlockEntity.MAX_PRIORITY);
        if (heart() != null) heart().index().sort();
    }

    @Override
    boolean hasButton(int id) {
        return id == ShelfMenu.LOWER || id == ShelfMenu.HIGHER;
    }

    @Override
    void press(int id) {
        setPriority(priority + (id == ShelfMenu.HIGHER ? 1 : -1));
    }

    @Override
    void saveSettings(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveSettings(tag, registries);
        tag.putByte("Priority", (byte) priority);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        priority = Math.clamp(tag.getByte("Priority"), -ShelfBlockEntity.MAX_PRIORITY, ShelfBlockEntity.MAX_PRIORITY);
    }
}
