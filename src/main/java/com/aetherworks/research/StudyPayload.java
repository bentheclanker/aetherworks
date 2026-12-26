package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player has held the key long enough to study this. */
public record StudyPayload(Target target) implements CustomPacketPayload {
    public static final Type<StudyPayload> TYPE = new Type<>(Aetherworks.id("study"));
    public static final StreamCodec<FriendlyByteBuf, StudyPayload> CODEC = Target.STREAM_CODEC.map(StudyPayload::new, StudyPayload::target);

    static void handle(StudyPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player) Study.study(player, payload.target);
    }

    @Override
    public Type<StudyPayload> type() {
        return TYPE;
    }
}
