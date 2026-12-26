package com.aetherworks.archive;

import com.aetherworks.archive.block.ShelfBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.ObjLongConsumer;

/** A memory crystal in a shelf. */
public final class Cell implements Store {
    /** Sent to clients by position, so new values go at the end. */
    public enum State {
        /** There is no crystal. */
        NONE,
        WORKING,
        /** Its file is being read. */
        LOADING,
        /** Another crystal with the same contents is in use. */
        COPY,
        /** This world has no contents for it, or they cannot be read. */
        UNKNOWN
    }

    public final ShelfBlockEntity shelf;
    public final CellItem type;
    private State state = State.LOADING;
    /** Null while it is empty and was never used, or cannot be used. */
    @Nullable CellData data;
    @Nullable private ArchiveIndex index;
    /** The item, wherever it is now. Its summary is only ever written here, so it cannot end up on another crystal. */
    private ItemStack stack = ItemStack.EMPTY;
    /** Revision that the summary in the item shows. */
    private int shown = -1;

    public Cell(ShelfBlockEntity shelf, CellItem type) {
        this.shelf = shelf;
        this.type = type;
    }

    private CellStore store() {
        return CellStore.of(((ServerLevel) shelf.getLevel()).getServer());
    }

    public State state() {
        return state;
    }

    public void mount(ItemStack stack) {
        this.stack = stack;
        CellLink link = CellItem.link(stack);
        state = link == null ? State.WORKING : store().mount(this, link.id());
    }

    /** Takes it out of use. */
    public void unmount() {
        describe();
        store().unmount(this);
        state = State.NONE;
        data = null;
    }

    /** Writes the summary into the item, if it is out of date. */
    public void describe() {
        if (data == null || shown == data.revision()) return;
        shown = data.revision();
        stack.set(ArchiveContent.CELL_LINK.get(), data.summary());
    }

    public long used() {
        return data == null ? 0 : data.used();
    }

    @Override
    public int kinds() {
        return data == null ? 0 : data.kinds();
    }

    @Override
    public int priority() {
        return shelf.priority();
    }

    @Override
    public long insert(ArchiveKey key, long amount, boolean simulate) {
        if (state != State.WORKING || key.isFluid() != type.fluid) return 0;
        long fits = Math.min(amount, type.capacity - used());
        if (fits <= 0) return 0;
        long held = amount(key);
        if (held == 0 && kinds() >= type.kinds || !shelf.filter().allows(key)) return 0;
        if (!simulate) {
            if (data == null) {
                store().create(this);
                shelf.linked(this);
            }
            data.set(key, held + fits);
            if (index != null) index.adjust(this, key, held, held + fits);
        }
        return fits;
    }

    @Override
    public long extract(ArchiveKey key, long amount, boolean simulate) {
        long held = state == State.WORKING ? amount(key) : 0, taken = Math.min(amount, held);
        if (taken <= 0) return 0;
        if (!simulate) {
            data.set(key, held - taken);
            if (index != null) index.adjust(this, key, held, held - taken);
        }
        return taken;
    }

    @Override
    public long amount(ArchiveKey key) {
        return data == null ? 0 : data.amount(key);
    }

    @Override
    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        if (data != null) data.forEach(visitor);
    }

    @Override
    public void attach(@Nullable ArchiveIndex index) {
        this.index = index;
    }
}
