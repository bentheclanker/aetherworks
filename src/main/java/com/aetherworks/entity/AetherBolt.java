package com.aetherworks.entity;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.joml.Vector3f;

/** A straight-flying shot of aether, fired by the staff and by the Hollow Engineer. */
public class AetherBolt extends ThrowableProjectile {
    static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.31f, 0.89f, 0.82f), 0.9f);
    private static final int LIFETIME = 80;

    private float damage;

    public AetherBolt(EntityType<? extends AetherBolt> type, Level level) {
        super(type, level);
    }

    public AetherBolt(Level level, LivingEntity shooter, float damage) {
        super(EntityContent.AETHER_BOLT.get(), shooter, level);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        // Aether is not slowed by water: undo the stronger drag thrown items get there (0.8 instead of 0.99).
        if (isInWater()) setDeltaMovement(getDeltaMovement().scale(0.99 / 0.8));
        if (level().isClientSide) {
            level().addParticle(DUST, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
            if (tickCount % 2 == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
        } else if (tickCount > LIFETIME) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        boolean allies = owner != null && owner.getType().is(EntityContent.CORRUPTED) && target.getType().is(EntityContent.CORRUPTED);
        return !allies && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!level().isClientSide) result.getEntity().hurt(damageSources().source(EntityContent.AETHER_BOLT_DAMAGE, this, getOwner()), damage);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(DUST, getX(), getY(), getZ(), 12, 0.2, 0.2, 0.2, 0);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY(), getZ(), 8, 0.1, 0.1, 0.1, 0.15);
            playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.8f, 1.5f);
            discard();
        }
    }

    @Override
    protected double getDefaultGravity() {
        return 0;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
    }
}
