package com.aetherworks.equipment.ascendant;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.equipment.EquipmentContent;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Runs the powers of worn ascendant armour. Flight is a modifier of NeoForge's flight attribute, so the game itself knows that
 * the player may fly, and flight from other mods is left alone.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class AscendantEffects {
    /** Aether per tick of flight, before {@link Knob#FLIGHT_COST}. Each of the four pieces pays a quarter. */
    public static final int FLIGHT_COST = 200;
    /** Below this share of charge, flight is only half as fast. */
    public static final float LOW = 0.1f;
    private static final int PAY_INTERVAL = 20;
    /** Share of gravity that is left while the player floats down after flight ended. */
    private static final double LANDING_GRAVITY = 0.125;
    /**
     * The game throws out whoever is in the air for 80 ticks without permission to fly, however fast he falls. It allows more time
     * under low gravity, which is why this is not the Slow Falling effect. For falls from very high up, permission is given for
     * two ticks out of so many, which starts the count again.
     */
    private static final int PERMIT_INTERVAL = 40, PERMIT = 2;
    private static final ResourceLocation LANDING = Aetherworks.id("ascendant_landing");
    private static final int SETTLING = 100, SETTLE_INTERVAL = 10;

    /** How far the crown sees ores. */
    public static final int SIGHT_RANGE = 24;
    /** How much faster the boots make their wearer. */
    public static final double FLEET_SPEED = 0.2;

    public static final float HEART_LIMIT = 4, HEART_HEALING = 10;
    public static final int HEART_COST = 100_000, HEART_PAUSE = 1200;

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) tick(player);
    }

    /** Runs before the game checks whether a flying player may fly, so there is no moment without permission after joining. */
    static void tick(ServerPlayer player) {
        int worn = AscendantArmorItem.worn(player);
        if (worn == 0 && !player.hasData(AscendantContent.STATE.get())) return;
        WearerState state = player.getData(AscendantContent.STATE.get());
        set(player, NeoForgeMod.CREATIVE_FLIGHT, 0, AttributeModifier.Operation.ADD_VALUE);
        for (Power power : Power.values()) power.apply(player, worn > 0 && power.isActive(player));
        if (worn > 0) {
            if (Power.SIGHT.isActive(player)) {
                player.removeEffect(MobEffects.BLINDNESS);
                player.removeEffect(MobEffects.DARKNESS);
            }
            heart(player, state);
        }
        fly(player, state, worn == 4);
        land(player, state);
        if (worn == 0 && state.isIdle(player.level().getGameTime())) player.removeData(AscendantContent.STATE.get());
    }

    // ---- Flight ----

    /** What each piece pays for one tick. */
    public static double share() {
        return FLIGHT_COST * Knob.FLIGHT_COST.get() / 4;
    }

    private static void fly(ServerPlayer player, WearerState state, boolean fullSet) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight == null) return;
        var id = AscendantContent.modifier(Power.FLIGHT);
        boolean wanted = player.isAlive() && !player.isCreative() && !player.isSpectator() && Power.FLIGHT.isActive(player);
        boolean flying = player.getAbilities().flying && !player.isPassenger();
        if (wanted && flying && !fliesOtherwise(player)) {
            state.owed += share();
            if (!canPay(player, state.owed)) {
                pay(player, state);
                wanted = false;
            } else {
                AscendantContent.award(player, AscendantContent.OFF_THE_GROUND);
            }
        }
        if (state.owed > 0 && (!flying || !wanted || state.owed >= share() * PAY_INTERVAL)) pay(player, state);

        if (wanted) {
            if (!flight.hasModifier(id)) flight.addTransientModifier(new AttributeModifier(id, 1, AttributeModifier.Operation.ADD_VALUE));
            state.settling = 0;
        } else if (flight.removeModifier(id) && !player.mayFly()) {
            state.settling = SETTLING;
            if (!player.onGround()) state.landing = true;
        }
        // For example somebody who left the game in flight and comes back with an empty set.
        if (fullSet && player.getAbilities().flying && !player.mayFly()) state.landing = true;

        // A client that took off just before it heard the news would believe that it flies, and be thrown out for hovering.
        if (state.settling > 0) {
            if (player.mayFly()) state.settling = 0;
            else if (--state.settling % SETTLE_INTERVAL == 0) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }

    /** Whether the player could fly without this armour: by game mode, command or another mod. Then flying is free. */
    public static boolean fliesOtherwise(Player player) {
        if (player.getAbilities().mayfly) return true;
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight == null) return false;
        if (flight.getBaseValue() > 0) return true;
        var own = AscendantContent.modifier(Power.FLIGHT);
        for (AttributeModifier modifier : flight.getModifiers()) if (!modifier.id().equals(own) && modifier.operation() == AttributeModifier.Operation.ADD_VALUE && modifier.amount() > 0) return true;
        return false;
    }

    private static boolean canPay(Player player, double owed) {
        for (ItemStack piece : player.getArmorSlots()) if (Charge.stored(piece) < owed) return false;
        return true;
    }

    /** Pieces that have less give what they have. */
    private static void pay(Player player, WearerState state) {
        int amount = (int) Math.ceil(state.owed);
        state.owed = 0;
        for (ItemStack piece : player.getArmorSlots()) if (piece.getItem() instanceof AscendantArmorItem) Charge.drain(piece, amount);
    }

    // ---- Coming down ----

    private static void land(ServerPlayer player, WearerState state) {
        if (state.landing && (!player.isAlive() || player.mayFly() || player.onGround() || player.isInWater() || player.isInLava() || player.isPassenger() || player.isFallFlying() || player.onClimbable()))
            state.landing = false;
        set(player, Attributes.GRAVITY, state.landing ? LANDING_GRAVITY - 1 : 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (!state.landing) {
            state.falling = 0;
            return;
        }
        player.resetFallDistance();
        // Taken back at the start of the next tick, before anything else looks at it.
        if (++state.falling % PERMIT_INTERVAL >= PERMIT_INTERVAL - PERMIT) set(player, NeoForgeMod.CREATIVE_FLIGHT, 1, AttributeModifier.Operation.ADD_VALUE);
    }

    /** Sets the modifier that belongs to the landing. 0 removes it. */
    private static void set(Player player, Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.hasModifier(LANDING) == (amount != 0)) return;
        if (amount == 0) instance.removeModifier(LANDING);
        else instance.addTransientModifier(new AttributeModifier(LANDING, amount, operation));
    }

    @SubscribeEvent
    static void fell(LivingFallEvent event) {
        LivingEntity entity = event.getEntity();
        if (Power.FEATHER.isActive(entity) || entity instanceof Player player && isLanding(player)) event.setCanceled(true);
    }

    /** Whether the player floats down after flight ended in the air. */
    public static boolean isLanding(Player player) {
        return player.hasData(AscendantContent.STATE.get()) && player.getData(AscendantContent.STATE.get()).landing;
    }

    /** What was flown is paid before the player is saved. */
    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player.hasData(AscendantContent.STATE.get())) pay(player, player.getData(AscendantContent.STATE.get()));
    }

    // ---- Other powers ----

    private static void heart(ServerPlayer player, WearerState state) {
        long time = player.level().getGameTime();
        if (player.getHealth() > HEART_LIMIT || !player.isAlive() || time < state.heartReady || player.isCreative() || player.isSpectator() || !Power.HEART.isActive(player)) return;
        if (!Charge.take(player.getItemBySlot(Power.HEART.slot), HEART_COST)) return;
        state.heartReady = time + HEART_PAUSE;
        player.heal(HEART_HEALING);
        player.serverLevel().sendParticles(ParticleTypes.HEART, player.getX(), player.getY(0.7), player.getZ(), 8, 0.4, 0.4, 0.4, 0);
        player.level().playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    @SubscribeEvent
    static void effect(MobEffectEvent.Applicable event) {
        MobEffectInstance effect = event.getEffectInstance();
        if (effect != null && (effect.is(MobEffects.BLINDNESS) || effect.is(MobEffects.DARKNESS)) && Power.SIGHT.isActive(event.getEntity()))
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    @SubscribeEvent
    static void hurt(LivingIncomingDamageEvent event) {
        if (event.getSource().is(EquipmentContent.CORRUPTION_DAMAGE) && AscendantArmorItem.isSetCharged(event.getEntity())) event.setCanceled(true);
    }

    private AscendantEffects() {}
}
