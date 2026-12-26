package com.aetherworks.finale;

import com.aetherworks.Aetherworks;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;

/** Names of the dimension of the last boss. They are safe to use even where the dimension itself is missing. */
public final class CrucibleKeys {
    public static final ResourceLocation CRUCIBLE = Aetherworks.id("crucible");
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, CRUCIBLE);
    public static final ResourceKey<LevelStem> STEM = ResourceKey.create(Registries.LEVEL_STEM, CRUCIBLE);
    public static final ResourceKey<DimensionType> TYPE = ResourceKey.create(Registries.DIMENSION_TYPE, CRUCIBLE);
    public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, CRUCIBLE);

    private CrucibleKeys() {}
}
