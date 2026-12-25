package com.aetherworks.datagen;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.world.BiomeModifier;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** One feature's generated data. Implementations are listed in {@link DataGen#FEATURES}. */
public interface FeatureData {
    /** Block states and block models, including the block's item model (use simpleBlockWithItem or similar). */
    default void blockStates(BlockStateProvider p) {}
    /** Item models for things that are not blocks. */
    default void itemModels(ItemModelProvider p) {}
    /** English text: translation key, then text. */
    default void lang(BiConsumer<String, String> add) {}
    default void recipes(RecipeOutput out, HolderLookup.Provider registries) {}
    default void tags(TagSink tags) {}
    /** Loot for this feature's blocks. DataGen fails if any registered block with loot has none. */
    default void blockLoot(BlockLoot loot) {}
    default void entityLoot(BiConsumer<EntityType<?>, LootTable.Builder> add, HolderLookup.Provider registries) {}
    default void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {}
    default void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {}
    default void placedFeatures(BootstrapContext<PlacedFeature> c) {}
    default void biomeModifiers(BootstrapContext<BiomeModifier> c) {}
    default void damageTypes(BootstrapContext<DamageType> c) {}

    interface TagSink {
        void block(net.minecraft.tags.TagKey<Block> tag, Block... blocks);
        void item(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag, net.minecraft.world.level.ItemLike... items);
        void blockTag(net.minecraft.tags.TagKey<Block> tag, net.minecraft.tags.TagKey<Block> child);
        void itemTag(net.minecraft.tags.TagKey<net.minecraft.world.item.Item> tag, net.minecraft.tags.TagKey<net.minecraft.world.item.Item> child);
        void entity(net.minecraft.tags.TagKey<EntityType<?>> tag, EntityType<?>... types);
    }

    interface BlockLoot {
        void dropSelf(Block block);
        /** Drops the item, with Fortune and Silk Touch support. */
        void dropOre(Block block, net.minecraft.world.item.Item drop);
        void add(Block block, LootTable.Builder table);
        HolderLookup.Provider registries();
    }
}
