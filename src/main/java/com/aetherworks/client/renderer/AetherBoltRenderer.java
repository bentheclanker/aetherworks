package com.aetherworks.client.renderer;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.model.AetherBoltModel;
import com.aetherworks.entity.AetherBolt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AetherBoltRenderer extends EntityRenderer<AetherBolt> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/aether_bolt.png");
    private final AetherBoltModel model;

    public AetherBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
        model = new AetherBoltModel(context.bakeLayer(AetherBoltModel.LAYER));
    }

    @Override
    public void render(AetherBolt bolt, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0, bolt.getBbHeight() / 2, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(partialTick, bolt.yRotO, bolt.getYRot())));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, bolt.xRotO, bolt.getXRot())));
        model.setupAnim(bolt, 0, 0, bolt.tickCount + partialTick, 0, 0);
        model.renderToBuffer(pose, buffers.getBuffer(model.renderType(TEXTURE)), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        pose.popPose();
        super.render(bolt, yaw, partialTick, pose, buffers, light);
    }

    @Override
    public ResourceLocation getTextureLocation(AetherBolt bolt) {
        return TEXTURE;
    }
}
