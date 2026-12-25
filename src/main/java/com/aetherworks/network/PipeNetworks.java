package com.aetherworks.network;

import com.aetherworks.Aetherworks;
import com.aetherworks.multiblock.ForgePartBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Finds and caches connected pipes, and shares out aether. A network is rebuilt only after something next to it changes. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class PipeNetworks {
    private static final Map<Level, Long2ObjectOpenHashMap<Network>> CACHE = new HashMap<>();

    /** Most aether that a network moves at once. */
    public static final int CONDUIT_LIMIT = 8000;

    /** One place where a network touches something that is not part of it. */
    public record Endpoint(NetworkNode node, Direction side, BlockPos target) {
        /** For networks of items and fluids, which only ever consist of pipes. */
        PipeBlockEntity pipe() {
            return (PipeBlockEntity) node;
        }
    }

    public static final class Network {
        private final List<BlockPos> pipes = new ArrayList<>();
        /** Highest priority first. */
        public final List<Endpoint> endpoints = new ArrayList<>();
        /** Set while moving something, so two networks that touch cannot call each other forever. */
        boolean busy;
        /** Where the next share of aether starts. */
        int next;
    }

    public static Network get(NetworkNode start) {
        Level level = start.getLevel();
        var networks = CACHE.computeIfAbsent(level, l -> new Long2ObjectOpenHashMap<>());
        Network cached = networks.get(start.getBlockPos().asLong());
        if (cached != null) return cached;
        Network network = build(level, start);
        for (BlockPos pos : network.pipes) networks.put(pos.asLong(), network);
        return network;
    }

    private static Network build(Level level, NetworkNode start) {
        Network network = new Network();
        var seen = new LongOpenHashSet();
        var queue = new ArrayDeque<NetworkNode>();
        queue.add(start);
        seen.add(start.getBlockPos().asLong());
        while (!queue.isEmpty()) {
            NetworkNode node = queue.poll();
            network.pipes.add(node.getBlockPos());
            for (Direction dir : Direction.values()) {
                if (!node.joins(dir) && !node.delivers(dir)) continue;
                BlockPos next = node.getBlockPos().relative(dir);
                if (!isReady(level, next)) {
                    // Whatever is there may load later. If it is a pipe, it will reset this network itself.
                    network.endpoints.add(new Endpoint(node, dir, next));
                    continue;
                }
                BlockEntity neighbour = level.getBlockEntity(next);
                if (neighbour instanceof NetworkNode other && other.carries() == start.carries() && node.joins(dir) && other.joins(dir.getOpposite())) {
                    if (seen.add(next.asLong())) queue.add(other);
                } else if (!level.getBlockState(next).isAir() && !(node instanceof PipeBlockEntity && neighbour instanceof PipeBlockEntity)) {
                    // Includes a tap whose side only works one way: it is passed aether like any machine.
                    network.endpoints.add(new Endpoint(node, dir, next));
                }
            }
        }
        network.endpoints.sort((a, b) -> b.node.priority(b.side) - a.node.priority(a.side));
        return network;
    }

    /** The network to deliver to, or null if this node is gone or the network is already delivering something. */
    @Nullable
    static Network idle(NetworkNode node) {
        if (node.isRemoved() || !(node.getLevel() instanceof ServerLevel)) return null;
        Network network = get(node);
        return network.busy ? null : network;
    }

    /** One position for all blocks that share an inventory: both halves of a chest, or a forge and its ports. */
    @Nullable
    static BlockPos owner(Level level, @Nullable BlockPos pos) {
        if (pos == null || !isReady(level, pos)) return pos;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            BlockPos other = pos.relative(ChestBlock.getConnectedDirection(state));
            return pos.compareTo(other) <= 0 ? pos : other;
        }
        if (level.getBlockEntity(pos) instanceof ForgePartBlockEntity part && part.controller() != null) return part.controller();
        return pos;
    }

    /** What an endpoint delivers into, or null if it cannot be used now. The except owner is where the goods came from. */
    @Nullable
    static <H> H handler(Level level, Endpoint end, BlockCapability<H, Direction> capability, @Nullable BlockPos except) {
        if (end.node().isRemoved() || !end.node().delivers(end.side()) || !isReady(level, end.target())
                || owner(level, end.target()).equals(except)) return null;
        return level.getCapability(capability, end.target(), end.side().getOpposite());
    }

    /**
     * Shares aether between everything that wants it, starting with a different machine each time.
     * A tap side that only works one way leads from one network into another. All of them are searched before anything
     * moves, so a machine that can be reached in several ways is still asked, and counted, once.
     */
    public static int insertEnergy(NetworkNode start, int amount, @Nullable BlockPos except, boolean simulate) {
        Network first = idle(start);
        if (first == null || amount <= 0) return 0;
        Level level = start.getLevel();
        BlockPos from = owner(level, except);
        int offered = Math.min(amount, CONDUIT_LIMIT), left = offered;
        List<Network> reached = new ArrayList<>(List.of(first));
        first.busy = true;
        try {
            // One entry for each block, so touching a machine twice does not give it two shares.
            Map<BlockPos, IEnergyStorage> found = new LinkedHashMap<>();
            for (int n = 0; n < reached.size(); n++) {
                for (var end : reached.get(n).endpoints) {
                    BlockPos owner = owner(level, end.target());
                    if (found.containsKey(owner)) continue;
                    IEnergyStorage target = handler(level, end, Capabilities.EnergyStorage.BLOCK, from);
                    if (target == null || !target.canReceive()) continue;
                    if (level.getBlockEntity(end.target()) instanceof NetworkNode next && next.carries() == PipeKind.AETHER) {
                        Network further = next.accepts(end.side().getOpposite()) ? idle(next) : null;
                        if (further == null) continue;
                        further.busy = true;
                        reached.add(further);
                    } else {
                        found.put(owner, target);
                    }
                }
            }
            if (found.isEmpty()) return 0;
            List<IEnergyStorage> targets = List.copyOf(found.values());
            int count = targets.size(), turn = first.next % count;
            // First pass gives everyone an equal share; second pass hands out what is left.
            // A simulation only needs the second, and running both would count the same space twice.
            for (int pass = simulate ? 1 : 0; pass < 2; pass++) {
                int share = pass == 0 ? Math.max(1, left / count) : left;
                for (int i = 0; i < count && left > 0; i++)
                    left -= targets.get((turn + i) % count).receiveEnergy(Math.min(share, left), simulate);
            }
            if (!simulate) first.next = turn + 1;
            return offered - left;
        } finally {
            for (Network network : reached) network.busy = false;
        }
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
