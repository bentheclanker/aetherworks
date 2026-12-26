package com.aetherworks.archive;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.ObjLongConsumer;

/** One place that keeps things for an archive: a memory crystal, or the inventory behind an Annex. */
public interface Store {
    /** Filled first and emptied last where it is higher. */
    int priority();

    /** Returns how much it took. When it simulates, some inventories of other mods promise more than they keep. */
    long insert(ArchiveKey key, long amount, boolean simulate);

    long extract(ArchiveKey key, long amount, boolean simulate);

    long amount(ArchiveKey key);

    void forEach(ObjLongConsumer<ArchiveKey> visitor);

    int kinds();

    /** From now on every change of an amount has to be told to this index with {@link ArchiveIndex#adjust}. Null when it no longer counts. */
    void attach(@Nullable ArchiveIndex index);

    /** A device with stores. */
    interface Holder {
        /** Those that can be used now. */
        List<Store> stores();

        /** Whether more of them will come in a moment. */
        default boolean loading() {
            return false;
        }
    }
}
