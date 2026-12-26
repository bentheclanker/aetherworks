package com.aetherworks.research;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers the packets of the journal. Called from the mod constructor. */
public final class ResearchContent {
    public static void register(IEventBus modBus) {
        modBus.addListener(ResearchContent::payloads);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(ResearchPayload.TYPE, ResearchPayload.CODEC, ResearchPayload::handle)
                .playToClient(LockNoticePayload.TYPE, LockNoticePayload.CODEC, LockNoticePayload::handle)
                .playToServer(StudyPayload.TYPE, StudyPayload.CODEC, StudyPayload::handle)
                .playToServer(ClaimPayload.TYPE, ClaimPayload.CODEC, ClaimPayload::handle);
    }

    private ResearchContent() {}
}
