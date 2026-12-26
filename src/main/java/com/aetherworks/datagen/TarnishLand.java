package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.tarnish.world.LastWell;
import com.aetherworks.tarnish.world.TarnishWorld;
import com.aetherworks.worldgen.VeinConfig;
import com.aetherworks.worldgen.VeinFrequency;
import com.aetherworks.worldgen.WorldgenContent;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.Pools;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.AmbientMoodSettings;
import net.minecraft.world.level.biome.AmbientParticleSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.SurfaceRules;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.TreeConfiguration;
import net.minecraft.world.level.levelgen.feature.featuresize.TwoLayersFeatureSize;
import net.minecraft.world.level.levelgen.feature.foliageplacers.BlobFoliagePlacer;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.feature.trunkplacers.ForkingTrunkPlacer;
import net.minecraft.world.level.levelgen.heightproviders.ConstantHeight;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;

import static com.aetherworks.material.AetherMaterial.*;
import static net.minecraft.world.level.levelgen.DensityFunctions.*;

/** The land of the Tarnish: its shape, biomes, features, ores and structures. {@link TarnishData} calls it. */
final class TarnishLand {
    private static final int HEIGHT = 256;

    // ---- Shape ----
    // Biomes follow two noises: wetness first, then warmth. The land blends over a small range around each border.

    private static final float WET = 0.22f, COLD = -0.17f, WARM = 0.20f;
    private static final double BLEND = 0.05;

    private static DensityFunction ref(HolderGetter<DensityFunction> functions, String id) {
        return new HolderHolder(functions.getOrThrow(ResourceKey.create(Registries.DENSITY_FUNCTION, ResourceLocation.withDefaultNamespace(id))));
    }

    /** From 0 below the border to 1 above it. */
    private static DensityFunction above(DensityFunction noise, double border) {
        return add(mul(noise, constant(0.5 / BLEND)), constant(0.5 - border * 0.5 / BLEND)).clamp(0, 1);
    }

    /** What to add to the gradient so that the land lies at this height. */
    private static DensityFunction height(double y) {
        return constant(y / HEIGHT * 2 - 1);
    }

    private static DensityFunction bumps(HolderGetter<NormalNoise.NoiseParameters> noises, ResourceKey<NormalNoise.NoiseParameters> noise, double scale, double blocks) {
        return mul(constant(blocks / HEIGHT * 2), noise(noises.getOrThrow(noise), scale, 0));
    }

