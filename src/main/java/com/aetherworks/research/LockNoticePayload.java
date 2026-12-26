package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Tells one player that this window refuses a recipe until the entry is finished. An empty entry means that it no longer refuses anything. */
public record LockNoticePayload(int containerId, String entry) implements CustomPacketPayload {
    public static final LockNoticePayload NONE = new LockNoticePayload(0, "");
    public static final Type<LockNoticePayload> TYPE = new Type<>(Aetherworks.id("research_lock"));
    public static final StreamCodec<ByteBuf, LockNoticePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, LockNoticePayload::containerId,
            ByteBufCodecs.STRING_UTF8, LockNoticePayload::entry, LockNoticePayload::new);

    static void handle(LockNoticePayload payload, IPayloadContext context) {
        ClientResearch.notice = payload;
    }

    @Override
    public Type<LockNoticePayload> type() {
        return TYPE;
    }
}
