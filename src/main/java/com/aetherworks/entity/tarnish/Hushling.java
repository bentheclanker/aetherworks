package com.aetherworks.entity.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.EnumSet;

/**
 * Looks like the stump of a hushwood tree until something makes a noise. It does not see: it wakes when somebody runs or
 * breaks a block near by, or touches it, and loses those who walk away quietly.
 */
public class Hushling extends TarnishMonster {
    /** Blocks within which running, and breaking a block, is heard. */
    public static final double HEARS_RUNNING = 12, HEARS_BREAKING = 16;
    private static final double TOUCH = 1.6;
    /** Ticks of quiet after which it forgets whom it hunts, and after which it folds up again. */
    public static final int FORGETS = 160;
    private static final int FOLDS = 100;
    private static final EntityDimensions STUMP = EntityDimensions.fixed(0.9f, 1.05f).withEyeHeight(0.7f);

    private static final EntityDataAccessor<Boolean> DATA_HIDDEN = SynchedEntityData.defineId(Hushling.class, EntityDataSerializers.BOOLEAN);

    private int quiet;
    /** From 0, folded up, to 1. Only for the model. */
    private float open, openBefore;

    public Hushling(EntityType<? extends Hushling> type, Level level) {
        super(type, level);
        xpReward = 10;
        // It begins as a stump, which the constructor of its parent does not know yet.
        refreshDimensions();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 34).add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new HideGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
    }

    /** Holds everything else back while it is a stump. */
    private final class HideGoal extends Goal {
        HideGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse() {
            return isHiding() && getTarget() == null;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_HIDDEN, true);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (DATA_HIDDEN.equals(key)) refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return isHiding() ? STUMP : super.getDefaultDimensions(pose);
    }

    public boolean isHiding() {
        return entityData.get(DATA_HIDDEN);
    }

    private void setHiding(boolean hiding) {
        if (hiding == isHiding()) return;
        if (hiding) {
            // Straight like a block.
            float yaw = Direction.fromYRot(getYRot()).toYRot();
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
            setXRot(0);
            getNavigation().stop();
        }
        entityData.set(DATA_HIDDEN, hiding);
    }

    // ---- Hearing ----

    /** Goes after a player who was heard. */
    void hear(Player player) {
        if (!isAlive() || isNoAi() || player instanceof FakePlayer || !EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(player) || !player.isAlive()) return;
        quiet = 0;
        if (getTarget() != null) return;
        setTarget(player);
        wake();
    }

    private void wake() {
        if (!isHiding()) return;
        setHiding(false);
        playSound(TarnishSounds.HUSHLING_WAKE.get(), 1.5f, 1f);
    }

    static void blockBroken(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && !event.isCanceled())
            for (Hushling hushling : level.getEntitiesOfClass(Hushling.class, new AABB(event.getPos()).inflate(HEARS_BREAKING))) hushling.hear(event.getPlayer());
    }

    private boolean isLoud(Player player) {
        double distance = distanceToSqr(player);
        return player.isSprinting() && distance <= HEARS_RUNNING * HEARS_RUNNING || distance <= TOUCH * TOUCH && !player.isShiftKeyDown();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() != null) wake();
        quiet++;
        if (tickCount % 5 == 0) for (Player player : level().players()) if (distanceToSqr(player) <= HEARS_RUNNING * HEARS_RUNNING && isLoud(player)) hear(player);
        if (getTarget() != null) {
            // While it can reach out for somebody, it needs not hear them.
            if (distanceToSqr(getTarget()) < 9) quiet = 0;
            if (quiet > FORGETS) {
                setTarget(null);
                setLastHurtByMob(null);
                quiet = 0;
            }
        } else if (!isHiding() && quiet > FOLDS && onGround()) {
            setHiding(true);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!super.hurt(source, amount)) return false;
        if (!level().isClientSide && isAlive()) {
            quiet = 0;
            wake();
        }
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) return;
        openBefore = open;
        open = tickCount < 2 ? (isHiding() ? 0 : 1) : Mth.approach(open, isHiding() ? 0 : 1, 0.12f);
        if (isHiding()) yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = getYRot();
    }

    public float open(float partialTick) {
        return Mth.lerp(partialTick, openBefore, open);
    }

    @Override public boolean isPushable() { return !isHiding() && super.isPushable(); }
    @Override protected SoundEvent getAmbientSound() { return isHiding() ? null : TarnishSounds.HUSHLING_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.HUSHLING_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.HUSHLING_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.WOOL_STEP, 0.2f, 0.7f); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Hidden", isHiding());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(DATA_HIDDEN, !tag.contains("Hidden") || tag.getBoolean("Hidden"));
    }
}
