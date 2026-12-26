package com.aetherworks.entity.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.MobScaling;
import com.aetherworks.finale.CoolantValveBlock;
import com.aetherworks.finale.Crucible;
import com.aetherworks.finale.CrucibleArena;
import com.aetherworks.finale.Fight;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.LookControl;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The last boss. It hangs in the middle of its arena in the Crucible and turns, but never leaves its place.
 * <p>
 * Assembly (above 70% health): only open to harm for a while after both of its {@link UnfinishedHand}s were struck limp.
 * Current (above 40%): it takes up one essence after another, which feeds it, while the opposite one hurts it more.
 * Overload (above 15%): it heats up, and four valves at the edge must be opened before it boils over. Then, unfinished:
 * faster, with a floor that falls and returns. Every attack is announced for at least 14 ticks.
 * <p>
 * No place is safe from it: whoever it takes harm from is within {@link #REACH}, and plates fall on everybody there,
 * wherever they stand, float or hide.
 */
public class Unfinished extends Monster {
    /** Wind-up is the warning before an attack lands; recovery is what follows until the next one can begin. Both are in ticks. */
    public enum Attack {
        NONE(0, 0), RISE(80, 10), BEAM(24, 54), RAIN(26, 14), PULSE(20, 52), COLLAPSE(40, 14), BLAST(60, 20), OPEN(1, 160), STUNNED(1, 200);

        public final int windup, recovery;

        Attack(int windup, int recovery) {
            this.windup = windup;
            this.recovery = recovery;
        }
    }

    public static final double HEALTH = 1000, DAMAGE = 16;
    /** Damage of each attack before the settings are applied, in the same measure as {@link #DAMAGE}. */
    public static final float BEAM_DAMAGE = 14, PLATE_DAMAGE = 12, PULSE_DAMAGE = 10, SLAM_DAMAGE = 14, BLAST_DAMAGE = 24;
    /** What no shield stops: the falling plates and the blast. */
    public static final ResourceKey<DamageType> CRUSH = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("unfinished"));
    /** Share of its health at which each further part of the fight begins. */
    public static final float SECOND = 0.7f, THIRD = 0.4f, LAST = 0.15f;
    /** Harm from further away than this is ignored. Everyone closer can be hit. */
    public static final double REACH = 48;
    public static final int RESET_TICKS = 400, DEATH_TICKS = 90;
    /** How long an essence lasts, how much more its opposite does, and what the same one does to it instead of harm. */
    public static final int ESSENCE_TICKS = 300;
    public static final float OPPOSITE = 1.5f, FED = 0.5f;
    /** Until it boils over, how long a valve must be held, and the pause before it heats up again. */
    public static final int HEAT_TICKS = 800, VALVE_TICKS = 40, HEAT_PAUSE = 300;
    /** The game repeats a use every four ticks. A longer gap than this means that somebody let go. */
    private static final int VALVE_GAP = 10;
    /** In the middle parts of the fight a limp hand rises again after this long. In the last part it does not. */
    public static final int HAND_RETURN = 300;
    public static final int FALLEN_TICKS = 160, COLLAPSE_PAUSE = 260;
    /** The beam turns through this many degrees while it burns, half of them before the place where its target was. */
    public static final float BEAM_ARC = 110;
    public static final int BEAM_TICKS = 46;
    public static final double BEAM_START = 2.4, BEAM_LENGTH = 31, BEAM_WIDTH = 0.35, BEAM_LOW = 0.35, BEAM_HIGH = 0.7;
    public static final double RING_START = 3, RING_END = 29, RING_SPEED = 0.55;
    private static final double RING_HEIGHT = 0.45;
    public static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(0.31f, 0.89f, 0.82f), 1.3f);
    private static final int LOOT_RANGE = 48, HAND_LOST = 100, HAND_PAUSE = 60;
    private static final float ROUNDING = 0.001f;

    private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.INT);
    /** The essence that feeds it, or -1. */
    private static final EntityDataAccessor<Integer> DATA_ESSENCE = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.INT);
    /** Direction in which the beam starts, and which way it turns. */
    private static final EntityDataAccessor<Float> DATA_AIM = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_CLOCKWISE = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.BOOLEAN);
    /** From 0 to 100. */
    private static final EntityDataAccessor<Integer> DATA_HEAT = SynchedEntityData.defineId(Unfinished.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossBarColor.WHITE, BossBarOverlay.NOTCHED_20);
    /** Value of tickCount when the current attack began. Kept on both sides, so the model can follow the attack. */
    private int attackStart;
    private int cooldown = 40, handPause = HAND_PAUSE, sinceRain;
    private final Set<UUID> struck = new HashSet<>();
    /** Players who dealt or took harm, and all who came to this fight. */
    private final Set<UUID> fighters = new LinkedHashSet<>();
    /** The left hand, then the right one. */
    private final UUID[] hands = new UUID[2];
    private final int[] handMissing = new int[2], handLimp = new int[2];
    private int essenceTicks;
    /** Ticks since it began to heat up, or -1 while it is cool. */
    private int heat = -1, heatPause;
    private boolean overloaded;
    private final boolean[] opened = new boolean[CrucibleArena.VALVES.size()];
    /** When somebody took hold of each valve, and when they last held it. Not saved. */
    private final long[] heldSince = new long[opened.length], heldLast = new long[opened.length];
    /** Which parts of the floor crack or are gone, and for how long they still are. */
    private int broken, brokenTicks, collapsePause = 60;
    private boolean fallen;
    /** Whether its end has been dealt with, and whether it was a win in the Crucible. */
    private boolean ended, won;
    /** The middle of the floor of its arena, or null for one that somebody called elsewhere. That one never changes a block. */
    @Nullable private BlockPos arena;
    private long lastFought = -1;
    /** While it takes harm, and while something kills it that nothing withstands, such as the command. */
    private boolean harmed, mayDie;

    public Unfinished(EntityType<? extends Unfinished> type, Level level) {
        super(type, level);
        xpReward = 800;
        noPhysics = true;
        setNoGravity(true);
        lookControl = new LookControl(this) {
            @Override public void tick() {}
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, DAMAGE).add(Attributes.ARMOR, 10)
                .add(Attributes.ARMOR_TOUGHNESS, 6).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.FOLLOW_RANGE, REACH).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Puts itself together in the middle of an arena. */
    public static Unfinished assemble(ServerLevel level, BlockPos arena) {
        Unfinished boss = new Unfinished(FinaleMobContent.UNFINISHED.get(), level);
        boss.moveTo(arena.getX() + 0.5, arena.getY() + 1, arena.getZ() + 0.5, 0, 0);
        boss.arena = arena.immutable();
        level.addFreshEntity(boss);
        boss.begin(Attack.RISE);
        return boss;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = yHeadRot;
            }
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK, 0);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_ESSENCE, -1);
        builder.define(DATA_AIM, 0f);
        builder.define(DATA_CLOCKWISE, true);
        builder.define(DATA_HEAT, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ATTACK.equals(key)) attackStart = tickCount;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (level() instanceof ServerLevel level) MobScaling.applyBoss(this, HEALTH, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE, arena == null ? fightersNear(level).size() : 1);
    }

    @Nullable
    public BlockPos arena() {
        return arena;
    }

    public Attack attack() {
        return Attack.values()[Mth.clamp(entityData.get(DATA_ATTACK), 0, Attack.values().length - 1)];
    }

    /** Ticks since the current attack began, for animation. */
    public float attackAge(float partialTick) {
        return tickCount - attackStart + partialTick;
    }

    public int phase() {
        return entityData.get(DATA_PHASE);
    }

    /** Whether its plates are shut, so that nothing hurts it. */
    public boolean isClosed() {
        return attack() == Attack.RISE || phase() == 1 && attack() != Attack.OPEN;
    }

    /** The essence that feeds it now, or null. */
    @Nullable
    public Essence essence() {
        int essence = entityData.get(DATA_ESSENCE);
        return essence < 0 || essence >= Essence.values().length ? null : Essence.values()[essence];
    }

    /** They come in pairs: ember and tide, terra and gale, lumen and umbra. */
    public static Essence opposite(Essence essence) {
        return Essence.values()[essence.ordinal() ^ 1];
    }

    /** From 0 to 1. */
    public float heat() {
        return entityData.get(DATA_HEAT) / 100f;
    }

    public Set<UUID> fighters() {
        return Set.copyOf(fighters);
    }

    /** Direction in degrees of the beam at some time of the attack. */
    public float beamAngle(float age) {
        float turned = Mth.clamp((age - Attack.BEAM.windup) / BEAM_TICKS, 0, 1) - 0.5f;
        return entityData.get(DATA_AIM) + turned * BEAM_ARC * (entityData.get(DATA_CLOCKWISE) ? 1 : -1);
    }

    /** How many beams burn at once, evenly round it. */
    public int beams() {
        return phase() == 4 ? 2 : 1;
    }

    /** How far the ring has come, or below 0 while there is none. */
    public static double ringRadius(float age) {
        double radius = RING_START + (age - Attack.PULSE.windup) * RING_SPEED;
        return age < Attack.PULSE.windup || radius > RING_END ? -1 : radius;
    }

    // ---- Fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) {
            if (arena == null) {
                if (level.getDifficulty() == Difficulty.PEACEFUL) {
                    discard();
                    return;
                }
                if (abandoned(level)) reset();
            }
            showBar(level);
            if (arena != null) showValves(level);
        }
        tickHands(level);
        updatePhase(level);
        tickEssence(level);
        tickHeat(level);
        tickFloor(level);

        LivingEntity target = getTarget();
        if (target != null && !canFight(target)) {
            setTarget(null);
            target = null;
        }
        if (attack() != Attack.NONE) {
            continueAttack(level, target);
            return;
        }
        if (cooldown > 0) cooldown--;
        if (target == null && tickCount % 10 == 0) target = pickTarget(level);
        if (target == null) return;
        face(target, 4);
        if (cooldown <= 0) chooseAttack(level);
    }

    private boolean canFight(LivingEntity e) {
        return e.isAlive() && e.level() == level() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e) && distanceToSqr(e) <= REACH * REACH;
    }

    private List<ServerPlayer> fightersNear(ServerLevel level) {
        return level.getPlayers(this::canFight);
    }

    /** Somebody else each time, so that everyone has to keep moving. Creatures that attacked it count when no player is there. */
    @Nullable
    private LivingEntity pickTarget(ServerLevel level) {
        List<ServerPlayer> near = fightersNear(level);
        LivingEntity target = near.isEmpty() ? getLastHurtByMob() : near.get(random.nextInt(near.size()));
        setTarget(target != null && canFight(target) && canHurt(target) ? target : null);
        return getTarget();
    }

    private void updatePhase(ServerLevel level) {
        if (attack() == Attack.RISE) return;
        float ratio = getHealth() / getMaxHealth();
        // One step at a time, so that no part can be skipped.
        if (phase() == 1 && ratio <= SECOND + ROUNDING) {
            setPhase(2);
            handLimp[0] = handLimp[1] = HAND_RETURN / 2;
            nextEssence(level);
            begin(Attack.PULSE);
        } else if (phase() == 2 && ratio <= THIRD + ROUNDING) {
            setPhase(3);
            entityData.set(DATA_ESSENCE, -1);
            overloaded = false;
            startHeat(level);
            begin(Attack.PULSE);
        } else if (phase() == 3 && overloaded && heat < 0 && ratio <= LAST + ROUNDING && attack() != Attack.STUNNED) {
            setPhase(4);
            tell(level, "unfinished_last");
            begin(Attack.PULSE);
        }
    }

    private void setPhase(int phase) {
        entityData.set(DATA_PHASE, phase);
        updateBar();
    }

    private void updateBar() {
        Essence essence = essence();
        bossBar.setColor(phase() >= 3 ? BossBarColor.RED : essence == null ? BossBarColor.WHITE : switch (essence) {
            case EMBER -> BossBarColor.RED;
            case TIDE -> BossBarColor.BLUE;
            case TERRA -> BossBarColor.GREEN;
            case GALE -> BossBarColor.WHITE;
            case LUMEN -> BossBarColor.YELLOW;
            case UMBRA -> BossBarColor.PURPLE;
        });
        bossBar.setDarkenScreen(heat >= 0);
    }

    private void tell(ServerLevel level, String key, Object... args) {
        // Also for those whom it leaves alone, or nobody could try it out in creative mode.
        for (ServerPlayer player : level.getPlayers(p -> p.isAlive() && distanceToSqr(p) <= REACH * REACH)) player.displayClientMessage(RitualEffects.message(key, args), true);
    }

    private void chooseAttack(ServerLevel level) {
        LivingEntity target = pickTarget(level);
        if (target == null) return;
        boolean grounded = target.getY() - getY() < 1.5 && target.getY() > getY() - 1;
        int roll = random.nextInt(10);
        if (phase() == 4 && collapsePause <= 0 && broken == 0) begin(Attack.COLLAPSE);
        // Nobody goes long without plates above them, so that hiding does not help.
        else if (!grounded || sinceRain >= 2 || roll < 3) begin(Attack.RAIN);
        else if (roll < 7) begin(Attack.BEAM);
        else begin(Attack.PULSE);
    }

    /** Starts an attack at once. */
    public void begin(Attack attack) {
        LivingEntity target = getTarget();
        if (attack == Attack.BEAM) {
            entityData.set(DATA_AIM, target == null ? getYHeadRot() : angleTo(target));
            entityData.set(DATA_CLOCKWISE, random.nextBoolean());
        }
        sinceRain = attack == Attack.RAIN ? 0 : sinceRain + 1;
        struck.clear();
        // Sent even when it is the same attack again, or players would see only the rest of the first.
        entityData.set(DATA_ATTACK, attack.ordinal(), true);
        attackStart = tickCount;
        switch (attack) {
            case RISE -> playSound(FinaleSounds.ASSEMBLE.get(), 4, 1);
            case BEAM -> playSound(FinaleSounds.CHARGE.get(), 3, 1.3f);
            case RAIN -> {
                playSound(FinaleSounds.CALL.get(), 3, 1);
                if (level() instanceof ServerLevel level) rain(level);
            }
            case PULSE -> playSound(FinaleSounds.CHARGE.get(), 3, 0.8f);
            case COLLAPSE -> {
                playSound(FinaleSounds.CRACK.get(), 4, 1);
                if (level() instanceof ServerLevel level) crack(level);
            }
            case BLAST -> playSound(FinaleSounds.ALARM.get(), 4, 1.4f);
            case OPEN, STUNNED -> playSound(FinaleSounds.OPEN.get(), 3, 1);
            case NONE -> {}
        }
    }

    private void continueAttack(ServerLevel level, @Nullable LivingEntity target) {
        Attack attack = attack();
        int age = tickCount - attackStart, since = age - attack.windup;
        switch (attack) {
            case BEAM -> {
                if (since == 0) playSound(FinaleSounds.BEAM.get(), 3, 1);
                setYHeadRot(Mth.approachDegrees(getYHeadRot(), beamAngle(age), 8));
                if (since >= 0 && since <= BEAM_TICKS) burn(level, age);
            }
            case PULSE -> {
                if (since == 0) playSound(FinaleSounds.PULSE.get(), 3, 1);
                double radius = ringRadius(age);
                if (radius >= 0) sweepRing(level, radius);
            }
            case RAIN -> {
                if (target != null) face(target, 3);
            }
            case BLAST -> {
                if (since == 0) boilOver(level);
            }
            case OPEN, STUNNED, RISE, COLLAPSE, NONE -> {}
        }
        if (since < attack.recovery) return;
        if (attack == Attack.OPEN) {
            playSound(FinaleSounds.CLOSED.get(), 3, 1);
            for (UnfinishedHand hand : hands(level)) hand.recover();
        }
        if (attack == Attack.STUNNED) heatPause = HEAT_PAUSE;
        entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        cooldown = switch (phase()) { case 1 -> 34; case 2 -> 26; case 3 -> 32; default -> 10; };
    }

    private float angleTo(Entity target) {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
    }

    private void face(Entity target, float speed) {
        setYHeadRot(Mth.approachDegrees(getYHeadRot(), angleTo(target), speed));
    }

    boolean canHurt(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof ArmorStand) && !(e instanceof UnfinishedHand) && !(e instanceof Unfinished) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e);
    }

    /** What an attack does in this world. */
    float damage(float base) {
        return (float) (base * getAttributeValue(Attributes.ATTACK_DAMAGE) / DAMAGE);
    }

    /** A shield stops this once, and is then of no use for a while. */
    boolean hit(LivingEntity victim, float base) {
        return hit(victim, damageSources().mobAttack(this), base);
    }

    /** Goes through shields. */
    boolean crush(LivingEntity victim, float base) {
        return hit(victim, damageSources().source(CRUSH, this), base);
    }

    @Override
    public boolean canDisableShield() {
        return true;
    }

    private boolean hit(LivingEntity victim, DamageSource source, float base) {
        if (!victim.hurt(source, damage(base))) return false;
        joined(victim);
        return true;
    }

    /** Remembers a player who takes part. */
    public void joined(@Nullable Entity entity) {
        if (!(entity instanceof ServerPlayer player) || player instanceof FakePlayer || player.isSpectator()) return;
        // Or it would heal at once from whoever fights it in creative mode.
        lastFought = level().getGameTime();
        if (!fighters.add(player.getUUID())) return;
        if (isAlive()) MobScaling.growBoss(this, HEALTH, Knob.BOSS_HEALTH, fighters.size());
    }

    // ---- Attacks ----

    /** One plate for everyone, wherever they are, and a few more anywhere on the floor. */
    private void rain(ServerLevel level) {
        List<ServerPlayer> near = fightersNear(level);
        for (ServerPlayer player : near) FallingPlate.mark(level, this, player.position());
        if (getTarget() != null && !(getTarget() instanceof Player)) FallingPlate.mark(level, this, getTarget().position());
        int more = 4 + 2 * phase();
        for (int i = 0; i < more; i++) {
            Vec3 way = Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(5 + random.nextDouble() * 21);
            FallingPlate.mark(level, this, position().add(way));
        }
    }

    /** The beam runs just above the floor. A jump clears it, and pillars stop it. Each is hit once at most. */
    private void burn(ServerLevel level, float age) {
        Vec3 core = new Vec3(getX(), getY() + (BEAM_LOW + BEAM_HIGH) / 2, getZ());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(core, core).inflate(BEAM_LENGTH, 0.4, BEAM_LENGTH), this::canHurt)) {
            if (struck.contains(victim.getUUID()) || !isInBeam(victim, age)) continue;
            Vec3 at = new Vec3(victim.getX(), core.y, victim.getZ());
            if (level.clip(new ClipContext(core.add(at.subtract(core).normalize().scale(BEAM_START)), at, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) continue;
            struck.add(victim.getUUID());
            hit(victim, BEAM_DAMAGE);
        }
    }

    private boolean isInBeam(LivingEntity victim, float age) {
        if (victim.getBoundingBox().minY - getY() > BEAM_HIGH || victim.getBoundingBox().maxY - getY() < BEAM_LOW) return false;
        double x = victim.getX() - getX(), z = victim.getZ() - getZ(), wide = BEAM_WIDTH + victim.getBbWidth() / 2;
        // Also halfway back to the last tick, because the far end moves fast.
        for (int beam = 0; beam < beams(); beam++) for (float back = 0; back < 1; back += 0.5f) {
            Vec3 way = Vec3.directionFromRotation(0, beamAngle(age - back) + beam * 360f / beams());
            double along = x * way.x + z * way.z, across = Math.abs(x * way.z - z * way.x);
            if (along > BEAM_START && along <= BEAM_LENGTH && across <= wide) return true;
        }
        return false;
    }

    /** Hits whoever has their feet on the floor where the ring passes. Each is hit once at most. */
    private void sweepRing(ServerLevel level, double radius) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RING_END + 1, 1, RING_END + 1), this::canHurt)) {
            double x = victim.getX() - getX(), z = victim.getZ() - getZ(), distance = Math.sqrt(x * x + z * z);
            if (Math.abs(distance - radius) > 0.75 || victim.getY() - getY() > RING_HEIGHT || struck.contains(victim.getUUID())) continue;
            struck.add(victim.getUUID());
            if (hit(victim, PULSE_DAMAGE)) victim.knockback(0.5, -x, -z);
        }
    }

    // ---- Hands ----

    /** Those that are there now. */
    public List<UnfinishedHand> hands(ServerLevel level) {
        return Arrays.stream(hands).filter(java.util.Objects::nonNull).map(level::getEntity).filter(e -> e instanceof UnfinishedHand h && h.isAlive()).map(e -> (UnfinishedHand) e).toList();
    }

    boolean holds(UnfinishedHand hand) {
        return hand.getUUID().equals(hands[hand.isLeft() ? 0 : 1]);
    }

    /** Where a hand hangs while it does nothing. */
    Vec3 handRest(boolean left) {
        double bob = Math.sin(tickCount * 0.07 + (left ? 0 : 2)) * 0.35;
        Vec3 ahead = Vec3.directionFromRotation(0, yBodyRot), aside = new Vec3(ahead.z, 0, -ahead.x).scale(left ? 5.6 : -5.6);
        return position().add(aside).add(ahead.scale(2.2)).add(0, 2.2 + bob, 0);
    }

    private void raise(ServerLevel level, int index) {
        UnfinishedHand hand = new UnfinishedHand(FinaleMobContent.UNFINISHED_HAND.get(), level);
        hand.moveTo(handRest(index == 0));
        hand.bind(this, index == 0);
        hands[index] = hand.getUUID();
        handMissing[index] = handLimp[index] = 0;
        level.addFreshEntity(hand);
    }

    private void tickHands(ServerLevel level) {
        if (attack() == Attack.RISE) return;
        if (handPause > 0) handPause--;
        int limp = 0;
        for (int i = 0; i < hands.length; i++) {
            UnfinishedHand hand = hands[i] != null && level.getEntity(hands[i]) instanceof UnfinishedHand h && h.isAlive() ? h : null;
            if (hand == null) {
                // The last part has no new helpers. Before that, one that something took away would lock the boss for ever.
                if (phase() < 4 && (hands[i] == null || ++handMissing[i] > HAND_LOST)) raise(level, i);
                continue;
            }
            handMissing[i] = 0;
            if (!hand.isLimp()) {
                handLimp[i] = 0;
                continue;
            }
            limp++;
            if (phase() == 1) continue;
            if (phase() == 4) hand.crumble(level);
            else if (++handLimp[i] >= HAND_RETURN) hand.recover();
        }
        if (phase() == 1 && limp == hands.length && attack() != Attack.OPEN) {
            tell(level, "unfinished_open", Attack.OPEN.recovery / 20);
            begin(Attack.OPEN);
        }
        if (handPause > 0 || attack() == Attack.OPEN || attack() == Attack.STUNNED || attack() == Attack.BLAST) return;
        List<ServerPlayer> near = fightersNear(level);
        for (UnfinishedHand hand : hands(level)) {
            if (!hand.isIdle() || near.isEmpty()) continue;
            hand.strike(near.get(random.nextInt(near.size())));
            handPause = phase() == 1 ? HAND_PAUSE : HAND_PAUSE * 2;
            break;
        }
    }

    /** A hand has just gone limp. */
    void handLimp() {
        if (phase() == 1 && level() instanceof ServerLevel level && hands(level).stream().anyMatch(h -> !h.isLimp())) tell(level, "unfinished_other_hand");
    }

    // ---- Current ----

    private void tickEssence(ServerLevel level) {
        if (phase() == 2 && --essenceTicks <= 0) nextEssence(level);
    }

    private void nextEssence(ServerLevel level) {
        Essence before = essence(), next;
        do next = Essence.values()[random.nextInt(Essence.values().length)]; while (next == before);
        setEssence(next);
        tell(level, "unfinished_essence", name(next), name(opposite(next)));
        playSound(FinaleSounds.TURN.get(), 3, 1);
    }

    private static Component name(Essence essence) {
        return Component.translatable("essence.aetherworks." + essence.id);
    }

    /** Takes up an essence for {@link #ESSENCE_TICKS}. */
    public void setEssence(Essence essence) {
        entityData.set(DATA_ESSENCE, essence.ordinal());
        essenceTicks = ESSENCE_TICKS;
        updateBar();
    }

    /** The essence that somebody strikes with: the shard that they hold in either hand. */
    @Nullable
    private static Essence strikesWith(DamageSource source) {
        if (!(source.getEntity() instanceof LivingEntity by)) return null;
        for (ItemStack held : new ItemStack[]{by.getOffhandItem(), by.getMainHandItem()})
            for (Essence essence : Essence.values()) if (held.is(ModItems.essenceShard(essence))) return essence;
        return null;
    }

    // ---- Overload ----

    private void startHeat(ServerLevel level) {
        heat = 0;
        Arrays.fill(opened, false);
        showValves(level);
        updateBar();
        tell(level, "unfinished_heat", HEAT_TICKS / 20);
        playSound(FinaleSounds.ALARM.get(), 4, 1);
    }

    private void tickHeat(ServerLevel level) {
        if (phase() != 3) return;
        if (heat < 0) {
            if (heatPause > 0 && attack() != Attack.STUNNED && attack() != Attack.BLAST && --heatPause == 0) startHeat(level);
            return;
        }
        heat++;
        entityData.set(DATA_HEAT, Mth.clamp(heat * 100 / HEAT_TICKS, 0, 100));
        if (heat % 100 == 0) playSound(FinaleSounds.ALARM.get(), 3, 1);
        // One that was called where there are no valves cools down by itself.
        if (arena == null && heat >= HEAT_TICKS / 4) cool(level);
        else if (heat >= HEAT_TICKS - Attack.BLAST.windup && attack() != Attack.BLAST) begin(Attack.BLAST);
    }

    public boolean isHeating() {
        return heat >= 0;
    }

    /** Valves that are still shut. */
    public int valvesLeft() {
        int left = 0;
        for (boolean open : opened) if (!open) left++;
        return heat < 0 ? 0 : left;
    }

    /** Somebody holds a valve. Whoever holds it for {@link #VALVE_TICKS} without a break opens it. */
    public void turnValve(int valve, ServerPlayer player) {
        if (!(level() instanceof ServerLevel level) || heat < 0 || opened[valve] || arena == null) return;
        long now = level.getGameTime();
        if (now - heldLast[valve] > VALVE_GAP) heldSince[valve] = now;
        heldLast[valve] = now;
        long held = now - heldSince[valve];
        BlockPos pos = arena.offset(CrucibleArena.VALVES.get(valve));
        level.playSound(null, pos, FinaleSounds.VALVE.get(), getSoundSource(), 0.8f, 0.8f + held * 0.02f);
        if (held < VALVE_TICKS) {
            player.displayClientMessage(RitualEffects.message("valve_turns", held * 100 / VALVE_TICKS), true);
            return;
        }
        opened[valve] = true;
        showValves(level);
        level.playSound(null, pos, FinaleSounds.VENT.get(), getSoundSource(), 2, 1);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 40, 0.3, 0.4, 0.3, 0.1);
        if (valvesLeft() > 0) tell(level, "valve_open", valvesLeft());
        else cool(level);
    }

    /** The coolant is in: it hangs limp for a while. */
    private void cool(ServerLevel level) {
        endHeat(level);
        playSound(FinaleSounds.VENT.get(), 4, 0.7f);
        tell(level, "unfinished_cooled", Attack.STUNNED.recovery / 20);
        begin(Attack.STUNNED);
    }

    private void endHeat(ServerLevel level) {
        heat = -1;
        overloaded = true;
        entityData.set(DATA_HEAT, 0);
        showValves(level);
        updateBar();
    }

    /** Hits everyone in the arena. Only the valves prevent it. */
    private void boilOver(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(REACH), e -> canHurt(e) && distanceToSqr(e) <= REACH * REACH)) {
            victim.invulnerableTime = 0;
            if (crush(victim, BLAST_DAMAGE)) victim.knockback(1, getX() - victim.getX(), getZ() - victim.getZ());
        }
        endHeat(level);
        heatPause = HEAT_PAUSE / 2;
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 5, getZ(), 8, 5, 2, 5, 0);
        playSound(FinaleSounds.BLAST.get(), 4, 1);
    }

    /** The valves in the arena always show what the boss knows, whatever happened to them. */
    private void showValves(ServerLevel level) {
        if (arena == null || !CrucibleArena.isHere(level)) return;
        for (int i = 0; i < opened.length; i++) {
            BlockPos pos = arena.offset(CrucibleArena.VALVES.get(i));
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof CoolantValveBlock)) continue;
            BlockState wanted = state.setValue(CoolantValveBlock.MODE, heat < 0 ? CoolantValveBlock.Mode.SHUT : opened[i] ? CoolantValveBlock.Mode.OPEN : CoolantValveBlock.Mode.HOT);
            if (state != wanted) level.setBlockAndUpdate(pos, wanted);
        }
    }

    // ---- The floor ----

    /** Every third part of the floor, so that there is always a way round. */
    private void crack(ServerLevel level) {
        int first = random.nextInt(3);
        broken = 0;
        for (int i = first; i < CrucibleArena.SEGMENTS; i += 3) broken |= 1 << i;
        brokenTicks = Attack.COLLAPSE.windup;
        fallen = false;
        if (arena != null) CrucibleArena.set(level, arena, broken, CrucibleArena.Floor.CRACKED);
    }

    private void tickFloor(ServerLevel level) {
        if (collapsePause > 0) collapsePause--;
        if (broken == 0 || --brokenTicks > 0) return;
        if (!fallen) {
            fallen = true;
            brokenTicks = FALLEN_TICKS;
            if (arena != null) CrucibleArena.set(level, arena, broken, CrucibleArena.Floor.FALLEN);
            playSound(FinaleSounds.CRACK.get(), 4, 0.6f);
        } else {
            mend(level);
            collapsePause = COLLAPSE_PAUSE - FALLEN_TICKS;
        }
    }

    private void mend(ServerLevel level) {
        if (broken != 0 && arena != null) CrucibleArena.set(level, arena, broken, CrucibleArena.Floor.WHOLE);
        broken = brokenTicks = 0;
        fallen = false;
    }

    /** Which parts of the floor are cracked or gone, one bit for each. */
    public int brokenFloor() {
        return broken;
    }

    // ---- The end ----

    /** Counts up while no player who could fight is near. Only for one that was called outside the Crucible. */
    private boolean abandoned(ServerLevel level) {
        long now = level.getGameTime();
        if (lastFought < 0) lastFought = now;
        boolean away = now - lastFought >= RESET_TICKS;
        if (!fightersNear(level).isEmpty()) lastFought = now;
        return away && (getHealth() < getMaxHealth() || phase() > 1);
    }

    private void reset() {
        setHealth(getMaxHealth());
        entityData.set(DATA_ESSENCE, -1);
        entityData.set(DATA_HEAT, 0);
        entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        heat = -1;
        heatPause = broken = brokenTicks = 0;
        overloaded = false;
        setPhase(1);
        setTarget(null);
        fighters.clear();
        cooldown = 40;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isDeadOrDying()) return;
        boolean wasDead = dead;
        super.die(source);
        if (wasDead || !dead || !(level() instanceof ServerLevel level)) return;
        // Again, because the game asks for no loot at all when creatures drop none in this world.
        end(level, source);
        for (UUID id : fighters) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            // The one who struck last has it from the game already.
            if (player != null && player != source.getEntity()) CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player, this, source);
        }
    }

    /** Its helpers crumble, the floor returns, and the fight is won. Only the first call does anything. Returns whether the shares wait in chests. */
    private boolean end(ServerLevel level, DamageSource source) {
        if (ended) return won;
        ended = true;
        hands(level).forEach(hand -> hand.crumble(level));
        mend(level);
        heat = -1;
        entityData.set(DATA_HEAT, 0);
        showValves(level);
        return won = arena != null && Crucible.won(level, this, id -> share(level, source, level.getPlayerByUUID(id)));
    }

    /** One share for each player who took part. In the Crucible it waits in a chest; elsewhere nobody else can pick it up. */
    @Override
    protected void dropFromLootTable(DamageSource source, boolean hitByPlayer) {
        ServerLevel level = (ServerLevel) level();
        if (end(level, source)) return;
        if (fighters.isEmpty()) {
            for (ItemStack stack : share(level, source, null)) spawnAtLocation(stack);
            return;
        }
        for (UUID id : fighters) {
            Player player = level.getPlayerByUUID(id);
            if (player == null || player.distanceToSqr(this) > LOOT_RANGE * LOOT_RANGE) continue;
            for (ItemStack stack : share(level, source, player)) {
                ItemEntity item = spawnAtLocation(stack, 0.5f);
                if (item == null) continue;
                item.setTarget(id);
                item.setExtendedLifetime();
            }
        }
    }

    private List<ItemStack> share(ServerLevel level, DamageSource source, @Nullable Player player) {
        LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, this).withParameter(LootContextParams.ORIGIN, position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source).withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
        if (player != null) params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player).withLuck(player.getLuck());
        return level.getServer().reloadableRegistries().getLootTable(getLootTable()).getRandomItems(params.create(LootContextParamSets.ENTITY));
    }

    @Override
    protected void tickDeath() {
        deathTime++;
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        if (deathTime % 4 == 0) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CALCITE.defaultBlockState()), getX(), getY() + 5, getZ(), 40, 1.8, 2.5, 1.8, 0.2);
        if (deathTime < DEATH_TICKS) return;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 5, getZ(), 200, 1, 2, 1, 0.4);
        level.broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    // ---- Harm ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            boolean before = mayDie;
            mayDie = true;
            try {
                return super.hurt(source, amount);
            } finally {
                mayDie = before;
            }
        }
        ServerPlayer player = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (isOutOfReach(source)) {
            refuse(player, "unfinished_too_far", Math.round(REACH));
            return false;
        }
        if (isClosed() && source.getEntity() != null) {
            if (attack() != Attack.RISE) refuse(player, "unfinished_closed");
            return false;
        }
        Essence essence = essence(), with = essence == null ? null : strikesWith(source);
        if (with != null && with == essence) {
            feed(amount);
            return false;
        }
        if (with != null && with == opposite(essence)) amount *= OPPOSITE;
        boolean before = harmed;
        harmed = true;
        try {
            if (!super.hurt(source, amount * MobScaling.damageTaken(this))) return false;
        } finally {
            harmed = before;
        }
        joined(source.getEntity());
        return true;
    }

    private void refuse(@Nullable ServerPlayer player, String key, Object... args) {
        if (invulnerableTime > 10) return;
        invulnerableTime = 20;
        playSound(FinaleSounds.BLOCKED.get(), 1, 1);
        if (level() instanceof ServerLevel level) level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 4.5, getZ(), 12, 1.5, 1, 1.5, 0.01);
        if (player != null) player.displayClientMessage(RitualEffects.message(key, args), true);
    }

    /** Heals from the essence that it has taken up, but not back into an earlier part of the fight, and no faster than it can be hurt. */
    private void feed(float amount) {
        if (invulnerableTime > 10) return;
        invulnerableTime = 20;
        setHealth(Math.min(getMaxHealth() * SECOND, getHealth() + amount * FED * MobScaling.damageTaken(this)));
        playSound(FinaleSounds.FEED.get(), 2, 1);
        if (level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + 4.5, getZ(), 15, 1.8, 1.5, 1.8, 0);
            if (essence() != null) tell(level, "unfinished_fed", name(essence()));
        }
    }

    /** One huge blow ends the part of the fight that it falls in, but not more. What finishes creatures off without any harm does nothing before the last part. */
    @Override
    public void setHealth(float health) {
        if (isAddedToLevel() && !level().isClientSide && !mayDie) {
            if (harmed && phase() < 4) health = Math.max(health, getMaxHealth() * switch (phase()) { case 1 -> SECOND; case 2 -> THIRD; default -> LAST; });
            else if (health <= 0 && (phase() < 4 || isClosed())) return;
        }
        super.setHealth(health);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return isClosed() || source.getEntity() == this || source.getEntity() instanceof UnfinishedHand || source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL)
                || source.is(DamageTypeTags.IS_DROWNING) || isOutOfReach(source);
    }

    /**
     * Whether nobody whom it could hit answers for this harm. Players must be near themselves, also when their pets fight
     * for them, and in the Crucible they must belong to the fight. Anything else counts only while some player who can fight is near.
     */
    boolean isOutOfReach(DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return false;
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet && pet.getOwner() != null) by = pet.getOwner();
        if (by != null && (by.level() != level || distanceToSqr(by) > REACH * REACH)) return true;
        if (by instanceof ServerPlayer player && !player.isCreative() && arena != null) {
            Fight fight = Crucible.at(level, position());
            if (fight != null && getUUID().equals(fight.boss()) && !fight.has(player.getUUID())) return true;
        }
        return (!(by instanceof Player) || by instanceof FakePlayer) && fightersNear(level).isEmpty();
    }

    // ---- Held in its place ----

    @Override public void travel(Vec3 input) {}
    @Override public void move(MoverType type, Vec3 motion) {}
    @Override public void push(double x, double y, double z) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public boolean canBeCollidedWith() { return isAlive(); }
    @Override protected void doPush(Entity entity) {}
    @Override public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {}
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL && super.canBeAffected(effect); }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canBeLeashed() { return false; }

    // ---- Client ----

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide || !isAlive()) return;
        Essence essence = essence();
        DustParticleOptions dust = essence == null ? LIGHT : new DustParticleOptions(Vec3.fromRGB24(essence.color).toVector3f(), 1.6f);
        for (int i = 0; i < (essence == null ? 1 : 5); i++) level().addParticle(dust, getRandomX(0.8), getY() + 2 + random.nextDouble() * 6, getRandomZ(0.8), 0, 0, 0);
        if (random.nextFloat() < heat()) level().addParticle(ParticleTypes.LAVA, getRandomX(0.4), getY() + 4.5, getRandomZ(0.4), 0, 0, 0);
        if (attack() == Attack.RISE && attackAge(0) < Attack.RISE.windup) for (int i = 0; i < 8; i++) {
            Vec3 from = position().add(Vec3.directionFromRotation(random.nextFloat() * -60, random.nextFloat() * 360).scale(9)), way = position().add(0, 4.5, 0).subtract(from).scale(0.07);
            level().addParticle(ParticleTypes.END_ROD, from.x, from.y, from.z, way.x, way.y, way.z);
        }
    }

    /** Beams and rings reach far, and so does the halo. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return attack() == Attack.BEAM || attack() == Attack.PULSE || attack() == Attack.BLAST ? getBoundingBox().inflate(BEAM_LENGTH, 2, BEAM_LENGTH) : getBoundingBox().inflate(3, 3, 3);
    }

    // ---- Boss bar, sounds and saving ----

    private void showBar(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) <= REACH * REACH) bossBar.addPlayer(player);
            else bossBar.removePlayer(player);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossBar.removePlayer(player);
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        bossBar.setName(getDisplayName());
    }

    @Override protected SoundEvent getAmbientSound() { return FinaleSounds.AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return FinaleSounds.HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return FinaleSounds.DEATH.get(); }
    @Override protected float getSoundVolume() { return 3; }
    @Override public float getVoicePitch() { return 0.9f + random.nextFloat() * 0.2f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
        tag.putInt("Essence", entityData.get(DATA_ESSENCE));
        tag.putInt("EssenceTicks", essenceTicks);
        tag.putInt("Heat", heat);
        tag.putInt("HeatPause", heatPause);
        tag.putBoolean("Overloaded", overloaded);
        int valves = 0;
        for (int i = 0; i < opened.length; i++) if (opened[i]) valves |= 1 << i;
        tag.putInt("Valves", valves);
        tag.putInt("Broken", broken);
        tag.putInt("BrokenTicks", brokenTicks);
        tag.putBoolean("FloorFallen", fallen);
        tag.putInt("CollapsePause", collapsePause);
        tag.putLong("LastFought", lastFought);
        if (attack() == Attack.OPEN || attack() == Attack.STUNNED) {
            tag.putInt("Limp", attack().ordinal());
            tag.putInt("LimpTicks", tickCount - attackStart);
        }
        if (arena != null) tag.put("Arena", NbtUtils.writeBlockPos(arena));
        for (int i = 0; i < hands.length; i++) if (hands[i] != null) tag.putUUID("Hand" + i, hands[i]);
        ListTag players = new ListTag();
        for (UUID id : fighters) players.add(NbtUtils.createUUID(id));
        tag.put("Fighters", players);
    }

    /** An attack that was under way is not saved: whoever comes back gets a moment first. Only the time that it stays open goes on. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_ESSENCE, tag.contains("Essence") ? tag.getInt("Essence") : -1);
        essenceTicks = tag.getInt("EssenceTicks");
        heat = tag.contains("Heat") ? Math.min(tag.getInt("Heat"), HEAT_TICKS - 2 * Attack.BLAST.windup) : -1;
        entityData.set(DATA_HEAT, Mth.clamp(heat * 100 / HEAT_TICKS, 0, 100));
        heatPause = tag.getInt("HeatPause");
        overloaded = tag.getBoolean("Overloaded");
        for (int i = 0; i < opened.length; i++) opened[i] = (tag.getInt("Valves") >> i & 1) != 0;
        broken = tag.getInt("Broken");
        brokenTicks = tag.getInt("BrokenTicks");
        fallen = tag.getBoolean("FloorFallen");
        if (tag.contains("CollapsePause")) collapsePause = tag.getInt("CollapsePause");
        lastFought = tag.contains("LastFought") ? tag.getLong("LastFought") : -1;
        arena = NbtUtils.readBlockPos(tag, "Arena").orElse(null);
        for (int i = 0; i < hands.length; i++) hands[i] = tag.hasUUID("Hand" + i) ? tag.getUUID("Hand" + i) : null;
        fighters.clear();
        for (Tag id : tag.getList("Fighters", Tag.TAG_INT_ARRAY)) fighters.add(NbtUtils.loadUUID(id));
        if (tag.contains("Limp")) {
            entityData.set(DATA_ATTACK, Mth.clamp(tag.getInt("Limp"), 0, Attack.values().length - 1));
            attackStart = tickCount - tag.getInt("LimpTicks");
        }
        setPhase(Mth.clamp(tag.getInt("Phase"), 1, 4));
        bossBar.setName(getDisplayName());
    }
}
