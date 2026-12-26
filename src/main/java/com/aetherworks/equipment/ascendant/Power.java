package com.aetherworks.equipment.ascendant;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.List;
import java.util.Locale;

/** What ascendant armour can do. The switches are saved on the pieces by order, so new powers go at the end. */
public enum Power {
    /** Shows nodes, corruption and the ores of a held material, and keeps blindness away. */
    SIGHT(EquipmentSlot.HEAD),
    /** Heals the wearer who is close to death. */
    HEART(EquipmentSlot.CHEST),
    TIDE(EquipmentSlot.LEGS, new Boost(Attributes.WATER_MOVEMENT_EFFICIENCY, 1, Operation.ADD_VALUE), new Boost(NeoForgeMod.SWIM_SPEED, 0.5, Operation.ADD_VALUE)),
    EARTH(EquipmentSlot.LEGS, new Boost(Attributes.STEP_HEIGHT, 0.4, Operation.ADD_VALUE), new Boost(Attributes.KNOCKBACK_RESISTANCE, 1, Operation.ADD_VALUE),
            new Boost(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 1, Operation.ADD_VALUE)),
    /** No damage from falls. */
    FEATHER(EquipmentSlot.FEET),
    FLEET(EquipmentSlot.FEET, new Boost(Attributes.MOVEMENT_SPEED, AscendantEffects.FLEET_SPEED, Operation.ADD_MULTIPLIED_BASE)),
    /** Belongs to the whole set. Its switch is on the plate, which holds the flight core. */
    FLIGHT(EquipmentSlot.CHEST);

    /** Part of an attribute that a power gives while it works. */
    private record Boost(Holder<Attribute> attribute, double amount, Operation operation) {}

    /** The piece that has the power and its switch. */
    public final EquipmentSlot slot;
    private final List<Boost> boosts;

    Power(EquipmentSlot slot, Boost... boosts) {
        this.slot = slot;
        this.boosts = List.of(boosts);
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable("power.aetherworks." + id());
    }

    /** Whether the piece has this power, charged or not. */
    public boolean isOn(ItemStack piece) {
        return piece.getItem() instanceof AscendantArmorItem armour && armour.getEquipmentSlot() == slot;
    }

    public boolean isSwitchedOff(ItemStack piece) {
        return (piece.getOrDefault(AscendantContent.POWERS_OFF.get(), 0) & 1 << ordinal()) != 0;
    }

    public void toggle(ItemStack piece) {
        int off = piece.getOrDefault(AscendantContent.POWERS_OFF.get(), 0) ^ 1 << ordinal();
        if (off == 0) piece.remove(AscendantContent.POWERS_OFF.get());
        else piece.set(AscendantContent.POWERS_OFF.get(), off);
    }

    /** Whether it works right now. Flight needs the other three pieces too. */
    public boolean isActive(LivingEntity wearer) {
        ItemStack piece = wearer.getItemBySlot(slot);
        return isOn(piece) && !isSwitchedOff(piece) && Charge.stored(piece) > 0 && (this != FLIGHT || AscendantArmorItem.isSetCharged(wearer));
    }

    /** Gives or takes the boosts. Only changes are sent to clients. */
    void apply(Player player, boolean active) {
        for (Boost boost : boosts) {
            AttributeInstance attribute = player.getAttribute(boost.attribute);
            var id = AscendantContent.modifier(this);
            if (attribute == null || attribute.hasModifier(id) == active) continue;
            if (active) attribute.addTransientModifier(new AttributeModifier(id, boost.amount, boost.operation));
            else attribute.removeModifier(id);
        }
    }
}
