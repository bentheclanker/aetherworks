package com.aetherworks.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The rules of the Crucible: nothing there can be built or broken, and what the dead had comes back to them. */
@EventBusSubscriber(modid = Aetherworks.MODID)
final class CrucibleEvents {
    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        Crucible.tick(event.getServer());
    }

    @SubscribeEvent
    static void started(ServerStartedEvent event) {
        ServerLevel level = Crucible.level(event.getServer());
        if (level != null) CrucibleBorder.keep(level);
    }

    // ---- Nothing changes there ----

    private static boolean isRefused(LevelAccessor level, @Nullable Entity by) {
        return level instanceof Level l && CrucibleArena.isHere(l) && !(by instanceof Player player && player.isCreative());
    }

    private static void tell(@Nullable Entity by) {
        if (by instanceof ServerPlayer player) player.displayClientMessage(RitualEffects.message("crucible_solid"), true);
    }

    @SubscribeEvent
    static void broken(BlockEvent.BreakEvent event) {
        if (!isRefused(event.getLevel(), event.getPlayer())) return;
        event.setCanceled(true);
        tell(event.getPlayer());
    }

    @SubscribeEvent
    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!isRefused(event.getLevel(), event.getEntity())) return;
        event.setCanceled(true);
        tell(event.getEntity());
    }

    /** On both sides, or the client would show a block that is not there. Valves and chests still work. */
    @SubscribeEvent
    static void usedOnBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!isRefused(event.getLevel(), event.getEntity())) return;
        event.setUseItem(TriState.FALSE);
        // Also for those who sneak with something in their hands, which is how one gives up at the gate.
        event.setUseBlock(TriState.TRUE);
    }

    @SubscribeEvent
    static void bucket(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getItemStack().getItem() instanceof BucketItem) || !isRefused(event.getLevel(), event.getEntity())) return;
        event.setCanceled(true);
        tell(event.getEntity());
    }

    @SubscribeEvent
    static void trampled(LivingDestroyBlockEvent event) {
        if (isRefused(event.getEntity().level(), event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void griefed(EntityMobGriefingEvent event) {
        if (event.getEntity() != null && CrucibleArena.isHere(event.getEntity().level())) event.setCanGrief(false);
    }

    @SubscribeEvent
    static void exploded(ExplosionEvent.Detonate event) {
        if (CrucibleArena.isHere(event.getLevel())) event.getAffectedBlocks().clear();
    }

    @SubscribeEvent
    static void spawned(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() == MobSpawnType.NATURAL && CrucibleArena.isHere(event.getLevel().getLevel())) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    /** Whatever lies in an arena waits there until the fight is over, however long that takes. */
    @SubscribeEvent
    static void lies(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item && event.getLevel() instanceof ServerLevel level && Crucible.at(level, item.position()) != null) item.setUnlimitedLifetime();
    }

    // ---- Players ----

    /** Nobody wakes up there, whatever sets their spawn. */
    @SubscribeEvent
    static void spawnSet(PlayerSetSpawnEvent event) {
        if (event.getNewSpawn() != null && event.getSpawnLevel() == CrucibleKeys.LEVEL) event.setCanceled(true);
    }

    @SubscribeEvent
    static void moved(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) CrucibleBorder.send(player);
    }

    /** After whatever may still save them. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CrucibleArena.isHere(player.level())) Crucible.died(player);
    }

    /** Last of all: whoever cancelled this before has put the items in a safe place, such as a grave. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void dropped(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CrucibleArena.isHere(player.level()) || !AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.get()) return;
        List<ItemStack> items = new ArrayList<>();
        event.getDrops().forEach(item -> items.add(item.getItem()));
        CrucibleData.of(player.server).owe(player.getUUID(), items);
        event.getDrops().clear();
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void droppedExperience(LivingExperienceDropEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !CrucibleArena.isHere(player.level()) || !AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.get() || event.getDroppedExperience() <= 0) return;
        CrucibleData data = CrucibleData.of(player.server);
        data.experience.merge(player.getUUID(), event.getDroppedExperience(), Integer::sum);
        data.setDirty();
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CrucibleBorder.send(player);
        Crucible.give(player);
    }

    /** The question comes again for whoever lost the connection while it was open. */
    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        CrucibleBorder.send(player);
        for (Fight fight : CrucibleData.of(player.server).all())
            if (fight.open > 0 && fight.asked.contains(player.getUUID()) && !fight.party.contains(player.getUUID())) Crucible.send(player, fight);
    }

    private CrucibleEvents() {}
}
