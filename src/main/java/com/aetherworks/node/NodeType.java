package com.aetherworks.node;

import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/** What a node is like. Troubled types can be made stable again by a ritual. */
public enum NodeType implements StringRepresentable {
    STABLE("Stable", 1f, false, ChatFormatting.AQUA),
    BRIGHT("Bright", 2f, false, ChatFormatting.YELLOW),
    FADING("Fading", 0.15f, true, ChatFormatting.GRAY),
    VOLATILE("Volatile", 1.25f, true, ChatFormatting.GOLD),
    TAINTED("Tainted", 0.75f, true, ChatFormatting.DARK_PURPLE),
    RAVENOUS("Ravenous", 0.5f, true, ChatFormatting.DARK_RED);

    public static final Codec<NodeType> CODEC = StringRepresentable.fromEnum(NodeType::values);
    public static final StreamCodec<RegistryFriendlyByteBuf, NodeType> STREAM_CODEC =
            NeoForgeStreamCodecs.enumCodec(NodeType.class).cast();

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final String displayName;
    /** Regeneration compared with a stable node of the same size. */
    public final float regeneration;
    public final boolean troubled;
    public final ChatFormatting format;

    NodeType(String displayName, float regeneration, boolean troubled, ChatFormatting format) {
        this.displayName = displayName;
        this.regeneration = regeneration;
        this.troubled = troubled;
        this.format = format;
    }

    /** The type an abused node decays into, or itself when it cannot get worse. */
    public NodeType worse(RandomSource random) {
        return switch (this) {
            case BRIGHT -> STABLE;
            case STABLE -> random.nextBoolean() ? FADING : VOLATILE;
            case FADING, VOLATILE -> TAINTED;
            case TAINTED, RAVENOUS -> this;
        };
    }

    public String translationKey() {
        return "node_type.aetherworks." + id;
    }

    public MutableComponent label() {
        return Component.translatable(translationKey()).withStyle(format);
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
