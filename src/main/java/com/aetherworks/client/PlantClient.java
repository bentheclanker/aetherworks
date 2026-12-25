package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.plant.DrumRenderer;
import com.aetherworks.client.plant.OrePlantScreen;
import com.aetherworks.plant.DrumBlock;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.RackBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Screen, turning drums and hints of the ore plant. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class PlantClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(PlantContent.ORE_PLANT_MENU.get(), OrePlantScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PlantContent.ORE_PLANT_BE.get(), DrumRenderer::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof DrumBlock || item.getBlock() instanceof RackBlock))
            event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private PlantClient() {}
}
