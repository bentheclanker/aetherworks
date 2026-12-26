package com.aetherworks.entity.tarnish;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** A floating mask with crystal tears. It keeps its distance and shoots them, three at a time. */
public class Weeper extends TarnishMonster {
    public static final int SHOTS = 3;
    /** Closer than this it backs away. */
    public static final double SHY = 6;
    private static final double FAR = 14;
    /** Ticks of warning before a volley, between two shots, and between two volleys. */
    static final int CHARGE = 20, SHOT_GAP = 5, PAUSE = 50;

    private static final EntityDataAccessor<Boolean> DATA_CHARGING = SynchedEntityData.defineId(Weeper.class, EntityDataSerializers.BOOLEAN);

    /** Runs from 0 to 1 while it gathers light. Only for the model. */
    private float glow, glowBefore;

    public Weeper(EntityType<? extends Weeper> type, Level level) {
        super(type, level);
        xpReward = 8;
        moveControl = new FlyingMoveControl(this, 20, true);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 26).add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.MOVEMENT_SPEED, 0.1).add(Attributes.FLYING_SPEED, 0.1)
                .add(Attributes.FOLLOW_RANGE, 28);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new VolleyGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomFlyingGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation navigation = new FlyingPathNavigation(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGING, false);
    }

    @Override
    public void travel(Vec3 input) {
        if (isControlledByLocalInstance()) {
            moveRelative(isInWater() || isInLava() ? 0.02f : getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.88));
        }
        calculateEntityAnimation(false);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide) return;
        glowBefore = glow;
        glow = Mth.approach(glow, entityData.get(DATA_CHARGING) ? 1 : 0, 1f / CHARGE);
        if (random.nextInt(entityData.get(DATA_CHARGING) ? 1 : 12) == 0) level().addParticle(Wellmaw.LIGHT, getRandomX(0.6), getY() + random.nextDouble() * 0.8, getRandomZ(0.6), 0, 0, 0);
    }

    public float glow(float partialTick) {
        return Mth.lerp(partialTick, glowBefore, glow);
    }

    void shoot(LivingEntity target) {
        TarnBolt bolt = new TarnBolt(level(), this, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
        Vec3 from = new Vec3(getX(), getEyeY() - 0.3, getZ()), aim = target.getBoundingBox().getCenter().subtract(from);
        bolt.setPos(from);
        bolt.shoot(aim.x, aim.y, aim.z, 0.9f, 2f);
        level().addFreshEntity(bolt);
        playSound(TarnishSounds.WEEPER_SHOOT.get(), 1f, 1f);
    }

    private final class VolleyGoal extends Goal {
        private int time;

        VolleyGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return getTarget() != null && getTarget().isAlive();
        }

        @Override
        public void start() {
            time = -PAUSE / 2;
        }

        @Override
        public void stop() {
            entityData.set(DATA_CHARGING, false);
            getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            boolean sees = getSensing().hasLineOfSight(target);
            keepDistance(target, sees);
            // Whoever breaks its sight before the volley begins is safe from it.
            if (time >= 0 && time < CHARGE && !sees) time = -PAUSE / 2;
            if (time >= 0 || sees) time++;
            else time = Math.min(-1, time + 1);
            entityData.set(DATA_CHARGING, time > 0 && time <= CHARGE);
            if (time == 1) playSound(TarnishSounds.WEEPER_CHARGE.get(), 1f, 1f);
            int since = time - CHARGE;
            if (since < 0) return;
            if (since % SHOT_GAP == 0) shoot(target);
            if (since >= (SHOTS - 1) * SHOT_GAP) time = -PAUSE;
        }

        private void keepDistance(LivingEntity target, boolean sees) {
            Vec3 away = position().subtract(target.position()).multiply(1, 0, 1);
            double distance = away.length();
            Vec3 way = distance < 0.1 ? new Vec3(1, 0, 0) : away.scale(1 / distance);
            if (distance < SHY) {
                getNavigation().stop();
                Vec3 to = position().add(way.scale(5));
                getMoveControl().setWantedPosition(to.x, target.getY() + 3.5, to.z, 1.4);
            } else if (distance > FAR || !sees) {
                if (tickCount % 10 == 0) getNavigation().moveTo(target.getX(), target.getY() + 2.5, target.getZ(), 1);
            } else {
                // Circles slowly.
                getNavigation().stop();
                Vec3 to = target.position().add(way.yRot(0.35f).scale(distance));
                getMoveControl().setWantedPosition(to.x, target.getY() + 2.5 + Math.sin(tickCount * 0.05), to.z, 0.6);
            }
        }
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {}
    @Override public boolean onClimbable() { return false; }
    @Override protected SoundEvent getAmbientSound() { return TarnishSounds.WEEPER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.WEEPER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.WEEPER_DEATH.get(); }
}
