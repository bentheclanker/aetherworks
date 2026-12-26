package com.aetherworks.client.everwell;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Screen and renderer of the Everwell. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class EverwellClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(EverwellContent.MENU.get(), EverwellScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(EverwellContent.EVERWELL_BE.get(), EverwellRenderer::new);
    }

    private EverwellClient() {}
}
