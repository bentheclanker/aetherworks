package com.aetherworks.network;

import com.aetherworks.Aetherworks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Finds and caches connected pipes. A network is rebuilt only after something next to it changes. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class PipeNetworks {
    private static final Map<Level, Long2ObjectOpenHashMap<Network>> CACHE = new HashMap<>();

    /** One place where a network touches something that is not a pipe. */
    public record Endpoint(PipeBlockEntity pipe, Direction side, BlockPos target) {}

    public static final class Network {
        private final List<BlockPos> pipes = new ArrayList<>();
        /** Highest priority first. */
        public final List<Endpoint> endpoints = new ArrayList<>();
        /** Set while moving something, so two networks that touch cannot call each other forever. */
        boolean busy;
        /** Where the next share of aether starts. */
        int next;
    }

    public static Network get(PipeBlockEntity start) {
        Level level = start.getLevel();
        var networks = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Network cached = networks.get(start.getBlockPos().asLong());
        if (cached != null) return cached;
        Network network = build(level, start);
        for (BlockPos pos : network.pipes) networks.put(pos.asLong(), network);
        return network;
    }

    private static Network build(Level level, PipeBlockEntity start) {
        Network network = new Network();
        var seen = new LongOpenHashSet();
        var queue = new ArrayDeque<PipeBlockEntity>();
        queue.add(start);
        seen.add(start.getBlockPos().asLong());
        while (!queue.isEmpty()) {
            PipeBlockEntity pipe = queue.poll();
            network.pipes.add(pipe.getBlockPos());
            for (Direction dir : Direction.values()) {
                if (pipe.mode(dir) == PipeBlockEntity.Mode.OFF) continue;
                BlockPos next = pipe.getBlockPos().relative(dir);
                if (!isReady(level, next)) {
                    // Whatever is there may load later. If it is a pipe, it will reset this network itself.
                    network.endpoints.add(new Endpoint(pipe, dir, next));
                } else if (level.getBlockEntity(next) instanceof PipeBlockEntity other) {
                    if (other.kind == start.kind && other.mode(dir.getOpposite()) != PipeBlockEntity.Mode.OFF && seen.add(next.asLong())) queue.add(other);
                } else if (!level.getBlockState(next).isAir()) {
                    network.endpoints.add(new Endpoint(pipe, dir, next));
                }
            }
        }
        network.endpoints.sort((a, b) -> b.pipe.priority(b.side) - a.pipe.priority(a.side));
        return network;
    }

    /** True if the chunk is fully loaded. Unlike most lookups this never loads it or waits for it. */
    public static boolean isReady(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Forgets every network at or next to pos. */
    public static void invalidate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return;
        var networks = CACHE.get(level);
        if (networks == null) return;
        drop(networks, pos);
        for (Direction d : Direction.values()) drop(networks, pos.relative(d));
    }

    private static void drop(Long2ObjectOpenHashMap<Network> networks, BlockPos pos) {
        Network network = networks.get(pos.asLong());
        if (network != null) for (BlockPos pipe : network.pipes) networks.remove(pipe.asLong(), network);
    }

    /** Networks hold block entities, which would otherwise keep a closed world in memory. */
    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) CACHE.remove(level);
    }

    private PipeNetworks() {}
}
