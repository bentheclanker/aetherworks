package com.aetherworks.everwell;

import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

import java.util.Collections;
import java.util.stream.Stream;

/** A Node Jar with a node of that type and at least that much capacity. How full it is does not matter. */
public record NodeIngredient(NodeType type, int capacity) implements ICustomIngredient {
    public static final MapCodec<NodeIngredient> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            NodeType.CODEC.fieldOf("node").forGetter(NodeIngredient::type),
            ExtraCodecs.POSITIVE_INT.fieldOf("capacity").forGetter(NodeIngredient::capacity)
    ).apply(i, NodeIngredient::new));

    @Override
    public boolean test(ItemStack stack) {
        NodeContents node = stack.is(NodeFeatureContent.JAR.get()) ? NodeJarItem.contents(stack) : null;
        return node != null && node.type() == type && node.capacity() >= capacity;
    }

    /** The smallest that will do, so that its tooltip says what is needed. */
    @Override
    public Stream<ItemStack> getItems() {
        return Stream.of(NodeJarItem.filled(new NodeContents(type, Collections.nCopies(Essence.values().length, 20), capacity, capacity, false)));
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return EverwellContent.NODE_INGREDIENT.get();
    }
}
