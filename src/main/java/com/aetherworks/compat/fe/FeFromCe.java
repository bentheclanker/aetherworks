package com.aetherworks.compat.fe;

import com.coreenergy.EnergyPort;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** What mods that use FE see of something that holds aether. Some keep it, so it asks each time whether the bridge is on. */
record FeFromCe(EnergyPort port) implements IEnergyStorage {
    @Override public int receiveEnergy(int amount, boolean simulate) { return amount <= 0 || !FeBridge.on() ? 0 : (int) port.insert(amount, simulate); }
    @Override public int extractEnergy(int amount, boolean simulate) { return amount <= 0 || !FeBridge.on() ? 0 : (int) port.extract(amount, simulate); }
    @Override public int getEnergyStored() { return FeBridge.on() ? shown(port.stored(), port.capacity()) : 0; }
    @Override public int getMaxEnergyStored() { return FeBridge.on() ? (int) Math.min(Integer.MAX_VALUE, port.capacity()) : 0; }
    @Override public boolean canExtract() { return FeBridge.on() && port.canExtract(); }
    @Override public boolean canReceive() { return FeBridge.on() && port.canInsert(); }

    /**
     * What to tell others, who can only count to the largest int and look at the difference to see how much room there is.
     * Small amounts of aether and of room are exact, and anything in between is half.
     */
    private static int shown(long stored, long capacity) {
        int max = Integer.MAX_VALUE, half = max / 2;
        if (capacity <= max || stored <= half) return (int) Math.min(max, stored);
        long room = Math.max(0, capacity - stored);
        return room <= half ? (int) (max - room) : half;
    }
}
