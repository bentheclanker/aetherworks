package com.aetherworks.archive;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ObjLongConsumer;

/**
 * Knows how much of everything is in a number of stores, and in which. Totals change together with the stores, so nothing is
 * ever counted again. Knows nothing about blocks.
 */
public final class ArchiveIndex {
    private static final class Entry {
        long total;
        final List<Store> holders = new ArrayList<>(1);
    }

    private static final Comparator<Store> HIGHEST_FIRST = Comparator.comparingInt(Store::priority).reversed();

    private final Map<ArchiveKey, Entry> entries = new Object2ObjectOpenHashMap<>();
    private final Set<Store> known = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Highest priority first. Replaced as a whole, because putting something into an inventory may take a store away. */
    private Store[] stores = {};
    private final ObjLongConsumer<ArchiveKey> changed;

    /** @param changed hears the new total of a kind after each change */
    public ArchiveIndex(ObjLongConsumer<ArchiveKey> changed) {
        this.changed = changed;
    }

    public void add(Collection<? extends Store> added) {
        List<Store> all = new ArrayList<>(Arrays.asList(stores));
        List<Store> news = new ArrayList<>();
        for (Store store : added) if (known.add(store)) news.add(store);
        if (news.isEmpty()) return;
        all.addAll(news);
        all.sort(HIGHEST_FIRST);
        stores = all.toArray(Store[]::new);
        for (Store store : news) {
            store.attach(this);
            store.forEach((key, amount) -> adjust(store, key, 0, amount));
        }
    }

    /** Must be called while the store still has everything in it. */
    public void remove(Store store) {
        if (!known.remove(store)) return;
        stores = Arrays.stream(stores).filter(s -> s != store).toArray(Store[]::new);
        store.attach(null);
        store.forEach((key, amount) -> adjust(store, key, amount, 0));
    }

    public boolean contains(Store store) {
        return known.contains(store);
    }

    /** In the order in which they are filled. */
    public List<Store> stores() {
        return List.of(stores);
    }

    /** Call after the priority of a store has changed. */
    public void sort() {
        Store[] sorted = stores.clone();
        Arrays.sort(sorted, HIGHEST_FIRST);
        stores = sorted;
    }

    /** A store had that much of a kind before, and now has another amount. */
    public void adjust(Store store, ArchiveKey key, long before, long now) {
        if (before == now) return;
        Entry entry = entries.computeIfAbsent(key, k -> new Entry());
        if (before == 0) entry.holders.add(store);
        else if (now == 0) entry.holders.remove(store);
        entry.total += now - before;
        if (entry.holders.isEmpty()) entries.remove(key);
        changed.accept(key, entry.total);
    }

    public long amount(ArchiveKey key) {
        Entry entry = entries.get(key);
        return entry == null ? 0 : entry.total;
    }

    public int kinds() {
        return entries.size();
    }

    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        entries.forEach((key, entry) -> visitor.accept(key, entry.total));
    }

    /** Of stores with the same priority, those that already hold the kind come first. */
    public long insert(ArchiveKey key, long amount, boolean simulate) {
        long left = amount;
        Store[] stores = this.stores;
        Entry entry = entries.get(key);
        List<Store> holders = entry == null ? List.of() : List.copyOf(entry.holders);
        for (int from = 0, to; from < stores.length && left > 0; from = to) {
            int priority = stores[from].priority();
            for (to = from + 1; to < stores.length && stores[to].priority() == priority; ) to++;
            for (Store store : holders) if (left > 0 && store.priority() == priority) left -= store.insert(key, left, simulate);
            for (int i = from; i < to && left > 0; i++)
                if (holders.isEmpty() || !holders.contains(stores[i])) left -= stores[i].insert(key, left, simulate);
        }
        return amount - left;
    }

    /** Lowest priority first. Of the same priority, small amounts go first, which makes room for other kinds. */
    public long extract(ArchiveKey key, long amount, boolean simulate) {
        Entry entry = entries.get(key);
        if (entry == null || amount <= 0) return 0;
        List<Store> holders = new ArrayList<>(entry.holders);
        if (holders.size() > 1) holders.sort(Comparator.comparingInt(Store::priority).thenComparingLong(store -> store.amount(key)));
        long left = amount;
        for (Store store : holders) {
            if (left <= 0) break;
            left -= store.extract(key, left, simulate);
        }
        return amount - left;
    }
}
