package com.aetherworks.compat.fe;

import com.coreenergy.EnergyPort;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** What Aetherworks sees of something that uses FE. Never believes that more was moved than was asked for. */
record CeFromFe(IEnergyStorage storage) implements EnergyPort {
    @Override
    public long insert(long amount, boolean simulate) {
        if (amount <= 0 || !FeBridge.on()) return 0;
        int asked = (int) Math.min(amount, Integer.MAX_VALUE);
        return Math.clamp(storage.receiveEnergy(asked, simulate), 0, asked);
    }

    @Override
    public long extract(long amount, boolean simulate) {
        if (amount <= 0 || !FeBridge.on()) return 0;
        int asked = (int) Math.min(amount, Integer.MAX_VALUE);
        return Math.clamp(storage.extractEnergy(asked, simulate), 0, asked);
    }

    @Override public long stored() { return FeBridge.on() ? Math.max(0, storage.getEnergyStored()) : 0; }
    @Override public long capacity() { return FeBridge.on() ? Math.max(0, storage.getMaxEnergyStored()) : 0; }
    @Override public boolean canInsert() { return FeBridge.on() && storage.canReceive(); }
    @Override public boolean canExtract() { return FeBridge.on() && storage.canExtract(); }
}
