package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.worldgen.VeinConfig;
import com.aetherworks.worldgen.VeinFrequency;
import com.aetherworks.worldgen.WorldgenContent;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.holdersets.OrHolderSet;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import static com.aetherworks.material.AetherMaterial.*;

final class WorldgenData implements FeatureData {
    /** A usual vein of radius 7 and height 4 holds about 150 ores. */
    private record Vein(AetherMaterial metal, float radius, float height, float density) {
        ResourceKey<ConfiguredFeature<?, ?>> key() {
            return ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id(metal.id + "_vein"));
        }
    }

    /** Where a vein is found. Veins that start in open air place nothing, so high ranges only matter in mountains. */
    private record Spread(AetherMaterial metal, String suffix, float perChunk, int minY, int maxY) {
        ResourceKey<PlacedFeature> key() {
            return ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id(metal.id + "_vein" + suffix));
        }
    }

    private static final List<Vein> VEINS = List.of(
            new Vein(COPPER, 8, 4, 0.6f), new Vein(IRON, 7, 4, 0.6f), new Vein(TIN, 7, 3.5f, 0.55f),
            new Vein(ZINC, 7, 3.5f, 0.55f), new Vein(LEAD, 7, 4, 0.55f), new Vein(SILVER, 6, 3.5f, 0.5f),
            new Vein(NICKEL, 6.5f, 3.5f, 0.5f), new Vein(GOLD, 6, 3, 0.5f), new Vein(AETHERIUM, 5, 3, 0.5f));

    // Copper, tin and shallow iron overlap at cave and hillside height so that a new player meets all three quickly.
    private static final List<Spread> SPREADS = List.of(
            new Spread(COPPER, "", 0.25f, 0, 96),
            new Spread(IRON, "_shallow", 0.22f, 16, 88), new Spread(IRON, "_deep", 0.16f, -56, 16), new Spread(IRON, "_mountain", 0.35f, 88, 224),
            new Spread(TIN, "", 0.22f, 8, 84),
            new Spread(ZINC, "", 0.16f, -16, 64),
            new Spread(LEAD, "", 0.16f, -40, 40),
            new Spread(SILVER, "", 0.11f, -48, 24),
            new Spread(NICKEL, "", 0.12f, -60, 16),
            new Spread(GOLD, "", 0.11f, -60, 20),
            new Spread(AETHERIUM, "", 0.08f, -60, -16));

    /** The rock a vein lies in, which also decides which of its ore blocks are used. */
    private enum Host { ROCK, NETHERRACK, NETHERRACK_AND_BASALT, END_STONE }

    /** A vein that belongs to certain biomes. Each has a biome modifier of its own. */
    private record Regional(AetherMaterial material, String suffix, float perChunk, float radius, float height, float density, int minY, int maxY, Host host, List<TagKey<Biome>> biomes,
                            List<ResourceKey<Biome>> lands) {
        Regional(AetherMaterial material, String suffix, float perChunk, float radius, float height, float density, int minY, int maxY, Host host, List<TagKey<Biome>> biomes) {
            this(material, suffix, perChunk, radius, height, density, minY, maxY, host, biomes, List.of());
        }

        String id() {
            return material.id + "_vein" + suffix;
        }

        ResourceKey<ConfiguredFeature<?, ?>> feature() {
            return ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id(id()));
        }

        ResourceKey<PlacedFeature> placed() {
            return ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id(id()));
        }

        List<OreConfiguration.TargetBlockState> targets() {
            List<OreConfiguration.TargetBlockState> targets = new ArrayList<>();
            if (host == Host.ROCK) {
                targets.add(target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), Form.ORE));
                if (material.has(Form.DEEPSLATE_ORE)) targets.add(target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES), Form.DEEPSLATE_ORE));
            } else if (host == Host.END_STONE) targets.add(target(new BlockMatchTest(Blocks.END_STONE), Form.END_ORE));
            else {
                targets.add(target(new BlockMatchTest(Blocks.NETHERRACK), Form.NETHER_ORE));
                if (host == Host.NETHERRACK_AND_BASALT) targets.add(target(new BlockMatchTest(Blocks.BASALT), Form.NETHER_ORE));
            }
            return targets;
        }

        private OreConfiguration.TargetBlockState target(RuleTest rock, Form ore) {
            return OreConfiguration.target(rock, MaterialItems.block(material, ore).defaultBlockState());
        }
    }

    // No biome may gain more than 0.40 of these for each chunk. A game test adds them up.
    private static final List<Regional> REGIONAL = List.of(
            new Regional(ALUMINUM, "", 0.14f, 7, 3, 0.5f, 32, 110, Host.ROCK, List.of(BiomeTags.IS_JUNGLE, BiomeTags.IS_SAVANNA, BiomeTags.IS_BADLANDS, Tags.Biomes.IS_SWAMP)),
            new Regional(TITANIUM, "", 0.14f, 7, 3, 0.45f, 0, 60, Host.ROCK, List.of(BiomeTags.IS_OCEAN, BiomeTags.IS_BEACH, BiomeTags.IS_RIVER)),
            new Regional(TUNGSTEN, "", 0.10f, 5, 3, 0.45f, -60, 32, Host.ROCK, List.of(BiomeTags.IS_MOUNTAIN, BiomeTags.IS_HILL)),
            new Regional(SULFUR, "", 0.08f, 5, 3, 0.5f, -50, 40, Host.ROCK, List.of(BiomeTags.IS_BADLANDS, Tags.Biomes.IS_DESERT)),
            new Regional(SULFUR, "_nether", 0.20f, 6, 3, 0.5f, 8, 116, Host.NETHERRACK, List.of(BiomeTags.IS_NETHER)),
            new Regional(SALT, "", 0.14f, 8, 3, 0.6f, 10, 62, Host.ROCK, List.of(BiomeTags.IS_OCEAN, BiomeTags.IS_BADLANDS, Tags.Biomes.IS_DESERT)),
            new Regional(FLUORITE, "", 0.08f, 4, 3, 0.4f, -40, 30, Host.ROCK, List.of(BiomeTags.IS_FOREST, BiomeTags.IS_TAIGA)),
            new Regional(PYRELITH, "", 0.12f, 4, 4, 0.35f, 10, 100, Host.NETHERRACK_AND_BASALT, List.of(BiomeTags.IS_NETHER)),
            new Regional(TIDEGLASS, "", 0.08f, 4, 3, 0.4f, -20, 50, Host.ROCK, List.of(BiomeTags.IS_OCEAN, BiomeTags.IS_RIVER, Tags.Biomes.IS_SWAMP)),
            // Most of this range is open air, so far fewer are found.
            new Regional(ZEPHYRITE, "", 0.20f, 4, 3, 0.4f, 90, 220, Host.ROCK, List.of(BiomeTags.IS_MOUNTAIN)),
            new Regional(MONAZITE, "", 0.06f, 5, 3, 0.45f, -60, 0, Host.ROCK, List.of(BiomeTags.IS_FOREST, Tags.Biomes.IS_PLAINS)),
            // The outer islands only. The island of the dragon has none.
            new Regional(NULLITE, "", 0.10f, 4, 3, 0.4f, 10, 60, Host.END_STONE, List.of(), List.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS)),
            new Regional(IRIDIUM, "", 0.05f, 4, 3, 0.4f, 10, 60, Host.END_STONE, List.of(), List.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS)),
            new Regional(EMPYRIUM, "", 0.06f, 4, 3, 0.35f, 10, 60, Host.END_STONE, List.of(), List.of(Biomes.END_HIGHLANDS)));

    private static List<PlacementModifier> placement(float perChunk, int minY, int maxY) {
        return List.of(new VeinFrequency(perChunk), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(minY), VerticalAnchor.absolute(maxY)), BiomeFilter.biome());
    }

    @Override
    public void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {
        for (Regional r : REGIONAL)
            c.register(r.feature(), new ConfiguredFeature<>(WorldgenContent.VEIN.get(), new VeinConfig(r.targets(), r.radius, r.height, r.density)));
        for (Vein v : VEINS) {
            var targets = List.of(
                    OreConfiguration.target(new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES), MaterialItems.block(v.metal, Form.ORE).defaultBlockState()),
                    OreConfiguration.target(new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES), MaterialItems.block(v.metal, Form.DEEPSLATE_ORE).defaultBlockState()));
            c.register(v.key(), new ConfiguredFeature<>(WorldgenContent.VEIN.get(), new VeinConfig(targets, v.radius, v.height, v.density)));
        }
    }

    @Override
    public void placedFeatures(BootstrapContext<PlacedFeature> c) {
        var veins = c.lookup(Registries.CONFIGURED_FEATURE);
        for (Spread s : SPREADS) {
            Vein vein = VEINS.stream().filter(v -> v.metal == s.metal).findFirst().orElseThrow();
            c.register(s.key(), new PlacedFeature(veins.getOrThrow(vein.key()), placement(s.perChunk, s.minY, s.maxY)));
        }
        for (Regional r : REGIONAL) c.register(r.placed(), new PlacedFeature(veins.getOrThrow(r.feature()), placement(r.perChunk, r.minY, r.maxY)));
    }

    @Override
    public void biomeModifiers(BootstrapContext<BiomeModifier> c) {
        var overworld = c.lookup(Registries.BIOME).getOrThrow(BiomeTags.IS_OVERWORLD);
        // Badlands keep ORE_GOLD_EXTRA, which is part of what makes them worth visiting.
        c.register(modifier("remove_vanilla_ores"), BiomeModifiers.RemoveFeaturesBiomeModifier.allSteps(overworld, features(c, Stream.of(
                OrePlacements.ORE_COPPER, OrePlacements.ORE_COPPER_LARGE, OrePlacements.ORE_IRON_UPPER, OrePlacements.ORE_IRON_MIDDLE,
                OrePlacements.ORE_IRON_SMALL, OrePlacements.ORE_GOLD, OrePlacements.ORE_GOLD_LOWER))));
        c.register(modifier("add_ore_veins"), new BiomeModifiers.AddFeaturesBiomeModifier(overworld,
                features(c, SPREADS.stream().map(Spread::key)), GenerationStep.Decoration.UNDERGROUND_ORES));
        var biomes = c.lookup(Registries.BIOME);
        for (Regional r : REGIONAL) {
            List<HolderSet<Biome>> places = r.lands.isEmpty() ? r.biomes.stream().<HolderSet<Biome>>map(biomes::getOrThrow).toList()
                    : List.of(HolderSet.direct(r.lands.stream().<Holder<Biome>>map(biomes::getOrThrow).toList()));
            c.register(modifier("add_" + r.id()), new BiomeModifiers.AddFeaturesBiomeModifier(places.size() == 1 ? places.getFirst() : new OrHolderSet<>(places),
                    features(c, Stream.of(r.placed())), GenerationStep.Decoration.UNDERGROUND_ORES));
        }
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("dataPack.aetherworks.gating", "Aetherworks progression");
        add.accept("dataPack.aetherworks.gating.description", "Diamond gear and some key recipes need Aetherworks materials");
    }

    private static HolderSet<PlacedFeature> features(BootstrapContext<BiomeModifier> c, Stream<ResourceKey<PlacedFeature>> keys) {
        var lookup = c.lookup(Registries.PLACED_FEATURE);
        return HolderSet.direct(keys.<Holder<PlacedFeature>>map(lookup::getOrThrow).toList());
    }

    private static ResourceKey<BiomeModifier> modifier(String id) {
        return ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Aetherworks.id(id));
    }
}
