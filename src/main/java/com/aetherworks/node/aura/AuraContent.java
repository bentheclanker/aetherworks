package com.aetherworks.node.aura;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers the packet of the node effects. Called from the mod constructor. */
public final class AuraContent {
    public static void register(IEventBus modBus) {
        modBus.addListener(AuraContent::payloads);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(AuraPayload.TYPE, AuraPayload.CODEC, AuraPayload::handle);
    }

    private AuraContent() {}
}
