package com.aetherworks.client.chamber;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.ChamberContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Screen, renderer and hints of the Node Engineering Chamber. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class ChamberClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ChamberContent.CHAMBER_MENU.get(), ChamberScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ChamberContent.CHAMBER_BE.get(), ChamberRenderer::new);
    }

    /** The controller and the port have the hints of all structures. */
    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.is(ChamberContent.CASING.asItem()) || stack.is(ChamberContent.FOCUS.asItem()) || stack.is(ChamberContent.WINDOW.asItem()))
            event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private ChamberClient() {}
}
