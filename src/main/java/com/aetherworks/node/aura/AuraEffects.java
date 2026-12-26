package com.aetherworks.node.aura;

import com.aetherworks.Aetherworks;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Carries out what {@link NodeAuras} decides. All of it runs on the server. Harm here never deals damage by itself. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class AuraEffects {
    static final int INTERVAL = 20;
    /** Follow range of creatures that hunt somebody under a harmful Umbra effect. */
    public static final ResourceLocation HUNT = Aetherworks.id("umbra_hunt");
    /** How long fire resistance and water breathing last, renewed every second. */
    private static final int EFFECT_TICKS = 100;

    /** The attribute modifiers of this essence. */
    public static ResourceLocation modifier(Essence essence) {
        return Aetherworks.id("node_effect/" + essence.id);
    }

    // ---- Players ----

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.tickRateManager().runsNormally()) return;
        for (ServerPlayer player : level.players()) {
            long time = NodeAuras.time(player);
            if (time % INTERVAL == 0) NodeAuras.apply(level, player, time / INTERVAL);
        }
    }

    /** Gives the player exactly the lasting part of these effects, and takes away what does not belong to them. */
    static void give(ServerPlayer player, AuraState state) {
        double strength = NodeAuras.harmStrength(player);
        AuraLevel ember = state.level(Essence.EMBER), tide = state.level(Essence.TIDE), terra = state.level(Essence.TERRA), gale = state.level(Essence.GALE);
        if (ember == AuraLevel.HELP) renew(player, MobEffects.FIRE_RESISTANCE);
        if (tide == AuraLevel.HELP) renew(player, MobEffects.WATER_BREATHING);
        set(player, Attributes.BURNING_TIME, modifier(Essence.EMBER), AuraRules.burningTime(ember, strength), Operation.ADD_MULTIPLIED_BASE);
        set(player, NeoForgeMod.SWIM_SPEED, modifier(Essence.TIDE), AuraRules.swimSpeed(tide, strength), Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.OXYGEN_BONUS, modifier(Essence.TIDE), AuraRules.oxygen(tide), Operation.ADD_VALUE);
        set(player, Attributes.BLOCK_BREAK_SPEED, modifier(Essence.TERRA), AuraRules.breakSpeed(terra, strength), Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.MOVEMENT_SPEED, modifier(Essence.GALE), AuraRules.speed(gale, strength), Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.SAFE_FALL_DISTANCE, modifier(Essence.GALE), AuraRules.safeFall(gale), Operation.ADD_VALUE);
    }

    /** Looks at the attribute itself, because a new body starts without the modifier. Nothing is sent if it is right already. */
    private static void set(LivingEntity entity, Holder<Attribute> attribute, ResourceLocation id, double amount, Operation operation) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier now = instance.getModifier(id);
        if (amount == 0) {
            if (now != null) instance.removeModifier(id);
            return;
        }
        AttributeModifier wanted = new AttributeModifier(id, amount, operation);
        if (!wanted.equals(now)) instance.addOrUpdateTransientModifier(wanted);
    }

    /** Leaves an effect from elsewhere alone, or its icon would vanish. */
    private static void renew(ServerPlayer player, Holder<MobEffect> effect) {
        MobEffectInstance now = player.getEffect(effect);
        if (now == null || now.isAmbient() && !now.showIcon()) player.addEffect(new MobEffectInstance(effect, EFFECT_TICKS, 0, true, false, false));
    }

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NodeAuras.refresh(player);
    }

    @SubscribeEvent
    static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NodeAuras.refresh(player);
    }

    /** Also after the End, which gives a new body too. */
    @SubscribeEvent
    static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NodeAuras.refresh(player);
    }

    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) NodeAuras.forget(player);
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        NodeAuras.forgetAll();
    }

    // ---- Ember, Tide and Lumen ----

    @SubscribeEvent
    static void burns(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getSource().is(DamageTypeTags.IS_FIRE)) return;
        AuraLevel level = NodeAuras.of(player).level(Essence.EMBER);
        if (level == AuraLevel.HARM) event.setAmount((float) (event.getAmount() * (1 + AuraRules.fireDamage(level, NodeAuras.harmStrength(player)))));
    }

    /** The client asks this for its own player as well, but that is no ServerPlayer. */
    @SubscribeEvent
    static void breathes(LivingBreatheEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int air = player.getAirSupply(), used = event.getConsumeAirAmount();
        // Below zero the game counts down to the next damage. That must not become faster.
        if (event.canBreathe() || used <= 0 || air <= 0) return;
        AuraLevel level = NodeAuras.of(player).level(Essence.TIDE);
        if (level != AuraLevel.HARM) return;
        double wanted = used * AuraRules.airUse(level, NodeAuras.harmStrength(player));
        event.setConsumeAirAmount(Math.max(used, Math.min(air, round(wanted, player.getRandom()))));
    }

    /** Rounds up as often as the fraction says, so that the average is right. */
    private static int round(double value, RandomSource random) {
        int whole = (int) value;
        return random.nextDouble() < value - whole ? whole + 1 : whole;
    }

    @SubscribeEvent
    static void heals(LivingHealEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        AuraLevel level = NodeAuras.of(player).level(Essence.LUMEN);
        if (level != AuraLevel.NONE) event.setAmount((float) (event.getAmount() * (1 + AuraRules.healing(level, NodeAuras.harmStrength(player)))));
    }

    /** Only under open sky, so mob farms with a roof work as before. */
    @SubscribeEvent
    static void monsterSpawns(MobSpawnEvent.PositionCheck event) {
        if (event.getSpawnType() != MobSpawnType.NATURAL || event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        ServerLevel level = event.getLevel().getLevel();
        BlockPos pos = BlockPos.containing(event.getX(), event.getY(), event.getZ());
        if (!level.canSeeSky(pos)) return;
        NodeBlockEntity node = NodeAuras.source(level, pos, Essence.LUMEN);
        if (node == null) return;
        if (level.random.nextDouble() < AuraRules.spawnsStopped(NodeAuras.active(node.type()))) event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
    }

    // ---- Umbra ----

    @SubscribeEvent
    static void isNoticed(LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getLookingEntity() != null && BossIndex.isBoss(event.getLookingEntity())) return;
        AuraLevel level = NodeAuras.of(player).level(Essence.UMBRA);
        if (level != AuraLevel.NONE) event.modifyVisibility(AuraRules.notice(level, NodeAuras.harmStrength(player)));
    }

    /**
     * Creatures drop a target beyond their own follow range, however visible it is, so that range has to grow with it. They set their
     * target again at every check, so the modifier goes soon after the effect does. Runs last, to see the target that counts.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void targets(LivingChangeTargetEvent event) {
        if (event.getTargetType() != LivingChangeTargetEvent.LivingTargetType.MOB_TARGET || !(event.getEntity() instanceof Mob mob) || mob.level().isClientSide) return;
        double extra = 0;
        if (event.getNewAboutToBeSetTarget() instanceof ServerPlayer player && NodeAuras.of(player).level(Essence.UMBRA) == AuraLevel.HARM && !BossIndex.isBoss(mob))
            extra = AuraRules.notice(AuraLevel.HARM, NodeAuras.harmStrength(player)) - 1;
        set(mob, Attributes.FOLLOW_RANGE, HUNT, extra, Operation.ADD_MULTIPLIED_TOTAL);
    }

    private AuraEffects() {}
}
