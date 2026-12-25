package com.aetherworks.entity;

import com.aetherworks.config.Knob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** A husk grown through with aether crystal. Its blows wear armour down, or slow anyone who has none. */
public class AetherThrall extends Monster {
    /** Extra durability taken from each worn piece of armour per hit. */
    public static final int ARMOR_DRAIN = 3;
    private static final int SLOW_TICKS = 40;
    private static final int SUMMONER_CHECK = 60;

    /** The boss that called this thrall, if any. Such thralls drop nothing and vanish with it. */
    @Nullable private UUID summoner;

    public AetherThrall(EntityType<? extends AetherThrall> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 28).add(Attributes.ATTACK_DAMAGE, 4.5).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.FOLLOW_RANGE, 32).add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, HollowEngineer.class, AetherThrall.class).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, IronGolem.class, true));
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.MOB_HEALTH, Knob.MOB_DAMAGE);
    }

    public void setSummoner(LivingEntity boss) {
        summoner = boss.getUUID();
    }

    public boolean wasSummonedBy(LivingEntity boss) {
        return boss.getUUID().equals(summoner);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server) {
            if (summoner != null && tickCount % SUMMONER_CHECK == 0 && !(server.getEntity(summoner) instanceof LivingEntity boss && boss.isAlive())) crumble();
        } else if (random.nextInt(8) == 0) {
            level().addParticle(AetherBolt.DUST, getRandomX(0.6), getRandomY(), getRandomZ(0.6), 0, 0, 0);
        }
    }

    /** Falls apart without drops. */
    void crumble() {
        if (level() instanceof ServerLevel server)
            server.sendParticles(ParticleTypes.SOUL, getX(), getY(0.5), getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        if (!super.doHurtTarget(target)) return false;
        if (target instanceof LivingEntity living && !level().isClientSide) drain(living);
        return true;
    }

    private static void drain(LivingEntity target) {
        boolean armoured = false;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            ItemStack stack = target.getItemBySlot(slot);
            if (!stack.isDamageableItem()) continue;
            stack.hurtAndBreak(ARMOR_DRAIN, target, slot);
            armoured = true;
        }
        if (!armoured) target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 1));
    }

    @Override
    protected boolean shouldDropLoot() {
        return summoner == null;
    }

    @Override
    public boolean shouldDropExperience() {
        return summoner == null;
    }

    /** Corruption can spawn it in daylight. */
    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.HUSK_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HUSK_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.HUSK_DEATH; }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.AMETHYST_CLUSTER_STEP, 0.25f, 0.6f); }
    @Override public float getVoicePitch() { return super.getVoicePitch() * 0.7f; }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (summoner != null) tag.putUUID("Summoner", summoner);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        summoner = tag.hasUUID("Summoner") ? tag.getUUID("Summoner") : null;
    }
}
