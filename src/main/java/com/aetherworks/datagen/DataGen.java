package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.advancements.critereon.ItemPredicate;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.tags.IntrinsicHolderTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.AdvancementProvider;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

@EventBusSubscriber(modid = Aetherworks.MODID)
public final class DataGen {
    static final List<FeatureData> FEATURES = List.of(new MaterialData(), new MachineData(), new FluidData(), new NodeData(),
            new CorruptionData(), new ForgeData(), new RitualData(), new EquipmentData(), new EntityData(), new WorldgenData(),
            new ModularArmsData(), new ChemistryData(), new AlloyData(), new PartData(), new StructureData(), new OilData(), new PlantData(),
            new VaultData(), new BeltData(), new ArchiveData(), new CraftData(), new DeskData(), new ChamberData(), new TarnishData(), new TarnishMobData(),
            new ReactorData(), new FinaleData(), new AscendantData(), new EverwellData(), new AuraData(), new AuraHudData(),
            new ResearchTextData(), new StudyData(), new LockData(), new JournalScreenData(), new JournalData(), new GuideData());

    @SubscribeEvent
    static void gather(GatherDataEvent event) {
        DataGenerator gen = event.getGenerator();
        PackOutput out = gen.getPackOutput();
        ExistingFileHelper files = event.getExistingFileHelper();

        var builtin = new DatapackBuiltinEntriesProvider(out, event.getLookupProvider(), new RegistrySetBuilder()
                .add(Registries.CONFIGURED_FEATURE, c -> FEATURES.forEach(f -> f.configuredFeatures(c)))
                .add(Registries.PLACED_FEATURE, c -> FEATURES.forEach(f -> f.placedFeatures(c)))
                .add(Registries.CONFIGURED_CARVER, c -> FEATURES.forEach(f -> f.carvers(c)))
                .add(Registries.BIOME, c -> FEATURES.forEach(f -> f.biomes(c)))
                .add(Registries.DENSITY_FUNCTION, c -> FEATURES.forEach(f -> f.densityFunctions(c)))
                .add(Registries.NOISE_SETTINGS, c -> FEATURES.forEach(f -> f.noiseSettings(c)))
                .add(Registries.DIMENSION_TYPE, c -> FEATURES.forEach(f -> f.dimensionTypes(c)))
                .add(Registries.LEVEL_STEM, c -> FEATURES.forEach(f -> f.levelStems(c)))
                .add(Registries.PROCESSOR_LIST, c -> FEATURES.forEach(f -> f.processorLists(c)))
                .add(Registries.TEMPLATE_POOL, c -> FEATURES.forEach(f -> f.templatePools(c)))
                .add(Registries.STRUCTURE, c -> FEATURES.forEach(f -> f.structures(c)))
                .add(Registries.STRUCTURE_SET, c -> FEATURES.forEach(f -> f.structureSets(c)))
                .add(Registries.DAMAGE_TYPE, c -> FEATURES.forEach(f -> f.damageTypes(c)))
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, c -> FEATURES.forEach(f -> f.biomeModifiers(c))), Set.of(Aetherworks.MODID));
        gen.addProvider(event.includeServer(), builtin);
        CompletableFuture<HolderLookup.Provider> lookup = builtin.getRegistryProvider();

        gen.addProvider(event.includeClient(), new BlockStateProvider(out, Aetherworks.MODID, files) {
            @Override protected void registerStatesAndModels() { FEATURES.forEach(f -> f.blockStates(this)); }
        });
        gen.addProvider(event.includeClient(), new ItemModelProvider(out, Aetherworks.MODID, files) {
            @Override protected void registerModels() { FEATURES.forEach(f -> f.itemModels(this)); }
        });
        gen.addProvider(event.includeClient(), new LanguageProvider(out, Aetherworks.MODID, "en_us") {
            @Override protected void addTranslations() { FEATURES.forEach(f -> f.lang(this::add)); }
        });
        gen.addProvider(event.includeServer(), new RecipeProvider(out, lookup) {
            @Override protected void buildRecipes(RecipeOutput output, HolderLookup.Provider registries) { FEATURES.forEach(f -> f.recipes(output, registries)); }
        });

