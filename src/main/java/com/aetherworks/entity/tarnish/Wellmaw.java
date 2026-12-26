package com.aetherworks.entity.tarnish;

import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.MobScaling;
import com.aetherworks.ritual.RitualEffects;
import com.aetherworks.tarnish.world.LastWell;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PowerableMob;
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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The boss of the Tarnish: a mouth that grew round a node, rooted to the {@link WellSealBlock} it came out of.
 * <p>
 * Roots (above 66% health): lines of roots, a ring to jump over, and rustlings. Shield (above 33%): {@link WellAnchor}s
 * round the wall keep all harm off until each of them is broken. Hunger: it pulls everyone in who does not stand behind
 * something, and bites. It cannot move and never changes a block. Every attack is announced for at least 14 ticks.
 * <p>
 * No place is safe from it: whoever it takes harm from is within {@link #REACH}, and whoever stands there where the roots
 * do not come, on a pillar, in a pit or down a passage, is sought out by {@link Attack#SEEK}, which nothing can block.
 */
public class Wellmaw extends Monster implements PowerableMob {
    /** Wind-up is the warning before an attack lands; recovery is what follows until the next one can begin. Both are in ticks. */
    public enum Attack {
        NONE(0, 0), EMERGE(60, 20), ROOTS(16, 16), RING(20, 38), CALL(20, 10), BOLTS(18, 26), PULL(18, 74), BITE(14, 14), STUNNED(1, 100), SEEK(22, 12);

        public final int windup, recovery;

        Attack(int windup, int recovery) {
            this.windup = windup;
            this.recovery = recovery;
        }
    }

    public static final double HEALTH = 600, DAMAGE = 12;
    /** Damage of each attack before the settings are applied, in the same measure as {@link #DAMAGE}. */
    public static final float ROOT_DAMAGE = 10, RING_DAMAGE = 8, BOLT_DAMAGE = 6, BITE_DAMAGE = 16;
    /** Share of its health at which the second and the third part of the fight begin. */
    public static final float SECOND = 0.66f, THIRD = 0.33f;
    /** Harm from further away than this is ignored, see {@link #isOutOfReach}. Everyone closer can be hit. */
    public static final double REACH = 32;
    /** With nobody this close for {@link #RESET_TICKS}, it goes back to sleep. */
    public static final double ARENA_RADIUS = 40;
    public static final int RESET_TICKS = 400;
    public static final int ANCHORS = 4, ANCHOR_RETURN = 500;
    public static final int CALLED = 3, MAX_CALLED = 6;
    public static final int PULL_TICKS = 60, PULL_PAUSE = 240;
    public static final int TAINT_PER_SECOND = 5, MAX_TAINT = 200;
    public static final int DEATH_TICKS = 70;
    /** Reach of the root lines, and half their width. */
    public static final double ROOT_LENGTH = 18, ROOT_WIDTH = 1.1;
    public static final double RING_START = 2.5, RING_END = 17.5, RING_SPEED = 0.5;
    /** Degrees between two lines of roots. */
    public static final float ROOT_SPREAD = 32;
    /** Half the width of the place where roots break out under somebody. */
    public static final double SEEK_RADIUS = 1.6;
    /** How far above and below its own feet the lines of roots hit, and how much nearer than that somebody must be to count as within their reach. */
    private static final double ROOT_HEIGHT = 2.2, ROOT_DEPTH = 4, ROOT_MARGIN = 1;
    /** The same for roots that seek somebody, from the place where they come up. Neither a jump nor a lift helps. */
    private static final double SEEK_HEIGHT = 4, SEEK_DEPTH = 2;
    private static final int SEEK_COOLDOWN = 10;
    private static final double RING_HEIGHT = 0.45, BITE_REACH = 2.4, PULL_RANGE = 24, PULL_FORCE = 0.08, PULL_SPEED = 0.35;
    private static final double ANCHOR_DISTANCE = 15, ANCHOR_HEIGHT = 1.4;
    private static final int CALL_PAUSE = 500, BOLTS_IN_CIRCLE = 12, VOLLEYS = 3, VOLLEY_GAP = 8;
    /** Ticks after which an anchor that is neither broken nor there is made again. */
    private static final int ANCHOR_LOST = 100;
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(0.78f, 0.32f, 1f), 1.3f);
    private static final int LOOT_RANGE = 48;
    private static final float ROUNDING = 0.001f;

    private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(Wellmaw.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(Wellmaw.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED = SynchedEntityData.defineId(Wellmaw.class, EntityDataSerializers.BOOLEAN);
    /** Direction of the middle line of roots. */
    private static final EntityDataAccessor<Float> DATA_AIM = SynchedEntityData.defineId(Wellmaw.class, EntityDataSerializers.FLOAT);
    /** Where the seeking roots come up, seen from its feet. */
    private static final EntityDataAccessor<Vector3f> DATA_SPOT = SynchedEntityData.defineId(Wellmaw.class, EntityDataSerializers.VECTOR3);

    /** One of the places round the wall that an anchor holds. */
    private static final class Slot {
        Vec3 at = Vec3.ZERO;
        boolean broken = true;
        @Nullable UUID anchor;
        int missing;
    }

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_6);
    /** Value of tickCount when the current attack began. Kept on both sides, so the model can follow the attack. */
    private int attackStart;
    private int cooldown = 40, callPause, pullPause;
    private final Set<UUID> struck = new HashSet<>();
    private final List<Slot> slots = new ArrayList<>();
    /** Ticks until broken anchors return, or -1 when none are due. */
    private int anchorTimer = -1;
    private boolean anchorsReturned;
    /** Players who dealt or took harm. Each gets a share. */
    private final Set<UUID> fighters = new LinkedHashSet<>();
    @Nullable private BlockPos seal;
    @Nullable private BoundingBox arena;
    /** What it has added to the corruption so far, before and after the settings. */
    private float fed, tainted;
    /** Game time when a player who could fight was last near, or -1 before the first check. */
    private long lastFought = -1;
    /** While it takes harm, and while something kills it that nothing withstands, such as the command. */
    private boolean harmed, mayDie;

    public Wellmaw(EntityType<? extends Wellmaw> type, Level level) {
        super(type, level);
        xpReward = 300;
        setNoGravity(true);
        lookControl = new LookControl(this) {
            @Override public void tick() {}
        };
        for (int i = 0; i < ANCHORS; i++) slots.add(new Slot());
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, DAMAGE).add(Attributes.ARMOR, 8)
                .add(Attributes.ARMOR_TOUGHNESS, 4).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.FOLLOW_RANGE, ARENA_RADIUS).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    /** Lets it break out of its seal. */
    public static Wellmaw rise(ServerLevel level, BlockPos seal) {
        Wellmaw boss = new Wellmaw(TarnishMobContent.WELLMAW.get(), level);
        boss.moveTo(seal.getX() + 0.5, seal.getY(), seal.getZ() + 0.5, 0, 0);
        boss.seal = seal.immutable();
        level.addFreshEntity(boss);
        boss.begin(Attack.EMERGE);
        // Whoever stands on the well is thrown clear of it.
        for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(0.5), e -> e != boss && !e.isSpectator())) {
            Vec3 away = near.position().subtract(boss.position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : away.normalize();
            near.setDeltaMovement(away.x * 0.9, 0.4, away.z * 0.9);
            near.hurtMarked = true;
        }
        return boss;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            /** The stump stays as it grew; only the mouth turns. */
            @Override
            public void clientTick() {
                yBodyRot = yBodyRotO = 0;
            }
        };
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK, 0);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_SHIELDED, false);
        builder.define(DATA_AIM, 0f);
        builder.define(DATA_SPOT, new Vector3f());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ATTACK.equals(key)) attackStart = tickCount;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        if (!(level() instanceof ServerLevel level)) return;
        MobScaling.applyBoss(this, HEALTH, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE, fightersNear(level, ARENA_RADIUS).size());
        if (seal != null && arena == null) {
            arena = LastWell.arena(level, seal);
            if (arena == null) arena = new BoundingBox(seal).inflatedBy(LastWell.RADIUS + 3, LastWell.HEIGHT / 2, LastWell.RADIUS + 3).moved(0, LastWell.HEIGHT / 2 - 2, 0);
        }
        WellGuard.add(this);
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) WellGuard.remove(this);
    }

    /** Everything that nobody can change while it lives, or null when it did not come out of a seal. */
    @Nullable
    public BoundingBox arena() {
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

    /** True while an anchor stands. The renderer uses this too. */
    @Override
    public boolean isPowered() {
        return entityData.get(DATA_SHIELDED);
    }

    /** How many lines of roots it sends out at a time. */
    public int rootLines() {
        return phase() == 1 ? 1 : 3;
    }

    /** Direction in degrees of one of the lines. */
    public float rootAngle(int line) {
        return entityData.get(DATA_AIM) + (line - (rootLines() - 1) / 2f) * ROOT_SPREAD;
    }

    /** The place where the seeking roots come up, seen from its feet. */
    public Vec3 seekSpot() {
        return new Vec3(entityData.get(DATA_SPOT));
    }

    /** How far the ring has come, or below 0 while there is none. */
    public static double ringRadius(float age) {
        double radius = RING_START + (age - Attack.RING.windup) * RING_SPEED;
        return age < Attack.RING.windup || radius > RING_END ? -1 : radius;
    }

    // ---- Fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0) {
            if (level.getDifficulty() == Difficulty.PEACEFUL || abandoned(level)) {
                reset(level);
                return;
            }
            if (seal != null && level.getBlockEntity(seal) instanceof WellSealBlockEntity block) block.adopt(this);
            showBar(level);
            if (phase() == 3) taint(level);
        }
        tickAnchors(level);
        updatePhase(level);
        if (callPause > 0) callPause--;
        if (pullPause > 0) pullPause--;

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
        face(target, 5);
        if (cooldown <= 0) chooseAttack(level);
    }

    private boolean canFight(LivingEntity e) {
        return e.isAlive() && e.level() == level() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e) && distanceToSqr(e) <= REACH * REACH;
    }

    private List<ServerPlayer> fightersNear(ServerLevel level, double range) {
        return level.getPlayers(p -> p.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(p) && distanceToSqr(p) <= range * range);
    }

    /** Somebody else each time, so that everyone has to keep moving. Creatures that attacked it count when no player is there. */
    @Nullable
    private LivingEntity pickTarget(ServerLevel level) {
        List<ServerPlayer> near = fightersNear(level, REACH);
        // Whoever walks past on the land above has nothing to do with this.
        near.removeIf(p -> arena != null && !arena.inflatedBy(2).isInside(p.blockPosition()) && !fighters.contains(p.getUUID()));
        LivingEntity target = near.isEmpty() ? getLastHurtByMob() : near.get(random.nextInt(near.size()));
        setTarget(target != null && canFight(target) && canHurt(target) ? target : null);
        return getTarget();
    }

    private void updatePhase(ServerLevel level) {
        if (isPowered() || phase() == 3 || attack() == Attack.EMERGE) return;
        float ratio = getHealth() / getMaxHealth();
        // One step at a time, so the second part cannot be skipped.
        if (phase() == 1 && ratio <= SECOND + ROUNDING) {
            setPhase(2);
            anchorTimer = -1;
            anchorsReturned = false;
            for (int i = 0; i < ANCHORS; i++) raise(level, i, true);
            setShielded(true);
            sound(TarnishSounds.WELLMAW_SHIELD.get(), 3f, 1f);
            begin(Attack.RING);
        } else if (phase() == 2 && ratio <= THIRD + ROUNDING) {
            setPhase(3);
            pullPause = 0;
            sound(TarnishSounds.WELLMAW_ROAR.get(), 4f, 0.7f);
            begin(Attack.PULL);
        }
    }

    private void setPhase(int phase) {
        entityData.set(DATA_PHASE, phase);
        bossBar.setColor(phase == 3 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE);
    }

    private void setShielded(boolean shielded) {
        entityData.set(DATA_SHIELDED, shielded);
        bossBar.setDarkenScreen(shielded);
    }

    private void chooseAttack(ServerLevel level) {
        LivingEntity target = pickTarget(level);
        if (target == null) return;
        boolean close = level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BITE_REACH, 0, BITE_REACH), this::canHurt).contains(target);
        int roll = random.nextInt(10);
        if (phase() == 1 && callPause <= 0 && getHealth() < getMaxHealth() * 0.95f) begin(Attack.CALL);
        else if (phase() == 3 && pullPause <= 0) begin(Attack.PULL);
        else if (!isInReachOfRoots(target)) begin(Attack.SEEK);
        else if (close && roll < 5) begin(phase() == 1 ? Attack.RING : Attack.BITE);
        else if (phase() >= 2 && roll < 7 && roll > 3) begin(Attack.BOLTS);
        else if (roll < 3) begin(Attack.RING);
        else begin(Attack.ROOTS);
    }

    /** Starts an attack at once. */
    public void begin(Attack attack) {
        LivingEntity target = getTarget();
        if (attack == Attack.ROOTS && target != null) {
            entityData.set(DATA_AIM, angleTo(target));
            setYHeadRot(angleTo(target));
        }
        if (attack == Attack.SEEK && target != null) {
            entityData.set(DATA_SPOT, target.position().subtract(position()).toVector3f());
            // Heard where it will strike, even if the boss itself is out of sight.
            level().playSound(null, target.getX(), target.getY(), target.getZ(), TarnishSounds.WELLMAW_ROOTS.get(), getSoundSource(), 1.5f, 1.3f);
        }
        if (attack == Attack.PULL) pullPause = PULL_PAUSE;
        if (attack == Attack.CALL) callPause = CALL_PAUSE;
        struck.clear();
        // Sent even when it is the same attack again, or players would see only the rest of the first.
        entityData.set(DATA_ATTACK, attack.ordinal(), true);
        attackStart = tickCount;
        switch (attack) {
            case EMERGE -> sound(TarnishSounds.WELLMAW_EMERGE.get(), 4f, 1f);
            case ROOTS -> sound(TarnishSounds.WELLMAW_ROOTS.get(), 2f, 0.8f);
            case RING -> sound(TarnishSounds.WELLMAW_ROOTS.get(), 2.5f, 0.55f);
            case SEEK -> sound(TarnishSounds.WELLMAW_ROOTS.get(), 2f, 1.1f);
            case CALL -> sound(TarnishSounds.WELLMAW_CALL.get(), 2.5f, 1f);
            case BOLTS -> sound(TarnishSounds.WELLMAW_BOLTS.get(), 2.5f, 0.7f);
            case PULL -> sound(TarnishSounds.WELLMAW_PULL.get(), 4f, 1f);
            case BITE -> sound(TarnishSounds.WELLMAW_ROAR.get(), 2.5f, 1.3f);
            case STUNNED -> sound(TarnishSounds.WELLMAW_STUNNED.get(), 3f, 1f);
            case NONE -> {}
        }
    }

    private void continueAttack(ServerLevel level, @Nullable LivingEntity target) {
        Attack attack = attack();
        int age = tickCount - attackStart, since = age - attack.windup;
        switch (attack) {
            case EMERGE -> {
                if (age % 4 == 0) crumbs(level, position(), 2.5, 20);
                if (since == 0) sound(TarnishSounds.WELLMAW_ROAR.get(), 4f, 0.8f);
            }
            case ROOTS -> {
                if (since == 0) strikeRoots(level);
            }
            case SEEK -> {
                if (since == 0) strikeSpot(level);
            }
            case RING -> {
                if (since == 0) sound(TarnishSounds.WELLMAW_SLAM.get(), 3f, 0.8f);
                double radius = ringRadius(age);
                if (radius >= 0) sweepRing(level, radius);
            }
            case CALL -> {
                if (since == 0) callRustlings(level);
            }
            case BOLTS -> {
                if (target != null) face(target, 4);
                if (since >= 0 && since % VOLLEY_GAP == 0 && since / VOLLEY_GAP < VOLLEYS) fireCircle(level, since / VOLLEY_GAP);
            }
            case PULL -> {
                if (target != null && since < PULL_TICKS) face(target, 3);
                if (since >= 0 && since < PULL_TICKS)
                    for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(PULL_RANGE, 2, PULL_RANGE), this::canHurt)) {
                        // Players move themselves, on their own side.
                        if (!(victim instanceof Player)) pull(victim);
                    }
                if (since == PULL_TICKS) bite(level, 0);
            }
            case BITE -> {
                // The direction locks before the bite, so stepping aside works.
                if (target != null && since < -5) face(target, 12);
                if (since == 0) bite(level, 0.35);
            }
            case STUNNED, NONE -> {}
        }
        if (since < attack.recovery) return;
        entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        cooldown = attack == Attack.SEEK ? SEEK_COOLDOWN : switch (phase()) { case 1 -> 28; case 2 -> 30; default -> 16; };
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        playSound(sound, volume, pitch);
    }

    private float angleTo(Entity target) {
        return (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
    }

    private void face(Entity target, float speed) {
        setYHeadRot(Mth.approachDegrees(getYHeadRot(), angleTo(target), speed));
        double flat = Math.sqrt(Math.pow(target.getX() - getX(), 2) + Math.pow(target.getZ() - getZ(), 2));
        setXRot(Mth.approachDegrees(getXRot(), Mth.clamp((float) (-Mth.atan2(target.getEyeY() - getEyeY(), flat) * Mth.RAD_TO_DEG), -30, 30), speed));
    }

    boolean canHurt(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof ArmorStand) && !e.getType().is(EntityContent.CORRUPTED) && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(e);
    }

    /** What an attack does in this world. */
    float damage(float base) {
        return (float) (base * getAttributeValue(Attributes.ATTACK_DAMAGE) / DAMAGE);
    }

    private boolean hit(LivingEntity victim, float base) {
        if (!victim.hurt(damageSources().mobAttack(this), damage(base))) return false;
        joined(victim);
        return true;
    }

    /** Remembers a player who takes part. */
    public void joined(@Nullable Entity entity) {
        if (!(entity instanceof ServerPlayer player) || player instanceof FakePlayer || player.isSpectator()) return;
        // Or it would heal at once from whoever fights it in creative mode.
        lastFought = level().getGameTime();
        if (!fighters.add(player.getUUID())) return;
        // Those who waited outside until it had risen count as well.
        if (isAlive()) MobScaling.growBoss(this, HEALTH, Knob.BOSS_HEALTH, fighters.size());
    }

    // ---- Attacks ----

    private void strikeRoots(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(ROOT_LENGTH, 0, ROOT_LENGTH).expandTowards(0, -ROOT_DEPTH, 0), this::canHurt)) {
            if (victim.getY() - getY() > ROOT_HEIGHT) continue;
            for (int line = 0; line < rootLines(); line++) {
                if (!isInLine(victim, rootAngle(line))) continue;
                if (hit(victim, ROOT_DAMAGE)) {
                    victim.push(0, 0.45, 0);
                    victim.hurtMarked = true;
                }
                break;
            }
        }
        sound(TarnishSounds.WELLMAW_SLAM.get(), 2f, 1.3f);
    }

    private boolean isInLine(LivingEntity victim, float angle) {
        Vec3 way = Vec3.directionFromRotation(0, angle);
        double x = victim.getX() - getX(), z = victim.getZ() - getZ(), along = x * way.x + z * way.z, across = Math.abs(x * way.z - z * way.x);
        return along > 0 && along <= ROOT_LENGTH && across <= ROOT_WIDTH + victim.getBbWidth() / 2;
    }

    /** Whether a line of roots can hit this creature where it is. If not, only {@link Attack#SEEK} is sure to find it. */
    public boolean isInReachOfRoots(LivingEntity e) {
        double x = e.getX() - getX(), z = e.getZ() - getZ(), far = ROOT_LENGTH - ROOT_MARGIN;
        return x * x + z * z <= far * far && e.getY() - getY() <= ROOT_HEIGHT - ROOT_MARGIN && e.getBoundingBox().maxY - getY() >= ROOT_MARGIN - ROOT_DEPTH;
    }

    /** Roots break out where somebody stood when the warning began. Neither walls nor height keep them off; a few steps do. */
    private void strikeSpot(ServerLevel level) {
        Vec3 spot = position().add(seekSpot());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(SEEK_RADIUS, 0, SEEK_RADIUS).expandTowards(0, SEEK_HEIGHT, 0).expandTowards(0, -SEEK_DEPTH, 0), this::canHurt)) {
            double x = victim.getX() - spot.x, z = victim.getZ() - spot.z;
            if (x * x + z * z > SEEK_RADIUS * SEEK_RADIUS || !hit(victim, ROOT_DAMAGE)) continue;
            victim.push(0, 0.45, 0);
            victim.hurtMarked = true;
        }
        level.sendParticles(LIGHT, spot.x, spot.y + 0.5, spot.z, 30, SEEK_RADIUS / 2, 0.6, SEEK_RADIUS / 2, 0);
        level.playSound(null, spot.x, spot.y, spot.z, TarnishSounds.WELLMAW_SLAM.get(), getSoundSource(), 1.5f, 1.4f);
    }

    /** Hits whoever has their feet on the floor where the ring passes. Each is hit once at most. */
    private void sweepRing(ServerLevel level, double radius) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(RING_END, 0, RING_END), this::canHurt)) {
            double x = victim.getX() - getX(), z = victim.getZ() - getZ(), distance = Math.sqrt(x * x + z * z);
            if (Math.abs(distance - radius) > 0.75 || victim.getY() - getY() > RING_HEIGHT || struck.contains(victim.getUUID())) continue;
            struck.add(victim.getUUID());
            if (hit(victim, RING_DAMAGE)) victim.knockback(0.6, -x, -z);
        }
    }

    private void fireCircle(ServerLevel level, int volley) {
        float damage = damage(BOLT_DAMAGE);
        for (int i = 0; i < BOLTS_IN_CIRCLE; i++) {
            Vec3 way = Vec3.directionFromRotation(0, getYHeadRot() + (i + volley / (float) VOLLEYS) * 360f / BOLTS_IN_CIRCLE);
            TarnBolt bolt = new TarnBolt(level, this, damage);
            Vec3 from = position().add(way.scale(getBbWidth() / 2 + 0.4)).add(0, 0.9, 0);
            bolt.setPos(from);
            bolt.shoot(way.x, 0, way.z, 0.55f, 0);
            level.addFreshEntity(bolt);
        }
        sound(TarnishSounds.WELLMAW_BOLTS.get(), 2f, 1.4f);
    }

    /** Living rustlings that belong to this boss. */
    public List<Rustling> called(ServerLevel level) {
        return level.getEntitiesOfClass(Rustling.class, getBoundingBox().inflate(ARENA_RADIUS), r -> r.isAlive() && r.wasSummonedBy(this));
    }

    /** Calls a few rustlings, and more when several players fight. Returns how many came. */
    public int callRustlings(ServerLevel level) {
        int count = Math.min(CALLED + Math.max(0, fightersNear(level, REACH).size() - 1), MAX_CALLED - called(level).size());
        for (int i = 0; i < count; i++) {
            Vec3 spot = freeSpot(level);
            if (spot == null) return i;
            Rustling rustling = new Rustling(TarnishMobContent.RUSTLING.get(), level);
            rustling.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
            rustling.setSummoner(this);
            rustling.setTarget(getTarget());
            level.addFreshEntity(rustling);
            crumbs(level, spot, 0.3, 12);
        }
        return Math.max(0, count);
    }

    /** A place on the floor near by with room for a rustling. */
    @Nullable
    private Vec3 freeSpot(ServerLevel level) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble() * Mth.TWO_PI, radius = 3.5 + random.nextDouble() * 5;
            BlockPos feet = BlockPos.containing(getX() + Math.cos(angle) * radius, getY(), getZ() + Math.sin(angle) * radius);
            if (level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4) == null || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
            AABB box = TarnishMobContent.RUSTLING.get().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(feet));
            if (level.noCollision(box) && !level.containsAnyLiquid(box)) return Vec3.atBottomCenterOf(feet);
        }
        return null;
    }

    private void crumbs(ServerLevel level, Vec3 at, double wide, int count) {
        BlockState floor = level.getBlockState(BlockPos.containing(at).below());
        if (!floor.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), at.x, at.y + 0.2, at.z, count, wide, 0.3, wide, 0.1);
    }

    private Vec3 mouth() {
        return new Vec3(getX(), getEyeY(), getZ());
    }

    /** Whether the pull reaches this creature. A wall or a pillar in between keeps it off. */
    public boolean isDrawn(Entity victim) {
        if (distanceToSqr(victim) > PULL_RANGE * PULL_RANGE) return false;
        return level().clip(new ClipContext(victim.getEyePosition(), mouth(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS
                || level().clip(new ClipContext(victim.position().add(0, 0.2, 0), mouth(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** One tick of the pull. It never gets faster than one can run. */
    void pull(Entity victim) {
        if (!isDrawn(victim)) return;
        Vec3 way = position().subtract(victim.position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1) return;
        way = way.normalize();
        Vec3 motion = victim.getDeltaMovement();
        double more = Math.min(PULL_FORCE, PULL_SPEED - motion.dot(way));
        if (more > 0) victim.setDeltaMovement(motion.add(way.scale(more)));
    }

    /** Hits everyone close in front of the mouth. A smaller number for the edge means a wider bite. */
    private void bite(ServerLevel level, double edge) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYHeadRot());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(BITE_REACH, 0, BITE_REACH), this::canHurt)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() > 1 && to.normalize().dot(ahead) < edge) continue;
            if (hit(victim, BITE_DAMAGE)) victim.knockback(1.4, -to.x, -to.z);
        }
        sound(TarnishSounds.WELLMAW_BITE.get(), 3f, 0.8f);
    }

    // ---- Shield ----

    /** Those that stand now. */
    public List<WellAnchor> anchors(ServerLevel level) {
        List<WellAnchor> standing = new ArrayList<>();
        for (Slot slot : slots) if (!slot.broken && slot.anchor != null && level.getEntity(slot.anchor) instanceof WellAnchor anchor) standing.add(anchor);
        return standing;
    }

    public int anchorsLeft() {
        return (int) slots.stream().filter(s -> !s.broken).count();
    }

    /** The place of an anchor: by the wall if there is room, or as far out as there is. */
    private Vec3 anchorSpot(ServerLevel level, int slot) {
        Vec3 way = Vec3.directionFromRotation(0, slot * 360f / ANCHORS), best = position().add(way.scale(3.5)).add(0, ANCHOR_HEIGHT, 0);
        for (double out = 3.5; out <= ANCHOR_DISTANCE; out += 0.5) {
            Vec3 at = position().add(way.scale(out)).add(0, ANCHOR_HEIGHT, 0);
            if (level.getChunkSource().getChunkNow(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4) == null) break;
            if (level.noBlockCollision(this, TarnishMobContent.WELL_ANCHOR.get().getDimensions().makeBoundingBox(at).inflate(0.3))) best = at;
        }
        return best;
    }

    private void raise(ServerLevel level, int index, boolean choosePlace) {
        Slot slot = slots.get(index);
        if (choosePlace) slot.at = anchorSpot(level, index);
        WellAnchor anchor = new WellAnchor(TarnishMobContent.WELL_ANCHOR.get(), level);
        anchor.moveTo(slot.at.x, slot.at.y, slot.at.z, 0, 0);
        anchor.bind(this, index);
        slot.anchor = anchor.getUUID();
        slot.broken = false;
        slot.missing = 0;
        level.addFreshEntity(anchor);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, slot.at.x, slot.at.y + 1, slot.at.z, 40, 0.4, 0.8, 0.4, 0.05);
    }

    boolean holds(WellAnchor anchor) {
        Slot slot = anchor.slot() < 0 || anchor.slot() >= slots.size() ? null : slots.get(anchor.slot());
        return slot != null && !slot.broken && anchor.getUUID().equals(slot.anchor);
    }

    void anchorBroken(WellAnchor anchor) {
        if (!holds(anchor)) return;
        slots.get(anchor.slot()).broken = true;
        if (!anchorsReturned && anchorTimer < 0) anchorTimer = ANCHOR_RETURN;
        if (anchorsLeft() == 0) dropShield();
    }

    private void dropShield() {
        anchorTimer = -1;
        setShielded(false);
        begin(Attack.STUNNED);
    }

    private void tickAnchors(ServerLevel level) {
        if (!isPowered()) return;
        if (anchorsLeft() == 0) {
            dropShield();
            return;
        }
        if (anchorTimer > 0 && --anchorTimer == 0) {
            anchorTimer = -1;
            anchorsReturned = true;
            for (int i = 0; i < slots.size(); i++) if (slots.get(i).broken) raise(level, i, false);
            sound(TarnishSounds.WELLMAW_SHIELD.get(), 3f, 1.2f);
        }
        // One that something took away without breaking it would hold the shield for ever.
        for (int i = 0; i < slots.size(); i++) {
            Slot slot = slots.get(i);
            if (slot.broken) continue;
            boolean there = slot.anchor != null && level.getEntity(slot.anchor) instanceof WellAnchor anchor && anchor.isAlive();
            slot.missing = there || !level.isPositionEntityTicking(BlockPos.containing(slot.at)) ? 0 : slot.missing + 1;
            if (slot.missing > ANCHOR_LOST) raise(level, i, false);
        }
    }

    // ---- Hunger ----

    private void taint(ServerLevel level) {
        if (fed >= MAX_TAINT || !Corruption.enabled()) return;
        float before = Corruption.get(level, blockPosition());
        Corruption.add(level, blockPosition(), TAINT_PER_SECOND);
        fed += TAINT_PER_SECOND;
        tainted += Corruption.get(level, blockPosition()) - before;
    }

    /** When the fight is over, however it ended, the land gets back what it took. */
    private void cleanUp(ServerLevel level) {
        if (tainted > 0) Corruption.cleanse(level, blockPosition(), 0, tainted);
        fed = tainted = 0;
        called(level).forEach(Rustling::crumble);
        for (Slot slot : slots) {
            slot.broken = true;
            if (slot.anchor != null && level.getEntity(slot.anchor) instanceof WellAnchor anchor) anchor.discard();
        }
        setShielded(false);
        anchorTimer = -1;
        anchorsReturned = false;
    }

    // ---- Leaving the fight ----

    /** Counts up while no player who could fight is near. Players in creative mode count only while they strike it. */
    private boolean abandoned(ServerLevel level) {
        long now = level.getGameTime();
        if (lastFought < 0) lastFought = now;
        // Checked before the timer is renewed, so time spent unloaded counts too.
        boolean away = now - lastFought >= RESET_TICKS;
        if (!fightersNear(level, ARENA_RADIUS).isEmpty()) lastFought = now;
        return away && (seal != null || getHealth() < getMaxHealth() || phase() > 1);
    }

    /** Goes back into its seal and leaves the offering there. Without a seal it heals and starts over. */
    private void reset(ServerLevel level) {
        cleanUp(level);
        sound(TarnishSounds.WELLMAW_STUNNED.get(), 3f, 0.7f);
        if (seal != null && level.getBlockEntity(seal) instanceof WellSealBlockEntity block) {
            block.returned(this);
            discard();
            return;
        }
        setHealth(getMaxHealth());
        setPhase(1);
        entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        setTarget(null);
        fighters.clear();
        callPause = pullPause = 0;
        cooldown = 40;
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isDeadOrDying()) return;
        boolean wasDead = dead;
        super.die(source);
        if (wasDead || !dead || !(level() instanceof ServerLevel level)) return;
        cleanUp(level);
        if (seal != null && level.getBlockEntity(seal) instanceof WellSealBlockEntity block) block.defeated(this);
        for (UUID id : fighters) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            // The one who struck last has it from the game already.
            if (player != null && player != source.getEntity()) CriteriaTriggers.PLAYER_KILLED_ENTITY.trigger(player, this, source);
        }
    }

    /** One share for each player who took part. Nobody else can pick it up, and it waits in the seal for those who are not there. */
    @Override
    protected void dropFromLootTable(DamageSource source, boolean hitByPlayer) {
        ServerLevel level = (ServerLevel) level();
        if (fighters.isEmpty()) {
            for (ItemStack stack : share(level, source, null)) spawnAtLocation(stack);
            return;
        }
        WellSealBlockEntity block = seal != null && level.getBlockEntity(seal) instanceof WellSealBlockEntity b ? b : null;
        for (UUID id : fighters) {
            Player player = level.getPlayerByUUID(id);
            boolean near = player != null && player.isAlive() && player.distanceToSqr(this) <= LOOT_RANGE * LOOT_RANGE;
            List<ItemStack> share = share(level, source, player);
            if (!near && block != null) {
                block.keep(id, share);
                continue;
            }
            for (ItemStack stack : share) {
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
        if (deathTime % 5 == 0) crumbs(level, position(), 2.5, 25);
        if (deathTime < DEATH_TICKS) return;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 200, 1.5, 1, 1.5, 0.3);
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
        if (isOutOfReach(source)) {
            showOutOfReach(this, source);
            return false;
        }
        if (isPowered() && source.getEntity() != null) {
            playSound(TarnishSounds.WELLMAW_BLOCKED.get(), 1f, 1.2f);
        }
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

    /** One huge blow ends the part of the fight that it falls in, but not more. What finishes creatures off without any harm does nothing before the last part. */
    @Override
    public void setHealth(float health) {
        if (isAddedToLevel() && !level().isClientSide && !mayDie) {
            if (harmed && phase() < 3) health = Math.max(health, getMaxHealth() * (phase() == 1 ? SECOND : THIRD));
            else if (health <= 0 && (phase() < 3 || isPowered())) return;
        }
        super.setHealth(health);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return isPowered() || attack() == Attack.EMERGE || source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || isOutOfReach(source);
    }

    /**
     * Whether nobody whom it could hit answers for this harm. Players must be near themselves, also when their pets fight
     * for them. Anything else, such as a dispenser or a golem, counts only while some player who can fight is near.
     */
    boolean isOutOfReach(DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return false;
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet && pet.getOwner() != null) by = pet.getOwner();
        if (by != null && (by.level() != level || distanceToSqr(by) > REACH * REACH)) return true;
        return (!(by instanceof Player) || by instanceof FakePlayer) && fightersNear(level, REACH).isEmpty();
    }

    /** Shows that harm from out of reach does nothing to the boss or an anchor, and tells the player why. */
    static void showOutOfReach(LivingEntity struck, DamageSource source) {
        if (!(struck.level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.SMOKE, struck.getX(), struck.getY(0.6), struck.getZ(), 12, struck.getBbWidth() / 2, 0.4, struck.getBbWidth() / 2, 0.01);
        struck.playSound(TarnishSounds.WELLMAW_BLOCKED.get(), 1f, 0.7f);
        Entity by = source.getEntity() instanceof OwnableEntity pet && pet.getOwner() != null ? pet.getOwner() : source.getEntity();
        if (by instanceof ServerPlayer player) player.displayClientMessage(RitualEffects.message("well_too_far", Math.round(REACH)), true);
    }

    // ---- Rooted to the spot ----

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
        Attack attack = attack();
        float age = attackAge(0);
        if (attack == Attack.PULL && age >= attack.windup && age < attack.windup + PULL_TICKS) {
            for (Player player : level().players()) if (player.isLocalPlayer() && canHurt(player) && !player.getAbilities().flying) pull(player);
            for (int i = 0; i < 6; i++) {
                double angle = random.nextDouble() * Mth.TWO_PI, far = 5 + random.nextDouble() * 12;
                Vec3 from = new Vec3(getX() + Math.cos(angle) * far, getY() + random.nextDouble() * 5, getZ() + Math.sin(angle) * far), way = mouth().subtract(from).scale(0.09);
                level().addParticle(ParticleTypes.WITCH, from.x, from.y, from.z, way.x, way.y, way.z);
            }
        } else if (attack == Attack.ROOTS && age < attack.windup) {
            for (int line = 0; line < rootLines(); line++) {
                Vec3 way = Vec3.directionFromRotation(0, rootAngle(line));
                for (int i = 0; i < 5; i++) warn(position().add(way.scale(2.5 + random.nextDouble() * (ROOT_LENGTH - 2.5))), ROOT_WIDTH);
            }
        } else if (attack == Attack.SEEK && age < attack.windup) {
            // A ring of light, which shows how far to step.
            Vec3 spot = position().add(seekSpot());
            for (int i = 0; i < 8; i++) {
                Vec3 at = spot.add(Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(SEEK_RADIUS));
                level().addParticle(LIGHT, at.x, at.y + 0.1 + random.nextDouble() * 0.4, at.z, 0, 0, 0);
            }
        } else if (attack == Attack.RING && age < attack.windup) {
            for (int i = 0; i < 6; i++) warn(position().add(Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(RING_START + random.nextDouble() * 1.5)), 0.3);
        }
        if (random.nextInt(3) == 0) level().addParticle(LIGHT, getRandomX(0.7), getY() + 1 + random.nextDouble() * 4, getRandomZ(0.7), 0, 0, 0);
    }

    private void warn(Vec3 at, double wide) {
        double x = at.x + (random.nextDouble() * 2 - 1) * wide, z = at.z + (random.nextDouble() * 2 - 1) * wide;
        level().addParticle(LIGHT, x, getY() + 0.1, z, 0, 0, 0);
        BlockState floor = level().getBlockState(BlockPos.containing(x, getY() - 0.5, z));
        if (!floor.isAir()) level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, floor), x, getY() + 0.1, z, 0, 0.1, 0);
    }

    /** Roots come up far away from it. */
    @Override
    public AABB getBoundingBoxForCulling() {
        if (attack() == Attack.SEEK) return getBoundingBox().minmax(new AABB(position().add(seekSpot()), position().add(seekSpot())).inflate(2));
        return getBoundingBox().inflate(attack() == Attack.ROOTS || attack() == Attack.RING ? ROOT_LENGTH : 2, 2, attack() == Attack.ROOTS || attack() == Attack.RING ? ROOT_LENGTH : 2);
    }

    // ---- Boss bar, sounds and saving ----

    /** Only for those in the arena, or everyone on the land above would see it. */
    private void showBar(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            boolean near = player.distanceToSqr(this) <= ARENA_RADIUS * ARENA_RADIUS && (arena == null || arena.inflatedBy(2).isInside(player.blockPosition()));
            if (near) bossBar.addPlayer(player);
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

    @Override protected SoundEvent getAmbientSound() { return TarnishSounds.WELLMAW_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.WELLMAW_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.WELLMAW_DEATH.get(); }
    @Override protected float getSoundVolume() { return 3f; }
    @Override public float getVoicePitch() { return 0.9f + random.nextFloat() * 0.2f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
        tag.putBoolean("Shielded", isPowered());
        tag.putInt("AnchorTimer", anchorTimer);
        tag.putBoolean("AnchorsReturned", anchorsReturned);
        tag.putInt("CallPause", callPause);
        tag.putInt("PullPause", pullPause);
        tag.putFloat("Fed", fed);
        tag.putFloat("Tainted", tainted);
        tag.putLong("LastFought", lastFought);
        if (seal != null) tag.put("Seal", NbtUtils.writeBlockPos(seal));
        if (arena != null) BoundingBox.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, arena).ifSuccess(t -> tag.put("Arena", t));
        ListTag players = new ListTag();
        for (UUID id : fighters) players.add(NbtUtils.createUUID(id));
        tag.put("Fighters", players);
        ListTag anchors = new ListTag();
        for (Slot slot : slots) {
            CompoundTag entry = new CompoundTag();
            entry.putBoolean("Broken", slot.broken);
            entry.putDouble("X", slot.at.x);
            entry.putDouble("Y", slot.at.y);
            entry.putDouble("Z", slot.at.z);
            if (slot.anchor != null) entry.putUUID("Anchor", slot.anchor);
            anchors.add(entry);
        }
        tag.put("Anchors", anchors);
    }

    /** An attack that was under way is not saved: whoever comes back gets a moment first. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhase(Mth.clamp(tag.getInt("Phase"), 1, 3));
        setShielded(tag.getBoolean("Shielded"));
        anchorTimer = tag.contains("AnchorTimer") ? tag.getInt("AnchorTimer") : -1;
        anchorsReturned = tag.getBoolean("AnchorsReturned");
        callPause = tag.getInt("CallPause");
        pullPause = tag.getInt("PullPause");
        fed = tag.getFloat("Fed");
        tainted = tag.getFloat("Tainted");
        lastFought = tag.contains("LastFought") ? tag.getLong("LastFought") : -1;
        seal = NbtUtils.readBlockPos(tag, "Seal").orElse(null);
        arena = tag.contains("Arena") ? BoundingBox.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("Arena")).result().orElse(null) : null;
        fighters.clear();
        for (Tag id : tag.getList("Fighters", Tag.TAG_INT_ARRAY)) fighters.add(NbtUtils.loadUUID(id));
        ListTag anchors = tag.getList("Anchors", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(anchors.size(), slots.size()); i++) {
            CompoundTag entry = anchors.getCompound(i);
            Slot slot = slots.get(i);
            slot.broken = entry.getBoolean("Broken");
            slot.at = new Vec3(entry.getDouble("X"), entry.getDouble("Y"), entry.getDouble("Z"));
            slot.anchor = entry.hasUUID("Anchor") ? entry.getUUID("Anchor") : null;
        }
        bossBar.setName(getDisplayName());
    }
}
