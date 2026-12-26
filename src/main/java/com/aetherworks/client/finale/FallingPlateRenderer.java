package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.FallingPlate;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Draws the mark on the floor, which closes until the plate lands, and the plate on its way down. */
final class FallingPlateRenderer extends EntityRenderer<FallingPlate> {
    private static final ResourceLocation TEXTURE = Aetherworks.id("textures/entity/falling_plate.png");
    private static final float FALL_TICKS = 9, HEIGHT = 15;
    private final ModelPart plate;

    FallingPlateRenderer(EntityRendererProvider.Context context) {
        super(context);
        plate = context.bakeLayer(FallingPlateModel.LAYER);
        shadowRadius = 0;
    }

    @Override
    public void render(FallingPlate entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(entity, yaw, partialTick, pose, buffers, light);
        float age = entity.tickCount + partialTick, left = FallingPlate.WARNING - age, gone = Mth.clamp((age - FallingPlate.WARNING - FallingPlate.REST + 5) / 5, 0, 1);
        if (left > 0) {
            float ready = Mth.clamp(age / FallingPlate.WARNING, 0, 1);
            var buffer = buffers.getBuffer(RenderType.lightning());
            GlowingRenderer.ring(pose, buffer, 0, 0.09, 0, FallingPlate.RADIUS, 0.2, 0x4FE3D0, 0.9f, 0.1f + 0.3f * ready);
            GlowingRenderer.ring(pose, buffer, 0, 0.11, 0, FallingPlate.RADIUS * (1 - ready) + 0.15, 0.12, 0xFFFFFF, 0.8f, 0);
        }
        if (left > FALL_TICKS || gone >= 1) return;
        float fall = Math.max(0, left / FALL_TICKS);
        pose.pushPose();
        // It gets faster on its way, tilts, and lies flat at the end. Then it sinks into the floor.
        pose.translate(0, HEIGHT * (1 - (1 - fall) * (1 - fall)) - 0.6 * gone, 0);
        pose.mulPose(Axis.YP.rotationDegrees(entity.getYRot()));
        pose.mulPose(Axis.XP.rotationDegrees(35 * fall));
        pose.scale(-1.15f, -1, 1.15f);
        plate.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(FallingPlate entity) {
        return TEXTURE;
    }
}
