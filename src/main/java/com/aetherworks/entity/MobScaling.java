package com.aetherworks.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Applies the difficulty settings to a mob once, when it first enters the world. */
public final class MobScaling {
    private static final ResourceLocation ID = Aetherworks.id("difficulty");
    /** The limit of the health attribute. */
    private static final double MOST_HEALTH = 1024;
    private static final String DAMAGE_TAKEN = "aetherworks:damage_taken";

    /** The modifiers are saved with the mob, so one loaded from disk already has them and keeps its health. */
    public static void apply(LivingEntity mob, Knob health, Knob damage) {
        if (mob.level().isClientSide || mob.getAttribute(Attributes.MAX_HEALTH).hasModifier(ID)) return;
        scale(mob, Attributes.MAX_HEALTH, health);
        scale(mob, Attributes.ATTACK_DAMAGE, damage);
        mob.setHealth(mob.getMaxHealth());
    }

    /**
     * As {@link #apply}, for a boss that grows with the number of players and may need more health than Minecraft allows.
     * It gets as much as fits, and takes less damage for the rest: its hurt method must multiply by {@link #damageTaken}.
     *
     * @param baseHealth health for one player on Challenging
     * @param players    how many take part when it appears; each after the first adds two fifths, up to three times the health
     */
    public static void applyBoss(Mob mob, double baseHealth, Knob health, Knob damage, int players) {
        AttributeInstance max = mob.getAttribute(Attributes.MAX_HEALTH);
        if (mob.level().isClientSide || max.hasModifier(ID)) return;
        setBossHealth(mob, bossHealth(baseHealth, health, players), 1);
        scale(mob, Attributes.ATTACK_DAMAGE, damage);
    }

    /** Gives a boss more health when more players take part than it was made for. It keeps the share that it has left, and never shrinks. */
    public static void growBoss(Mob mob, double baseHealth, Knob health, int players) {
        double wanted = bossHealth(baseHealth, health, players);
        if (mob.level().isClientSide || wanted < mob.getMaxHealth() / damageTaken(mob) + 0.5) return;
        setBossHealth(mob, wanted, mob.getHealth() / mob.getMaxHealth());
    }

    private static double bossHealth(double base, Knob health, int players) {
        return base * health.get() * Math.min(3, 1 + 0.4 * (Math.max(1, players) - 1));
    }

    private static void setBossHealth(Mob mob, double wanted, float left) {
        AttributeInstance max = mob.getAttribute(Attributes.MAX_HEALTH);
        double fits = Math.min(MOST_HEALTH, wanted);
        max.addOrReplacePermanentModifier(new AttributeModifier(ID, fits - max.getBaseValue(), AttributeModifier.Operation.ADD_VALUE));
        if (wanted > fits) mob.getPersistentData().putFloat(DAMAGE_TAKEN, (float) (fits / wanted));
        mob.setHealth(mob.getMaxHealth() * left);
    }

    /** The share of all damage that a boss takes. Saved with it. */
    public static float damageTaken(Mob mob) {
        return mob.getPersistentData().contains(DAMAGE_TAKEN) ? mob.getPersistentData().getFloat(DAMAGE_TAKEN) : 1;
    }

    private static void scale(LivingEntity mob, Holder<Attribute> attribute, Knob knob) {
        mob.getAttribute(attribute).addPermanentModifier(new AttributeModifier(ID, knob.get() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private MobScaling() {}
}
