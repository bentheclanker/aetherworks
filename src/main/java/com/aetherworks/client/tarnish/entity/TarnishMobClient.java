package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Models and renderers of the creatures of the Tarnish and the Wellmaw. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class TarnishMobClient {
    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(RustlingModel.LAYER, RustlingModel::createLayer);
        event.registerLayerDefinition(SlagwalkerModel.LAYER, SlagwalkerModel::createLayer);
        event.registerLayerDefinition(WeeperModel.LAYER, WeeperModel::createLayer);
        event.registerLayerDefinition(HushlingModel.LAYER, HushlingModel::createLayer);
        event.registerLayerDefinition(LampbackModel.LAYER, LampbackModel::createLayer);
        event.registerLayerDefinition(WellmawModel.LAYER, () -> WellmawModel.createLayer(CubeDeformation.NONE));
        event.registerLayerDefinition(WellmawModel.SHIELD_LAYER, () -> WellmawModel.createLayer(new CubeDeformation(1)));
        event.registerLayerDefinition(RootSpikeModel.LAYER, RootSpikeModel::createLayer);
        event.registerLayerDefinition(WellAnchorModel.LAYER, WellAnchorModel::createLayer);
        event.registerLayerDefinition(TarnBoltModel.LAYER, TarnBoltModel::createLayer);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TarnishMobContent.RUSTLING.get(), c -> new GlowingMobRenderer<>(c, new RustlingModel(c.bakeLayer(RustlingModel.LAYER)), "rustling", 0.35f, 0));
        event.registerEntityRenderer(TarnishMobContent.SLAGWALKER.get(), c -> new GlowingMobRenderer<>(c, new SlagwalkerModel(c.bakeLayer(SlagwalkerModel.LAYER)), "slagwalker", 0.8f, 3));
        event.registerEntityRenderer(TarnishMobContent.WEEPER.get(), c -> new GlowingMobRenderer<>(c, new WeeperModel(c.bakeLayer(WeeperModel.LAYER)), "weeper", 0.35f, 4));
        event.registerEntityRenderer(TarnishMobContent.HUSHLING.get(), c -> new GlowingMobRenderer<>(c, new HushlingModel(c.bakeLayer(HushlingModel.LAYER)), "hushling", 0.5f, 0));
        event.registerEntityRenderer(TarnishMobContent.LAMPBACK.get(), c -> new GlowingMobRenderer<>(c, new LampbackModel(c.bakeLayer(LampbackModel.LAYER)), "lampback", 0.8f, 9));
        event.registerEntityRenderer(TarnishMobContent.WELL_ANCHOR.get(), c -> new GlowingMobRenderer<>(c, new WellAnchorModel(c.bakeLayer(WellAnchorModel.LAYER)), "well_anchor", 0, 10));
        event.registerEntityRenderer(TarnishMobContent.WELLMAW.get(), WellmawRenderer::new);
        event.registerEntityRenderer(TarnishMobContent.TARN_BOLT.get(), TarnBoltRenderer::new);
    }

    private TarnishMobClient() {}
}
