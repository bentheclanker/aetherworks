package com.aetherworks.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Applies the difficulty settings to a mob once, when it first enters the world. */
final class MobScaling {
    private static final ResourceLocation ID = Aetherworks.id("difficulty");

    /** The modifiers are saved with the mob, so one loaded from disk already has them and keeps its health. */
    static void apply(LivingEntity mob, Knob health, Knob damage) {
        if (mob.level().isClientSide || mob.getAttribute(Attributes.MAX_HEALTH).hasModifier(ID)) return;
        scale(mob, Attributes.MAX_HEALTH, health);
        scale(mob, Attributes.ATTACK_DAMAGE, damage);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void scale(LivingEntity mob, Holder<Attribute> attribute, Knob knob) {
        mob.getAttribute(attribute).addPermanentModifier(new AttributeModifier(ID, knob.get() - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private MobScaling() {}
}
