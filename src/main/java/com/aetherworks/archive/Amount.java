package com.aetherworks.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** So many items or mB of one kind, always more than 0. */
public record Amount(ArchiveKey key, long amount) {
    private static final Codec<Long> POSITIVE = Codec.LONG.validate(n -> n > 0 ? DataResult.success(n) : DataResult.error(() -> n + " is not more than 0"));

    public static final Codec<Amount> CODEC = RecordCodecBuilder.create(i -> i.group(
            ArchiveKey.CODEC.fieldOf("key").forGetter(Amount::key), POSITIVE.fieldOf("amount").forGetter(Amount::amount)).apply(i, Amount::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, Amount> STREAM_CODEC = StreamCodec.composite(
            ArchiveKey.STREAM_CODEC, Amount::key, ByteBufCodecs.VAR_LONG, Amount::amount, Amount::new);

    public Amount {
        if (amount <= 0) throw new IllegalArgumentException(amount + " of " + key);
    }
}
