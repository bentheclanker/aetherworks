package com.aetherworks.node;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Finds loaded nodes without scanning blocks, and joins them with ley lines. Used on the server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class NodeIndex {
    public static final double LINK_RANGE = 48;
    public static final int MAX_LINKS = 3;
    private static final int LINK_INTERVAL = 20;

    private static final class LevelNodes {
        final Map<BlockPos, NodeBlockEntity> nodes = new HashMap<>();
        boolean relink;
    }

    private record Pair(NodeBlockEntity a, NodeBlockEntity b, double distance) {}

    /** Entries are dropped when their level unloads, so no level is kept alive by this map. */
    private static final Map<ServerLevel, LevelNodes> LEVELS = new IdentityHashMap<>();

    /** Closest loaded node whose centre is within range blocks, or null. */
    @Nullable
    public static NodeBlockEntity nearest(ServerLevel level, BlockPos pos, double range) {
        return nearest(level, pos, range, node -> true);
    }

    /** As above, but only among nodes that match. */
    @Nullable
    public static NodeBlockEntity nearest(ServerLevel level, BlockPos pos, double range, Predicate<NodeBlockEntity> wanted) {
        LevelNodes loaded = LEVELS.get(level);
        if (loaded == null) return null;
        NodeBlockEntity best = null;
        double bestDistance = range * range;
        for (NodeBlockEntity node : loaded.nodes.values()) {
            double distance = node.getBlockPos().distSqr(pos);
            if (distance <= bestDistance && wanted.test(node)) {
                best = node;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Every loaded node within range blocks, nearest first. */
    public static List<NodeBlockEntity> within(ServerLevel level, BlockPos pos, double range) {
        LevelNodes loaded = LEVELS.get(level);
        if (loaded == null) return List.of();
        return loaded.nodes.values().stream().filter(n -> n.getBlockPos().distSqr(pos) <= range * range)
                .sorted(Comparator.comparingDouble(n -> n.getBlockPos().distSqr(pos))).toList();
    }

    /** Every loaded node, in no order. Costs nothing but the walk, so it suits checks that run all the time. The action must not add or remove nodes. */
    public static void forEach(ServerLevel level, Consumer<NodeBlockEntity> action) {
        LevelNodes loaded = LEVELS.get(level);
        if (loaded != null) loaded.nodes.values().forEach(action);
    }

    static void add(ServerLevel level, NodeBlockEntity node) {
        LevelNodes loaded = LEVELS.computeIfAbsent(level, l -> new LevelNodes());
        loaded.nodes.put(node.getBlockPos(), node);
        loaded.relink = true;
    }

    static void remove(ServerLevel level, NodeBlockEntity node) {
        LevelNodes loaded = LEVELS.get(level);
        // A replacement may already have taken this position.
        if (loaded != null && loaded.nodes.remove(node.getBlockPos(), node)) loaded.relink = true;
    }

    /** Joins the closest pairs first until each node has its limit, so links are always mutual. */
    private static void relink(LevelNodes loaded) {
        List<NodeBlockEntity> nodes = new ArrayList<>(loaded.nodes.values());
        List<Pair> pairs = new ArrayList<>();
        for (int i = 0; i < nodes.size(); i++) {
            for (int j = i + 1; j < nodes.size(); j++) {
                double distance = nodes.get(i).getBlockPos().distSqr(nodes.get(j).getBlockPos());
                if (distance <= LINK_RANGE * LINK_RANGE) pairs.add(new Pair(nodes.get(i), nodes.get(j), distance));
            }
        }
        // The position breaks ties, so that reloading a world gives the same links.
        pairs.sort(Comparator.comparingDouble(Pair::distance)
                .thenComparingLong(p -> Math.min(p.a.getBlockPos().asLong(), p.b.getBlockPos().asLong()))
                .thenComparingLong(p -> Math.max(p.a.getBlockPos().asLong(), p.b.getBlockPos().asLong())));
        Map<NodeBlockEntity, List<BlockPos>> links = new IdentityHashMap<>();
        for (NodeBlockEntity node : nodes) links.put(node, new ArrayList<>());
        for (Pair pair : pairs) {
            List<BlockPos> a = links.get(pair.a), b = links.get(pair.b);
            if (a.size() >= MAX_LINKS || b.size() >= MAX_LINKS) continue;
            a.add(pair.b.getBlockPos());
            b.add(pair.a.getBlockPos());
        }
        links.forEach(NodeBlockEntity::setLinks);
    }

    @SubscribeEvent
    static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % LINK_INTERVAL != 0) return;
        LevelNodes loaded = LEVELS.get(level);
        if (loaded == null || !loaded.relink) return;
        loaded.relink = false;
        relink(loaded);
    }

    @SubscribeEvent
    static void levelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    @SubscribeEvent
    static void serverStopped(ServerStoppedEvent event) {
        LEVELS.clear();
    }

    private NodeIndex() {}
}
