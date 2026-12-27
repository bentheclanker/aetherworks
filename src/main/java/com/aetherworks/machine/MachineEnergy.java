package com.aetherworks.machine;

import com.coreenergy.EnergyBuffer;
import com.coreenergy.EnergyPort;

/** A machine's own buffer. External access goes through {@link #view}. */
public final class MachineEnergy {
    public int capacity;
    private EnergyBuffer buffer;
    private final Runnable changed;

    public MachineEnergy(int capacity, Runnable changed) {
        this.capacity = capacity;
        this.buffer = new EnergyBuffer(capacity);
        this.changed = changed;
    }

    /** Keeps what is in it, as far as it fits. */
    void resize(int capacity) {
        if (capacity == this.capacity) return;
        int kept = Math.min(stored(), capacity);
        this.capacity = capacity;
        buffer = new EnergyBuffer(capacity);
        buffer.set(kept);
    }

    /** Never more than the capacity, so it fits an int. */
    public int stored() {
        return (int) buffer.stored();
    }

    public void set(int value) {
        buffer.set(value);
    }

    public int add(int amount, boolean simulate) {
        return (int) insert(amount, simulate);
    }

    public int take(int amount, boolean simulate) {
        return (int) extract(amount, simulate);
    }

    private long insert(long amount, boolean simulate) {
        long moved = buffer.insert(amount, simulate);
        if (!simulate && moved > 0) changed.run();
        return moved;
    }

    private long extract(long amount, boolean simulate) {
        long moved = buffer.extract(amount, simulate);
        if (!simulate && moved > 0) changed.run();
        return moved;
    }

    /** Hands up to max to something else, and loses only what that accepted. */
    public void give(EnergyPort target, int max) {
        long offered = Math.min(max, buffer.stored());
        if (offered > 0 && target.canInsert()) extract(target.insert(offered, false), false);
    }

    public EnergyPort view(boolean receive, boolean extract) {
        return new EnergyPort() {
            @Override public long insert(long amount, boolean simulate) { return receive ? MachineEnergy.this.insert(amount, simulate) : 0; }
            @Override public long extract(long amount, boolean simulate) { return extract ? MachineEnergy.this.extract(amount, simulate) : 0; }
            @Override public long stored() { return buffer.stored(); }
            @Override public long capacity() { return capacity; }
            @Override public boolean canInsert() { return receive; }
            @Override public boolean canExtract() { return extract; }
        };
    }
}
