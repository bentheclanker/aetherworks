package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.TarnBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

class TarnBoltRenderer extends EntityRenderer<TarnBolt> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/tarn_bolt.png");
    private final ModelPart model;

    TarnBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = context.bakeLayer(TarnBoltModel.LAYER);
    }

    @Override
    public void render(TarnBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, bolt.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, bolt.yRotO, bolt.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, bolt.xRotO, bolt.getXRot())));
        pose.mulPose(Axis.ZP.rotationDegrees((bolt.tickCount + partialTick) * 20));
        model.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(bolt, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(TarnBolt bolt) {
        return TEXTURE;
    }
}
