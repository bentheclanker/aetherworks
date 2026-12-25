package com.aetherworks.corruption;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells one player how corrupted their chunk is. */
public record CorruptionPayload(float value) implements CustomPacketPayload {
    public static final Type<CorruptionPayload> TYPE = new Type<>(Aetherworks.id("corruption"));
    public static final StreamCodec<ByteBuf, CorruptionPayload> CODEC = ByteBufCodecs.FLOAT.map(CorruptionPayload::new, CorruptionPayload::value);

    /** Latest value this client received. Kept here so the handler needs no client classes. */
    public static float received;

    static void handle(CorruptionPayload payload, IPayloadContext context) {
        received = payload.value;
    }

    @Override
    public Type<CorruptionPayload> type() {
        return TYPE;
    }
}