        var blockTags = new BlockTagsProvider(out, lookup, Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    @Override public void block(TagKey<Block> tag, Block... blocks) { tag(tag).add(blocks); }
                    @Override public void blockTag(TagKey<Block> tag, TagKey<Block> child) { tag(tag).addTag(child); }
                }));
            }
        };
        gen.addProvider(event.includeServer(), blockTags);
        gen.addProvider(event.includeServer(), new IntrinsicHolderTagsProvider<Item>(out, Registries.ITEM, lookup,
                item -> item.builtInRegistryHolder().key(), Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    @Override public void item(TagKey<Item> tag, ItemLike... items) { for (ItemLike i : items) tag(tag).add(i.asItem()); }
                    @Override public void itemTag(TagKey<Item> tag, TagKey<Item> child) { tag(tag).addTag(child); }
                }));
            }
        });
        gen.addProvider(event.includeServer(), new IntrinsicHolderTagsProvider<EntityType<?>>(out, Registries.ENTITY_TYPE, lookup,
                type -> type.builtInRegistryHolder().key(), Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    @Override public void entity(TagKey<EntityType<?>> tag, EntityType<?>... types) { tag(tag).add(types); }
                }));
            }
        });

        gen.addProvider(event.includeServer(), new TagsProvider<Biome>(out, Registries.BIOME, lookup, Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    @Override public void biome(TagKey<Biome> tag, List<ResourceKey<Biome>> biomes) { tag(tag).addAll(biomes); }
                    @Override public void biomeTag(TagKey<Biome> tag, TagKey<Biome> child) { tag(tag).addTag(child); }
                }));
            }
        });
        gen.addProvider(event.includeServer(), new TagsProvider<Structure>(out, Registries.STRUCTURE, lookup, Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    @Override public void structure(TagKey<Structure> tag, List<ResourceKey<Structure>> structures) { tag(tag).addAll(structures); }
                }));
            }
        });

        gen.addProvider(event.includeServer(), new TagsProvider<DamageType>(out, Registries.DAMAGE_TYPE, lookup, Aetherworks.MODID, files) {
            @Override
            protected void addTags(HolderLookup.Provider provider) {
                FEATURES.forEach(f -> f.tags(new Sink() {
                    // Optional, as they always were, so that a data pack may remove a damage type.
                    @Override public void damageType(TagKey<DamageType> tag, List<ResourceKey<DamageType>> types) { types.forEach(type -> tag(tag).addOptional(type.location())); }
                }));
            }
        });

        gen.addProvider(event.includeServer(), new LootTableProvider(out, Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(Blocks::new, LootContextParamSets.BLOCK),
                new LootTableProvider.SubProviderEntry(registries -> consumer -> FEATURES.forEach(f ->
                        f.entityLoot((type, table) -> consumer.accept(type.getDefaultLootTable(), table), registries)), LootContextParamSets.ENTITY),
                new LootTableProvider.SubProviderEntry(registries -> consumer -> FEATURES.forEach(f -> f.chestLoot(consumer, registries)), LootContextParamSets.CHEST)), lookup));
        gen.addProvider(event.includeServer(), new AdvancementProvider(out, lookup, files, List.of(
                (registries, saver, helper) -> FEATURES.forEach(f -> f.advancements(saver, registries)))));
    }

    private abstract static class Sink implements FeatureData.TagSink {
        @Override public void block(TagKey<Block> tag, Block... blocks) {}
        @Override public void item(TagKey<Item> tag, ItemLike... items) {}
        @Override public void blockTag(TagKey<Block> tag, TagKey<Block> child) {}
        @Override public void itemTag(TagKey<Item> tag, TagKey<Item> child) {}
        @Override public void entity(TagKey<EntityType<?>> tag, EntityType<?>... types) {}
        @Override public void biome(TagKey<Biome> tag, List<ResourceKey<Biome>> biomes) {}
        @Override public void biomeTag(TagKey<Biome> tag, TagKey<Biome> child) {}
        @Override public void structure(TagKey<Structure> tag, List<ResourceKey<Structure>> structures) {}
        @Override public void damageType(TagKey<DamageType> tag, List<ResourceKey<DamageType>> types) {}
    }

    private static final class Blocks extends BlockLootSubProvider implements FeatureData.BlockLoot {
        Blocks(HolderLookup.Provider registries) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        }

        @Override protected void generate() { FEATURES.forEach(f -> f.blockLoot(this)); }
        @Override protected Iterable<Block> getKnownBlocks() { return ModBlocks.BLOCKS.getEntries().stream().map(DeferredHolder::get).<Block>map(b -> b).toList(); }
        @Override public void dropSelf(Block block) { super.dropSelf(block); }
        @Override public void dropOre(Block block, Item drop) { add(block, createOreDrop(block, drop)); }
        @Override public void add(Block block, LootTable.Builder table) { super.add(block, table); }
        @Override public HolderLookup.Provider registries() { return registries; }
    }

    // ---- Helpers for recipe unlock conditions ----

    public static Criterion<?> has(ItemLike item) {
        return InventoryChangeTrigger.TriggerInstance.hasItems(item);
    }

    public static Criterion<?> has(TagKey<Item> tag) {
        return InventoryChangeTrigger.TriggerInstance.hasItems(ItemPredicate.Builder.item().of(tag));
    }

    public static String name(ItemLike item) {
        return BuiltInRegistries.ITEM.getKey(item.asItem()).getPath();
    }

    private DataGen() {}
}
