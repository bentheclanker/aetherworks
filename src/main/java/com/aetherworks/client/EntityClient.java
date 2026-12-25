package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.model.AetherBoltModel;
import com.aetherworks.client.model.HollowEngineerModel;
import com.aetherworks.client.model.ShardlingModel;
import com.aetherworks.client.model.ThrallModel;
import com.aetherworks.client.renderer.AetherBoltRenderer;
import com.aetherworks.client.renderer.HollowEngineerRenderer;
import com.aetherworks.client.renderer.ShardlingRenderer;
import com.aetherworks.client.renderer.ThrallRenderer;
import com.aetherworks.entity.EntityContent;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Models and renderers for the mobs, the boss and the aether bolt. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class EntityClient {
    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ThrallModel.LAYER, ThrallModel::createLayer);
        event.registerLayerDefinition(ShardlingModel.LAYER, ShardlingModel::createLayer);
        event.registerLayerDefinition(HollowEngineerModel.LAYER, () -> HollowEngineerModel.createLayer(CubeDeformation.NONE));
        event.registerLayerDefinition(HollowEngineerModel.SHIELD_LAYER, () -> HollowEngineerModel.createLayer(new CubeDeformation(0.8f)));
        event.registerLayerDefinition(AetherBoltModel.LAYER, AetherBoltModel::createLayer);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(EntityContent.THRALL.get(), ThrallRenderer::new);
        event.registerEntityRenderer(EntityContent.SHARDLING.get(), ShardlingRenderer::new);
        event.registerEntityRenderer(EntityContent.HOLLOW_ENGINEER.get(), HollowEngineerRenderer::new);
        event.registerEntityRenderer(EntityContent.AETHER_BOLT.get(), AetherBoltRenderer::new);
    }

    private EntityClient() {}
}
