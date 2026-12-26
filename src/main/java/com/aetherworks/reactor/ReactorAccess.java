package com.aetherworks.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** All that the rest of the mod needs to know of an Aether Reactor. A loaded reactor adds itself to {@link ReactorIndex}. Server thread only. */
public interface ReactorAccess {
    /** A reactor counts as running after this long at 100% or more without a break. */
    int STEADY_TICKS = 600;

    /** Where distances are measured from. */
    BlockPos position();

    /** For how many ticks it has worked at 100% or more, or only waited for room for its aether. 0 without fuel, with a hole in the shell or when set below 100%. */
    int steadyTicks();

    int storedEnergy();

    /** Takes exactly that much aether from the buffer, or nothing if there is less. Returns whether it did. */
    boolean takeEnergy(int amount);

    default boolean isRunning() {
        return steadyTicks() >= STEADY_TICKS;
    }

    /** The nearest reactor within radius blocks that has worked at 100% for {@link #STEADY_TICKS}, or null. */
    @Nullable
    static ReactorAccess runningNear(ServerLevel level, BlockPos pos, int radius) {
        return runningNear(level, pos, radius, 0);
    }

    /** As above, but only a reactor that holds at least that much aether. */
    @Nullable
    static ReactorAccess runningNear(ServerLevel level, BlockPos pos, int radius, int energy) {
        return ReactorIndex.nearest(level, pos, radius, reactor -> reactor.isRunning() && reactor.storedEnergy() >= energy);
    }
}