    static void noiseSettings(BootstrapContext<NoiseGeneratorSettings> c) {
        var functions = c.lookup(Registries.DENSITY_FUNCTION);
        var noises = c.lookup(Registries.NOISE);
        DensityFunction shiftX = ref(functions, "shift_x"), shiftZ = ref(functions, "shift_z");
        DensityFunction warmth = flatCache(shiftedNoise2d(shiftX, shiftZ, 0.75, noises.getOrThrow(Noises.TEMPERATURE)));
        DensityFunction wetness = flatCache(shiftedNoise2d(shiftX, shiftZ, 0.4, noises.getOrThrow(Noises.VEGETATION)));

        DensityFunction flats = add(height(68), bumps(noises, Noises.GRAVEL, 0.5, 5));
        DensityFunction wood = add(height(76), add(bumps(noises, Noises.GRAVEL, 0.9, 11), bumps(noises, Noises.SURFACE, 0.4, 3)));
        // Islands stand out of the sludge here and there.
        DensityFunction works = add(height(42), add(bumps(noises, Noises.GRAVEL, 2.2, 19), bumps(noises, Noises.SURFACE, 0.7, 4)));
        // Pillars begin where a noise is high, and rise steeply. A slower noise makes some much taller than others.
        DensityFunction pillar = add(mul(noise(noises.getOrThrow(Noises.PILLAR), 3.2, 0.25), constant(5)), constant(-1.1)).clamp(0, 1);
        DensityFunction tall = add(constant(0.42), mul(constant(0.34), noise(noises.getOrThrow(Noises.GRAVEL), 1.7, 0))).clamp(0.1, 0.72);
        DensityFunction spires = add(add(height(61), bumps(noises, Noises.GRAVEL, 0.8, 7)), mul(pillar, tall));

        DensityFunction offset = lerp(cache2d(above(wetness, WET)), lerp(cache2d(above(warmth, WARM)), lerp(cache2d(above(warmth, COLD)), wood, flats), spires), works);
        DensityFunction rough = mul(constant(0.05), noise(noises.getOrThrow(Noises.SURFACE_SECONDARY), 1, 2));
        DensityFunction land = add(add(yClampedGradient(0, HEIGHT, 1, -1), offset), rough);
        DensityFunction solid = cacheOnce(mul(constant(8), land));

        DensityFunction layers = mul(constant(4), noise(noises.getOrThrow(Noises.CAVE_LAYER), 8).square());
        DensityFunction halls = add(add(constant(0.19), noise(noises.getOrThrow(Noises.CAVE_CHEESE), 2 / 3.0)).clamp(-1, 1),
                add(constant(1.5), mul(constant(-0.64), solid)).clamp(0, 0.5));
        DensityFunction entrances = ref(functions, "overworld/caves/entrances");
        DensityFunction tunnels = add(ref(functions, "overworld/caves/spaghetti_2d"), ref(functions, "overworld/caves/spaghetti_roughness_function"));
        DensityFunction columns = ref(functions, "overworld/caves/pillars");
        DensityFunction caves = max(min(min(add(layers, halls), entrances), tunnels), rangeChoice(columns, -1_000_000, 0.03, constant(-1_000_000), columns));
        DensityFunction carved = rangeChoice(solid, -1_000_000, 1.5625, min(solid, mul(constant(5), entrances)), caves);
        DensityFunction shape = mul(interpolated(blendDensity(ends(carved))), constant(0.64)).squeeze();

        c.register(TarnishKeys.NOISE, new NoiseGeneratorSettings(NoiseSettings.create(0, HEIGHT, 1, 2), TarnishContent.TARNSTONE.get().defaultBlockState(),
                // The sludge is put in later, so that caves stay dry.
                Blocks.AIR.defaultBlockState(),
                new NoiseRouter(zero(), zero(), zero(), zero(), warmth, wetness, zero(), zero(), zero(), zero(), ends(solid).clamp(-64, 64), shape, zero(), zero(), zero()),
                surface(), List.of(), TarnishWorld.SLUDGE_LEVEL, false, false, false, false));
    }

    /** Closes the floor and keeps the highest blocks free. */
    private static DensityFunction ends(DensityFunction inner) {
        DensityFunction top = lerp(yClampedGradient(HEIGHT - 20, HEIGHT - 4, 1, 0), -0.3, inner);
        return lerp(yClampedGradient(0, 20, 0, 1), 0.12, top);
    }

