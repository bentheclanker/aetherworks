package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** The player pressed the key for the Pocket Archive. */
public record OpenPocketPayload() implements CustomPacketPayload {
    public static final Type<OpenPocketPayload> TYPE = new Type<>(Aetherworks.id("open_pocket_archive"));
    public static final StreamCodec<ByteBuf, OpenPocketPayload> CODEC = StreamCodec.unit(new OpenPocketPayload());

    /** Only when no other window is open, as with the key itself. */
    static void handle(OpenPocketPayload payload, IPayloadContext context) {
        if (context.player() instanceof ServerPlayer player && player.isAlive() && player.containerMenu == player.inventoryMenu) PocketArchiveItem.openAny(player);
    }

    @Override
    public Type<OpenPocketPayload> type() {
        return TYPE;
    }
}
