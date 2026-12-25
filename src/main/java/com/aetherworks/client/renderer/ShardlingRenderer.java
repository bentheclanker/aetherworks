package com.aetherworks.client.renderer;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.model.ShardlingModel;
import com.aetherworks.entity.Shardling;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ShardlingRenderer extends MobRenderer<Shardling, ShardlingModel> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/shardling.png");

    public ShardlingRenderer(EntityRendererProvider.Context context) {
        super(context, new ShardlingModel(context.bakeLayer(ShardlingModel.LAYER)), 0.3f);
        addLayer(new GlowLayer<>(this, Aetherworks.id("textures/entity/shardling_glow.png")));
    }

    @Override
    public ResourceLocation getTextureLocation(Shardling shardling) {
        return TEXTURE;
    }
}
