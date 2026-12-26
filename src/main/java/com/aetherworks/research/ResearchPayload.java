package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Gives one player their whole book. */
public record ResearchPayload(Book book) implements CustomPacketPayload {
    public static final Type<ResearchPayload> TYPE = new Type<>(Aetherworks.id("research"));
    public static final StreamCodec<ByteBuf, ResearchPayload> CODEC = Book.STREAM_CODEC.map(ResearchPayload::new, ResearchPayload::book);

    static void handle(ResearchPayload payload, IPayloadContext context) {
        ClientResearch.receive(payload.book);
    }

    @Override
    public Type<ResearchPayload> type() {
        return TYPE;
    }
}