    private static SurfaceRules.RuleSource surface() {
        var floor = SurfaceRules.ON_FLOOR;
        var under = SurfaceRules.UNDER_FLOOR;
        var rust = SurfaceRules.state(TarnishContent.RUST_PLATE.get().defaultBlockState());
        var ash = SurfaceRules.state(TarnishContent.ASH_SOIL.get().defaultBlockState());
        var plates = SurfaceRules.noiseCondition(Noises.SURFACE, -0.12, 0.35);
        var top = SurfaceRules.sequence(
                SurfaceRules.ifTrue(SurfaceRules.isBiome(TarnishKeys.RUST_FLATS), SurfaceRules.sequence(
                        SurfaceRules.ifTrue(floor, SurfaceRules.sequence(SurfaceRules.ifTrue(plates, rust), ash)),
                        SurfaceRules.ifTrue(under, SurfaceRules.sequence(SurfaceRules.ifTrue(SurfaceRules.noiseCondition(Noises.SURFACE, 0.1, 0.25), rust), ash)))),
                SurfaceRules.ifTrue(SurfaceRules.isBiome(TarnishKeys.QUIET_WOOD), SurfaceRules.ifTrue(under, SurfaceRules.ifTrue(SurfaceRules.not(SurfaceRules.steep()), ash))),
                SurfaceRules.ifTrue(SurfaceRules.isBiome(TarnishKeys.DROWNED_WORKS), SurfaceRules.ifTrue(under, SurfaceRules.sequence(
                        SurfaceRules.ifTrue(SurfaceRules.noiseCondition(Noises.SURFACE, 0.3), rust), ash))),
                SurfaceRules.ifTrue(SurfaceRules.isBiome(TarnishKeys.WEEPING_SPIRES), SurfaceRules.ifTrue(floor,
                        SurfaceRules.ifTrue(SurfaceRules.noiseCondition(Noises.SURFACE, 0.05), SurfaceRules.ifTrue(SurfaceRules.not(SurfaceRules.steep()), ash)))));
        return SurfaceRules.sequence(
                SurfaceRules.ifTrue(SurfaceRules.verticalGradient("bedrock_floor", VerticalAnchor.bottom(), VerticalAnchor.aboveBottom(5)), SurfaceRules.state(Blocks.BEDROCK.defaultBlockState())),
                SurfaceRules.ifTrue(SurfaceRules.abovePreliminarySurface(), top),
                SurfaceRules.ifTrue(SurfaceRules.verticalGradient("deep_tarnstone", VerticalAnchor.absolute(20), VerticalAnchor.absolute(28)),
                        SurfaceRules.state(TarnishContent.DEEP_TARNSTONE.get().defaultBlockState())));
    }

    static void dimensionTypes(BootstrapContext<DimensionType> c) {
        // It is always night, but the sky still gives light. So creatures of the dark may come at any light of the sky, and never near lamps.
        c.register(TarnishKeys.TYPE, new DimensionType(OptionalLong.of(13_000), true, false, false, true, 1, false, false, 0, HEIGHT, HEIGHT, BlockTags.INFINIBURN_OVERWORLD,
                TarnishKeys.TARNISH, 0.05f, new DimensionType.MonsterSettings(false, false, UniformInt.of(0, 11), 0)));
    }

