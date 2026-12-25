package com.aetherworks.vault;

import com.aetherworks.network.PipeNetworks;
import com.aetherworks.structure.PortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/** A valve or terminal. A terminal moves only so much in each tick, and pushes aether out when it is set to that. */
public class VaultPortBlockEntity extends PortBlockEntity {
    /** Most aether through one terminal in a tick, each way. */
    public static final int TERMINAL_LIMIT = 50_000;

    private long countedAt = -1;
    private int in, out;
    private int lastSignal;

    public VaultPortBlockEntity(BlockPos pos, BlockState state) {
        super(VaultContent.PORT_BE.get(), pos, state);
    }

    int signal() {
        return controller() instanceof VaultBlockEntity vault ? vault.signal() : 0;
    }

    void serverTick() {
        int signal = signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
        if (controller() instanceof BatteryVaultBlockEntity battery && mode() == VaultBlockEntity.OUT) push(battery.outward(worldPosition));
    }

    private void push(Direction side) {
        BlockPos next = worldPosition.relative(side);
        if (!PipeNetworks.isReady(level, next)) return;
        IEnergyStorage from = energy(side), to = level.getCapability(Capabilities.EnergyStorage.BLOCK, next, side.getOpposite());
        if (from == null || to == null || !to.canReceive()) return;
        int offered = from.extractEnergy(TERMINAL_LIMIT, true);
        if (offered > 0) from.extractEnergy(to.receiveEnergy(offered, false), false);
    }

    /** A new tick, a new allowance. */
    private void count() {
        if (countedAt == level.getGameTime()) return;
        countedAt = level.getGameTime();
        in = out = 0;
    }

    @Nullable
    @Override
    public IEnergyStorage energy(@Nullable Direction side) {
        IEnergyStorage all = super.energy(side);
        if (all == null) return null;
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int max, boolean simulate) {
                count();
                int moved = all.receiveEnergy(Math.min(max, TERMINAL_LIMIT - in), simulate);
                if (!simulate) in += moved;
                return moved;
            }

            @Override
            public int extractEnergy(int max, boolean simulate) {
                count();
                int moved = all.extractEnergy(Math.min(max, TERMINAL_LIMIT - out), simulate);
                if (!simulate) out += moved;
                return moved;
            }

            @Override public int getEnergyStored() { return all.getEnergyStored(); }
            @Override public int getMaxEnergyStored() { return all.getMaxEnergyStored(); }
            @Override public boolean canExtract() { return all.canExtract(); }
            @Override public boolean canReceive() { return all.canReceive(); }
        };
    }
}
