package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;

import java.util.List;

/** Names of the corrupted dimension that other features need. They are safe to use even where the dimension itself is missing. */
public final class TarnishKeys {
    public static final ResourceLocation TARNISH = Aetherworks.id("tarnish");
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, TARNISH);
    public static final ResourceKey<LevelStem> STEM = ResourceKey.create(Registries.LEVEL_STEM, TARNISH);
    public static final ResourceKey<DimensionType> TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, TARNISH);
    public static final ResourceKey<NoiseGeneratorSettings> NOISE = ResourceKey.create(Registries.NOISE_SETTINGS, TARNISH);

    public static final ResourceKey<Biome> RUST_FLATS = biome("rust_flats"), WEEPING_SPIRES = biome("weeping_spires"), DROWNED_WORKS = biome("drowned_works"),
            QUIET_WOOD = biome("quiet_wood");
    public static final List<ResourceKey<Biome>> BIOMES = List.of(RUST_FLATS, WEEPING_SPIRES, DROWNED_WORKS, QUIET_WOOD);
    /** All four biomes, wherever they are found. */
    public static final TagKey<Biome> IS_TARNISH = TagKey.create(Registries.BIOME, Aetherworks.id("is_tarnish"));

    /** Rock that the ores of the Tarnish replace. */
    public static final TagKey<Block> ORE_REPLACEABLES = BlockTags.create(Aetherworks.id("tarnish_ore_replaceables"));
    public static final ResourceKey<Block> TARNSTONE = block("tarnstone"), DEEP_TARNSTONE = block("deep_tarnstone");

    private static ResourceKey<Biome> biome(String id) {
        return ResourceKey.create(Registries.BIOME, Aetherworks.id(id));
    }

    private static ResourceKey<Block> block(String id) {
        return ResourceKey.create(Registries.BLOCK, Aetherworks.id(id));
    }

    private TarnishKeys() {}
}
