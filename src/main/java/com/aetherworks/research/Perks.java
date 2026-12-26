package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/** The lasting bonuses that change the player. The others are asked for where they matter. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class Perks {
    /** Makes the modifiers fit the book. Changes nothing if they do already. */
    public static void update(ServerPlayer player) {
        set(player, Perk.DEFT_HANDS, Attributes.BLOCK_BREAK_SPEED, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Perk.LONG_ARM, Attributes.BLOCK_INTERACTION_RANGE, AttributeModifier.Operation.ADD_VALUE);
        set(player, Perk.SURE_FOOT, Attributes.SAFE_FALL_DISTANCE, AttributeModifier.Operation.ADD_VALUE);
    }

    public static ResourceLocation id(Perk perk) {
        return Aetherworks.id("perk/" + perk.id);
    }

    /** Asks the attribute itself, because a new body after death has lost it. */
    private static void set(ServerPlayer player, Perk perk, Holder<Attribute> attribute, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        boolean wanted = Research.hasPerk(player, perk);
        if (wanted == instance.hasModifier(id(perk))) return;
        if (wanted) instance.addTransientModifier(new AttributeModifier(id(perk), perk.value, operation));
        else instance.removeModifier(id(perk));
    }

    @SubscribeEvent
    static void seen(LivingEvent.LivingVisibilityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getLookingEntity() != null && event.getLookingEntity().getType().is(Tags.EntityTypes.BOSSES)) return;
        if (Research.hasPerk(player, Perk.SOFT_STEP)) event.modifyVisibility(1 - Perk.SOFT_STEP.value);
    }

    private Perks() {}
}
