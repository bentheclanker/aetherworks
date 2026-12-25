package com.aetherworks.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration.TargetBlockState;

import java.util.List;

/**
 * One kind of ore vein.
 *
 * @param targets which blocks are replaced, and by what
 * @param radius  usual horizontal radius in blocks
 * @param height  usual vertical radius in blocks
 * @param density chance for a block at the very centre to be ore; the edges are much sparser
 */
public record VeinConfig(List<TargetBlockState> targets, float radius, float height, float density) implements FeatureConfiguration {
    public static final Codec<VeinConfig> CODEC = RecordCodecBuilder.create(i -> i.group(
            TargetBlockState.CODEC.listOf().fieldOf("targets").forGetter(VeinConfig::targets),
            Codec.floatRange(1, VeinFeature.MAX_RADIUS).fieldOf("radius").forGetter(VeinConfig::radius),
            Codec.floatRange(1, VeinFeature.MAX_RADIUS).fieldOf("height").forGetter(VeinConfig::height),
            Codec.floatRange(0, 1).fieldOf("density").forGetter(VeinConfig::density)
    ).apply(i, VeinConfig::new));
}
