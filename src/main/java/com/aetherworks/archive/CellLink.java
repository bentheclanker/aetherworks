package com.aetherworks.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * What the item of a used memory crystal carries: where its contents are saved, and a summary for its tooltip. The contents
 * themselves are never in the item, so that a copy of it copies nothing.
 *
 * @param kinds   how many kinds it held when it was last looked at
 * @param amount  how many items or mB
 * @param unknown how many of the kinds belong to mods that are not installed
 */
public record CellLink(UUID id, int kinds, long amount, int unknown) {
    public static final Codec<CellLink> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("id").forGetter(CellLink::id),
            Codec.INT.optionalFieldOf("kinds", 0).forGetter(CellLink::kinds),
            Codec.LONG.optionalFieldOf("amount", 0L).forGetter(CellLink::amount),
            Codec.INT.optionalFieldOf("unknown", 0).forGetter(CellLink::unknown)).apply(i, CellLink::new));
    public static final StreamCodec<ByteBuf, CellLink> STREAM_CODEC = StreamCodec.composite(UUIDUtil.STREAM_CODEC, CellLink::id,
            ByteBufCodecs.VAR_INT, CellLink::kinds, ByteBufCodecs.VAR_LONG, CellLink::amount, ByteBufCodecs.VAR_INT, CellLink::unknown, CellLink::new);
}
