package com.aetherworks.entity.finale;

import com.aetherworks.config.Knob;
import com.aetherworks.entity.MobScaling;
import com.aetherworks.finale.CrucibleArena;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A hand of the {@link Unfinished}. It never dies while the boss needs it: without health it goes limp, until the boss takes it up again. */
public class UnfinishedHand extends Mob {
    /** Lock is the warning: the hand hangs still over the place that it is about to strike. */
    public enum Act { REST, CHASE, LOCK, DOWN, RETURN, LIMP }

    public static final double HEALTH = 150;
    public static final int CHASE_TICKS = 24, LOCK_TICKS = 16, DOWN_TICKS = 30, RETURN_TICKS = 24;
    /** Half the width of the place that it strikes. */
    public static final double RADIUS = 2.6;
    private static final double HOVER = 6.5, SPEED = 0.85;
    /** One that no boss needs any more goes out after this long. */
    private static final int ALONE = 60;

    private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(UnfinishedHand.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_LEFT = SynchedEntityData.defineId(UnfinishedHand.class, EntityDataSerializers.BOOLEAN);

    @Nullable private UUID boss;
    @Nullable private LivingEntity victim;
    private int actStart, alone;
    /** While something kills it that nothing withstands, such as the command. */
    private boolean mayDie;

    public UnfinishedHand(EntityType<? extends UnfinishedHand> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, Unfinished.DAMAGE).add(Attributes.ARMOR, 4).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ACT, 0);
        builder.define(DATA_LEFT, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_ACT.equals(key)) actStart = tickCount;
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE);
    }

    void bind(Unfinished boss, boolean left) {
        this.boss = boss.getUUID();
        entityData.set(DATA_LEFT, left);
    }

    public boolean isLeft() {
        return entityData.get(DATA_LEFT);
    }

    public Act act() {
        return Act.values()[Mth.clamp(entityData.get(DATA_ACT), 0, Act.values().length - 1)];
    }

    /** Ticks since it began what it does now, for animation. */
    public float actAge(float partialTick) {
        return tickCount - actStart + partialTick;
    }

    private void act(Act act) {
        entityData.set(DATA_ACT, act.ordinal(), true);
        actStart = tickCount;
    }

    public boolean isLimp() {
        return act() == Act.LIMP;
    }

    boolean isIdle() {
        return act() == Act.REST;
    }

    @Nullable
    private Unfinished boss() {
        return boss != null && level() instanceof ServerLevel server && server.getEntity(boss) instanceof Unfinished unfinished && unfinished.isAlive() ? unfinished : null;
    }

    /** Goes after somebody and strikes. */
    public void strike(LivingEntity victim) {
        this.victim = victim;
        act(Act.CHASE);
        playSound(FinaleSounds.REACH.get(), 2, 1);
    }

    /** Full of strength again. */
    void recover() {
        setHealth(getMaxHealth());
        act(Act.RETURN);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (act() == Act.LOCK) for (int i = 0; i < 5; i++) {
                Vec3 at = position().add(Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(RADIUS));
                level().addParticle(Unfinished.LIGHT, at.x, floorBelow() + 0.1 + random.nextDouble() * 0.3, at.z, 0, 0, 0);
            }
            return;
        }
        Unfinished owner = boss();
        if (owner == null || !owner.holds(this)) {
            if (boss != null && ++alone > ALONE) crumble(level);
            return;
        }
        alone = 0;
        int age = tickCount - actStart;
        double floor = owner.getY();
        switch (act()) {
            case REST, RETURN -> {
                go(owner.handRest(isLeft()), act() == Act.REST ? 0.5 : SPEED);
                face(owner.yBodyRot);
                if (act() == Act.RETURN && age >= RETURN_TICKS) act(Act.REST);
            }
            case CHASE -> {
                if (victim == null || !victim.isAlive() || victim.level() != level || !owner.canHurt(victim)) {
                    act(Act.RETURN);
                    return;
                }
                go(new Vec3(victim.getX(), Math.max(floor, victim.getY()) + HOVER, victim.getZ()), SPEED);
                if (age >= CHASE_TICKS) act(Act.LOCK);
            }
            case LOCK -> {
                if (age < LOCK_TICKS) return;
                slam(level, owner, floor);
                act(Act.DOWN);
            }
            case DOWN -> {
                if (age >= DOWN_TICKS) act(Act.RETURN);
            }
            case LIMP -> go(new Vec3(getX(), floor, getZ()), 0.6);
        }
    }

    private void go(Vec3 to, double speed) {
        Vec3 way = to.subtract(position());
        double far = way.length();
        setPos(far <= speed ? to : position().add(way.scale(Math.max(speed, far * 0.12) / far)));
    }

    private void face(float yaw) {
        setYRot(yaw);
        yBodyRot = yHeadRot = yaw;
    }

    /** Hits everyone below it, however high they are. */
    private void slam(ServerLevel level, Unfinished owner, double floor) {
        AABB below = new AABB(getX() - RADIUS, floor - 1, getZ() - RADIUS, getX() + RADIUS, getY() + 1, getZ() + RADIUS);
        setPos(getX(), floor, getZ());
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, below, owner::canHurt)) {
            double x = e.getX() - getX(), z = e.getZ() - getZ();
            if (x * x + z * z <= RADIUS * RADIUS && owner.hit(e, Unfinished.SLAM_DAMAGE)) e.knockback(0.9, -x, -z);
        }
        BlockState ground = level.getBlockState(blockPosition().below());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.CALCITE.defaultBlockState() : ground), getX(), floor + 0.2, getZ(), 60, 1.5, 0.2, 1.5, 0.15);
        playSound(FinaleSounds.SLAM.get(), 2.5f, 1);
    }

    /** Height of the floor for the ring on the client. */
    public double floorBelow() {
        return CrucibleArena.isHere(level()) ? CrucibleArena.FLOOR + 1 : getY() - HOVER;
    }

    void crumble(ServerLevel level) {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CALCITE.defaultBlockState()), getX(), getY(0.5), getZ(), 80, 0.8, 0.8, 0.8, 0.1);
        playSound(FinaleSounds.HURT.get(), 1.5f, 0.7f);
        discard();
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
        Unfinished owner = boss();
        if (owner != null && owner.isOutOfReach(source)) return false;
        if (!super.hurt(source, amount)) return false;
        if (owner != null) owner.joined(source.getEntity());
        return true;
    }

    /** Never quite dead, or the game would take it away. Asked here because effects of other mods set the health of what they finish off without any harm. */
    @Override
    public void setHealth(float health) {
        boolean spent = health <= 0 && isAddedToLevel() && !level().isClientSide && !mayDie;
        super.setHealth(spent ? 1 : health);
        if (!spent || isLimp()) return;
        act(Act.LIMP);
        playSound(FinaleSounds.LIMP.get(), 2, 1);
        if (boss() instanceof Unfinished owner) owner.handLimp();
    }

    @Override
    public void die(DamageSource source) {
        if (!level().isClientSide && !isDeadOrDying()) return;
        super.die(source);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        Entity by = source.getEntity();
        return isLimp() || by == null || by instanceof Unfinished || by instanceof UnfinishedHand || source.is(DamageTypes.IN_WALL);
    }

    @Override public void travel(Vec3 input) {}
    @Override public void move(MoverType type, Vec3 motion) {}
    @Override public void push(double x, double y, double z) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return FinaleSounds.HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return FinaleSounds.LIMP.get(); }

    /** The ring lies far below it. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5).expandTowards(0, -HOVER - 20, 0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (boss != null) tag.putUUID("Boss", boss);
        tag.putBoolean("Left", isLeft());
        tag.putBoolean("Limp", isLimp());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        entityData.set(DATA_LEFT, tag.getBoolean("Left"));
        entityData.set(DATA_ACT, (tag.getBoolean("Limp") ? Act.LIMP : Act.RETURN).ordinal());
    }
}
