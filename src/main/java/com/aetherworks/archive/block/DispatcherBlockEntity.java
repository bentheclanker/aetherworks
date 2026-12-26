package com.aetherworks.archive.block;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.KeyFilter;
import com.aetherworks.archive.Listener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Sends chosen items and fluids from storage into the block in front, always or up to a chosen amount. */
public class DispatcherBlockEntity extends ConnectorBlockEntity implements Listener {
    /** Buttons for one sample. The number of a button is {@link FilterMenu#OWN} + 1 + sample x this + one of these. */
    public static final int MODE = 0, ORDER = 1, LESS = 2, MORE = 3, MUCH_LESS = 4, MUCH_MORE = 5, BUTTONS = 6;
    public static final int MAX_KEPT = 1_000_000;
    private static final int KEEP_ITEMS = 64, KEEP_FLUID = 1000;
    /** Ticks until something that could not be made is asked for again. */
    private static final int ORDER_AGAIN = 200;

    /** For each sample, how much should be in the block. 0 sends without end. */
    private final int[] kept = new int[KeyFilter.SIZE];
    /** Whether to have it made when there is none. */
    private final boolean[] orders = new boolean[KeyFilter.SIZE];
    private final UUID[] plans = new UUID[KeyFilter.SIZE], jobs = new UUID[KeyFilter.SIZE];
    private final long[] orderAfter = new long[KeyFilter.SIZE];
    /** The sample that comes first next time. */
    private int turn;

    public DispatcherBlockEntity(BlockPos pos, BlockState state) {
        super(ArchiveContent.DISPATCHER_BE.get(), pos, state);
    }

    public int kept(int slot) {
        return kept[slot];
    }

    public boolean orders(int slot) {
        return orders[slot];
    }

    // ---- Work ----

    @Override
    boolean move(Archive archive, @Nullable IItemHandler items, @Nullable IFluidHandler fluids) {
        long itemsLeft = batch(false), fluidLeft = batch(true);
        boolean moved = false, pipe = isPipe(target());
        int first = turn;
        for (int i = 0; i < KeyFilter.SIZE; i++) {
            int slot = (first + i) % KeyFilter.SIZE;
            ArchiveKey key = filter().get(slot);
            if (key == null || (key.isFluid() ? fluids == null || fluidLeft <= 0 : items == null || itemsLeft <= 0)) continue;
            long want = key.isFluid() ? fluidLeft : itemsLeft;
            if (kept[slot] > 0) {
                if (pipe) {
                    // It would never find anything there, and so send or order without end.
                    status = Status.NO_COUNT;
                    continue;
                }
                long missing = kept[slot] - (key instanceof ItemKey item ? Transfer.count(items, item) : Transfer.count(fluids, (FluidKey) key));
                if (missing <= 0) continue;
                want = Math.min(want, missing);
            }
            long there = archive.extract(key, want, true);
            if (there < want && orders[slot]) order(archive.jobs(), slot, key, want - there);
            if (there <= 0) continue;
            long room = put(items, fluids, key, there, true);
            if (room <= 0) {
                status = Status.FULL;
                continue;
            }
            long taken = archive.extract(key, room, false), put = put(items, fluids, key, taken, false);
            if (put < taken) {
                long back = taken - put;
                keepRest(key, back - archive.insert(key, back, false));
            }
            if (put <= 0) continue;
            if (key.isFluid()) fluidLeft -= put;
            else itemsLeft -= put;
            if (!moved) turn = (slot + 1) % KeyFilter.SIZE;
            moved = true;
        }
        return moved;
    }

    private static long put(@Nullable IItemHandler items, @Nullable IFluidHandler fluids, ArchiveKey key, long amount, boolean simulate) {
        if (amount <= 0) return 0;
        return key instanceof ItemKey item ? Transfer.insert(items, item, amount, simulate, null) : Transfer.insert(fluids, (FluidKey) key, amount, simulate);
    }

