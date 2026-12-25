package com.aetherworks.node;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Registers this feature's content. Called from the mod constructor, before the shared registers are attached. */
public final class NodeFeatureContent {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Aetherworks.MODID);
    private static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Aetherworks.MODID);

    public static final ResourceKey<DamageType> NODE_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("node"));

    /** Has no block item: nodes are found, moved in a jar, or placed by the creative items. */
    public static final DeferredBlock<AetherNodeBlock> NODE = ModBlocks.BLOCKS.registerBlock("aether_node", AetherNodeBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).noCollission().noOcclusion().noLootTable().strength(-1f, 3_600_000f)
                    .lightLevel(s -> 9).sound(SoundType.AMETHYST).pushReaction(PushReaction.BLOCK).isValidSpawn((s, l, p, t) -> false));
    public static final Supplier<BlockEntityType<NodeBlockEntity>> NODE_BE = ModContent.BLOCK_ENTITIES.register("aether_node",
            () -> BlockEntityType.Builder.of(NodeBlockEntity::new, NODE.get()).build(null));

    public static final DeferredItem<AetherLensItem> LENS = ModItems.ITEMS.registerItem("aether_lens", AetherLensItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<NodeJarItem> JAR = ModItems.ITEMS.registerItem("node_jar", NodeJarItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<NodeCatalystItem> CATALYST = ModItems.ITEMS.registerItem("node_catalyst", NodeCatalystItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<CreativeNodeItem> GOOD_NODE = ModItems.ITEMS.registerItem("creative_good_node", p -> new CreativeNodeItem(p, false),
            new Item.Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<CreativeNodeItem> BAD_NODE = ModItems.ITEMS.registerItem("creative_bad_node", p -> new CreativeNodeItem(p, true),
            new Item.Properties().rarity(Rarity.EPIC));
    public static final Supplier<DataComponentType<NodeContents>> NODE_CONTENTS = ModContent.COMPONENTS.registerComponentType("node_contents",
            b -> b.persistent(NodeContents.CODEC).networkSynchronized(NodeContents.STREAM_CODEC));

    public static final Supplier<NodeFeature> NODE_FEATURE = FEATURES.register("aether_node", NodeFeature::new);
    public static final Supplier<PlacementModifierType<NodeFrequencyFilter>> FREQUENCY_FILTER =
            PLACEMENTS.register("node_frequency", () -> () -> NodeFrequencyFilter.CODEC);

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        PLACEMENTS.register(modBus);
    }

    private NodeFeatureContent() {}
}
