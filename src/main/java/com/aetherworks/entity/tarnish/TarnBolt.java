package com.aetherworks.entity.tarnish;

import com.aetherworks.entity.EntityContent;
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

/** A splinter of vexalite, shot by weepers and by the Wellmaw. It flies straight and passes through their own kind. */
public class TarnBolt extends ThrowableProjectile {
    private static final int LIFETIME = 70;

    private float damage;

    public TarnBolt(EntityType<? extends TarnBolt> type, Level level) {
        super(type, level);
    }

    public TarnBolt(Level level, LivingEntity shooter, float damage) {
        super(TarnishMobContent.TARN_BOLT.get(), shooter, level);
        this.damage = damage;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        // Not slowed by water: undo the stronger drag thrown items get there (0.8 instead of 0.99).
        if (isInWater()) setDeltaMovement(getDeltaMovement().scale(0.99 / 0.8));
        if (level().isClientSide) {
            if (tickCount % 2 == 0) level().addParticle(Wellmaw.LIGHT, getX(), getY() + getBbHeight() / 2, getZ(), 0, 0, 0);
        } else if (tickCount > LIFETIME) {
            discard();
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        return !target.getType().is(EntityContent.CORRUPTED) && super.canHitEntity(target);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level().isClientSide || !(result.getEntity() instanceof Entity victim)) return;
        LivingEntity shooter = getOwner() instanceof LivingEntity living ? living : null;
        if (victim.hurt(damageSources().mobProjectile(this, shooter), damage) && shooter instanceof Wellmaw boss) boss.joined(victim);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(Wellmaw.LIGHT, getX(), getY(), getZ(), 8, 0.15, 0.15, 0.15, 0);
        playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 0.9f);
        discard();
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
