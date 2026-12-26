package com.aetherworks.entity;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.ClipContext;
import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PowerableMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The boss: an empty suit of brass armour that still follows its last orders.
 * <p>
 * Phase 1 uses hammer sweeps and aether bolts. Phase 2 (66% health) opens by calling thralls behind a shield.
 * Phase 3 (33%) is faster and adds a ground slam. Every attack has a wind-up during which the boss stands still,
 * so it can be avoided. It never breaks blocks.
 */
public class HollowEngineer extends Monster implements PowerableMob {
    /** Wind-up is the warning before an attack lands; recovery is the pause after it. Both are in ticks. */
    public enum Attack {
        NONE(0, 0), SWEEP(14, 10), BOLTS(20, 26), SUMMON(30, 10), SLAM(28, 16);

        public final int windup, recovery;

        Attack(int windup, int recovery) {
            this.windup = windup;
            this.recovery = recovery;
        }
    }

    public static final int MAX_THRALLS = 4;
    public static final double SLAM_RADIUS = 6;
    /** With no player this close for {@link #RESET_TICKS}, the fight starts over. */
    public static final double ARENA_RADIUS = 40;
    public static final int RESET_TICKS = 400;
    private static final double SWEEP_REACH = 4;
    private static final int SHIELD_TICKS = 160;
    private static final int VOLLEYS = 3, VOLLEY_GAP = 8;
    private static final ResourceLocation RAGE_SPEED = Aetherworks.id("overdrive");

