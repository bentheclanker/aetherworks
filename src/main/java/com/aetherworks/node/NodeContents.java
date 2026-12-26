package com.aetherworks.node;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

import java.util.List;

/**
 * Everything that makes one node different from another. Immutable, so the same object serves the block entity,
 * the jar item and the network.
 *
 * @param essences one amount per {@link Essence}, in declaration order. They describe the mix and are not used up.
 * @param degraded whether the node has been weakened and not mended since. It then regains aether more slowly
 */
public record NodeContents(NodeType type, List<Integer> essences, int capacity, int aether, boolean degraded) {
    /** Natural nodes reach 1600 (2000 in some biomes), a catalyst stops at 3200, and nothing ever makes one larger than the last. */
    public static final int MIN_CAPACITY = 100, CATALYST_MAX = 3200, ABSOLUTE_MAX = 12_800;
    /** A degraded node regains aether at this share of its speed. */
    public static final float DEGRADED_REGENERATION = 0.75f;
    private static final int KINDS = Essence.values().length;

    /** Used for nodes placed by command, so they are predictable. */
    public static final NodeContents DEFAULT = new NodeContents(NodeType.STABLE, List.of(20, 20, 20, 20, 20, 20), 800, 800, false);

    public static final Codec<NodeContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            NodeType.CODEC.fieldOf("type").forGetter(NodeContents::type),
            ExtraCodecs.NON_NEGATIVE_INT.listOf(KINDS, KINDS).fieldOf("essences").forGetter(NodeContents::essences),
            ExtraCodecs.POSITIVE_INT.fieldOf("capacity").forGetter(NodeContents::capacity),
            ExtraCodecs.NON_NEGATIVE_INT.fieldOf("aether").forGetter(NodeContents::aether),
            Codec.BOOL.optionalFieldOf("degraded", false).forGetter(NodeContents::degraded)
    ).apply(i, NodeContents::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, NodeContents> STREAM_CODEC = StreamCodec.composite(
            NodeType.STREAM_CODEC, NodeContents::type,
            ByteBufCodecs.VAR_INT.<RegistryFriendlyByteBuf>cast().apply(ByteBufCodecs.list(KINDS)), NodeContents::essences,
            ByteBufCodecs.VAR_INT, NodeContents::capacity,
            ByteBufCodecs.VAR_INT, NodeContents::aether,
            ByteBufCodecs.BOOL, NodeContents::degraded,
            NodeContents::new);

    public NodeContents {
        essences = List.copyOf(essences);
        aether = Math.clamp(aether, 0, capacity);
    }

    public int essence(Essence essence) {
        return essences.get(essence.ordinal());
    }

    public NodeContents withType(NodeType type) {
        return new NodeContents(type, essences, capacity, aether, degraded);
    }

    public NodeContents withAether(int aether) {
        return new NodeContents(type, essences, capacity, aether, degraded);
    }

    /** Never goes below {@link #MIN_CAPACITY}, unless the node was already smaller than that. */
    public NodeContents withLessCapacity(int lost) {
        return new NodeContents(type, essences, Math.max(Math.min(capacity, MIN_CAPACITY), capacity - lost), aether, degraded);
    }

    /** One step better: troubled, then stable, then bright. Also mends it, fills it and adds a quarter to its capacity. */
    public NodeContents improved() {
        NodeType better = type.troubled ? NodeType.STABLE : NodeType.BRIGHT;
        int larger = Math.max(capacity, Math.min(CATALYST_MAX, capacity + Math.max(1, capacity / 4)));
        return new NodeContents(better, essences, larger, larger, false);
    }

    public NodeContents asDegraded() {
        return new NodeContents(type, essences, capacity, aether, true);
    }

    /** The line for a degraded node in tooltips and in the lens. */
    public static MutableComponent degradedText() {
        return Component.translatable("tooltip.aetherworks.node.degraded", Math.round(DEGRADED_REGENERATION * 100));
    }

    /** The essence a node gives as shards: the one it holds most of. The first in the list wins a draw, and an empty mix gives Terra. */
    public Essence strongestEssence() {
        Essence best = Essence.TERRA;
        int most = 0;
        for (Essence e : Essence.values()) if (essence(e) > most) {
            best = e;
            most = essence(e);
        }
        return best;
    }

    /** Average colour of the mix. Squared weights keep the strongest essence recognisable. */
    public int color() {
        float r = 0, g = 0, b = 0, total = 0;
        for (Essence e : Essence.values()) {
            float w = (float) essence(e) * essence(e);
            r += w * (e.color >> 16 & 255);
            g += w * (e.color >> 8 & 255);
            b += w * (e.color & 255);
            total += w;
        }
        return total == 0 ? 0xFFFFFF : (int) (r / total) << 16 | (int) (g / total) << 8 | (int) (b / total);
    }
}
