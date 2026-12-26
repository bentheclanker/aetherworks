package com.aetherworks.client.everwell;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellBlockEntity;
import com.aetherworks.node.Essence;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The star in the cage: rays that turn against each other, three rings around it, one light for each essence, and a shaft
 * of light upwards. The more aether it gives, the brighter it is.
 */
public final class EverwellRenderer implements BlockEntityRenderer<EverwellBlockEntity> {
    private static final RenderType GLOW = glow("glow"), RAYS = glow("rays"), RING = glow("ring"), SHAFT = glow("ley");
    private static final int GOLD = 0xFFD98A, ROSE = 0xFF8FC8, WHITE = 0xFFF6E8;
    private static final float SHAFT_HEIGHT = 3.5f;

    public EverwellRenderer(BlockEntityRendererProvider.Context context) {}

    /** Drawn additively, so nothing needs sorting. */
    private static RenderType glow(String name) {
        return RenderType.EYES.apply(Aetherworks.id("textures/node/" + name + ".png"), RenderStateShard.LIGHTNING_TRANSPARENCY);
    }

    @Override
    public void render(EverwellBlockEntity well, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (well.getLevel() == null) return;
        // Wraps after an hour, which keeps the sums precise.
        float time = well.getLevel().getGameTime() % 72000 + partialTick, power = 0.45f + 0.55f * well.shine(partialTick);
        float pulse = 1 + 0.05f * Mth.sin(time * 0.05f);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        shaft(well, time, power, pose, buffers);

        // Each ring leans another way and turns around its own axis.
        for (int i = 0; i < 3; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(time * (0.7f + 0.3f * i) + i * 60));
            pose.mulPose(Axis.XP.rotationDegrees(55 + 35 * i));
            float size = (1.5f + 0.35f * i) * (0.9f + 0.1f * power);
            int color = i == 1 ? ROSE : GOLD;
            quad(buffers.getBuffer(RING), pose, size, time * 1.5f, color, 0.75f * power);
            // Both faces, because which one the camera sees changes as it turns.
            pose.mulPose(Axis.XP.rotationDegrees(180));
            quad(buffers.getBuffer(RING), pose, size, -time * 1.5f, color, 0.75f * power);
            pose.popPose();
        }

        var camera = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        for (Essence essence : Essence.values()) {
            float angle = time * 0.045f + essence.ordinal() * Mth.TWO_PI / Essence.values().length, tilt = Mth.sin(time * 0.011f + essence.ordinal() * 2.1f);
            pose.pushPose();
            pose.translate(Mth.cos(angle) * 0.85f, 0.45f * tilt * Mth.sin(angle * 2), Mth.sin(angle) * 0.85f);
            pose.mulPose(camera);
            quad(buffers.getBuffer(GLOW), pose, 0.34f * pulse, 0, essence.color, 0.6f + 0.4f * power);
            pose.popPose();
        }

        pose.mulPose(camera);
        quad(buffers.getBuffer(GLOW), pose, (1.6f + 0.9f * power) * pulse, 0, ROSE, 0.55f * power);
        quad(buffers.getBuffer(RAYS), pose, 1.2f + 1.1f * power, time * 0.5f, GOLD, 0.85f * power);
        quad(buffers.getBuffer(RAYS), pose, (0.9f + 0.8f * power) * pulse, -time * 0.8f, WHITE, 0.8f * power);
        quad(buffers.getBuffer(GLOW), pose, 0.7f * pulse, 0, WHITE, 1);
        pose.popPose();
    }

    /** An upright band that turns towards the camera and fades out at the top. */
    private static void shaft(EverwellBlockEntity well, float time, float power, PoseStack pose, MultiBufferSource buffers) {
        Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(well.getBlockPos()));
        double flat = Math.max(1e-3, Math.hypot(view.x, view.z));
        float width = 0.22f + 0.02f * Mth.sin(time * 0.1f), x = (float) (-view.z / flat) * width, z = (float) (view.x / flat) * width;
        int low = FastColor.ARGB32.color((int) (150 * power), GOLD), high = FastColor.ARGB32.color(0, GOLD);
        VertexConsumer out = buffers.getBuffer(SHAFT);
        float from = -time * 0.02f, to = from + SHAFT_HEIGHT;
        for (int side = 1; side >= -1; side -= 2) {
            vertex(out, pose.last(), -x * side, 0, -z * side, from, 1, low);
            vertex(out, pose.last(), -x * side, SHAFT_HEIGHT, -z * side, to, 1, high);
            vertex(out, pose.last(), x * side, SHAFT_HEIGHT, z * side, to, 0, high);
            vertex(out, pose.last(), x * side, 0, z * side, from, 0, low);
        }
    }

    private static void quad(VertexConsumer out, PoseStack pose, float size, float degrees, int rgb, float alpha) {
        int color = FastColor.ARGB32.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
        float h = size / 2;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        PoseStack.Pose last = pose.last();
        vertex(out, last, -h, -h, 0, 0, 1, color);
        vertex(out, last, h, -h, 0, 1, 1, color);
        vertex(out, last, h, h, 0, 1, 0, color);
        vertex(out, last, -h, h, 0, 0, 0, color);
        pose.popPose();
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** The light reaches far beyond the block. */
    @Override
    public AABB getRenderBoundingBox(EverwellBlockEntity well) {
        return new AABB(well.getBlockPos()).inflate(1).expandTowards(0, SHAFT_HEIGHT, 0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
