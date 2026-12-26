package com.aetherworks.entity.tarnish;

import com.aetherworks.config.AetherConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.UUID;

/** A beetle of scrap metal that comes in swarms. If the settings allow it, it eats metal that lies on the ground. */
public class Rustling extends TarnishMonster {
    public static final int SWARM_MIN = 4, SWARM_MAX = 7;
    /** No more than two full swarms this close together. */
    public static final int CROWD = 2 * SWARM_MAX, CROWD_RANGE = 64;
    private static final int SUMMONER_CHECK = 60, MEAL = 20;

    /** The boss that called it, if any. Such rustlings drop nothing and vanish with it. */
    @Nullable private UUID summoner;

    public Rustling(EntityType<? extends Rustling> type, Level level) {
        super(type, level);
        xpReward = 2;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 12).add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.32).add(Attributes.FOLLOW_RANGE, 24);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new LeapAtTargetGoal(this, 0.3f));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(4, new EatMetalGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6f));
        targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    static boolean canSpawn(EntityType<Rustling> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, net.minecraft.util.RandomSource random) {
        return checkMonsterSpawnRules(type, level, reason, pos, random) && (reason != MobSpawnType.NATURAL || !isCrowded(level, pos));
    }

    public static boolean isCrowded(ServerLevelAccessor level, BlockPos pos) {
        return level.getEntitiesOfClass(Rustling.class, new AABB(pos).inflate(CROWD_RANGE)).size() >= CROWD;
    }

    @Override
    public int getMaxSpawnClusterSize() {
        return SWARM_MAX;
    }

    void setSummoner(LivingEntity boss) {
        summoner = boss.getUUID();
    }

    public boolean wasSummonedBy(LivingEntity boss) {
        return boss.getUUID().equals(summoner);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (summoner != null && tickCount % SUMMONER_CHECK == 0 && level() instanceof ServerLevel server
                && !(server.getEntity(summoner) instanceof LivingEntity boss && boss.isAlive())) crumble();
    }

    /** Falls apart without drops. */
    void crumble() {
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.WAX_OFF, getX(), getY(0.5), getZ(), 10, 0.3, 0.2, 0.3, 0.5);
        discard();
    }

    @Override protected boolean shouldDropLoot() { return summoner == null; }
    @Override public boolean shouldDropExperience() { return summoner == null; }

    // ---- Eating ----

    static boolean mayEat() {
        return AetherConfig.SERVER_SPEC.isLoaded() && AetherConfig.RUSTLINGS_EAT_METAL.get();
    }

    /** Takes one item of a stack and heals a little. */
    public boolean eat(ItemEntity meal) {
        ItemStack stack = meal.getItem();
        if (!mayEat() || summoner != null || !meal.isAlive() || !stack.is(TarnishMobContent.RUSTLING_FOOD)
                || !net.neoforged.neoforge.event.EventHooks.canEntityGrief(level(), this)) return false;
        if (level() instanceof ServerLevel server)
            server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)), meal.getX(), meal.getY() + 0.2, meal.getZ(), 6, 0.1, 0.1, 0.1, 0.05);
        ItemStack left = stack.copyWithCount(stack.getCount() - 1);
        if (left.isEmpty()) meal.discard();
        else meal.setItem(left);
        heal(2);
        playSound(TarnishSounds.RUSTLING_EAT.get(), 0.6f, 1f);
        return true;
    }

    private final class EatMetalGoal extends Goal {
        @Nullable private ItemEntity meal;
        private int pause, patience;

        EatMetalGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (--pause > 0) return false;
            pause = 20;
            if (!mayEat() || summoner != null || getTarget() != null) return false;
            meal = level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(8, 3, 8), i -> i.isAlive() && i.onGround() && i.getItem().is(TarnishMobContent.RUSTLING_FOOD))
                    .stream().min(java.util.Comparator.comparingDouble(Rustling.this::distanceToSqr)).orElse(null);
            patience = 200;
            return meal != null;
        }

        @Override
        public boolean canContinueToUse() {
            return meal != null && meal.isAlive() && getTarget() == null && --patience > 0;
        }

        @Override
        public void tick() {
            if (distanceToSqr(meal) > 1.3) {
                if (patience % 10 == 0) getNavigation().moveTo(meal, 1);
            } else if (patience % MEAL == 0 && !eat(meal)) {
                meal = null;
            }
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void stop() {
            meal = null;
            getNavigation().stop();
        }
    }

    @Override protected SoundEvent getAmbientSound() { return TarnishSounds.RUSTLING_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.RUSTLING_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.RUSTLING_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.COPPER_STEP, 0.1f, 1.8f); }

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
