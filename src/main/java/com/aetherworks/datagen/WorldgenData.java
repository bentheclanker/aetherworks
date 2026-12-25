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
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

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

    @Override
    public void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {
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
            c.register(s.key(), new PlacedFeature(veins.getOrThrow(vein.key()), List.of(
                    new VeinFrequency(s.perChunk), InSquarePlacement.spread(),
                    HeightRangePlacement.uniform(VerticalAnchor.absolute(s.minY), VerticalAnchor.absolute(s.maxY)), BiomeFilter.biome())));
        }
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
