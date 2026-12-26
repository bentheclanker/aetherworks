package com.aetherworks.entity.tarnish;

import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.entity.MobScaling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/** A gentle beast with a lamp of crystal on its back, which slowly burns corruption away. */
public class Lampback extends Animal {
    /** Each takes this much corruption from its chunk every minute, but only the first few in a chunk count. */
    public static final int CLEANSED = 1, MOST_IN_CHUNK = 4;
    private static final int MINUTE = 1200;

    public Lampback(EntityType<? extends Lampback> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.ARMOR, 4).add(Attributes.ATTACK_DAMAGE, 0).add(Attributes.MOVEMENT_SPEED, 0.17).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.6));
        goalSelector.addGoal(2, new BreedGoal(this, 1));
        goalSelector.addGoal(3, new TemptGoal(this, 1.2, this::isFood, false));
        goalSelector.addGoal(4, new FollowParentGoal(this, 1.2));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    /** Any natural ground of the Tarnish will do. It never is bright there, so light does not matter. */
    static boolean canSpawn(EntityType<Lampback> type, ServerLevelAccessor level, MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getBlockState(pos.below()).is(com.aetherworks.tarnish.TarnishContent.TARNISH_GROUND);
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.MOB_HEALTH, Knob.MOB_DAMAGE);
    }

    @Override
    public float getWalkTargetValue(BlockPos pos, LevelReader level) {
        return 0;
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return stack.is(TarnishMobContent.LAMPBACK_FOOD);
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return TarnishMobContent.LAMPBACK.get().create(level);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server) {
            if ((server.getGameTime() + getId()) % MINUTE == 0) cleanse(server);
        } else if (random.nextInt(12) == 0) {
            level().addParticle(ParticleTypes.GLOW, getRandomX(0.6), getY(1) + random.nextDouble() * 0.5, getRandomZ(0.6), 0, 0.02, 0);
        }
    }

    /** One minute's worth of cleansing. Returns whether this one counts. */
    public boolean cleanse(ServerLevel level) {
        ChunkPos chunk = chunkPosition();
        AABB column = new AABB(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(), chunk.getMaxBlockX() + 1, level.getMaxBuildHeight(), chunk.getMaxBlockZ() + 1);
        List<Lampback> herd = level.getEntitiesOfClass(Lampback.class, column, l -> l.isAlive() && l.chunkPosition().equals(chunk));
        herd.sort(Comparator.comparingInt(Lampback::getId));
        int place = herd.indexOf(this);
        if (place < 0 || place >= MOST_IN_CHUNK) return false;
        if (Corruption.canCleanse(level, blockPosition())) {
            Corruption.cleanse(level, blockPosition(), 0, CLEANSED);
            level.sendParticles(ParticleTypes.WAX_ON, getX(), getY(1.1), getZ(), 8, 0.4, 0.3, 0.4, 0.5);
        }
        return true;
    }

    @Override protected SoundEvent getAmbientSound() { return TarnishSounds.LAMPBACK_AMBIENT.get(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.LAMPBACK_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.LAMPBACK_DEATH.get(); }
    @Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.CAMEL_STEP, 0.3f, 0.7f); }
}
