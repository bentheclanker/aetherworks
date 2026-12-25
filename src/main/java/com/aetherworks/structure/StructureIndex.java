package com.aetherworks.structure;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Knows every loaded structure controller, decides when each looks at its blocks again, and tells ports which one they
 * belong to. Server thread only.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class StructureIndex {
    private static final int CHECKS_PER_TICK = 2;
    /** Small structures are quick to look at, so there may be more checks until this much time has gone. */
    private static final long CHECK_NANOS = 500_000;

    private static final class Loaded {
        final Set<StructureController> all = Collections.newSetFromMap(new IdentityHashMap<>());
        /** Due for a check: first those near a block that changed, then those whose regular time has come. Block entities have no equals, so both sets go by identity. */
        final Set<StructureController> changed = new LinkedHashSet<>(), regular = new LinkedHashSet<>();
        /** Where ports have to look for their controller again. */
        final List<BoundingBox> ports = new ArrayList<>();
    }

    private static final Map<ServerLevel, Loaded> LEVELS = new IdentityHashMap<>();
    private static int version;

    /** Changes whenever any port may belong to another controller than before. */
    static int version() {
        return version;
    }

    public static void add(StructureController controller) {
        if (!(controller.getLevel() instanceof ServerLevel level)) return;
        Loaded loaded = LEVELS.computeIfAbsent(level, l -> new Loaded());
        loaded.all.add(controller);
        loaded.changed.add(controller);
        if (controller.formed()) refreshPorts(loaded, controller.area());
    }

    /** For a controller that is gone or unloaded. */
    public static void remove(StructureController controller) {
        Loaded loaded = controller.getLevel() instanceof ServerLevel level ? LEVELS.get(level) : null;
        if (loaded == null || !loaded.all.remove(controller)) return;
        loaded.changed.remove(controller);
        loaded.regular.remove(controller);
        if (controller.formed()) refreshPorts(loaded, controller.area());
    }

    /** A port was loaded, and its controller may have come or gone while it was not. */
    static void loaded(PortBlockEntity port) {
        if (port.getLevel() instanceof ServerLevel level) refreshPorts(LEVELS.computeIfAbsent(level, l -> new Loaded()), new BoundingBox(port.getBlockPos()));
    }

    /** A block that structures are made of appeared or disappeared at pos. */
    public static void changed(Level level, BlockPos pos) {
        Loaded loaded = level instanceof ServerLevel ? LEVELS.get(level) : null;
        if (loaded == null) return;
        for (StructureController controller : loaded.all) if (controller.area().inflatedBy(1).isInside(pos)) loaded.changed.add(controller);
    }

    /** A structure formed, broke or changed. Before is the area it had. */
    public static void changed(StructureController controller, BoundingBox before) {
        Loaded loaded = controller.getLevel() instanceof ServerLevel level ? LEVELS.get(level) : null;
        if (loaded == null) return;
        refreshPorts(loaded, before);
        refreshPorts(loaded, controller.area());
    }

    private static void refreshPorts(Loaded loaded, BoundingBox area) {
        version++;
        if (!loaded.ports.contains(area)) loaded.ports.add(area);
    }

    /** The formed structure that the block at pos belongs to. If there are several, the controller with the lowest position gets it. */
    @Nullable
    static StructureController find(ServerLevel level, BlockPos pos) {
        Loaded loaded = LEVELS.get(level);
        StructureController best = null;
        if (loaded != null) for (StructureController c : loaded.all)
            if (c.formed() && !c.isRemoved() && c.area().isInside(pos) && c.contains(pos)
                    && (best == null || c.getBlockPos().asLong() < best.getBlockPos().asLong())) best = c;
        return best;
    }

    /** Whether every chunk of the area is loaded. */
    public static boolean isReady(Level level, BoundingBox area) {
        for (int x = SectionPos.blockToSectionCoord(area.minX()); x <= SectionPos.blockToSectionCoord(area.maxX()); x++)
            for (int z = SectionPos.blockToSectionCoord(area.minZ()); z <= SectionPos.blockToSectionCoord(area.maxZ()); z++)
                if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        return true;
    }

    /** The loaded ports in an area. */
    public static List<PortBlockEntity> ports(ServerLevel level, BoundingBox area) {
        List<PortBlockEntity> ports = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(area.minX()); x <= SectionPos.blockToSectionCoord(area.maxX()); x++)
            for (int z = SectionPos.blockToSectionCoord(area.minZ()); z <= SectionPos.blockToSectionCoord(area.maxZ()); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk != null) for (var be : chunk.getBlockEntities().values())
                    if (be instanceof PortBlockEntity port && !port.isRemoved() && area.isInside(port.getBlockPos())) ports.add(port);
            }
        return ports;
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        Loaded loaded = event.getLevel() instanceof ServerLevel ? LEVELS.get(event.getLevel()) : null;
        if (loaded == null) return;
        // Spread over time by position, so that many structures do not all look on the same tick.
        for (StructureController c : loaded.all)
            if (Math.floorMod(event.getLevel().getGameTime() + c.getBlockPos().asLong(), c.checkInterval()) == 0) loaded.regular.add(c);
        long start = System.nanoTime();
        for (int i = 0; i < CHECKS_PER_TICK || System.nanoTime() - start < CHECK_NANOS; i++) {
            StructureController due = next(loaded);
            if (due == null) break;
            // A structure that is only half loaded keeps its state, or it would flicker off at the edge of the loaded world.
            if (!due.isRemoved() && (!due.formed() || isReady(event.getLevel(), due.area()))) due.check();
        }
        if (loaded.ports.isEmpty()) return;
        List<BoundingBox> areas = List.copyOf(loaded.ports);
        loaded.ports.clear();
        Set<PortBlockEntity> ports = new LinkedHashSet<>();
        for (BoundingBox area : areas) ports.addAll(ports((ServerLevel) event.getLevel(), area));
        ports.forEach(PortBlockEntity::refresh);
    }

    @Nullable
    private static StructureController next(Loaded loaded) {
        Iterator<StructureController> due = (loaded.changed.isEmpty() ? loaded.regular : loaded.changed).iterator();
        if (!due.hasNext()) return null;
        StructureController first = due.next();
        due.remove();
        loaded.regular.remove(first);
        return first;
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    private StructureIndex() {}
}
