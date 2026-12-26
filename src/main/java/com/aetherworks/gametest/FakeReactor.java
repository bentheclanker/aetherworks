package com.aetherworks.gametest;

import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.reactor.ReactorIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;

/** Stands in for an Aether Reactor in tests of what needs one. Take it away with {@link #close} in the same tick or batch, or other tests find it. */
final class FakeReactor implements ReactorAccess, AutoCloseable {
    private final ServerLevel level;
    private final BlockPos pos;
    int steady, energy;

    /** A reactor that has run for long enough and holds that much aether. The position is that of the test. */
    FakeReactor(GameTestHelper helper, BlockPos pos, int energy) {
        this.level = helper.getLevel();
        this.pos = helper.absolutePos(pos);
        this.steady = STEADY_TICKS;
        this.energy = energy;
        ReactorIndex.add(level, this);
    }

    @Override
    public BlockPos position() {
        return pos;
    }

    @Override
    public int steadyTicks() {
        return steady;
    }

    @Override
    public int storedEnergy() {
        return energy;
    }

    @Override
    public boolean takeEnergy(int amount) {
        if (amount > energy) return false;
        energy -= amount;
        return true;
    }

    @Override
    public void close() {
        ReactorIndex.remove(level, this);
    }
}
