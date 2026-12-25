package com.aetherworks.worldgen;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Ore veins, and the optional data pack that moves key vanilla recipes behind Tier 2. */
public final class WorldgenContent {
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Aetherworks.MODID);
    private static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS = DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, Aetherworks.MODID);

    public static final Supplier<VeinFeature> VEIN = FEATURES.register("ore_vein", VeinFeature::new);
    public static final Supplier<PlacementModifierType<VeinFrequency>> VEIN_FREQUENCY = PLACEMENTS.register("vein_frequency", () -> () -> VeinFrequency.CODEC);

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        PLACEMENTS.register(modBus);
        modBus.addListener(WorldgenContent::addGatingPack);
    }

    /** Common config is loaded before any data pack repository is built, so the setting can be read here. */
    private static void addGatingPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !AetherConfig.COMMON_SPEC.isLoaded() || !AetherConfig.recipeGating()) return;
        event.addPackFinders(Aetherworks.id("data/aetherworks/datapacks/gating"), PackType.SERVER_DATA,
                Component.translatable("dataPack.aetherworks.gating"), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private WorldgenContent() {}
}
