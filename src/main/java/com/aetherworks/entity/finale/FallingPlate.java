package com.aetherworks.entity.finale;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A plate that tears loose from the {@link Unfinished}. A ring marks where it lands. Nothing above or around somebody keeps it off, but a few steps do. */
public class FallingPlate extends Entity {
    /** Ticks from the mark to the blow, and how long the plate lies there afterwards. */
    public static final int WARNING = 26, REST = 12;
    public static final double RADIUS = 1.9;
    /** How far it reaches above and below the mark, so that neither a jump nor a lift helps. */
    private static final double ABOVE = 4, BELOW = 2;

    @Nullable private Unfinished boss;

    public FallingPlate(EntityType<? extends FallingPlate> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static FallingPlate mark(ServerLevel level, Unfinished boss, Vec3 at) {
        FallingPlate plate = new FallingPlate(FinaleMobContent.FALLING_PLATE.get(), level);
        plate.boss = boss;
        plate.moveTo(at.x, at.y, at.z, boss.getRandom().nextFloat() * 360, 0);
        level.addFreshEntity(plate);
        return plate;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (tickCount < WARNING) for (int i = 0; i < 4; i++) {
                Vec3 at = position().add(Vec3.directionFromRotation(0, random.nextFloat() * 360).scale(RADIUS));
                level().addParticle(Unfinished.LIGHT, at.x, at.y + 0.1 + random.nextDouble() * 0.3, at.z, 0, 0, 0);
            }
            return;
        }
        if (boss == null || !boss.isAlive() || tickCount > WARNING + REST) discard();
        else if (tickCount == WARNING) land(level);
    }

    private void land(ServerLevel level) {
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(RADIUS, 0, RADIUS).expandTowards(0, ABOVE, 0).expandTowards(0, -BELOW, 0), boss::canHurt)) {
            double x = victim.getX() - getX(), z = victim.getZ() - getZ();
            if (x * x + z * z <= RADIUS * RADIUS) boss.crush(victim, Unfinished.PLATE_DAMAGE);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CALCITE.defaultBlockState()), getX(), getY() + 0.3, getZ(), 40, RADIUS / 2, 0.2, RADIUS / 2, 0.1);
        level.playSound(null, getX(), getY(), getZ(), FinaleSounds.PLATE.get(), boss.getSoundSource(), 1.4f, 0.9f + random.nextFloat() * 0.2f);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isAttackable() { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }

    /** The plate is seen on its way down. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().expandTowards(0, 16, 0);
    }
}
