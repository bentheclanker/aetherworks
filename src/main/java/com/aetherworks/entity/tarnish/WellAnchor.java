package com.aetherworks.entity.tarnish;

import com.aetherworks.config.Knob;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.MobScaling;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/** A node caught in bronze, one of those that hold the shield of a {@link Wellmaw}. Aether bolts drain it, which works faster than blows. */
public class WellAnchor extends Mob {
    public static final double HEALTH = 60;
    /** How much more an aether bolt does. */
    public static final float DRAIN = 3;
    private static final int CHECK = 20;

    /** Where the boss is, for the stream of light between them. */
    private static final EntityDataAccessor<Optional<net.minecraft.core.BlockPos>> DATA_BOSS = SynchedEntityData.defineId(WellAnchor.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    @Nullable private UUID boss;
    private int slot = -1;

    public WellAnchor(EntityType<? extends WellAnchor> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BOSS, Optional.empty());
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        MobScaling.apply(this, Knob.BOSS_HEALTH, Knob.BOSS_DAMAGE);
    }

    void bind(Wellmaw boss, int slot) {
        this.boss = boss.getUUID();
        this.slot = slot;
        entityData.set(DATA_BOSS, Optional.of(boss.blockPosition()));
    }

    int slot() {
        return slot;
    }

    @Nullable
    private Wellmaw boss() {
        return boss != null && level() instanceof ServerLevel server && server.getEntity(boss) instanceof Wellmaw wellmaw ? wellmaw : null;
    }

    @Override
    public void tick() {
        super.tick();
        Optional<net.minecraft.core.BlockPos> held = entityData.get(DATA_BOSS);
        if (level() instanceof ServerLevel server) {
            // One that no boss needs any more goes out. While the boss is not loaded it waits.
            if (boss == null || tickCount % CHECK != 0 || held.isEmpty() || !server.isPositionEntityTicking(held.get())) return;
            Wellmaw wellmaw = boss();
            if (wellmaw == null || !wellmaw.isAlive() || !wellmaw.holds(this)) discard();
        } else if (held.isPresent() && isAlive()) {
            Vec3 from = position().add(0, getBbHeight() / 2, 0), to = Vec3.atBottomCenterOf(held.get()).add(0, 3.1, 0);
            Vec3 at = from.lerp(to, (tickCount % 30 + random.nextFloat()) / 30f);
            // An arc, as in a coil.
            double bow = Math.sin(at.distanceTo(from) / Math.max(1, to.distanceTo(from)) * Math.PI) * 2;
            level().addParticle(Wellmaw.LIGHT, at.x, at.y + bow, at.z, 0, 0, 0);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && isOutOfReach(source)) {
            Wellmaw.showOutOfReach(this, source);
            return false;
        }
        if (!super.hurt(source, source.is(EntityContent.AETHER_BOLT_DAMAGE) ? amount * DRAIN : amount)) return false;
        if (boss() instanceof Wellmaw wellmaw) wellmaw.joined(source.getEntity());
        return true;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (super.isInvulnerableTo(source)) return true;
        Entity by = source.getEntity();
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (by == null || by.getType().is(EntityContent.CORRUPTED) || isOutOfReach(source));
    }

    /** It is the boss that must be able to hit back, so the distance to that one counts. */
    private boolean isOutOfReach(DamageSource source) {
        if (level().isClientSide || boss == null) return false;
        Wellmaw wellmaw = boss();
        return wellmaw == null || wellmaw.isOutOfReach(source);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (dead && boss() instanceof Wellmaw wellmaw) wellmaw.anchorBroken(this);
    }

    /** Bursts at once. */
    @Override
    protected void tickDeath() {
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        server.sendParticles(Wellmaw.LIGHT, getX(), getY(0.5), getZ(), 60, 0.5, 0.8, 0.5, 0);
        server.sendParticles(ParticleTypes.END_ROD, getX(), getY(0.5), getZ(), 30, 0.2, 0.4, 0.2, 0.2);
        remove(RemovalReason.KILLED);
    }

    @Override public void travel(Vec3 input) {}
    @Override public void move(MoverType type, Vec3 motion) {}
    @Override public void push(double x, double y, double z) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean requiresCustomPersistence() { return true; }
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }
    @Override protected boolean canRide(Entity vehicle) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return TarnishSounds.ANCHOR_HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return TarnishSounds.ANCHOR_BREAK.get(); }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (boss != null) tag.putUUID("Boss", boss);
        tag.putInt("Slot", slot);
        entityData.get(DATA_BOSS).ifPresent(at -> tag.put("At", net.minecraft.nbt.NbtUtils.writeBlockPos(at)));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        slot = tag.contains("Slot") ? tag.getInt("Slot") : -1;
        entityData.set(DATA_BOSS, net.minecraft.nbt.NbtUtils.readBlockPos(tag, "At"));
    }
}
