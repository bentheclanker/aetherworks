package com.aetherworks.network;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Finds and caches connected pipes. A network is rebuilt only after something next to it changes. */
public final class PipeNetworks {
    private static final int MAX_PIPES = 4096;
    private static final Map<Level, Long2ObjectOpenHashMap<Network>> CACHE = new WeakHashMap<>();

    /** One place where a network touches something that is not a pipe. */
    public record Endpoint(PipeBlockEntity pipe, Direction side) {
        public BlockPos target() {
            return pipe.getBlockPos().relative(side);
        }
    }

    public static final class Network {
        final List<BlockPos> pipes = new ArrayList<>();
        /** Nearest first from where the search began, then by priority. */
        public final List<Endpoint> endpoints = new ArrayList<>();
        /** Set while moving something, so two networks that touch cannot call each other forever. */
        boolean busy;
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
        var seen = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        var queue = new ArrayDeque<PipeBlockEntity>();
        queue.add(start);
        seen.add(start.getBlockPos().asLong());
        while (!queue.isEmpty() && network.pipes.size() < MAX_PIPES) {
            PipeBlockEntity pipe = queue.poll();
            network.pipes.add(pipe.getBlockPos());
            for (Direction dir : Direction.values()) {
                if (pipe.mode(dir) == PipeBlockEntity.Mode.OFF) continue;
                BlockPos next = pipe.getBlockPos().relative(dir);
                if (!level.isLoaded(next)) continue;
                if (level.getBlockEntity(next) instanceof PipeBlockEntity other) {
                    if (other.kind == start.kind && other.mode(dir.getOpposite()) != PipeBlockEntity.Mode.OFF && seen.add(next.asLong())) queue.add(other);
                } else {
                    network.endpoints.add(new Endpoint(pipe, dir));
                }
            }
        }
        network.endpoints.sort((a, b) -> b.pipe.priority(b.side) - a.pipe.priority(a.side));
        return network;
    }

    public static void invalidate(Level level, BlockPos pos) {
        var networks = CACHE.get(level);
        if (networks == null) return;
        drop(networks, pos);
        for (Direction d : Direction.values()) drop(networks, pos.relative(d));
    }

    private static void drop(Long2ObjectOpenHashMap<Network> networks, BlockPos pos) {
        Network network = networks.get(pos.asLong());
        if (network != null) for (BlockPos pipe : network.pipes) networks.remove(pipe.asLong());
    }

    public static void clear(Level level) {
        CACHE.remove(level);
    }

    private PipeNetworks() {}
}
