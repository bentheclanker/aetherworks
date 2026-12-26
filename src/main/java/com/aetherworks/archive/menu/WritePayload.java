package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.craft.BlueprintData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** What the player has put together for a blueprint. Of a crafting recipe the server only believes the grid. */
public record WritePayload(int menu, BlueprintData data) implements CustomPacketPayload {
    /** Minecraft refuses larger packets from a client. */
    public static final int MAX_BYTES = 30_000;

    public static final Type<WritePayload> TYPE = new Type<>(Aetherworks.id("desk_blueprint"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WritePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, WritePayload::menu,
            BlueprintData.STREAM_CODEC, WritePayload::data, WritePayload::new);

    static void handle(WritePayload payload, IPayloadContext context) {
        if (context.player().containerMenu instanceof CraftingDeskMenu menu && menu.containerId == payload.menu) menu.write(payload.data);
    }

    @Override
    public Type<WritePayload> type() {
        return TYPE;
    }
}
