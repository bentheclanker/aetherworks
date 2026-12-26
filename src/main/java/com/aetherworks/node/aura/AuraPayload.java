package com.aetherworks.node.aura;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells one player which node effects they are under. */
public record AuraPayload(int packed) implements CustomPacketPayload {
    public static final Type<AuraPayload> TYPE = new Type<>(Aetherworks.id("node_effects"));
    public static final StreamCodec<ByteBuf, AuraPayload> CODEC = ByteBufCodecs.VAR_INT.map(AuraPayload::new, AuraPayload::packed);

    static void handle(AuraPayload payload, IPayloadContext context) {
        ClientAuras.state = new AuraState(payload.packed);
    }

    @Override
    public Type<AuraPayload> type() {
        return TYPE;
    }
}
