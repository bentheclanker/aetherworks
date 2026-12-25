package com.aetherworks.belt;

import com.aetherworks.network.PipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** One way out of a belt, splitter, sorter or loader: onto a belt or into an inventory. */
final class Outlet {
    private final BeltEngine engine;
    private final Direction dir;
    private final boolean pipes;
    @Nullable final BeltBlockEntity belt;
    private final int entry;
    @Nullable private final BlockCapabilityCache<IItemHandler, Direction> cache;
    private boolean closed;

    /** Rise is 1 for the upper end of a slope. Belts do not feed pipes, so that both can cross without mixing. */
    Outlet(BeltEngine engine, BlockPos from, Direction dir, int rise, boolean pipes, BeltSource source) {
        this.engine = engine;
        this.dir = dir;
        this.pipes = pipes;
        belt = engine.target(from, dir, rise);
        entry = belt == null ? 0 : BeltEngine.entry(belt, dir);
        cache = belt == null && engine.level instanceof ServerLevel level ? BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level,
                from.relative(dir).above(rise), dir.getOpposite(), () -> !closed, () -> engine.wake(source.task())) : null;
    }

    /** Ends the listener. */
    void close() {
        closed = true;
    }

    /** Whether it leads to a chunk that is not loaded, or is the last one that is. An inventory there may have a part in the next chunk, which asking would load. */
    private boolean outOfReach() {
        return cache != null && !closed && !cache.level().getChunkSource().isPositionTicking(ChunkPos.asLong(cache.pos()));
    }

    /** The inventory, unless it is out of reach. */
    @Nullable
    IItemHandler inventory() {
        IItemHandler handler = cache == null || closed || outOfReach() ? null : cache.getCapability();
        if (handler == null) return null;
        BlockState state = cache.level().getBlockState(cache.pos());
        if (!pipes && state.getBlock() instanceof PipeBlock) return null;
        // The other half may have been unloaded and loaded again since, and the cache would not know.
        boolean twoHalves = state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE;
        return twoHalves ? cache.level().getCapability(Capabilities.ItemHandler.BLOCK, cache.pos(), cache.context()) : handler;
    }

    /** Whether there is an inventory, or one may come into reach. Neither always says so. */
    boolean worthAsking() {
        return outOfReach() || inventory() != null;
    }

    /**
     * Hands over the pile or a part of it. Afterwards it is either on another belt or has shrunk by what was taken.
     * Returns whether anything moved.
     */
    boolean offer(Pile pile, BeltSource source) {
        if (belt != null) return engine.enter(belt, entry, pile, source, dir.getOpposite());
        IItemHandler handler = inventory();
        if (handler == null) return false;
        int before = pile.stack.getCount();
        // Inserted for real at once: a simulation could promise more than there is room for.
        ItemStack rest = ItemHandlerHelper.insertItemStacked(handler, pile.stack, false);
        pile.stack = rest;
        return rest.getCount() < before;
    }
}
