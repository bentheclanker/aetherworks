package com.aetherworks.gametest;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.Provider;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.ObjLongConsumer;

/** An archive in memory that keeps the rules of {@link Archive}, for testing autocrafting and screens without any blocks. */
final class TestArchive implements Archive {
    private final UUID id = UUID.randomUUID();
    private final ServerLevel level;
    private final Map<ArchiveKey, Long> contents = new HashMap<>();
    /** With a copy of what each wants to hear, as only the answer at the start counts. */
    private final Map<Listener, Set<ArchiveKey>> listeners = new LinkedHashMap<>();

    final List<Provider> providers = new ArrayList<>();
    JobBoard jobs = JobBoard.NONE;
    /** Aether left. */
    long power = Long.MAX_VALUE;
    /** Items and mB that fit altogether. */
    long capacity = Long.MAX_VALUE;
    private boolean online = true;
    /** How often something was asked for. */
    int requests;

    TestArchive(ServerLevel level) {
        this.level = level;
    }

    void setOnline(boolean online) {
        if (this.online == online) return;
        this.online = online;
        List.copyOf(listeners.keySet()).forEach(Listener::reset);
    }

    /** Everything it holds, whether it is online or not. */
    Map<ArchiveKey, Long> contents() {
        return Map.copyOf(contents);
    }

    @Override public UUID id() { return id; }
    @Override public ServerLevel level() { return level; }
    @Override public boolean online() { return online; }

    @Override
    public long insert(ArchiveKey key, long amount, boolean simulate) {
        if (!online || amount <= 0) return 0;
        long claimed = Math.min(amount, jobs.claim(key, amount, simulate));
        long used = contents.values().stream().mapToLong(Long::longValue).sum(), stored = Math.min(amount - claimed, Math.max(0, capacity - used));
        if (!simulate && stored > 0) change(key, stored);
        return claimed + stored;
    }

    @Override
    public long extract(ArchiveKey key, long amount, boolean simulate) {
        requests++;
        if (!online || amount <= 0) return 0;
        long taken = Math.min(amount, amount(key));
        if (!simulate && taken > 0) change(key, -taken);
        return taken;
    }

    private void change(ArchiveKey key, long by) {
        long total = contents.merge(key, by, Long::sum);
        if (total == 0) contents.remove(key);
        for (var entry : List.copyOf(listeners.entrySet())) if (entry.getValue() == null || entry.getValue().contains(key)) entry.getKey().changed(key, total);
    }

    @Override
    public long amount(ArchiveKey key) {
        return online ? contents.getOrDefault(key, 0L) : 0;
    }

    @Override
    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        if (online) contents.forEach(visitor::accept);
    }

    @Override
    public void listen(Listener listener) {
        listeners.putIfAbsent(listener, listener.keys() == null ? null : Set.copyOf(listener.keys()));
    }

    @Override public void forget(Listener listener) { listeners.remove(listener); }
    @Override public JobBoard jobs() { return jobs; }
    @Override public List<Provider> providers() { return providers.stream().sorted(Comparator.comparingInt(Provider::priority).reversed()).toList(); }

    @Override
    public boolean usePower(int amount) {
        if (power < amount) return false;
        power -= amount;
        return true;
    }
}
