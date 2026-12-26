package com.aetherworks.tarnish.world;

import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Covers the low land of one chunk with sludge. This is no fluid of the terrain, so caves below stay dry. */
public final class SludgeFeature extends Feature<NoneFeatureConfiguration> {
    private static final double ICE_SCALE = 1 / 60.0, ICE_FROM = 0.5;

    public SludgeFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        // Its biomes may turn up in other dimensions, where nothing says that low land is a basin.
        if (level.getLevel().dimension() != TarnishKeys.LEVEL) return false;
        BlockState sludge = TarnishContent.TARN_SLUDGE.get().defaultBlockState(), ice = TarnishContent.SLUDGE_ICE.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean any = false;
        for (int dx = 0; dx < 16; dx++) for (int dz = 0; dz < 16; dz++) {
            int x = context.origin().getX() + dx, z = context.origin().getZ() + dz;
            int ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            if (ground <= level.getMinBuildHeight()) continue;
            for (int y = ground; y < TarnishWorld.SLUDGE_LEVEL; y++) {
                boolean frozen = y == TarnishWorld.SLUDGE_LEVEL - 1 && Biome.BIOME_INFO_NOISE.getValue(x * ICE_SCALE, z * ICE_SCALE, false) > ICE_FROM;
                level.setBlock(pos.set(x, y, z), frozen ? ice : sludge, Block.UPDATE_CLIENTS);
                any = true;
            }
        }
        return any;
    }
}