    static void levelStems(BootstrapContext<LevelStem> c) {
        var biomes = c.lookup(Registries.BIOME);
        var places = new Climate.ParameterList<Holder<Biome>>(List.of(
                Pair.of(place(-2, 2, WET, 2), biomes.getOrThrow(TarnishKeys.DROWNED_WORKS)),
                Pair.of(place(-2, COLD, -2, WET), biomes.getOrThrow(TarnishKeys.QUIET_WOOD)),
                Pair.of(place(COLD, WARM, -2, WET), biomes.getOrThrow(TarnishKeys.RUST_FLATS)),
                Pair.of(place(WARM, 2, -2, WET), biomes.getOrThrow(TarnishKeys.WEEPING_SPIRES))));
        c.register(TarnishKeys.STEM, new LevelStem(c.lookup(Registries.DIMENSION_TYPE).getOrThrow(TarnishKeys.TYPE),
                new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromList(places), c.lookup(Registries.NOISE_SETTINGS).getOrThrow(TarnishKeys.NOISE))));
    }

    private static Climate.ParameterPoint place(float warmFrom, float warmTo, float wetFrom, float wetTo) {
        var any = Climate.Parameter.point(0);
        return Climate.parameters(Climate.Parameter.span(warmFrom, warmTo), Climate.Parameter.span(wetFrom, wetTo), any, any, any, any, 0);
    }

    // ---- Features ----

    /** A vein that is found only here. */
    private record Vein(AetherMaterial ore, float perChunk, float radius, float height, float density, int minY, int maxY) {}

    private static final List<Vein> VEINS = List.of(new Vein(MURKITE, 0.30f, 7, 4, 0.55f, 5, 200), new Vein(DUSKSILVER, 0.16f, 6, 3, 0.50f, 5, 100),
            new Vein(VEXALITE, 0.14f, 4, 4, 0.40f, 20, 160), new Vein(HOLLOWITE, 0.05f, 3, 3, 0.35f, 5, 40));

    private static final String SLUDGE = "tarn_sludge", GEAR = "buried_gear", CONDUITS = "dead_conduits", CLUSTERS = "vexalite_clusters", ICHOR = "ichor_pool", HALL = "sunken_hall", TREES = "hushwood_trees";

    private static ResourceKey<ConfiguredFeature<?, ?>> feature(String id) {
        return ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id(id));
    }

    private static ResourceKey<PlacedFeature> placed(String id) {
        return ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id(id));
    }

    private static String vein(Vein v) {
        return "tarnished_" + v.ore.id + "_vein";
    }

    static void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {
        for (Vein v : VEINS) {
            var targets = List.of(OreConfiguration.target(new TagMatchTest(TarnishKeys.ORE_REPLACEABLES), MaterialItems.block(v.ore, Form.TARN_ORE).defaultBlockState()));
            c.register(feature(vein(v)), new ConfiguredFeature<>(WorldgenContent.VEIN.get(), new VeinConfig(targets, v.radius, v.height, v.density)));
        }
        plain(c, SLUDGE, TarnishWorld.SLUDGE.get());
        plain(c, GEAR, TarnishWorld.GEAR.get());
        plain(c, CONDUITS, TarnishWorld.CONDUITS.get());
        plain(c, CLUSTERS, TarnishWorld.CLUSTERS.get());
        plain(c, ICHOR, TarnishWorld.ICHOR_POOL.get());
        plain(c, HALL, TarnishWorld.HALL.get());
        c.register(TarnishContent.HUSHWOOD_TREE, new ConfiguredFeature<>(Feature.TREE, new TreeConfiguration.TreeConfigurationBuilder(
                BlockStateProvider.simple(TarnishContent.HUSHWOOD_LOG.get()), new ForkingTrunkPlacer(6, 3, 3),
                BlockStateProvider.simple(TarnishContent.HUSHWOOD_LEAVES.get()), new BlobFoliagePlacer(ConstantInt.of(2), ConstantInt.of(0), 3),
                new TwoLayersFeatureSize(1, 0, 2)).dirt(BlockStateProvider.simple(TarnishContent.ASH_SOIL.get())).ignoreVines().build()));
    }

    private static void plain(BootstrapContext<ConfiguredFeature<?, ?>> c, String id, Feature<NoneFeatureConfiguration> feature) {
        c.register(feature(id), new ConfiguredFeature<>(feature, NoneFeatureConfiguration.INSTANCE));
    }

    static void placedFeatures(BootstrapContext<PlacedFeature> c) {
        for (Vein v : VEINS) place(c, vein(v), feature(vein(v)), new VeinFrequency(v.perChunk), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(v.minY), VerticalAnchor.absolute(v.maxY)), BiomeFilter.biome());
        // Runs once for each chunk, from its corner.
        place(c, SLUDGE, feature(SLUDGE), BiomeFilter.biome());
        surface(c, GEAR, 9);
        surface(c, CONDUITS, 3);
        surface(c, ICHOR, 6);
        surface(c, HALL, 14);
        place(c, CLUSTERS, feature(CLUSTERS), CountPlacement.of(14), InSquarePlacement.spread(),
                HeightRangePlacement.uniform(VerticalAnchor.absolute(52), VerticalAnchor.absolute(150)), BiomeFilter.biome());
        place(c, TREES, TarnishContent.HUSHWOOD_TREE, CountPlacement.of(UniformInt.of(2, 5)), InSquarePlacement.spread(), HeightmapPlacement.onHeightmap(Heightmap.Types.OCEAN_FLOOR),
                BlockPredicateFilter.forPredicate(BlockPredicate.wouldSurvive(TarnishContent.HUSHWOOD_SAPLING.get().defaultBlockState(), Vec3i.ZERO)), BiomeFilter.biome());
    }

    private static void surface(BootstrapContext<PlacedFeature> c, String id, int chunks) {
        place(c, id, feature(id), RarityFilter.onAverageOnceEvery(chunks), InSquarePlacement.spread(), HeightmapPlacement.onHeightmap(Heightmap.Types.WORLD_SURFACE_WG), BiomeFilter.biome());
    }

    private static void place(BootstrapContext<PlacedFeature> c, String id, ResourceKey<ConfiguredFeature<?, ?>> feature, PlacementModifier... how) {
        c.register(placed(id), new PlacedFeature(c.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(feature), List.of(how)));
    }

    /** Nodes are added like everywhere else. */
    static void biomeModifiers(BootstrapContext<BiomeModifier> c) {
        c.register(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Aetherworks.id("aether_node_tarnish")), new BiomeModifiers.AddFeaturesBiomeModifier(
                c.lookup(Registries.BIOME).getOrThrow(TarnishKeys.IS_TARNISH), HolderSet.direct(c.lookup(Registries.PLACED_FEATURE).getOrThrow(placed("aether_node"))),
                GenerationStep.Decoration.TOP_LAYER_MODIFICATION));
    }

    // ---- Biomes ----

    static void biomes(BootstrapContext<Biome> c) {
        c.register(TarnishKeys.RUST_FLATS, biome(c, 0x8A4B2E, 0x3A1A16, new AmbientParticleSettings(ParticleTypes.ASH, 0.03f), List.of(GEAR, CONDUITS), List.of()));
        c.register(TarnishKeys.WEEPING_SPIRES, biome(c, 0x5E3A5C, 0x2A1430, null, List.of(), List.of(CLUSTERS)));
        c.register(TarnishKeys.DROWNED_WORKS, biome(c, 0x474A2C, 0x241E18, null, List.of(CONDUITS, HALL, ICHOR), List.of()));
        c.register(TarnishKeys.QUIET_WOOD, biome(c, 0x8D8790, 0x3A343E, new AmbientParticleSettings(ParticleTypes.WHITE_ASH, 0.008f), List.of(), List.of(TREES)));
    }

    /** The lists keep one order in all biomes, or the game refuses to start. */
    private static Biome biome(BootstrapContext<Biome> c, int fog, int sky, AmbientParticleSettings particles, List<String> ground, List<String> growth) {
        var features = c.lookup(Registries.PLACED_FEATURE);
        var generation = new BiomeGenerationSettings.Builder(features, c.lookup(Registries.CONFIGURED_CARVER));
        generation.addFeature(GenerationStep.Decoration.RAW_GENERATION, features.getOrThrow(placed(SLUDGE)));
        for (String id : ground) generation.addFeature(GenerationStep.Decoration.LOCAL_MODIFICATIONS, features.getOrThrow(placed(id)));
        for (Vein v : VEINS) generation.addFeature(GenerationStep.Decoration.UNDERGROUND_ORES, features.getOrThrow(placed(vein(v))));
        for (String id : growth) generation.addFeature(GenerationStep.Decoration.VEGETAL_DECORATION, features.getOrThrow(placed(id)));
        var mobs = new MobSpawnSettings.Builder()
                .addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(EntityContent.THRALL.get(), 20, 1, 2))
                .addSpawn(MobCategory.MONSTER, new MobSpawnSettings.SpawnerData(EntityContent.SHARDLING.get(), 15, 1, 2));
        var effects = new BiomeSpecialEffects.Builder().fogColor(fog).skyColor(sky).waterColor(0x5B4A3A).waterFogColor(0x241C18).foliageColorOverride(0xD5D2CF).grassColorOverride(0x8A8278)
                .ambientMoodSound(new AmbientMoodSettings(SoundEvents.AMBIENT_CAVE, 6000, 8, 2));
        if (particles != null) effects.ambientParticle(particles);
        return new Biome.BiomeBuilder().hasPrecipitation(false).temperature(0.9f).downfall(0).specialEffects(effects.build()).mobSpawnSettings(mobs.build()).generationSettings(generation.build()).build();
    }

    // ---- Structures ----

    private static final ResourceKey<Structure> OUTPOST = structure("rusted_outpost"), FOUNDRY = structure("drowned_foundry");
    private static final int APART = 6;

    private static ResourceKey<Structure> structure(String id) {
        return ResourceKey.create(Registries.STRUCTURE, Aetherworks.id(id));
    }

    private static ResourceKey<StructureTemplatePool> pool(String id) {
        return ResourceKey.create(Registries.TEMPLATE_POOL, Aetherworks.id(id));
    }

    static void templatePools(BootstrapContext<StructureTemplatePool> c) {
        var end = c.lookup(Registries.TEMPLATE_POOL).getOrThrow(Pools.EMPTY);
        c.register(pool("rusted_outpost/start"), new StructureTemplatePool(end, List.of(Pair.of(piece("rusted_outpost/yard"), 1)), StructureTemplatePool.Projection.RIGID));
        c.register(pool("rusted_outpost/houses"), new StructureTemplatePool(end, List.of(Pair.of(piece("rusted_outpost/workshop"), 3), Pair.of(piece("rusted_outpost/store"), 3),
                Pair.of(piece("rusted_outpost/chimney"), 2), Pair.of(piece("rusted_outpost/wall"), 2)), StructureTemplatePool.Projection.RIGID));
        c.register(pool("drowned_foundry"), new StructureTemplatePool(end, List.of(Pair.of(piece("drowned_foundry"), 1)), StructureTemplatePool.Projection.RIGID));
    }

    private static java.util.function.Function<StructureTemplatePool.Projection, ? extends StructurePoolElement> piece(String id) {
        return StructurePoolElement.single(Aetherworks.id(id).toString());
    }

    static void structures(BootstrapContext<Structure> c) {
        var biomes = c.lookup(Registries.BIOME);
        var pools = c.lookup(Registries.TEMPLATE_POOL);
        c.register(OUTPOST, new JigsawStructure(settings(HolderSet.direct(biomes.getOrThrow(TarnishKeys.RUST_FLATS), biomes.getOrThrow(TarnishKeys.QUIET_WOOD)), TerrainAdjustment.BEARD_THIN),
                pools.getOrThrow(pool("rusted_outpost/start")), 2, ConstantHeight.of(VerticalAnchor.absolute(0)), false, Heightmap.Types.WORLD_SURFACE_WG));
        c.register(FOUNDRY, new JigsawStructure(settings(HolderSet.direct(biomes.getOrThrow(TarnishKeys.DROWNED_WORKS)), TerrainAdjustment.BEARD_THIN),
                pools.getOrThrow(pool("drowned_foundry")), 1, ConstantHeight.of(VerticalAnchor.absolute(0)), false, Heightmap.Types.WORLD_SURFACE_WG));
        c.register(LastWell.KEY, new LastWell(settings(biomes.getOrThrow(TarnishKeys.IS_TARNISH), TerrainAdjustment.NONE)));
    }

    private static Structure.StructureSettings settings(HolderSet<Biome> biomes, TerrainAdjustment ground) {
        return new Structure.StructureSettings(biomes, Map.of(), GenerationStep.Decoration.SURFACE_STRUCTURES, ground);
    }

    static void structureSets(BootstrapContext<StructureSet> c) {
        var structures = c.lookup(Registries.STRUCTURE);
        var well = c.register(LastWell.SET, new StructureSet(structures.getOrThrow(LastWell.KEY), new RandomSpreadStructurePlacement(48, 20, RandomSpreadType.LINEAR, 730_412_907)));
        // The others keep away from the wells.
        c.register(set("rusted_outpost"), new StructureSet(structures.getOrThrow(OUTPOST), away(well, 24, 8, 730_412_911)));
        c.register(set("drowned_foundry"), new StructureSet(structures.getOrThrow(FOUNDRY), away(well, 32, 12, 730_412_923)));
    }

    private static ResourceKey<StructureSet> set(String id) {
        return ResourceKey.create(Registries.STRUCTURE_SET, Aetherworks.id(id));
    }

    @SuppressWarnings("deprecation")
    private static StructurePlacement away(Holder<StructureSet> from, int spacing, int separation, int salt) {
        return new RandomSpreadStructurePlacement(Vec3i.ZERO, StructurePlacement.FrequencyReductionMethod.DEFAULT, 1, salt,
                Optional.of(new StructurePlacement.ExclusionZone(from, APART)), spacing, separation, RandomSpreadType.LINEAR);
    }

    private TarnishLand() {}
}
