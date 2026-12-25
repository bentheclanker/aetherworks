package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Screens and renderers of giant tanks and batteries. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class VaultClient {
    // A subscriber without any listener is an error, so this stays even while there is nothing to draw.
    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {}

    private VaultClient() {}
}
