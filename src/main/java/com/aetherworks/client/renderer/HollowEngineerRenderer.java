package com.aetherworks.client.renderer;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.model.HollowEngineerModel;
import com.aetherworks.entity.HollowEngineer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.resources.ResourceLocation;

public class HollowEngineerRenderer extends MobRenderer<HollowEngineer, HollowEngineerModel> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/hollow_engineer.png");
    private static final ResourceLocation SHIELD = Aetherworks.id("textures/entity/hollow_engineer_shield.png");

    public HollowEngineerRenderer(EntityRendererProvider.Context context) {
        super(context, new HollowEngineerModel(context.bakeLayer(HollowEngineerModel.LAYER)), 0.9f);
        addLayer(new GlowLayer<>(this, Aetherworks.id("textures/entity/hollow_engineer_glow.png")));
        HollowEngineerModel shell = new HollowEngineerModel(context.bakeLayer(HollowEngineerModel.SHIELD_LAYER));
        addLayer(new EnergySwirlLayer<HollowEngineer, HollowEngineerModel>(this) {
            @Override protected float xOffset(float tick) { return tick * 0.01f; }
            @Override protected ResourceLocation getTextureLocation() { return SHIELD; }
            @Override protected EntityModel<HollowEngineer> model() { return shell; }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(HollowEngineer boss) {
        return TEXTURE;
    }
}
