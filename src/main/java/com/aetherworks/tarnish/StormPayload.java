package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.IntConsumer;

/** Tells a client in the Tarnish how many more ticks the rust storm lasts. Sent again and again while it does. */
public record StormPayload(int ticks) implements CustomPacketPayload {
    public static final Type<StormPayload> TYPE = new Type<>(Aetherworks.id("rust_storm"));
    public static final StreamCodec<FriendlyByteBuf, StormPayload> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.ticks), buf -> new StormPayload(buf.readVarInt()));

    /** Set by the client, so that this class needs none of its classes. */
    public static IntConsumer show = ticks -> {};

    static void handle(StormPayload payload, IPayloadContext context) {
        show.accept(payload.ticks);
    }

    @Override
    public Type<StormPayload> type() {
        return TYPE;
    }
}
