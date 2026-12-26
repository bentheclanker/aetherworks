package com.aetherworks.vault;

import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.structure.PortBlockEntity;
import com.coreenergy.EnergyPort;
import com.coreenergy.TickLimit;
import com.coreenergy.Transfer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** A valve or terminal. A terminal moves only so much in each tick, and pushes aether out when it is set to that. */
public class VaultPortBlockEntity extends PortBlockEntity {
    /** Most aether through one terminal in a tick, each way. */
    public static final int TERMINAL_LIMIT = 50_000;

    private final TickLimit in = new TickLimit(), out = new TickLimit();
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
        EnergyPort from = energy(side), to = level.getCapability(CoreEnergy.BLOCK, next, side.getOpposite());
        if (from != null && to != null) Transfer.move(from, to, TERMINAL_LIMIT);
    }

    @Nullable
    @Override
    public EnergyPort energy(@Nullable Direction side) {
        EnergyPort all = super.energy(side);
        if (all == null) return null;
        return new EnergyPort() {
            @Override public long insert(long amount, boolean simulate) { return count(in, all.insert(allowed(in, amount), simulate), simulate); }
            @Override public long extract(long amount, boolean simulate) { return count(out, all.extract(allowed(out, amount), simulate), simulate); }
            @Override public long stored() { return all.stored(); }
            @Override public long capacity() { return all.capacity(); }
            @Override public boolean canInsert() { return all.canInsert(); }
            @Override public boolean canExtract() { return all.canExtract(); }
        };
    }

    private long allowed(TickLimit way, long amount) {
        return Math.min(amount, way.left(level.getGameTime(), TERMINAL_LIMIT));
    }

    private long count(TickLimit way, long moved, boolean simulate) {
        if (!simulate) way.use(level.getGameTime(), moved);
        return moved;
    }
}
