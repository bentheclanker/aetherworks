package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.equipment.ascendant.AscendantArmorItem;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** What makes each part of the Tarnish dangerous. {@link Knob#TARNISH_HAZARDS} says how often, and how much it hurts. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class TarnishHazards {
    public static final ResourceKey<DamageType> SLUDGE_DAMAGE = damage("tarn_sludge"), STORM_DAMAGE = damage("rust_storm"), CRYSTAL_DAMAGE = damage("falling_crystal");

    // Storms, in ticks.
    public static final int STORM_PAUSE_MIN = 12_000, STORM_PAUSE_MAX = 24_000, STORM_MIN = 1200, STORM_MAX = 1800;
    public static final int STORM_INTERVAL = 80, PIECES = 2;
    public static final float STORM_HURT = 1f;
    private static final int TELL = 40;

    // Falling crystals.
    /** Average ticks between two crystals for each player. */
    public static final int CRYSTAL_PAUSE = 900;
    public static final int WARNING = 20;
    public static final float CRYSTAL_HURT = 6f;
    /** A roof this close keeps crystals off. */
    public static final int ROOF = 8;

    /** Brightest light that burns in the Quiet Wood, and how much of the usual distance creatures there notice one from. */
    public static final int BRIGHTEST = 9;
    public static final double NOTICED = 0.5;

    private static final class State {
        /** When the next storm begins, and when the present one ends. */
        long next = -1, until;
        final List<Falling> falling = new ArrayList<>();
    }

    private record Falling(BlockPos at, long when) {}

    /** Not saved. After a restart the next storm is simply rolled again. */
    private static final Map<ServerLevel, State> STATES = new IdentityHashMap<>();

    private static ResourceKey<DamageType> damage(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id(id));
    }

    // ---- Running ----

    @SubscribeEvent
    static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == TarnishKeys.LEVEL && !level.players().isEmpty()) run(level);
    }

    /** One tick of everything. Only while somebody is there. */
    public static void run(ServerLevel level) {
        State state = STATES.computeIfAbsent(level, l -> new State());
        long time = level.getGameTime();
        double often = Knob.TARNISH_HAZARDS.get();
        // A time that has passed means that nobody was here to see that storm. The next one is as far off as after any other.
        if (state.next < 0 || time > state.next) state.next = time + pause(level.random, often);
        if (time == state.next) startStorm(level, level.random.nextInt(STORM_MIN, STORM_MAX + 1));
        long left = state.until - time;
        if (left >= 0 && (left % TELL == 0)) tell(level, (int) left);
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isCreative() || !player.isAlive()) continue;
            if (left > 0 && time % 20 == 0) storm(level, player, time % STORM_INTERVAL == 0);
            if (level.random.nextDouble() * CRYSTAL_PAUSE < often && isIn(level, player.blockPosition(), TarnishKeys.WEEPING_SPIRES)) aim(level, player);
        }
        if (!state.falling.isEmpty()) for (Falling falling : List.copyOf(state.falling)) {
            if (time < falling.when) dust(level, falling.at);
            else {
                state.falling.remove(falling);
                land(level, falling.at);
            }
        }
    }

    private static int pause(RandomSource random, double often) {
        return (int) (random.nextInt(STORM_PAUSE_MIN, STORM_PAUSE_MAX + 1) / Math.max(0.1, often));
    }

    private static void tell(ServerLevel level, int left) {
        for (ServerPlayer player : level.players()) if (player.connection.hasChannel(StormPayload.TYPE)) PacketDistributor.sendToPlayer(player, new StormPayload(left));
    }

    // ---- Rust storms ----

    /** Begins a storm now. The next one follows after the usual pause. */
    public static void startStorm(ServerLevel level, int ticks) {
        State state = STATES.computeIfAbsent(level, l -> new State());
        state.until = level.getGameTime() + ticks;
        state.next = state.until + pause(level.random, Knob.TARNISH_HAZARDS.get());
        tell(level, ticks);
        for (ServerPlayer player : level.players())
            if (isIn(level, player.blockPosition(), TarnishKeys.RUST_FLATS)) player.displayClientMessage(RitualEffects.message("rust_storm"), true);
    }

    public static boolean isStormy(ServerLevel level) {
        State state = STATES.get(level);
        return state != null && level.getGameTime() < state.until;
    }

    /** Slows a player who stands in the open, and hurts if it is time for that. */
    public static void storm(ServerLevel level, ServerPlayer player, boolean hurt) {
        BlockPos pos = player.blockPosition();
        if (!isIn(level, pos, TarnishKeys.RUST_FLATS) || isCovered(level, player) || isArmoured(player) || QuietLanternBlockEntity.isNear(level, pos)) return;
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false, true));
        if (hurt) player.hurt(level.damageSources().source(STORM_DAMAGE), (float) (STORM_HURT * Knob.TARNISH_HAZARDS.get()));
    }

    private static boolean isCovered(Level level, Player player) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ()) > player.getEyeY();
    }

    /** Any two pieces of voidsteel, murksteel or ascendant armour. */
    static boolean isArmoured(LivingEntity entity) {
        int pieces = AscendantArmorItem.worn(entity);
        for (ItemStack stack : entity.getArmorSlots()) if (GearSet.VOIDSTEEL.isArmor(stack) || GearSet.MURKSTEEL.isArmor(stack)) pieces++;
        return pieces >= PIECES;
    }

    // ---- Falling crystals ----

    /** Lets a crystal loose above a player, unless something protects them. */
    public static boolean aim(ServerLevel level, ServerPlayer player) {
        BlockPos pos = player.blockPosition();
        if (QuietLanternBlockEntity.isNear(level, pos) || !player.onGround() || hasRoof(level, pos)) return false;
        STATES.computeIfAbsent(level, l -> new State()).falling.add(new Falling(pos, level.getGameTime() + WARNING));
        level.playSound(null, pos, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS, 2f, 0.5f);
        return true;
    }

    private static boolean hasRoof(ServerLevel level, BlockPos pos) {
        for (int up = 2; up <= ROOF; up++) if (level.getBlockState(pos.above(up)).blocksMotion()) return true;
        return false;
    }

    private static void dust(ServerLevel level, BlockPos at) {
        var dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, TarnishContent.TARNSTONE.get().defaultBlockState());
        level.sendParticles(dust, at.getX() + 0.5, at.getY() + 5, at.getZ() + 0.5, 4, 0.6, 1, 0.6, 0);
    }

    public static void land(ServerLevel level, BlockPos at) {
        var shards = new BlockParticleOption(ParticleTypes.BLOCK, TarnishContent.VEXALITE_CLUSTER.get().defaultBlockState());
        level.sendParticles(shards, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 40, 0.6, 0.4, 0.6, 0.1);
        level.playSound(null, at, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 2f, 0.6f);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(1, 1, 1)))
            entity.hurt(level.damageSources().source(CRYSTAL_DAMAGE), (float) (CRYSTAL_HURT * Knob.TARNISH_HAZARDS.get()));
    }

    // ---- The Quiet Wood ----

    /** Lamps that are too bright cannot be set up. A Quiet Lantern can, but it only counts as one from the next tick on. */
    @SubscribeEvent
    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != TarnishKeys.LEVEL || !(event.getEntity() instanceof Player player) || player.isCreative()) return;
        if (event.getPlacedBlock().is(TarnishContent.QUIET_LANTERN.get())) return;
        if (!isTooBright(level, event.getPos(), event.getPlacedBlock().getLightEmission(level, event.getPos()))) return;
        event.setCanceled(true);
        player.displayClientMessage(RitualEffects.message("quiet_dark"), true);
    }

    public static boolean isTooBright(ServerLevel level, BlockPos pos, int light) {
        return light > BRIGHTEST && isIn(level, pos, TarnishKeys.QUIET_WOOD) && !QuietLanternBlockEntity.isNear(level, pos);
    }

    /** The wood swallows steps. Only running is heard. */
    @SubscribeEvent
    static void noticed(LivingEvent.LivingVisibilityEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player && !entity.isSprinting() && entity.level().dimension() == TarnishKeys.LEVEL && isIn(entity.level(), entity.blockPosition(), TarnishKeys.QUIET_WOOD))
            event.modifyVisibility(NOTICED);
    }

    // ---- Shared ----

    static boolean isIn(Level level, BlockPos pos, ResourceKey<Biome> biome) {
        return level.getBiome(pos).is(biome);
    }

    @SubscribeEvent
    static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) STATES.remove(level);
    }

    private TarnishHazards() {}
}
