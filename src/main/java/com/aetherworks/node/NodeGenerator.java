package com.aetherworks.node;

import com.aetherworks.config.AetherConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.Tags;

import java.util.Arrays;

import static com.aetherworks.node.Essence.*;
import static com.aetherworks.node.NodeType.*;

/** Decides what a newly generated node is like from where it is. */
public final class NodeGenerator {
    /** Ravenous nodes stay at least this far from the world spawn, measured horizontally. */
    public static final int SAFE_SPAWN_DISTANCE = 100;

    private final RandomSource random;
    private final Holder<Biome> biome;
    private final int[] essences = new int[Essence.values().length];
    private final int[] odds = {50, 10, 20, 12, 6, 2};

    private NodeGenerator(RandomSource random, Holder<Biome> biome) {
        this.random = random;
        this.biome = biome;
    }

    public static NodeContents roll(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        NodeGenerator g = at(level, pos, random);
        if (!ravenousAllowed(level, pos)) g.odds[RAVENOUS.ordinal()] = 0;
        return g.build(g.pickType());
    }

    /** As {@link #roll}, but of a chosen type. */
    public static NodeContents create(ServerLevelAccessor level, BlockPos pos, RandomSource random, NodeType type) {
        return at(level, pos, random).build(type);
    }

    private static NodeGenerator at(ServerLevelAccessor level, BlockPos pos, RandomSource random) {
        NodeGenerator g = new NodeGenerator(random, level.getBiome(pos));
        g.applyBiome(pos.getY() < 0 && g.biome.is(BiomeTags.IS_OVERWORLD));
        return g;
    }

    private NodeContents build(NodeType type) {
        // Two dice make middling sizes common: 400-1600, about 870 on average for most types.
        int capacity = 400 + random.nextInt(471) + random.nextInt(471);
        if (type == BRIGHT) capacity = Math.min(1600, capacity * 3 / 2);
        if (type == FADING) capacity = Math.max(400, capacity * 3 / 4);
        float fill = type == FADING ? 0.4f : 0.8f + 0.2f * random.nextFloat();
        return new NodeContents(type, Arrays.stream(essences).boxed().toList(), capacity, Math.round(capacity * fill), false);
    }

    private static boolean ravenousAllowed(ServerLevelAccessor level, BlockPos pos) {
        // World generation can run before the per-world settings are read.
        if (AetherConfig.SERVER_SPEC.isLoaded() && !AetherConfig.RAVENOUS_NODES.get()) return false;
        BlockPos spawn = level.getLevelData().getSpawnPos();
        double dx = pos.getX() - spawn.getX(), dz = pos.getZ() - spawn.getZ();
        return dx * dx + dz * dz > SAFE_SPAWN_DISTANCE * SAFE_SPAWN_DISTANCE;
    }

    private void applyBiome(boolean deep) {
        for (int i = 0; i < essences.length; i++) essences[i] = random.nextInt(9);
        favour(BiomeTags.IS_OCEAN, TIDE, 40);
        favour(BiomeTags.IS_RIVER, TIDE, 30);
        favour(BiomeTags.IS_BEACH, TIDE, 20);
        favour(Tags.Biomes.IS_SWAMP, TIDE, 20);
        favour(Tags.Biomes.IS_HOT_OVERWORLD, EMBER, 25);
        favour(BiomeTags.IS_BADLANDS, EMBER, 20);
        favour(BiomeTags.IS_FOREST, TERRA, 35);
        favour(BiomeTags.IS_JUNGLE, TERRA, 40);
        favour(BiomeTags.IS_TAIGA, TERRA, 25);
        favour(Tags.Biomes.IS_LUSH, TERRA, 20);
        favour(BiomeTags.IS_MOUNTAIN, GALE, 40);
        favour(Tags.Biomes.IS_WINDSWEPT, GALE, 25);
        favour(Tags.Biomes.IS_SNOWY, LUMEN, 30);
        favour(Tags.Biomes.IS_PLAINS, LUMEN, 25);
        favour(Tags.Biomes.IS_DESERT, LUMEN, 25);
        favour(Tags.Biomes.IS_FLORAL, LUMEN, 15);
        favour(Tags.Biomes.IS_SPOOKY, UMBRA, 35);
        if (deep) essences[UMBRA.ordinal()] += 30;

        if (biome.is(BiomeTags.IS_NETHER)) {
            essences[EMBER.ordinal()] += 45;
            essences[UMBRA.ordinal()] += 15;
            setOdds(30, 8, 12, 30, 14, 6);
        } else if (biome.is(BiomeTags.IS_END)) {
            essences[UMBRA.ordinal()] += 35;
            essences[GALE.ordinal()] += 20;
            essences[LUMEN.ordinal()] += 20;
            setOdds(35, 18, 20, 15, 4, 8);
        } else {
            if (deep) {
                odds[VOLATILE.ordinal()] += 5;
                odds[RAVENOUS.ordinal()] += 2;
            }
            if (biome.is(Tags.Biomes.IS_SPOOKY) || biome.is(Tags.Biomes.IS_SWAMP) || biome.is(Biomes.DEEP_DARK)) odds[TAINTED.ordinal()] += 12;
            if (biome.is(Tags.Biomes.IS_FLORAL) || biome.is(Tags.Biomes.IS_LUSH)) odds[BRIGHT.ordinal()] += 10;
        }
    }

    private void favour(TagKey<Biome> tag, Essence essence, int amount) {
        if (biome.is(tag)) essences[essence.ordinal()] += amount / 2 + random.nextInt(amount);
    }

    private void setOdds(int... values) {
        System.arraycopy(values, 0, odds, 0, odds.length);
    }

    private NodeType pickType() {
        int roll = random.nextInt(Arrays.stream(odds).sum());
        for (NodeType type : NodeType.values()) {
            roll -= odds[type.ordinal()];
            if (roll < 0) return type;
        }
        return STABLE;
    }
}
