package com.aetherworks.tarnish.world;

import com.aetherworks.Aetherworks;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.corruption.Corruption;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Registers the terrain pieces of the Tarnish: features and structure types. Called from {@link com.aetherworks.tarnish.TarnishContent}. */
public final class TarnishWorld {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Aetherworks.MODID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Aetherworks.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Aetherworks.MODID);

    /** Where the land is lower than this, sludge covers it. The topmost sludge is one block below. */
    public static final int SLUDGE_LEVEL = 48;

    public static final Supplier<SludgeFeature> SLUDGE = FEATURES.register("tarn_sludge", SludgeFeature::new);
    public static final Supplier<GearFeature> GEAR = FEATURES.register("buried_gear", GearFeature::new);
    public static final Supplier<ConduitLineFeature> CONDUITS = FEATURES.register("dead_conduits", ConduitLineFeature::new);
    public static final Supplier<ClusterFeature> CLUSTERS = FEATURES.register("vexalite_clusters", ClusterFeature::new);
    public static final Supplier<IchorPoolFeature> ICHOR_POOL = FEATURES.register("ichor_pool", IchorPoolFeature::new);
    public static final Supplier<HallFeature> HALL = FEATURES.register("sunken_hall", HallFeature::new);

    public static final Supplier<StructureType<LastWell>> LAST_WELL = STRUCTURES.register("last_well", () -> () -> LastWell.CODEC);
    public static final Supplier<StructurePieceType> LAST_WELL_PIECE = PIECES.register("last_well", () -> (StructurePieceType.StructureTemplateType) LastWell.Piece::new);

    private static final Map<ResourceKey<Biome>, Float> CORRUPTION = new HashMap<>(Map.of(TarnishKeys.RUST_FLATS, 250f, TarnishKeys.WEEPING_SPIRES, 200f,
            TarnishKeys.DROWNED_WORKS, 420f, TarnishKeys.QUIET_WOOD, 350f));

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        STRUCTURES.register(modBus);
        PIECES.register(modBus);
        Corruption.setBase(TarnishKeys.LEVEL, TarnishWorld::corruption);
    }

    /** How corrupted the land of a biome is by nature. Nothing cleans it below that. */
    public static float corruption(Holder<Biome> biome) {
        return biome.unwrapKey().map(CORRUPTION::get).orElse(0f);
    }

    /** The biome at the surface in the middle of the chunk counts. */
    private static float corruption(ServerLevel level, LevelChunk chunk) {
        return corruption(chunk.getNoiseBiome(2 + (chunk.getPos().x << 2), SLUDGE_LEVEL + 16 >> 2, 2 + (chunk.getPos().z << 2)));
    }

    private TarnishWorld() {}
}
