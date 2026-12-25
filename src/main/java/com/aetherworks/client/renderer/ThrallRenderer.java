package com.aetherworks.client.renderer;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.model.ThrallModel;
import com.aetherworks.entity.AetherThrall;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ThrallRenderer extends MobRenderer<AetherThrall, ThrallModel> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/aether_thrall.png");

    public ThrallRenderer(EntityRendererProvider.Context context) {
        super(context, new ThrallModel(context.bakeLayer(ThrallModel.LAYER)), 0.5f);
        addLayer(new GlowLayer<>(this, Aetherworks.id("textures/entity/aether_thrall_glow.png")));
    }

    @Override
    public ResourceLocation getTextureLocation(AetherThrall thrall) {
        return TEXTURE;
    }
}
