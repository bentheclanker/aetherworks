package com.aetherworks.node.aura;

import com.aetherworks.Aetherworks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Knows the loaded bosses, so that nobody has to search for them. Used on the server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class BossIndex {
    /** Entries are dropped when their level unloads, so no level is kept alive by this map. */
    private static final Map<ServerLevel, Set<Entity>> LEVELS = new IdentityHashMap<>();

    static boolean isBoss(Entity entity) {
        return entity instanceof LivingEntity && entity.getType().is(Tags.EntityTypes.BOSSES);
    }

    /** Whether a living boss is within range blocks. */
    static boolean isNear(ServerLevel level, Vec3 pos, double range) {
        Set<Entity> bosses = LEVELS.get(level);
        if (bosses == null) return false;
        for (Entity boss : bosses) if (boss.isAlive() && boss.position().closerThan(pos, range)) return true;
        return false;
    }

    /** Runs last, because others may keep an entity from joining. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && isBoss(event.getEntity()))
            LEVELS.computeIfAbsent(level, l -> Collections.newSetFromMap(new IdentityHashMap<>())).add(event.getEntity());
    }

    @SubscribeEvent
    static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Set<Entity> bosses = LEVELS.get(level);
        if (bosses != null) bosses.remove(event.getEntity());
    }

    @SubscribeEvent
    static void levelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    @SubscribeEvent
    static void serverStopped(ServerStoppedEvent event) {
        LEVELS.clear();
    }

    private BossIndex() {}
}
