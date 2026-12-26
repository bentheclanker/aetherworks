package com.aetherworks.corruption;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Research;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What corruption does to crops, monsters and players. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class CorruptionEffects {
    private static final int CHECK_INTERVAL = 20, DAMAGE_INTERVAL = 80;
    /** Smallest change worth sending to a player. */
    private static final float SYNC_STEP = 5f;

    private static final class Seen {
        float sent = -SYNC_STEP;
        CorruptionStage stage = CorruptionStage.CLEAR;
    }

    /** Touched only by the server thread. */
    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    // ---- Players ----

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % CHECK_INTERVAL != 0 || !level.tickRateManager().runsNormally()) return;
        boolean hurt = level.getGameTime() % DAMAGE_INTERVAL == 0;
        for (ServerPlayer player : List.copyOf(level.players())) {
            float value = Corruption.get(level, player.blockPosition());
            Seen seen = SEEN.computeIfAbsent(player.getUUID(), id -> new Seen());
            sync(player, seen, value);
            warn(player, seen, value);
            if (hurt) hurt(player, value);
        }
    }

    private static void sync(ServerPlayer player, Seen seen, float value) {
        boolean cleared = value == 0 && seen.sent > 0;
        if (!cleared && Math.abs(value - seen.sent) < SYNC_STEP) return;
        seen.sent = value;
        if (player.connection.hasChannel(CorruptionPayload.TYPE)) PacketDistributor.sendToPlayer(player, new CorruptionPayload(value));
    }

    private static void warn(ServerPlayer player, Seen seen, float value) {
        CorruptionStage now = CorruptionStage.of(value, seen.stage);
        if (now == seen.stage) return;
        boolean worse = now.compareTo(seen.stage) > 0;
        seen.stage = now;
        if (player.isSpectator() || (!worse && now != CorruptionStage.CLEAR)) return;
        player.displayClientMessage(Component.translatable(now.warningKey())
                .withStyle(now == CorruptionStage.DAMAGE ? ChatFormatting.RED : worse ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA), true);
    }

    /** Hurts the player if the value is high enough. Returns whether any damage was dealt. */
    public static boolean hurt(Player player, float value) {
        if (value < Corruption.DAMAGE || player.isCreative() || player.isSpectator() || !player.isAlive()) return false;
        double spared = player instanceof ServerPlayer server && Research.hasPerk(server, Perk.CLEAN_LUNGS) ? Perk.CLEAN_LUNGS.value : 0;
        return player.hurt(player.damageSources().source(CorruptionContent.DAMAGE), damage(value) * (float) (1 - spared));
    }

    /** From one point at the threshold to four at full corruption, before the difficulty setting. */
    public static float damage(float value) {
        return Mth.clampedMap(value, Corruption.DAMAGE, Corruption.MAX, 1f, 4f) * (float) Knob.CORRUPTION_DAMAGE.get();
    }

    /** Forgetting what was sent makes the new client, body or dimension start from the right value. */
    private static void refresh(Player player) {
        if (!(player instanceof ServerPlayer server)) return;
        Seen seen = new Seen();
        SEEN.put(server.getUUID(), seen);
        sync(server, seen, Corruption.get(server.serverLevel(), server.blockPosition()));
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        refresh(event.getEntity());
    }

    @SubscribeEvent
    static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        refresh(event.getEntity());
    }

    @SubscribeEvent
    static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        refresh(event.getEntity());
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        SEEN.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        SEEN.clear();
    }

    // ---- Crops ----

    @SubscribeEvent
    static void cropGrows(CropGrowEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        float value = Corruption.get(level, event.getPos());
        if (value >= Corruption.CROPS && level.random.nextFloat() < Mth.clampedMap(value, Corruption.CROPS, Corruption.MAX, 0.5f, 0.9f))
            event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    // ---- Mutated mobs ----

    /** Runs last so that spawns already cancelled by other mods are left alone. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void monsterSpawns(FinalizeSpawnEvent event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.isSpawnCancelled() || !AetherConfig.MUTATED_MOBS.get()) return;
        Mob mob = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || level.getDifficulty() == Difficulty.PEACEFUL
                || mob.getType().getCategory() != MobCategory.MONSTER || isOurs(mob.getType())) return;
        float value = Corruption.get(level, mob.blockPosition());
        if (value < Corruption.MUTATION || level.random.nextFloat() >= Mth.clampedMap(value, Corruption.MUTATION, Corruption.MAX, 0.25f, 0.7f)) return;
        if (!spawnMutant(level, mob)) return;
        event.setSpawnCancelled(true);
        event.setCanceled(true);
    }

    private static boolean spawnMutant(ServerLevel level, Mob original) {
        BlockPos pos = original.blockPosition();
        // Sea and sky monsters are left alone, because the mutants need ground to stand on.
        if (!level.getFluidState(pos).isEmpty() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return false;
        EntityType<?> type = pickMutant(level.random);
        if (type == null || !level.noCollision(type.getSpawnAABB(original.getX(), original.getY(), original.getZ()))) return false;
        if (!(type.create(level) instanceof Mob mutant)) return false;
        mutant.moveTo(original.getX(), original.getY(), original.getZ(), original.getYRot(), 0);
        // EVENT rather than NATURAL, so that this spawn never comes back through monsterSpawns.
        EventHooks.finalizeMobSpawn(mutant, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        // Another mod may refuse the mutant, in which case the original monster still spawns.
        return level.tryAddFreshEntityWithPassengers(mutant) && mutant.isAddedToLevel();
    }

    @Nullable
    private static EntityType<?> pickMutant(RandomSource random) {
        String id = random.nextInt(5) < 3 ? "aether_thrall" : "shardling";
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Aetherworks.id(id)).orElse(null);
    }

    private static boolean isOurs(EntityType<?> type) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals(Aetherworks.MODID);
    }

    private CorruptionEffects() {}
}
