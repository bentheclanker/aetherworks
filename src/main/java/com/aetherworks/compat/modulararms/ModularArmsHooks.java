package com.aetherworks.compat.modulararms;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Entry point of the optional Modular Arms connection. This class must not use any dev.modulararms class,
 * because it also runs without that mod. Most of the connection is JSON written by tools/generate_modular_arms.py.
 */
public final class ModularArmsHooks {
    public static final String CORE = "modulararms";
    public static final String SMELTERY = "modulararms_smeltery";
    public static final String POWER = "modulararms_power";

    /** Metals that make good tool parts. Tin and zinc are too soft and are only used in alloys. */
    public static final List<AetherMaterial> PART_MATERIALS = List.of(AetherMaterial.LEAD, AetherMaterial.BRONZE, AetherMaterial.NICKEL,
            AetherMaterial.BRASS, AetherMaterial.SILVER, AetherMaterial.INVAR, AetherMaterial.ELECTRUM, AetherMaterial.AETHERIUM,
            AetherMaterial.STEEL, AetherMaterial.VOIDSTEEL, AetherMaterial.TITANIUM, AetherMaterial.TUNGSTEN, AetherMaterial.STAINLESS_STEEL,
            AetherMaterial.HUSHSTEEL, AetherMaterial.STARBRASS, AetherMaterial.EMBERBRONZE,
            AetherMaterial.COBALT, AetherMaterial.MURKITE, AetherMaterial.DUSKSILVER, AetherMaterial.MURKSTEEL, AetherMaterial.HALLOWBRASS,
            AetherMaterial.IRIDIUM, AetherMaterial.SUPERALLOY, AetherMaterial.DAWNSTEEL, AetherMaterial.EMPYRIUM, AetherMaterial.ASCENDIUM);

    /**
     * Data packs with the traits of one module each. They are separate because Modular Arms ignores conditions in
     * trait files, and refuses a whole material if one of its traits belongs to a missing module.
     */
    private static final Map<String, String> TRAIT_PACKS = Map.of("armour", "modulararms_armour", "power", POWER,
            "arcana", "modulararms_arcana", "trinkets", "modulararms_trinkets");

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, Aetherworks.MODID);

    static {
        CONDITIONS.register("modular_arms", () -> ModularArmsCondition.CODEC);
    }

    public static void register(IEventBus modBus) {
        // Needed even without Modular Arms, or our own conditional files could not be read and skipped.
        CONDITIONS.register(modBus);
        if (!ModList.get().isLoaded(CORE)) return;
        modBus.addListener(ModularArmsHooks::addPacks);
        try {
            ModularArmsTraits.register();
            if (FMLEnvironment.dist.isClient()) ModularArmsManual.register();
        } catch (LinkageError e) {
            // Modular Arms has no published API, so a later version may move these classes. The game must still start.
            Aetherworks.LOGGER.error("This version of Modular Arms does not support Aetherworks traits and manual pages", e);
        }
    }

    /** Tier 2 metals must be cast. Without the Smeltery that would make them unusable, so the limit needs it. */
    public static boolean castOnly() {
        return new ModularArmsCondition(Optional.of(SMELTERY), Optional.of(true)).test();
    }

    private static void addPacks(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA || !ModularArmsCondition.module(CORE).test()) return;
        // A material's file holds a single part_builder value, so each setting has its own copy of the Tier 2 files.
        addPack(event, castOnly() ? "cast_only" : "part_builder");
        TRAIT_PACKS.forEach((pack, module) -> {
            if (ModList.get().isLoaded(module)) addPack(event, pack);
        });
    }

    private static void addPack(AddPackFindersEvent event, String name) {
        event.addPackFinders(Aetherworks.id("data/aetherworks/modulararms/packs/" + name), PackType.SERVER_DATA,
                Component.translatable("pack.aetherworks.modulararms." + name), PackSource.BUILT_IN, true, Pack.Position.TOP);
    }

    private ModularArmsHooks() {}
}