    private static final EntityDataAccessor<Integer> DATA_ATTACK = SynchedEntityData.defineId(HollowEngineer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PHASE = SynchedEntityData.defineId(HollowEngineer.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_SHIELDED = SynchedEntityData.defineId(HollowEngineer.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_6);
    /** Value of tickCount when the current attack began. Kept on both sides, so the model can follow the attack. */
    private int attackStart;
    private int cooldown = 40;
    private int shieldTicks;
    private int summonCooldown;
    /** Game time when a player who could fight was last near, or -1 before the first check. */
    private long lastFought = -1;
    private int outOfReach;

    public HollowEngineer(EntityType<? extends HollowEngineer> type, Level level) {
        super(type, level);
        xpReward = 150;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 10).add(Attributes.ARMOR, 8)
                .add(Attributes.ARMOR_TOUGHNESS, 2).add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.FOLLOW_RANGE, ARENA_RADIUS)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.95).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        // Fighting is driven by customServerAiStep; goals only cover idling and choosing a target.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6) {
            @Override public boolean canUse() { return isIdle() && super.canUse(); }
            @Override public boolean canContinueToUse() { return isIdle() && super.canContinueToUse(); }
        });
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f) {
            @Override public boolean canUse() { return isIdle() && super.canUse(); }
            @Override public boolean canContinueToUse() { return isIdle() && super.canContinueToUse(); }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this, AetherThrall.class, Shardling.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    private boolean isIdle() {
        return getTarget() == null && attack() == Attack.NONE;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ATTACK, 0);
        builder.define(DATA_PHASE, 1);
        builder.define(DATA_SHIELDED, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ATTACK.equals(key)) attackStart = tickCount;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE);
    }

    public Attack attack() {
        return Attack.values()[entityData.get(DATA_ATTACK)];
    }

    /** Ticks since the current attack began, for animation. */
    public float attackAge(float partialTick) {
        return tickCount - attackStart + partialTick;
    }

    public int phase() {
        return entityData.get(DATA_PHASE);
    }

    /** True while the shield is up. The renderer uses this too. */
    @Override
    public boolean isPowered() {
        return entityData.get(DATA_SHIELDED);
    }

    // ---- Fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (tickCount % 20 == 0 && abandoned(level)) {
            reset(level);
            return;
        }
        tickShield(level);
        updatePhase();
        if (summonCooldown > 0) summonCooldown--;

        LivingEntity target = getTarget();
        if (attack() != Attack.NONE) {
            continueAttack(level, target);
            return;
        }
        if (cooldown > 0) cooldown--;
        if (target == null || !target.isAlive()) {
            outOfReach = 0;
            return;
        }
        getLookControl().setLookAt(target, 30f, 30f);
        chase(level, target);
        if (cooldown <= 0) chooseAttack(level, target);
    }

    private void updatePhase() {
        if (isPowered() || phase() == 3) return;
        float ratio = getHealth() / getMaxHealth();
        // One step at a time, so a huge hit cannot skip the second phase.
        if (phase() == 1 && ratio <= 0.66f) {
            setPhase(2);
            setShield(SHIELD_TICKS);
            playSound(SoundEvents.BEACON_ACTIVATE, 2f, 0.7f);
            begin(Attack.SUMMON);
        } else if (phase() == 2 && ratio <= 0.33f) {
            setPhase(3);
            playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2f, 0.5f);
            begin(Attack.SLAM);
        }
    }

    private void setPhase(int phase) {
        entityData.set(DATA_PHASE, phase);
        bossBar.setColor(phase == 1 ? BossEvent.BossBarColor.BLUE : phase == 2 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED);
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        speed.removeModifier(RAGE_SPEED);
        if (phase == 3) speed.addTransientModifier(new AttributeModifier(RAGE_SPEED, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private void setShield(int ticks) {
        shieldTicks = ticks;
        entityData.set(DATA_SHIELDED, ticks > 0);
    }

    /** The shield runs out by itself, or falls early once the thralls it was covering for are dead. */
    private void tickShield(ServerLevel level) {
        if (shieldTicks <= 0) return;
        shieldTicks--;
        boolean summoned = shieldTicks < SHIELD_TICKS - Attack.SUMMON.windup - Attack.SUMMON.recovery;
        if (shieldTicks == 0 || summoned && shieldTicks % 10 == 0 && thralls(level).isEmpty()) {
            setShield(0);
            playSound(SoundEvents.BEACON_DEACTIVATE, 2f, 1f);
        }
    }

    private void chase(ServerLevel level, LivingEntity target) {
        double distance = distanceTo(target);
        if (distance > 2.8) {
            if (tickCount % 10 == 0) getNavigation().moveTo(target, 1.0);
        } else {
            getNavigation().stop();
        }
        int patience = phase() == 3 ? 80 : 140;
        boolean canAttack = canAttackFrom(position(), target);
        if (distance <= SWEEP_REACH + 1 && canAttack) {
            outOfReach = 0;
        } else if (++outOfReach >= patience) {
            outOfReach = patience - 40;
            if (blinkTo(level, target)) {
                outOfReach = 0;
            } else if (!canAttack) {
                // Sealed away where nothing can reach the player: shield up and undo the damage done.
                setShield(SHIELD_TICKS);
                heal(getMaxHealth() * 0.04f);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY(0.6), getZ(), 12, 0.8, 1, 0.8, 0);
            }
        }
    }

    /** Whether the hammer or the cannon could reach the target from here. */
    private boolean canAttackFrom(Vec3 feet, LivingEntity target) {
        if (feet.distanceTo(target.position()) <= SWEEP_REACH) return true;
        Vec3 eye = feet.add(0, getEyeHeight(), 0);
        return level().clip(new ClipContext(eye, target.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    /** Steps through the aether to a clear spot near the target. The pause afterwards gives the player time to react. */
    private boolean blinkTo(ServerLevel level, LivingEntity target) {
        Vec3 spot = null;
        for (int i = 0; i < 4 && spot == null; i++) {
            Vec3 found = standingSpot(level, target.position(), 3, 6, getType());
            if (found == null) return false;
            if (canAttackFrom(found, target)) spot = found;
        }
        if (spot == null) return false;
        burst(level, ParticleTypes.REVERSE_PORTAL, 40);
        getNavigation().stop();
        teleportTo(spot.x, spot.y, spot.z);
        burst(level, ParticleTypes.REVERSE_PORTAL, 40);
        playSound(SoundEvents.ENDERMAN_TELEPORT, 1.5f, 0.6f);
        cooldown = 25;
        return true;
    }

    private void burst(ServerLevel level, ParticleOptions particle, int count) {
        level.sendParticles(particle, getX(), getY(0.5), getZ(), count, 0.6, 1.2, 0.6, 0.05);
    }

    private void chooseAttack(ServerLevel level, LivingEntity target) {
        double distance = distanceTo(target);
        boolean enraged = phase() == 3;
        if (phase() >= 2 && summonCooldown <= 0 && thralls(level).size() < MAX_THRALLS) begin(Attack.SUMMON);
        else if (enraged && distance <= SLAM_RADIUS && random.nextInt(5) < 2) begin(Attack.SLAM);
        else if (distance <= SWEEP_REACH) begin(Attack.SWEEP);
        else if (distance <= ARENA_RADIUS && hasLineOfSight(target)) begin(Attack.BOLTS);
    }

    private void begin(Attack attack) {
        getNavigation().stop();
        entityData.set(DATA_ATTACK, attack.ordinal());
        attackStart = tickCount;
        SoundEvent warning = switch (attack) {
            case NONE -> null;
            case SWEEP -> SoundEvents.IRON_GOLEM_REPAIR;
            case BOLTS -> SoundEvents.BEACON_POWER_SELECT;
            case SUMMON -> SoundEvents.EVOKER_PREPARE_SUMMON;
            case SLAM -> SoundEvents.WARDEN_SONIC_CHARGE;
        };
        if (warning != null) playSound(warning, 1.6f, attack == Attack.BOLTS ? 1.5f : 0.8f);
    }

    private void continueAttack(ServerLevel level, @Nullable LivingEntity target) {
        Attack attack = attack();
        int age = tickCount - attackStart;
        boolean landing = age == attack.windup;
        switch (attack) {
            case SWEEP -> {
                // The direction locks before the hammer falls, so stepping aside works.
                if (target != null && age < attack.windup - 5) face(target);
                if (landing) sweep(level);
            }
            case BOLTS -> {
                if (target != null) face(target);
                if (age < attack.windup) {
                    Vec3 muzzle = muzzle();
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 2, 0.15, 0.15, 0.15, 0.02);
                } else if (target != null && (age - attack.windup) % VOLLEY_GAP == 0 && (age - attack.windup) / VOLLEY_GAP < VOLLEYS) {
                    fireVolley(level, target);
                }
            }
            case SUMMON -> {
                if (age % 3 == 0) burst(level, ParticleTypes.SOUL, 4);
                if (landing) summonThralls();
            }
            case SLAM -> {
                if (age < attack.windup && age % 3 == 0) ring(level, AetherBolt.DUST);
                if (landing) slam(level);
            }
            case NONE -> {}
        }
        if (age >= attack.windup + attack.recovery) {
            entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
            cooldown = switch (phase()) { case 1 -> 34; case 2 -> 28; default -> 14; } + (attack == Attack.BOLTS ? 20 : 0);
        }
    }

    private void face(LivingEntity target) {
        float wanted = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90f;
        float yaw = Mth.approachDegrees(getYRot(), wanted, 15f);
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0, getYRot());
    }

    /** End of the cannon on the left arm. */
    private Vec3 muzzle() {
        Vec3 forward = forward();
        return position().add(forward.scale(1.2)).add(forward.z * 0.8, 2.2, -forward.x * 0.8);
    }

    private boolean canHurt(LivingEntity e) {
        return e != this && e.isAlive() && !(e instanceof ArmorStand) && !e.getType().is(EntityContent.CORRUPTED);
    }

    private void sweep(ServerLevel level) {
        Vec3 forward = forward();
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SWEEP_REACH, 1, SWEEP_REACH), this::canHurt)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            boolean inFront = to.lengthSqr() < 1 || to.normalize().dot(forward) > 0.4;
            if (inFront && to.length() - victim.getBbWidth() / 2 <= SWEEP_REACH) doHurtTarget(victim);
        }
        Vec3 centre = position().add(forward.scale(2.2));
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, centre.x, getY(0.4), centre.z, 5, 0.8, 0.2, 0.8, 0);
        playSound(SoundEvents.IRON_GOLEM_ATTACK, 1.5f, 0.6f);
    }

    private void fireVolley(ServerLevel level, LivingEntity target) {
        Vec3 from = muzzle();
        Vec3 aim = target.getBoundingBox().getCenter().subtract(from);
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.6f;
        int spread = phase() == 3 ? 1 : 0;
        for (int i = -spread; i <= spread; i++) {
            AetherBolt bolt = new AetherBolt(level, this, damage);
            bolt.setPos(from);
            Vec3 direction = aim.yRot(i * 14 * Mth.DEG_TO_RAD);
            bolt.shoot(direction.x, direction.y, direction.z, 0.9f, 0f);
            level.addFreshEntity(bolt);
        }
        playSound(SoundEvents.SHULKER_SHOOT, 1.5f, 0.7f);
    }

    private void ring(ServerLevel level, ParticleOptions particle) {
        for (int i = 0; i < 32; i++) {
            double angle = i * Mth.TWO_PI / 32;
            level.sendParticles(particle, getX() + Math.cos(angle) * SLAM_RADIUS, getY() + 0.15, getZ() + Math.sin(angle) * SLAM_RADIUS, 1, 0, 0, 0, 0);
        }
    }

    /** Hits everything near the ground inside the marked ring. Leaving it, or standing two blocks up, avoids the blow. */
    private void slam(ServerLevel level) {
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 1.4f;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(SLAM_RADIUS, 2, SLAM_RADIUS), this::canHurt)) {
            double dx = victim.getX() - getX(), dz = victim.getZ() - getZ();
            if (dx * dx + dz * dz > SLAM_RADIUS * SLAM_RADIUS || victim.getY() - getY() >= 1.9) continue;
            if (!victim.hurt(damageSources().mobAttack(this), damage)) continue;
            victim.knockback(1.3, -dx, -dz);
            victim.push(0, 0.35, 0);
            victim.hurtMarked = true;
        }
        ring(level, ParticleTypes.CLOUD);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.3, getZ(), 6, 2, 0.1, 2, 0);
        playSound(SoundEvents.MACE_SMASH_GROUND_HEAVY, 2f, 0.7f);
    }

    /** Living thralls that belong to this boss. */
    public List<AetherThrall> thralls(ServerLevel level) {
        return level.getEntitiesOfClass(AetherThrall.class, getBoundingBox().inflate(64), t -> t.isAlive() && t.wasSummonedBy(this));
    }

    /** Calls two or three thralls, but never more than {@link #MAX_THRALLS} at once. Returns how many came. */
    public int summonThralls() {
        ServerLevel level = (ServerLevel) level();
        summonCooldown = 500;
        int count = Math.min(phase() == 3 ? 3 : 2, MAX_THRALLS - thralls(level).size());
        for (int i = 0; i < count; i++) {
            Vec3 spot = standingSpot(level, position(), 2, 5, EntityContent.THRALL.get());
            if (spot == null) spot = position();
            AetherThrall thrall = new AetherThrall(EntityContent.THRALL.get(), level);
            thrall.moveTo(spot.x, spot.y, spot.z, random.nextFloat() * 360, 0);
            thrall.setSummoner(this);
            thrall.setTarget(getTarget());
            level.addFreshEntity(thrall);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, spot.x, spot.y + 1, spot.z, 20, 0.3, 0.8, 0.3, 0.02);
        }
        return Math.max(0, count);
    }

    /** A random dry place on solid ground around centre with room for the given creature, or null if none was found. */
    @Nullable
    private Vec3 standingSpot(ServerLevel level, Vec3 centre, double near, double far, EntityType<?> type) {
        for (int attempt = 0; attempt < 24; attempt++) {
            double angle = random.nextDouble() * Mth.TWO_PI, radius = Mth.lerp(random.nextDouble(), near, far);
            BlockPos column = BlockPos.containing(centre.x + Math.cos(angle) * radius, centre.y, centre.z + Math.sin(angle) * radius);
            if (!level.isLoaded(column)) continue;
            for (int dy = 2; dy >= -3; dy--) {
                BlockPos feet = column.above(dy);
                if (!level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)) continue;
                Vec3 spot = Vec3.atBottomCenterOf(feet);
                AABB box = type.getDimensions().makeBoundingBox(spot);
                if (level.noCollision(box) && !level.containsAnyLiquid(box)) return spot;
            }
        }
        return null;
    }

    // ---- Leaving the fight ----

    /** Counts up while no player who could fight is near. Players in creative mode count only while they strike it. */
    private boolean abandoned(ServerLevel level) {
        Player player = level.getNearestPlayer(getX(), getY(), getZ(), ARENA_RADIUS, EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(Entity::isAlive));
        long now = level.getGameTime();
        if (lastFought < 0) lastFought = now;
        // Checked before the timer is renewed, so time spent unloaded counts too.
        boolean away = now - lastFought >= RESET_TICKS;
        if (player != null) lastFought = now;
        return away && (getHealth() < getMaxHealth() || phase() > 1);
    }

    public void lastFoughtForTest(long time) {
        lastFought = time;
    }

    private void reset(ServerLevel level) {
        setHealth(getMaxHealth());
        setPhase(1);
        setShield(0);
        entityData.set(DATA_ATTACK, Attack.NONE.ordinal());
        setTarget(null);
        summonCooldown = 0;
        cooldown = 40;
        thralls(level).forEach(AetherThrall::crumble);
        playSound(SoundEvents.IRON_GOLEM_REPAIR, 2f, 0.6f);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && isDeadOrDying()) {
            thralls(level).forEach(AetherThrall::crumble);
            burst(level, ParticleTypes.SOUL_FIRE_FLAME, 60);
            burst(level, ParticleTypes.LARGE_SMOKE, 40);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && isPowered() && source.getEntity() != null && isInvulnerableTo(source)) playSound(SoundEvents.SHIELD_BLOCK, 0.8f, 1.4f);
        if (!super.hurt(source, amount)) return false;
        if (source.getEntity() instanceof Player player && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer) && !player.isSpectator()
                && distanceToSqr(player) <= ARENA_RADIUS * ARENA_RADIUS) lastFought = level().getGameTime();
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        return isPowered() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypes.IN_WALL) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING);
    }

    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return effect.getEffect().value().getCategory() != MobEffectCategory.HARMFUL && super.canBeAffected(effect); }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public void makeStuckInBlock(BlockState state, Vec3 motionMultiplier) {}

    // ---- Boss bar, sounds and saving ----

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossBar.addPlayer(player);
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

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.CONDUIT_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.IRON_GOLEM_STEP, 1f, 0.7f); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
        tag.putInt("ShieldTicks", shieldTicks);
        tag.putInt("SummonCooldown", summonCooldown);
        tag.putLong("LastFought", lastFought);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Phase")) setPhase(Mth.clamp(tag.getInt("Phase"), 1, 3));
        setShield(tag.getInt("ShieldTicks"));
        summonCooldown = tag.getInt("SummonCooldown");
        lastFought = tag.contains("LastFought") ? tag.getLong("LastFought") : -1;
        bossBar.setName(getDisplayName());
    }
}
