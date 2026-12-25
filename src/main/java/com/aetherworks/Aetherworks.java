package com.aetherworks;

import com.aetherworks.compat.modulararms.ModularArmsHooks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.guide.GuideContent;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.registry.ModContent;
import com.aetherworks.ritual.RitualContent;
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

        GuideContent.register(modBus);
        ModContent.init();
        NodeFeatureContent.register(modBus);
        CorruptionContent.register(modBus);
        ForgeContent.register(modBus);
        RitualContent.register(modBus);
        EquipmentContent.register(modBus);
        EntityContent.register(modBus);
        WorldgenContent.register(modBus);
        ModularArmsHooks.register(modBus);
        ModContent.register(modBus);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
