package com.aetherworks;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.belt.BeltContent;
import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.compat.fe.FeBridge;
import com.aetherworks.compat.modulararms.ModularArmsHooks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.finale.FinaleContent;
import com.aetherworks.guide.GuideContent;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.aura.AuraContent;
import com.aetherworks.oil.OilContent;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.registry.ModContent;
import com.aetherworks.research.ResearchContent;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.worldgen.WorldgenContent;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(Aetherworks.MODID)
public final class Aetherworks {
    public static final String MODID = "aetherworks";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Aetherworks(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, AetherConfig.COMMON_SPEC);
        container.registerConfig(ModConfig.Type.SERVER, AetherConfig.SERVER_SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, AetherConfig.CLIENT_SPEC);

        CoreEnergy.register(modBus);
        GuideContent.register(modBus);
        ModContent.init();
        NodeFeatureContent.register(modBus);
        CorruptionContent.register(modBus);
        ForgeContent.register(modBus);
        RitualContent.register(modBus);
        EquipmentContent.register(modBus);
        EntityContent.register(modBus);
        WorldgenContent.register(modBus);
        StructureContent.register(modBus);
        OilContent.register(modBus);
        PlantContent.register(modBus);
        VaultContent.register(modBus);
        BeltContent.register(modBus);
        ArchiveContent.register(modBus);
        CraftContent.register(modBus);
        DeskContent.register(modBus);
        ChamberContent.register(modBus);
        TarnishContent.register(modBus);
        TarnishMobContent.register(modBus);
        ReactorContent.register(modBus);
        FinaleContent.register(modBus);
        AscendantContent.register(modBus);
        EverwellContent.register(modBus);
        AuraContent.register(modBus);
        ResearchContent.register(modBus);
        ModularArmsHooks.register(modBus);
        FeBridge.register(modBus);
        ModContent.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
