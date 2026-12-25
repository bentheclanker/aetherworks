package com.aetherworks.belt;

import com.aetherworks.Aetherworks;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** What happened on the belts of one chunk in one tick. */
record BeltEventsPayload(List<BeltEvent> events) implements CustomPacketPayload {
    static final Type<BeltEventsPayload> TYPE = new Type<>(Aetherworks.id("belt_events"));
    static final StreamCodec<RegistryFriendlyByteBuf, BeltEventsPayload> CODEC = BeltEvent.CODEC.apply(ByteBufCodecs.list()).map(BeltEventsPayload::new, BeltEventsPayload::events);

    static void handle(BeltEventsPayload payload, IPayloadContext context) {
        BeltEngine.of(context.player().level()).apply(payload.events);
    }

    @Override
    public Type<BeltEventsPayload> type() {
        return TYPE;
    }
}
