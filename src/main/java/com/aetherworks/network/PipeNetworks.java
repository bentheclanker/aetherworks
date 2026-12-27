package com.aetherworks.network;

import com.aetherworks.Aetherworks;
import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.energy.CoreEnergy;
import com.coreenergy.EnergyPort;
import com.coreenergy.EnergyShare;
import com.coreenergy.TickLimit;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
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
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds and caches connected conduits, shares out power and passes on redstone signals. A network is rebuilt only after
 * something next to it changes. Through {@link ConduitLinks} it can reach into other levels, so a position alone never says
 * which block is meant. Server thread only.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class PipeNetworks {
    /** Networks by position, for each kind. One that spans several levels is found in each of them. */
    private static final Map<Level, EnumMap<PipeKind, Long2ObjectOpenHashMap<Network>>> CACHE = new HashMap<>();
    static final int ANY_CHANNEL = -1;
    /** Blocks with a link into a chunk that is not loaded, by that chunk. They look again as soon as it is. */
    private static final Map<ServerLevel, Long2ObjectOpenHashMap<Set<Spot>>> WAITING = new HashMap<>();
    /** The network that is reading redstone now. It must not see its own signals, or they would never go out. */
    @Nullable private static Network muted;

    /** Most power that a network of basic conduits moves in one tick. */
    public static final int CONDUIT_LIMIT = 8000;

    /** One place where a network touches something that is not part of it. */
    public record Endpoint(NetworkNode node, Direction side, Place target) {
        /** For networks of items and fluids, which only ever consist of conduits. */
        SideSettings settings() {
            return ((Conduit) node).side(side);
        }

        boolean serves(int channel) {
            return channel == ANY_CHANNEL || node.channel(side) == channel;
        }

        /** Colour of the side that touches the target, as a number of vanilla's dyes. */
        public int colour() {
            return node.channel(side);
        }
    }

    /** A block in some level. */
    public record Spot(Level level, BlockPos pos) {}

    public static final class Network {
        private final PipeKind kind;
        private final List<NetworkNode> nodes = new ArrayList<>();
        /** Those of the nodes that use aether themselves. They are part of the network and never one of its ends. */
        private final List<NetworkNode> users = new ArrayList<>();
        /** That of the slowest conduit. */
        public ConduitTier tier = ConduitTier.BASIC;
        /** Highest priority first. Never air, but the target may lie in land that is not loaded: ask {@link #isReady(Place)} before looking at it. */
        public final List<Endpoint> endpoints = new ArrayList<>();
        /** Set while moving something, so two networks that touch cannot call each other forever. */
        boolean busy;
        /** Where the next share of aether starts. */
        int next;
        /** Power moved in this tick. */
        private final TickLimit power = new TickLimit();
        /** Strongest redstone signal of each colour, or null until it is first needed. */
        @Nullable private int[] signals;
        /** The tick in which the signals were last passed on. */
        private int signalledAt = -1;
        /** Hears about far blocks that start or stop accepting things. Kept here because levels only hold it weakly. */
        private final ICapabilityInvalidationListener farListener = () -> {
            drop(this);
            return false;
        };

        private Network(PipeKind kind) {
            this.kind = kind;
        }

        private long powerLeft(int time) {
            return power.left(time, (long) CONDUIT_LIMIT * tier.speed);
        }
    }

    public static Network get(NetworkNode start) {
        Level level = start.getLevel();
        PipeKind kind = start.carries();
        var networks = cached(level, kind);
        Network cached = networks.get(start.getBlockPos().asLong());
        if (cached != null) return cached;
        Network network = build(start);
        for (NetworkNode node : network.nodes) (node.getLevel() == level ? networks : cached(node.getLevel(), kind)).put(node.getBlockPos().asLong(), network);
        return network;
    }

    private static Long2ObjectOpenHashMap<Network> cached(Level level, PipeKind kind) {
        return CACHE.computeIfAbsent(level, l -> new EnumMap<>(PipeKind.class)).computeIfAbsent(kind, k -> new Long2ObjectOpenHashMap<>());
    }

    /** One clock for all levels, so that a network in several of them has one limit for each tick. */
    private static int now(NetworkNode node) {
        return node.getLevel().getServer().getTickCount();
    }

    // ---- Neighbours ----

    /** The block that this side of a block meets: the one next to it, or the far end of a link. Null if the far end is not available. The chunk may not be loaded. */
    @Nullable
    static Place neighbour(Level level, BlockPos pos, Direction side) {
        ServerLevel server = (ServerLevel) level;
        Link link = ConduitLinks.find(server, pos, side);
        return link == null ? new Place(server, pos.relative(side), side.getOpposite()) : link.far();
    }

    /** Whether what {@link #neighbour} found is the far end of a link. */
    static boolean isFar(Level level, BlockPos pos, Direction side, @Nullable Place place) {
        return place == null || place.level() != level || place.face() != side.getOpposite() || !place.pos().equals(pos.relative(side));
    }

    /** As above, or null without a side or on a client. */
    @Nullable
    public static Place neighbour(NetworkNode node, @Nullable Direction side) {
        return side == null || !(node.getLevel() instanceof ServerLevel) ? null : neighbour(node.getLevel(), node.getBlockPos(), side);
    }

    public static boolean isReady(Place place) {
        return isReady(place.level(), place.pos());
    }

    /** The conduits at the far end of each link of this block, if there are any now. */
    private static List<PipeBlockEntity> linked(Level level, BlockPos pos) {
        List<PipeBlockEntity> found = new ArrayList<>();
        for (Direction side : Direction.values()) {
            Place far = neighbour(level, pos, side);
            if (far != null && isFar(level, pos, side, far) && isReady(far) && far.level().getBlockEntity(far.pos()) instanceof PipeBlockEntity bundle) found.add(bundle);
        }
        return found;
    }

    /** Makes the far ends of links look again after a conduit here came or went. The game itself only tells the blocks next to it. */
    static void wakeLinked(Level level, BlockPos pos) {
        if (level instanceof ServerLevel) for (PipeBlockEntity bundle : linked(level, pos)) bundle.scheduleUpdate();
    }

    public static void linkChanged(ServerLevel level, BlockPos pos) {
        invalidate(level, pos);
        if (!isReady(level, pos)) return;
        if (level.getBlockEntity(pos) instanceof PipeBlockEntity bundle) bundle.changed();
        else level.invalidateCapabilities(pos);
    }

    /** Makes the block at pos look again when the chunk of a far block has loaded. That block may not tell, because the block entities of a level without players sleep. */
    static void waitFor(Place far, Level level, BlockPos pos) {
        WAITING.computeIfAbsent(far.level(), l -> new Long2ObjectOpenHashMap<>()).computeIfAbsent(ChunkPos.asLong(far.pos()), c -> new HashSet<>()).add(new Spot(level, pos));
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (WAITING.isEmpty()) return;
        List<Spot> ready = new ArrayList<>();
        for (var level : WAITING.entrySet()) level.getValue().long2ObjectEntrySet().removeIf(chunk -> {
            if (level.getKey().getChunkSource().getChunkNow(ChunkPos.getX(chunk.getLongKey()), ChunkPos.getZ(chunk.getLongKey())) == null) return false;
            ready.addAll(chunk.getValue());
            return true;
        });
        WAITING.values().removeIf(Map::isEmpty);
        // A block that has unloaded meanwhile looks by itself when it is back.
        ready.removeIf(spot -> !isReady(spot.level, spot.pos));
        for (Spot spot : ready) invalidate(spot.level, spot.pos);
        for (Spot spot : ready) if (spot.level.getBlockEntity(spot.pos) instanceof PipeBlockEntity bundle) bundle.update();
    }

    // ---- Building ----

    /** The member of a network of that kind at pos, or null. */
    @Nullable
    private static NetworkNode nodeAt(Place place, PipeKind kind) {
        BlockEntity be = place.level().getBlockEntity(place.pos());
        if (be instanceof PipeBlockEntity bundle) return bundle.conduit(kind);
        return be instanceof NetworkNode node && node.carries() == kind ? node : null;
    }

    private static Network build(NetworkNode start) {
        Network network = new Network(start.carries());
        ConduitTier slowest = null;
        var seen = new ReferenceOpenHashSet<NetworkNode>();
        var queue = new ArrayDeque<NetworkNode>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            NetworkNode node = queue.poll();
            network.nodes.add(node);
            if (network.kind == PipeKind.POWER && node.wants() != null) network.users.add(node);
            if (node instanceof Conduit conduit && (slowest == null || conduit.tier.compareTo(slowest) < 0)) slowest = conduit.tier;
            for (Direction dir : Direction.values()) {
                if (!node.joins(dir) && !node.delivers(dir)) continue;
                Place next = neighbour(node.getLevel(), node.getBlockPos(), dir);
                if (next == null) continue;
                boolean far = isFar(node.getLevel(), node.getBlockPos(), dir, next);
                if (!isReady(next)) {
                    // Whatever is there may load later. If it is a conduit, it will reset this network itself.
                    if (far) waitFor(next, node.getLevel(), node.getBlockPos());
                    network.endpoints.add(new Endpoint(node, dir, next));
                    continue;
                }
                if (far) next.level().registerCapabilityListener(next.pos(), network.farListener);
                NetworkNode other = nodeAt(next, start.carries());
                if (other != null && node.joins(dir) && other.joins(next.face())) {
                    if (seen.add(other)) queue.add(other);
                } else if (!next.level().getBlockState(next.pos()).isAir() && !(node instanceof Conduit && next.level().getBlockEntity(next.pos()) instanceof PipeBlockEntity)) {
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

    /** One block for all blocks that share an inventory: both halves of a chest, or a structure and its ports. */
    @Nullable
    public static Spot owner(@Nullable Place place) {
        if (place == null) return null;
        return new Spot(place.level(), isReady(place) ? owner(place.level(), place.pos()) : place.pos());
    }

    private static BlockPos owner(Level level, BlockPos pos) {
        BlockPos other = otherHalf(level, pos);
        if (other != null) return pos.compareTo(other) <= 0 ? pos : other;
        BlockPos owner = level.getBlockEntity(pos) instanceof SharedBlock shared ? shared.owner() : null;
        return owner == null ? pos : owner;
    }

    /** Where the other half of a double chest is, or null if there is none at pos. */
    @Nullable
    private static BlockPos otherHalf(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE ? pos.relative(ChestBlock.getConnectedDirection(state)) : null;
    }

    /** Whether the block is loaded, and with it the other half of a double chest. A chest that is asked for its contents would load that. */
    public static boolean isWhole(Place place) {
        if (!isReady(place)) return false;
        BlockPos other = otherHalf(place.level(), place.pos());
        return other == null || isReady(place.level(), other);
    }

    /** Makes the block at pos look again when the missing half of a chest has loaded. */
    static void waitForOtherHalf(Place chest, Level level, BlockPos pos) {
        BlockPos other = otherHalf(chest.level(), chest.pos());
        if (other != null) waitFor(new Place(chest.level(), other, chest.face()), level, pos);
    }

    /** What an endpoint delivers into, or null if it cannot be used now. The except owner is where the goods came from. */
    @Nullable
    static <H> H handler(Endpoint end, BlockCapability<H, Direction> capability, @Nullable Spot except) {
        if (end.node().isRemoved() || !end.node().delivers(end.side()) || !end.node().active(end.side()) || !isWhole(end.target())
                || owner(end.target()).equals(except)) return null;
        return end.target().level().getCapability(capability, end.target().pos(), end.target().face());
    }

    static long powerLimit(NetworkNode node) {
        Network network = idle(node);
        return network == null ? 0 : network.powerLeft(now(node));
    }

    /** A network and the colour in which power entered it. Its place in the list is the number of its route. */
    private record Reached(Network network, int channel) {}

    /**
     * Shares power between everything that wants it, starting with a different machine each time.
     * Machines at sides with a higher priority are filled first.
     * A tap side that only works one way leads from one network into another. All of them are searched before anything
     * moves, so a machine that can be reached in several ways is still asked, and counted, once.
     */
    public static long insertEnergy(NetworkNode start, long amount, @Nullable Place except, int channel, boolean simulate) {
        Network first = idle(start);
        if (first == null || amount <= 0) return 0;
        Spot from = owner(except);
        int time = now(start);
        long room = first.powerLeft(time);
        if (room <= 0) return 0;
        // Network 0 and route 0 are where the power enters. The offer is cut to the room there.
        var share = new EnergyShare(amount, room, first.next, simulate);
        List<Reached> reached = new ArrayList<>(List.of(new Reached(first, channel)));
        // By their numbers in the share, as are the ports of the targets.
        List<Network> networks = new ArrayList<>(List.of(first));
        List<EnergyPort> ports = new ArrayList<>();
        first.busy = true;
        try {
            // One entry for each block, so touching a machine twice does not give it two shares.
            Set<Spot> found = new HashSet<>();
            for (int n = 0; n < reached.size(); n++) {
                Reached now = reached.get(n);
                for (NetworkNode node : now.network.users) {
                    // Their sides have no colour, which counts as the first one.
                    if (now.channel != ANY_CHANNEL && now.channel != 0) break;
                    EnergyPort own = node.isRemoved() ? null : node.wants();
                    if (own == null) continue;
                    Spot spot = new Spot(node.getLevel(), node.getBlockPos());
                    if (spot.equals(from) || !found.add(spot)) continue;
                    ports.add(own);
                    share.addTarget(0, n);
                }
                for (var end : now.network.endpoints) {
                    if (!end.serves(now.channel)) continue;
                    Spot owner = owner(end.target());
                    if (found.contains(owner)) continue;
                    EnergyPort target = handler(end, CoreEnergy.BLOCK, from);
                    if (target == null || !target.canInsert()) continue;
                    NetworkNode next = nodeAt(end.target(), PipeKind.POWER);
                    if (next == null) {
                        found.add(owner);
                        ports.add(target);
                        share.addTarget(end.node().priority(end.side()), n);
                        continue;
                    }
                    Direction side = end.target().face();
                    if (next.isRemoved() || !next.accepts(side) || !next.active(side)) continue;
                    Reached further = new Reached(get(next), next.channel(side));
                    int id = networks.indexOf(further.network);
                    // Already searched in this colour, or in use by something else that is still running.
                    if (reached.contains(further) || further.network.busy && id < 0) continue;
                    if (id < 0) {
                        id = share.addNetwork(further.network.powerLeft(time));
                        networks.add(further.network);
                        further.network.busy = true;
                    }
                    share.addRoute(id, n);
                    reached.add(further);
                }
            }
            if (ports.isEmpty()) return 0;
            while (share.next()) share.accept(ports.get(share.target()).insert(share.amount(), simulate));
            if (!simulate) {
                first.next = first.next == Integer.MAX_VALUE ? 0 : first.next + 1;
                for (int i = 0; i < networks.size(); i++) networks.get(i).power.use(time, share.movedThrough(i));
            }
            return share.moved();
        } finally {
            for (Network network : networks) network.busy = false;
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
                for (Direction side : Direction.values()) {
                    if (!((Conduit) node).mode(side).extracts()) continue;
                    Place next = neighbour(node.getLevel(), node.getBlockPos(), side);
                    if (next == null) continue;
                    BlockPos from = next.pos();
                    if (next.level().hasChunksAt(from.offset(-3, -1, -3), from.offset(3, 1, 3)) && !joined(node, side, next))
                        signals[node.channel(side)] = Math.max(signals[node.channel(side)], strength(next.level(), from, next.face().getOpposite()));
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

    /** Whether that side forms one network with the neighbour that was found there. */
    static boolean joined(NetworkNode node, Direction side, Place next) {
        if (!node.joins(side) || !isReady(next)) return false;
        NetworkNode other = nodeAt(next, node.carries());
        return other != null && other.joins(next.face());
    }

    /** Reads every signal again and passes on what changed. */
    static void updateRedstone(Conduit start) {
        if (start.isRemoved() || !(start.getLevel() instanceof ServerLevel)) return;
        Network network = get(start);
        // Every conduit asks for this after a change nearby. Whatever changes from here on asks again in the next tick.
        if (network.signalledAt == now(start)) return;
        network.signalledAt = now(start);
        readSignals(network);
        int[] signals = network.signals;
        record Change(Conduit conduit, Place target) {}
        List<Change> changes = new ArrayList<>();
        for (NetworkNode node : network.nodes) {
            Conduit conduit = (Conduit) node;
            for (Direction side : Direction.values()) {
                Place next = neighbour(conduit.getLevel(), conduit.getBlockPos(), side);
                // Try again when that chunk loads, or the block there would never hear of it.
                if (next == null || !isReady(next)) continue;
                byte signal = conduit.delivers(side) && !joined(conduit, side, next) ? (byte) signals[conduit.channel(side)] : 0;
                if (conduit.emitted[side.ordinal()] == signal) continue;
                conduit.emitted[side.ordinal()] = signal;
                conduit.bundle.setChanged();
                changes.add(new Change(conduit, next));
            }
        }
        // Only after everything is up to date, because each of these may look at the signals again.
        for (Change change : changes) {
            ServerLevel level = change.target.level();
            BlockPos target = change.target.pos();
            Direction face = change.target.face();
            var block = change.conduit.bundle.getBlockState().getBlock();
            level.neighborChanged(target, block, target.relative(face));
            if (level.hasChunksAt(target.offset(-2, 0, -2), target.offset(2, 0, 2))) level.updateNeighborsAtExceptFromFacing(target, block, face);
        }
    }

    /** True if the chunk is fully loaded. Unlike most lookups this never loads it or waits for it. */
    public static boolean isReady(Level level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Forgets every network at or next to pos, and those at the far ends of its links. */
    public static void invalidate(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || CACHE.isEmpty()) return;
        drop(level, pos);
        for (Direction d : Direction.values()) {
            drop(level, pos.relative(d));
            Link link = ConduitLinks.find(server, pos, d);
            if (link != null && link.far() != null) drop(link.far().level(), link.far().pos());
        }
    }

    private static void drop(Level level, BlockPos pos) {
        var kinds = CACHE.get(level);
        if (kinds == null) return;
        for (var networks : kinds.values()) {
            Network network = networks.get(pos.asLong());
            if (network != null) drop(network);
        }
    }

    private static void drop(Network network) {
        for (NetworkNode node : network.nodes) {
            var kinds = CACHE.get(node.getLevel());
            var networks = kinds == null ? null : kinds.get(network.kind);
            if (networks != null) networks.remove(node.getBlockPos().asLong(), network);
        }
    }

    /** Networks hold block entities, which would otherwise keep a closed world in memory. */
    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        // Networks of other levels may reach into this one. All of them are built again when they are needed.
        CACHE.clear();
        WAITING.remove(level);
        for (var chunks : WAITING.values()) for (Set<Spot> spots : chunks.values()) spots.removeIf(spot -> spot.level == level);
    }

    private PipeNetworks() {}
}
