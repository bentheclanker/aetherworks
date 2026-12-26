package com.aetherworks.archive.block;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveKey;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** A sample that the player dragged out of JEI into the open menu. */
public record FilterPayload(int menu, int slot, ArchiveKey key) implements CustomPacketPayload {
    public static final Type<FilterPayload> TYPE = new Type<>(Aetherworks.id("archive_sample"));
    public static final StreamCodec<RegistryFriendlyByteBuf, FilterPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FilterPayload::menu,
            ByteBufCodecs.VAR_INT, FilterPayload::slot, ArchiveKey.STREAM_CODEC, FilterPayload::key, FilterPayload::new);

    @Override
    public Type<FilterPayload> type() {
        return TYPE;
    }
}
