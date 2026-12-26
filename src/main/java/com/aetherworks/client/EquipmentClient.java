package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.GearSet;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Explains what voidsteel and murksteel gear does on the items themselves. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class EquipmentClient {
    @SubscribeEvent
    static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        String key = GearSet.VOIDSTEEL.isTool(stack) ? "voidsteel_tool" : GearSet.VOIDSTEEL.isArmor(stack) ? "voidsteel_armor" : GearSet.MURKSTEEL.isArmor(stack) ? "murksteel_armor" : null;
        if (key != null) event.getToolTip().add(1, Component.translatable("tooltip.aetherworks." + key).withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    private EquipmentClient() {}
}
