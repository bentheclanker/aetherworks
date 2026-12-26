package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Draws a creature with a texture of its own name, and over it the parts that stay bright in the dark. */
class GlowingMobRenderer<T extends Mob, M extends EntityModel<T>> extends MobRenderer<T, M> {
    private final ResourceLocation texture;
    private final int light;

    /** Light is the least block light that it is drawn with. */
    GlowingMobRenderer(EntityRendererProvider.Context context, M model, String name, float shadow, int light) {
        super(context, model, shadow);
        this.light = light;
        texture = Aetherworks.id("textures/entity/" + name + ".png");
        RenderType glow = RenderType.eyes(Aetherworks.id("textures/entity/" + name + "_glow.png"));
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return glow;
            }
        });
    }

    @Override
    protected int getBlockLightLevel(T mob, BlockPos pos) {
        return Math.max(light, super.getBlockLightLevel(mob, pos));
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) {
        return texture;
    }
}
