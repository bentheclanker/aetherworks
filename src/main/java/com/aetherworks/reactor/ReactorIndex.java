package com.aetherworks.reactor;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** The loaded reactors of each level. A reactor adds itself in onLoad and leaves in setRemoved. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ReactorIndex {
    private static final Map<ServerLevel, Map<BlockPos, ReactorAccess>> LEVELS = new IdentityHashMap<>();

    public static void add(ServerLevel level, ReactorAccess reactor) {
        LEVELS.computeIfAbsent(level, l -> new HashMap<>()).put(reactor.position().immutable(), reactor);
    }

    public static void remove(ServerLevel level, ReactorAccess reactor) {
        Map<BlockPos, ReactorAccess> loaded = LEVELS.get(level);
        // A replacement may already have taken this position.
        if (loaded != null) loaded.remove(reactor.position(), reactor);
    }

    /** All loaded reactors of a level. A copy, so that they may come and go meanwhile. */
    public static List<ReactorAccess> all(ServerLevel level) {
        return List.copyOf(LEVELS.getOrDefault(level, Map.of()).values());
    }

    /** The nearest loaded reactor within radius blocks that matches, or null. */
    @Nullable
    public static ReactorAccess nearest(ServerLevel level, BlockPos pos, int radius, Predicate<ReactorAccess> wanted) {
        ReactorAccess best = null;
        double closest = (double) radius * radius;
        for (ReactorAccess reactor : LEVELS.getOrDefault(level, Map.of()).values()) {
            double distance = reactor.position().distSqr(pos);
            if (distance > closest || !wanted.test(reactor)) continue;
            best = reactor;
            closest = distance;
        }
        return best;
    }

    @SubscribeEvent
    static void levelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    @SubscribeEvent
    static void serverStopped(ServerStoppedEvent event) {
        LEVELS.clear();
    }

    private ReactorIndex() {}
}
