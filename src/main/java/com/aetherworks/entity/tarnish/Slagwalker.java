package com.aetherworks.entity.tarnish;

import com.aetherworks.entity.EntityContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;

/** A slow heap of slag. Its chest is a plate, its back an open furnace, and it leaves embers where it walks. The embers are no blocks and burn nothing down. */
public class Slagwalker extends TarnishMonster {
    /** Share of the harm that gets through from the front, and what the open back takes. */
    public static final float FRONT = 0.5f, BACK = 2f;
    /** Ticks that embers glow. */
    public static final int EMBERS = 60;
    private static final int MOST_EMBERS = 10;

    private record Ember(Vec3 at, int until) {}

    private final ArrayDeque<Ember> embers = new ArrayDeque<>();

    public Slagwalker(EntityType<? extends Slagwalker> type, Level level) {
        super(type, level);
        xpReward = 15;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 4).add(Attributes.MOVEMENT_SPEED, 0.19)
                .add(Attributes.FOLLOW_RANGE, 24).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** What part of the harm gets through from where it comes from. */
    public float exposure(DamageSource source) {
        Vec3 from = source.getSourcePosition();
        if (from == null || source.is(DamageTypeTags.BYPASSES_ARMOR)) return 1;
        Vec3 to = from.subtract(position()).multiply(1, 0, 1);
        if (to.lengthSqr() < 1e-4) return 1;
        double ahead = to.normalize().dot(Vec3.directionFromRotation(0, yBodyRot));
        return ahead > 0.5 ? FRONT : ahead < -0.4 ? BACK : 1;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        float share = exposure(source);
        boolean hurt = super.hurt(source, amount * share);
        if (hurt && share < 1) playSound(TarnishSounds.SLAGWALKER_BLOCK.get(), 1f, 1f);
        return hurt;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server) smoulder(server);
        else if (random.nextInt(3) == 0) {
            Vec3 back = position().subtract(Vec3.directionFromRotation(0, yBodyRot).scale(0.7));
            level().addParticle(random.nextBoolean() ? ParticleTypes.FLAME : ParticleTypes.SMOKE, back.x + (random.nextDouble() - 0.5) * 0.6, getY() + 1.1 + random.nextDouble() * 0.7,
                    back.z + (random.nextDouble() - 0.5) * 0.6, 0, 0.03, 0);
        }
    }

    private void smoulder(ServerLevel level) {
        while (!embers.isEmpty() && embers.peek().until <= tickCount) embers.poll();
        if (onGround() && !isInWaterOrRain() && (embers.isEmpty() || embers.peekLast().at.distanceToSqr(position()) > 0.8)) {
            if (embers.size() >= MOST_EMBERS) embers.poll();
            embers.add(new Ember(position(), tickCount + EMBERS));
        }
        if (tickCount % 5 != 0) return;
        for (Ember ember : embers) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, ember.at.x, ember.at.y + 0.1, ember.at.z, 2, 0.3, 0.02, 0.3, 0.004);
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(ember.at, 0.9, 0.8, 0.9), e -> e != this && e.isAlive() && !e.fireImmune() && !e.getType().is(EntityContent.CORRUPTED)))
                victim.igniteForTicks(EMBERS);
        }
    }

    @Override protected SoundEvent getAmbientSound() { return TarnishSounds.SLAGWALKER_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.SLAGWALKER_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.SLAGWALKER_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.NETHERITE_BLOCK_STEP, 0.6f, 0.5f); }
}
