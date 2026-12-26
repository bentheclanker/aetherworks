package com.aetherworks.entity.tarnish;

import com.aetherworks.Aetherworks;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Keeps an arena as it is while its Wellmaw is awake. It follows from the loaded bosses alone, so nothing stays locked
 * when one is gone, whatever took it away. Used on the server thread only.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class WellGuard {
    private static final Set<Wellmaw> AWAKE = Collections.newSetFromMap(new IdentityHashMap<>());

    static void add(Wellmaw boss) {
        AWAKE.add(boss);
    }

    static void remove(Wellmaw boss) {
        AWAKE.remove(boss);
    }

    public static boolean isGuarded(LevelAccessor level, BlockPos pos) {
        for (Wellmaw boss : AWAKE) if (boss.isAlive() && boss.level() == level && boss.arena() != null && boss.arena().isInside(pos)) return true;
        return false;
    }

    private static boolean isRefused(LevelAccessor level, BlockPos pos, @Nullable Entity by) {
        if (AWAKE.isEmpty() || level.isClientSide() || by instanceof Player player && player.isCreative() || !isGuarded(level, pos)) return false;
        if (by instanceof Player player) player.displayClientMessage(RitualEffects.message("well_guarded"), true);
        return true;
    }

    @SubscribeEvent
    static void broken(BlockEvent.BreakEvent event) {
        if (isRefused(event.getLevel(), event.getPos(), event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (isRefused(event.getLevel(), event.getPos(), event.getEntity())) event.setCanceled(true);
    }

    /** Emptying a bucket is no placing of a block in the eyes of the game. */
    @SubscribeEvent
    static void bucket(PlayerInteractEvent.RightClickItem event) {
        if (event.getItemStack().getItem() instanceof BucketItem && isRefused(event.getLevel(), event.getEntity().blockPosition(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void trampled(LivingDestroyBlockEvent event) {
        if (isRefused(event.getEntity().level(), event.getPos(), null)) event.setCanceled(true);
    }

    @SubscribeEvent
    static void exploded(ExplosionEvent.Detonate event) {
        if (!AWAKE.isEmpty()) event.getAffectedBlocks().removeIf(pos -> isGuarded(event.getLevel(), pos));
    }

    /** Only what the boss calls takes part. */
    @SubscribeEvent
    static void spawned(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && !AWAKE.isEmpty() && isGuarded(event.getLevel().getLevel(), BlockPos.containing(event.getX(), event.getY(), event.getZ())))
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        AWAKE.clear();
    }

    private WellGuard() {}
}
