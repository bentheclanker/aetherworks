package com.aetherworks.machine;

import net.neoforged.neoforge.energy.IEnergyStorage;

/** A machine's own buffer. External access goes through {@link #view}. */
public final class MachineEnergy {
    public final int capacity;
    private int stored;
    private final Runnable changed;

    public MachineEnergy(int capacity, Runnable changed) {
        this.capacity = capacity;
        this.changed = changed;
    }

    public int stored() {
        return stored;
    }

    public void set(int value) {
        stored = Math.max(0, Math.min(capacity, value));
    }

    public int add(int amount, boolean simulate) {
        int moved = Math.max(0, Math.min(amount, capacity - stored));
        if (!simulate && moved > 0) {
            stored += moved;
            changed.run();
        }
        return moved;
    }

    public int take(int amount, boolean simulate) {
        int moved = Math.max(0, Math.min(amount, stored));
        if (!simulate && moved > 0) {
            stored -= moved;
            changed.run();
        }
        return moved;
    }

    public IEnergyStorage view(boolean receive, boolean extract) {
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return receive ? add(max, simulate) : 0; }
            @Override public int extractEnergy(int max, boolean simulate) { return extract ? take(max, simulate) : 0; }
            @Override public int getEnergyStored() { return stored; }
            @Override public int getMaxEnergyStored() { return capacity; }
            @Override public boolean canExtract() { return extract; }
            @Override public boolean canReceive() { return receive; }
        };
    }
}
