package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.ritual.RitualContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class RitualClient {
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(RitualContent.ALTAR_BE.get(), AltarRenderer::new);
        event.registerBlockEntityRenderer(RitualContent.PEDESTAL_BE.get(), AltarRenderer::new);
    }

    private RitualClient() {}
}
