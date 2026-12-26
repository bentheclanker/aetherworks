package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player wants the reward of this entry, or every reward that waits if it is empty. */
public record ClaimPayload(String entry) implements CustomPacketPayload {
    /** Longer than any entry id. */
    private static final int MAX_LENGTH = 64;
    public static final Type<ClaimPayload> TYPE = new Type<>(Aetherworks.id("research_claim"));
    public static final StreamCodec<ByteBuf, ClaimPayload> CODEC = ByteBufCodecs.stringUtf8(MAX_LENGTH).map(ClaimPayload::new, ClaimPayload::entry);

    static void handle(ClaimPayload payload, IPayloadContext context) {
        // A dead player has no use for items, which would lie where they died.
        if (!(context.player() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()) return;
        if (payload.entry.isEmpty()) Journal.entries().forEach(entry -> Research.claim(player, entry.id()));
        else Research.claim(player, payload.entry);
    }

    @Override
    public Type<ClaimPayload> type() {
        return TYPE;
    }
}
