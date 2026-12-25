package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Hints on ports and on the controllers of structures. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class StructureClient {
    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof BlockItem item)) return;
        if (item.getBlock() instanceof PortBlock) event.getToolTip().add(grey("port"));
        else if (item.getBlock() instanceof PlantControllerBlock) event.getToolTip().add(grey("structure_controller"));
    }

    private static Component grey(String key) {
        return Component.translatable("tooltip.aetherworks." + key).withStyle(ChatFormatting.GRAY);
    }

    private StructureClient() {}
}
