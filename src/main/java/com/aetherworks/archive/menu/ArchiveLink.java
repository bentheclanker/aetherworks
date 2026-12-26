package com.aetherworks.archive.menu;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/** The archive that a Pocket Archive belongs to, and where its Heart was then. A Heart that was moved is still found by its id. */
public record ArchiveLink(UUID archive, GlobalPos pos) {
    public static final Codec<ArchiveLink> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.fieldOf("archive").forGetter(ArchiveLink::archive), GlobalPos.CODEC.fieldOf("pos").forGetter(ArchiveLink::pos)).apply(i, ArchiveLink::new));
    public static final StreamCodec<ByteBuf, ArchiveLink> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ArchiveLink::archive, GlobalPos.STREAM_CODEC, ArchiveLink::pos, ArchiveLink::new);
}
