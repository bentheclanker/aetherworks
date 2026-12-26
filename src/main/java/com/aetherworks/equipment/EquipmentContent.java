package com.aetherworks.equipment;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.tarnish.TarnishKeys;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.function.Supplier;

/** Registers the gear of each metal and the aether staff, and applies what voidsteel and murksteel do besides. */
public final class EquipmentContent {
    /** Share of corruption damage a full voidsteel set lets through. */
    public static final float VOIDSTEEL_WARD = 0.5f;
    /** Damage multiplier of voidsteel weapons against corrupted creatures. */
    public static final float VOIDSTEEL_BANE = 1.25f;
    /** Land that is less corrupted than this cannot hurt the wearer of a full murksteel set. */
    public static final float MURKSTEEL_LIMIT = 900f;
    /** Night vision blinks in its last ten seconds, so it is renewed long before. */
    private static final int SIGHT_TICKS = 400, SIGHT_INTERVAL = 80;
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
        NeoForge.EVENT_BUS.addListener(EquipmentContent::playerTick);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, STORED_AETHER.get(),
                AetherStaffItem.CAPACITY, AetherStaffItem.CHARGE_RATE, AetherStaffItem.CAPACITY), STAFF.get());
    }

    private static void adjustDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.getSource().is(CORRUPTION_DAMAGE)) {
            if (GearSet.VOIDSTEEL.isFullyWornBy(victim)) event.setAmount(event.getAmount() * VOIDSTEEL_WARD);
            else if (GearSet.MURKSTEEL.isFullyWornBy(victim) && victim.level() instanceof ServerLevel level && Corruption.get(level, victim.blockPosition()) < MURKSTEEL_LIMIT)
                event.setCanceled(true);
        } else if (victim.getType().is(EntityContent.CORRUPTED) && GearSet.VOIDSTEEL.isTool(event.getSource().getWeaponItem())) {
            event.setAmount(event.getAmount() * VOIDSTEEL_BANE);
        }
    }

    private static void playerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.tickCount % SIGHT_INTERVAL == 0) sharpenSight(player, player.level().dimension());
    }

    /** A full murksteel set lets its wearer see in the dark of the Tarnish. */
    public static void sharpenSight(Player player, ResourceKey<Level> dimension) {
        if (dimension == TarnishKeys.LEVEL && GearSet.MURKSTEEL.isFullyWornBy(player))
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, SIGHT_TICKS, 0, true, false, false));
    }

    private EquipmentContent() {}
}