    /** Has something made. Each sample has one open order at a time. */
    private void order(JobBoard board, int slot, ArchiveKey key, long amount) {
        if (jobs[slot] != null) {
            if (board.jobs().stream().anyMatch(job -> job.id().equals(jobs[slot]))) return;
            jobs[slot] = null;
            setChanged();
        }
        if (plans[slot] == null) {
            if (level.getGameTime() >= orderAfter[slot] && board.craftable().contains(key)) plans[slot] = board.plan(null, key, amount);
            return;
        }
        JobBoard.Plan plan = board.plan(plans[slot]);
        if (plan != null) switch (plan.state()) {
            case WORKING -> {
                return;
            }
            case READY -> {
                jobs[slot] = board.start(plans[slot]);
                // Storage has changed since. The next plan will know.
                if (jobs[slot] == null) board.discard(plans[slot]);
                setChanged();
            }
            case MISSING, TOO_COMPLICATED -> {
                board.discard(plans[slot]);
                orderAfter[slot] = level.getGameTime() + ORDER_AGAIN;
            }
        }
        plans[slot] = null;
    }

    private void forgetPlan(int slot) {
        if (plans[slot] != null && archive() != null) archive().jobs().discard(plans[slot]);
        plans[slot] = null;
        orderAfter[slot] = 0;
    }

    // ---- Hearing about new things in storage ----

    @Override
    public void changed(ArchiveKey key, long total) {
        if (total > 0) wake();
    }

    @Override
    public void reset() {
        wake();
    }

    @Override
    public Set<ArchiveKey> keys() {
        Set<ArchiveKey> keys = new HashSet<>();
        for (int i = 0; i < KeyFilter.SIZE; i++) if (filter().get(i) != null) keys.add(filter().get(i));
        return keys;
    }

    @Override
    protected void connected(@Nullable Archive before, @Nullable Archive now) {
        if (before != null) before.forget(this);
        if (now != null) now.listen(this);
        for (int i = 0; i < KeyFilter.SIZE; i++) plans[i] = null;
    }

    // ---- Settings ----

    @Override
    void sampleChanged(int slot) {
        ArchiveKey key = filter().get(slot);
        if (key == null) {
            kept[slot] = 0;
            orders[slot] = false;
        } else if (kept[slot] > 0) kept[slot] = key.isFluid() ? KEEP_FLUID : KEEP_ITEMS;
        jobs[slot] = null;
        forgetPlan(slot);
        if (heart() != null) {
            heart().forget(this);
            heart().listen(this);
        }
    }

    @Override
    boolean hasButton(int id) {
        return id > FilterMenu.OWN && id <= FilterMenu.OWN + BUTTONS * KeyFilter.SIZE;
    }

    public static int button(int slot, int action) {
        return FilterMenu.OWN + 1 + slot * BUTTONS + action;
    }

    @Override
    void press(int id) {
        int slot = (id - FilterMenu.OWN - 1) / BUTTONS, action = (id - FilterMenu.OWN - 1) % BUTTONS;
        ArchiveKey key = filter().get(slot);
        if (key == null) return;
        int little = key.isFluid() ? 1000 : 1, much = key.isFluid() ? 16_000 : 64;
        switch (action) {
            case MODE -> kept[slot] = kept[slot] > 0 ? 0 : key.isFluid() ? KEEP_FLUID : KEEP_ITEMS;
            case ORDER -> {
                orders[slot] = !orders[slot];
                forgetPlan(slot);
            }
            case LESS -> change(slot, -little, little);
            case MORE -> change(slot, little, little);
            case MUCH_LESS -> change(slot, -much, little);
            case MUCH_MORE -> change(slot, much, little);
        }
    }

    private void change(int slot, int by, int least) {
        if (kept[slot] > 0) kept[slot] = Math.clamp((long) kept[slot] + by, least, MAX_KEPT);
    }

    @Override
    void saveSettings(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveSettings(tag, registries);
        tag.putIntArray("Kept", kept.clone());
        int bits = 0;
        for (int i = 0; i < KeyFilter.SIZE; i++) if (orders[i]) bits |= 1 << i;
        tag.putInt("Orders", bits);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("Turn", (byte) turn);
        for (int i = 0; i < KeyFilter.SIZE; i++) if (jobs[i] != null) tag.putUUID("Job" + i, jobs[i]);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] saved = tag.getIntArray("Kept");
        for (int i = 0; i < KeyFilter.SIZE; i++) {
            kept[i] = i < saved.length ? Math.clamp(saved[i], 0, MAX_KEPT) : 0;
            orders[i] = (tag.getInt("Orders") & 1 << i) != 0;
            jobs[i] = tag.hasUUID("Job" + i) ? tag.getUUID("Job" + i) : null;
        }
        turn = Math.floorMod(tag.getByte("Turn"), KeyFilter.SIZE);
    }
}
