package com.aetherworks.equipment;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.function.Supplier;

/** Registers steel and voidsteel gear and the aether staff, and applies the voidsteel perks. */
public final class EquipmentContent {
    /** Share of corruption damage a full voidsteel set lets through. */
    public static final float VOIDSTEEL_WARD = 0.5f;
    /** Damage multiplier of voidsteel weapons against corrupted creatures. */
    public static final float VOIDSTEEL_BANE = 1.25f;
    /** Defined by the corruption feature. */
    public static final ResourceKey<DamageType> CORRUPTION_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("corruption"));

    static {
        GearSet.registerAll();
    }

    public static final DeferredItem<AetherStaffItem> STAFF = ModItems.ITEMS.registerItem("aether_staff", AetherStaffItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));

    public static final Supplier<DataComponentType<Integer>> STORED_AETHER = ModContent.COMPONENTS.registerComponentType("stored_aether",
            b -> b.persistent(ExtraCodecs.NON_NEGATIVE_INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    public static void register(IEventBus modBus) {
        GearSet.ARMOR_MATERIALS.register(modBus);
        modBus.addListener(EquipmentContent::capabilities);
        NeoForge.EVENT_BUS.addListener(EquipmentContent::adjustDamage);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, STORED_AETHER.get(),
                AetherStaffItem.CAPACITY, AetherStaffItem.CHARGE_RATE, AetherStaffItem.CAPACITY), STAFF.get());
    }

    private static void adjustDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.getSource().is(CORRUPTION_DAMAGE)) {
            if (GearSet.VOIDSTEEL.isFullyWornBy(victim)) event.setAmount(event.getAmount() * VOIDSTEEL_WARD);
        } else if (victim.getType().is(EntityContent.CORRUPTED) && GearSet.VOIDSTEEL.isTool(event.getSource().getWeaponItem())) {
            event.setAmount(event.getAmount() * VOIDSTEEL_BANE);
        }
    }

    private EquipmentContent() {}
}
