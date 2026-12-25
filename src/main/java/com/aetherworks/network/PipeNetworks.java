package com.aetherworks.network;

import com.aetherworks.Aetherworks;
import com.aetherworks.multiblock.ForgePartBlockEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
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
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Finds and caches connected conduits, shares out power and passes on redstone signals. A network is rebuilt only after something next to it changes. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class PipeNetworks {
    /** Networks by position, for each kind. */
    private static final Map<Level, EnumMap<PipeKind, Long2ObjectOpenHashMap<Network>>> CACHE = new HashMap<>();
    static final int ANY_CHANNEL = -1;
    /** The network that is reading redstone now. It must not see its own signals, or they would never go out. */
    @Nullable private static Network muted;

    /** Most power that a network of basic conduits moves in one tick. */
    public static final int CONDUIT_LIMIT = 8000;

    /** One place where a network touches something that is not part of it. */
    public record Endpoint(NetworkNode node, Direction side, BlockPos target) {
        /** For networks of items and fluids, which only ever consist of conduits. */
        SideSettings settings() {
            return ((Conduit) node).side(side);
        }

        boolean serves(int channel) {
            return channel == ANY_CHANNEL || node.channel(side) == channel;
        }
    }

    public static final class Network {
        private final List<NetworkNode> nodes = new ArrayList<>();
        /** That of the slowest conduit. */
        ConduitTier tier = ConduitTier.BASIC;
        /** Highest priority first. */
        public final List<Endpoint> endpoints = new ArrayList<>();
        /** Set while moving something, so two networks that touch cannot call each other forever. */
        boolean busy;
        /** Where the next share of aether starts. */
        int next;
        /** Power moved in the tick at which it was last used. */
        private int used;
        private long usedAt = -1;
        /** Strongest redstone signal of each colour, or null until it is first needed. */
        @Nullable private int[] signals;
        /** The tick in which the signals were last passed on. */
        private long signalledAt = -1;

        private int powerLeft(long time) {
            if (usedAt != time) {
                usedAt = time;
                used = 0;
            }
            return CONDUIT_LIMIT * tier.speed - used;
        }
    }

    public static Network get(NetworkNode start) {
        Level level = start.getLevel();
        PipeKind kind = start.carries();
        var networks = CACHE.computeIfAbsent(level, l -> new EnumMap<>(PipeKind.class)).computeIfAbsent(kind, k -> new Long2ObjectOpenHashMap<>());
        Network cached = networks.get(start.getBlockPos().asLong());
        if (cached != null) return cached;
        Network network = build(level, start);
        for (NetworkNode node : network.nodes) networks.put(node.getBlockPos().asLong(), network);
        return network;
    }

    /** The member of a network of that kind at pos, or null. */
    @Nullable
    static NetworkNode nodeAt(Level level, BlockPos pos, PipeKind kind) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof PipeBlockEntity bundle) return bundle.conduit(kind);
        return be instanceof NetworkNode node && node.carries() == kind ? node : null;
    }

    private static Network build(Level level, NetworkNode start) {
        Network network = new Network();
        ConduitTier slowest = null;
        var seen = new LongOpenHashSet();
        var queue = new ArrayDeque<NetworkNode>();
        queue.add(start);
        seen.add(start.getBlockPos().asLong());
        while (!queue.isEmpty()) {
            NetworkNode node = queue.poll();
            network.nodes.add(node);
            if (node instanceof Conduit conduit && (slowest == null || conduit.tier.compareTo(slowest) < 0)) slowest = conduit.tier;
            for (Direction dir : Direction.values()) {
                if (!node.joins(dir) && !node.delivers(dir)) continue;
                BlockPos next = node.getBlockPos().relative(dir);
                if (!isReady(level, next)) {
                    // Whatever is there may load later. If it is a conduit, it will reset this network itself.
                    network.endpoints.add(new Endpoint(node, dir, next));
                    continue;
                }
                NetworkNode other = nodeAt(level, next, start.carries());
                if (other != null && node.joins(dir) && other.joins(dir.getOpposite())) {
                    if (seen.add(next.asLong())) queue.add(other);
                } else if (!level.getBlockState(next).isAir() && !(node instanceof Conduit && level.getBlockEntity(next) instanceof PipeBlockEntity)) {
                    // Includes a tap whose side only works one way: it is passed power like any machine.
                    network.endpoints.add(new Endpoint(node, dir, next));
                }
            }
        }
        if (slowest != null) network.tier = slowest;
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
        if (end.node().isRemoved() || !end.node().delivers(end.side()) || !end.node().active(end.side()) || !isReady(level, end.target())
                || owner(level, end.target()).equals(except)) return null;
        return level.getCapability(capability, end.target(), end.side().getOpposite());
    }

    static int powerLimit(NetworkNode node) {
        Network network = idle(node);
        return network == null ? 0 : network.powerLeft(node.getLevel().getGameTime());
    }

    /** A network, the colour in which power entered it, and the one it came from. */
    private record Reached(Network network, int channel, @Nullable Reached before) {
        boolean same(Reached other) {
            return network == other.network && channel == other.channel;
        }
    }

    private record Found(IEnergyStorage storage, int priority, Reached route) {
        /** Gives it that much, or what every network on the way still allows. */
        int give(int amount, Map<Network, Integer> left, boolean simulate) {
            for (Reached r = route; r != null; r = r.before) amount = Math.min(amount, left.get(r.network));
            if (amount <= 0) return 0;
            int moved = storage.receiveEnergy(amount, simulate);
            Set<Network> passed = new HashSet<>();
            for (Reached r = route; r != null; r = r.before) if (passed.add(r.network)) left.merge(r.network, -moved, Integer::sum);
            return moved;
        }
    }

    /**
     * Shares power between everything that wants it, starting with a different machine each time.
     * Machines at sides with a higher priority are filled first.
     * A tap side that only works one way leads from one network into another. All of them are searched before anything
     * moves, so a machine that can be reached in several ways is still asked, and counted, once.
     */
    public static int insertEnergy(NetworkNode start, int amount, @Nullable BlockPos except, int channel, boolean simulate) {
        Network first = idle(start);
        if (first == null || amount <= 0) return 0;
        Level level = start.getLevel();
        BlockPos from = owner(level, except);
        long time = level.getGameTime();
        int offered = Math.min(amount, first.powerLeft(time)), left = offered;
        if (offered <= 0) return 0;
        List<Reached> reached = new ArrayList<>(List.of(new Reached(first, channel, null)));
        first.busy = true;
        try {
            // One entry for each block, so touching a machine twice does not give it two shares.
            Map<BlockPos, Found> found = new LinkedHashMap<>();
            for (int n = 0; n < reached.size(); n++) {
                Reached now = reached.get(n);
                for (var end : now.network.endpoints) {
                    if (!end.serves(now.channel)) continue;
                    BlockPos owner = owner(level, end.target());
                    if (found.containsKey(owner)) continue;
                    IEnergyStorage target = handler(level, end, Capabilities.EnergyStorage.BLOCK, from);
                    if (target == null || !target.canReceive()) continue;
                    NetworkNode next = nodeAt(level, end.target(), PipeKind.POWER);
                    if (next == null) {
                        found.put(owner, new Found(target, end.node().priority(end.side()), now));
                        continue;
                    }
                    Direction side = end.side().getOpposite();
                    if (next.isRemoved() || !next.accepts(side) || !next.active(side)) continue;
                    Reached further = new Reached(get(next), next.channel(side), now);
                    // Already searched in this colour, or in use by something else that is still running.
                    if (reached.stream().anyMatch(further::same) || further.network.busy && reached.stream().noneMatch(r -> r.network == further.network)) continue;
                    further.network.busy = true;
                    reached.add(further);
                }
            }
            if (found.isEmpty()) return 0;
            Map<Network, Integer> allowed = new HashMap<>();
            for (Reached r : reached) allowed.computeIfAbsent(r.network, n -> n.powerLeft(time));
            var byPriority = new TreeMap<Integer, List<Found>>(Comparator.reverseOrder());
            for (Found f : found.values()) byPriority.computeIfAbsent(f.priority, p -> new ArrayList<>()).add(f);
            for (List<Found> targets : byPriority.values()) {
                int count = targets.size(), turn = first.next % count;
                // First pass gives everyone an equal share; second pass hands out what is left.
                // A simulation only needs the second, and running both would count the same space twice.
                for (int pass = simulate ? 1 : 0; pass < 2; pass++) {
                    int share = pass == 0 ? Math.max(1, left / count) : left;
                    for (int i = 0; i < count && left > 0; i++)
                        left -= targets.get((turn + i) % count).give(Math.min(share, left), allowed, simulate);
                }
            }
            if (!simulate) {
                first.next = first.next == Integer.MAX_VALUE ? 0 : first.next + 1;
                allowed.forEach((network, rest) -> network.used += network.powerLeft(time) - rest);
            }
            return offered - left;
        } finally {
            for (Reached r : reached) r.network.busy = false;
        }
    }

    // ---- Redstone ----

    /** Strength of the signal of that colour in a conduit's network. */
    static int signal(Conduit conduit, int channel) {
        if (conduit.isRemoved() || !(conduit.getLevel() instanceof ServerLevel)) return 0;
        Network network = get(conduit);
        // Asked while the network is still finding out: it has nothing to say yet.
        if (network == muted) return 0;
        if (network.signals == null) readSignals(network);
        return network.signals[channel];
    }

    private static void readSignals(Network network) {
        int[] signals = new int[SideSettings.COLOURS];
        Network before = muted;
        muted = network;
        try {
            for (NetworkNode node : network.nodes) {
                Level level = node.getLevel();
                for (Direction side : Direction.values()) {
                    if (!((Conduit) node).mode(side).extracts()) continue;
                    BlockPos from = node.getBlockPos().relative(side);
                    if (level.hasChunksAt(from.offset(-3, -1, -3), from.offset(3, 1, 3)) && !joined(node, side))
                        signals[node.channel(side)] = Math.max(signals[node.channel(side)], strength(level, from, side));
                }
            }
        } finally {
            muted = before;
        }
        network.signals = signals;
    }

    /**
     * As Level.getSignal, but dust counts only for what it would have if this network were silent.
     * Dust remembers its strength, so a network that lights the same dust it reads would otherwise stay on forever.
     */
    private static int strength(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        int signal = state.getSignal(level, pos, side);
        if (signal > 0 && state.is(Blocks.REDSTONE_WIRE)) return Math.min(signal, wireStrength(level, pos));
        if (state.shouldCheckWeakPower(level, pos, side)) for (Direction d : Direction.values()) {
            BlockPos next = pos.relative(d);
            BlockState source = level.getBlockState(next);
            int direct = source.getDirectSignal(level, next, d);
            if (direct > signal) signal = Math.max(signal, source.is(Blocks.REDSTONE_WIRE) ? Math.min(direct, wireStrength(level, next)) : direct);
        }
        return signal;
    }

    /** What the dust there gets from everything around it right now, found in the same way as the game does. */
    private static int wireStrength(Level level, BlockPos pos) {
        int powered = 0, dust = 0;
        boolean covered = level.getBlockState(pos.above()).isRedstoneConductor(level, pos.above());
        for (Direction d : Direction.values()) {
            BlockPos next = pos.relative(d);
            BlockState state = level.getBlockState(next);
            boolean solid = state.isRedstoneConductor(level, next);
            if (!state.is(Blocks.REDSTONE_WIRE)) powered = Math.max(powered, state.getSignal(level, next, d));
            // Dust powers blocks only weakly, which other dust does not notice.
            if (state.shouldCheckWeakPower(level, next, d)) for (Direction e : Direction.values()) {
                BlockPos far = next.relative(e);
                BlockState source = level.getBlockState(far);
                if (!source.is(Blocks.REDSTONE_WIRE)) powered = Math.max(powered, source.getDirectSignal(level, far, e));
            }
            if (d.getAxis() == Direction.Axis.Y) continue;
            dust = Math.max(dust, wirePower(state));
            if (solid && !covered) dust = Math.max(dust, wirePower(level.getBlockState(next.above())));
            else if (!solid) dust = Math.max(dust, wirePower(level.getBlockState(next.below())));
        }
        return Math.max(powered, dust - 1);
    }

    private static int wirePower(BlockState state) {
        return state.is(Blocks.REDSTONE_WIRE) ? state.getValue(RedStoneWireBlock.POWER) : 0;
    }

    /** Whether a neighbour may see the signals of this conduit now. */
    static boolean isMuted(Conduit conduit) {
        return muted != null && muted == get(conduit);
    }

    static boolean joined(NetworkNode node, Direction side) {
        BlockPos next = node.getBlockPos().relative(side);
        if (!node.joins(side) || !isReady(node.getLevel(), next)) return false;
        NetworkNode other = nodeAt(node.getLevel(), next, node.carries());
        return other != null && other.joins(side.getOpposite());
    }

    /** Reads every signal again and passes on what changed. */
    static void updateRedstone(Conduit start) {
        if (start.isRemoved() || !(start.getLevel() instanceof ServerLevel level)) return;
        Network network = get(start);
        // Every conduit asks for this after a change nearby. Whatever changes from here on asks again in the next tick.
        if (network.signalledAt == level.getGameTime()) return;
        network.signalledAt = level.getGameTime();
        readSignals(network);
        int[] signals = network.signals;
        record Change(BlockPos pos, Direction side) {}
        List<Change> changes = new ArrayList<>();
        for (NetworkNode node : network.nodes) {
            Conduit conduit = (Conduit) node;
            for (Direction side : Direction.values()) {
                byte signal = conduit.delivers(side) && !joined(conduit, side) ? (byte) signals[conduit.channel(side)] : 0;
                if (conduit.emitted[side.ordinal()] == signal) continue;
                // Try again when that chunk loads, or the block there would never hear of it.
                if (!isReady(level, conduit.getBlockPos().relative(side))) continue;
                conduit.emitted[side.ordinal()] = signal;
                conduit.bundle.setChanged();
                changes.add(new Change(conduit.getBlockPos(), side));
            }
        }
        // Only after everything is up to date, because each of these may look at the signals again.
        for (Change change : changes) {
            BlockPos target = change.pos.relative(change.side);
            var block = level.getBlockState(change.pos).getBlock();
            level.neighborChanged(target, block, change.pos);
            if (level.hasChunksAt(target.offset(-2, 0, -2), target.offset(2, 0, 2))) level.updateNeighborsAtExceptFromFacing(target, block, change.side.getOpposite());
        }
    }

    /** True if the chunk is fully loaded. Unlike most lookups this never loads it or waits for it. */
    public static boolean isReady(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Forgets every network at or next to pos. */
    public static void invalidate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return;
        var kinds = CACHE.get(level);
        if (kinds == null) return;
        for (var networks : kinds.values()) {
            drop(networks, pos);
            for (Direction d : Direction.values()) drop(networks, pos.relative(d));
        }
    }

    private static void drop(Long2ObjectOpenHashMap<Network> networks, BlockPos pos) {
        Network network = networks.get(pos.asLong());
        if (network != null) for (NetworkNode node : network.nodes) networks.remove(node.getBlockPos().asLong(), network);
    }

    /** Networks hold block entities, which would otherwise keep a closed world in memory. */
    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) CACHE.remove(level);
    }

    private PipeNetworks() {}
}
