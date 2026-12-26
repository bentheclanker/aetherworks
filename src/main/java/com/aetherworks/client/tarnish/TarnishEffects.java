package com.aetherworks.client.tarnish;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** The sky of the Tarnish: dark rust without a sun, and a broken ring of light. */
final class TarnishEffects extends DimensionSpecialEffects {
    /** The biome's colours are meant as they are, so the eternal night darkens them only a little. */
    private static final float FOG = 0.62f;
    private static final int STEPS = 24, RING_STEPS = 96;
    private static final float DISTANCE = 100, RING = 46;

    TarnishEffects() {
        super(Float.NaN, true, SkyType.NONE, false, false);
    }

    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 biome, float daylight) {
        return biome.scale(FOG);
    }

    @Override
    public boolean isFoggyAt(int x, int y) {
        return false;
    }

    @Nullable
    @Override
    public float[] getSunriseColor(float timeOfDay, float partialTick) {
        return null;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, Camera camera, Matrix4f projection, boolean foggy, Runnable setupFog) {
        setupFog.run();
        if (foggy || camera.getFluidInCamera() != FogType.NONE
                || camera.getEntity() instanceof LivingEntity e && (e.hasEffect(MobEffects.BLINDNESS) || e.hasEffect(MobEffects.DARKNESS))) return true;
        PoseStack pose = new PoseStack();
        pose.mulPose(modelView);
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        try {
            RenderSystem.defaultBlendFunc();
            dome(pose.last().pose(), Vec3.fromRGB24(level.getBiome(camera.getBlockPosition()).value().getSkyColor()));
            RenderSystem.blendFuncSeparate(SourceFactor.SRC_ALPHA, DestFactor.ONE, SourceFactor.ONE, DestFactor.ZERO);
            pose.mulPose(Axis.YP.rotationDegrees(35));
            pose.mulPose(Axis.XP.rotationDegrees(38));
            // One turn in twenty minutes.
            pose.mulPose(Axis.YP.rotationDegrees((ticks + partialTick) * 360 / 24_000));
            float breath = 0.85f + 0.15f * Mth.sin((ticks + partialTick) * 0.02f);
            ring(pose.last().pose(), 9, 0xB2431C, 0.16f * breath);
            ring(pose.last().pose(), 3.2f, 0xE8803A, 0.4f * breath);
            ring(pose.last().pose(), 0.9f, 0xFFE2B0, 0.95f * breath);
        } finally {
            RenderSystem.disableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
        }
        return true;
    }

    /** From nothing at the horizon, where the fog's colour is already there, to the colour of the sky overhead. */
    private static void dome(Matrix4f m, Vec3 sky) {
        float r = (float) sky.x, g = (float) sky.y, b = (float) sky.z;
        var dome = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float[] heights = {-0.02f, 0.18f, 0.5f, 1.2f}, strengths = {0, 0.55f, 0.9f, 1};
        for (int band = 0; band < heights.length - 1; band++) for (int i = 0; i < STEPS; i++) {
            point(dome, m, i, heights[band], r, g, b, strengths[band]);
            point(dome, m, i + 1, heights[band], r, g, b, strengths[band]);
            point(dome, m, i + 1, heights[band + 1], r, g, b, strengths[band + 1]);
            point(dome, m, i, heights[band + 1], r, g, b, strengths[band + 1]);
        }
        BufferUploader.drawWithShader(dome.buildOrThrow());
        var top = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION_COLOR);
        top.addVertex(m, 0, DISTANCE, 0).setColor(r, g, b, 1);
        for (int i = 0; i <= STEPS; i++) point(top, m, i, heights[heights.length - 1], r, g, b, 1);
        BufferUploader.drawWithShader(top.buildOrThrow());
    }

    /** Height is the angle above the horizon. */
    private static void point(BufferBuilder buffer, Matrix4f m, int step, float height, float r, float g, float b, float alpha) {
        float a = step * Mth.TWO_PI / STEPS, flat = Mth.cos(height) * DISTANCE;
        buffer.addVertex(m, Mth.cos(a) * flat, Mth.sin(height) * DISTANCE, Mth.sin(a) * flat).setColor(r, g, b, alpha);
    }

    /** Whether the ring is broken at this step. */
    private static boolean isGap(int step) {
        int at = Math.floorMod(step, RING_STEPS);
        return at < 9 || at > 30 && at < 34 || at > 51 && at < 65 || at == 80 || at == 81;
    }

    private static void ring(Matrix4f m, float width, int color, float alpha) {
        Vec3 c = Vec3.fromRGB24(color);
        var ring = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < RING_STEPS; i++) {
            if (isGap(i)) continue;
            // Broken pieces have drifted a little.
            float drift = i > 30 && i < 60 ? 2.5f : i >= 80 ? -1.5f : 0;
            float a0 = isGap(i - 1) ? 0 : alpha, a1 = isGap(i + 1) ? 0 : alpha;
            for (int side = -1; side <= 1; side += 2) {
                edge(ring, m, i, RING + drift, c, a0);
                edge(ring, m, i + 1, RING + drift, c, a1);
                edge(ring, m, i + 1, RING + drift + side * width, c, 0);
                edge(ring, m, i, RING + drift + side * width, c, 0);
            }
        }
        BufferUploader.drawWithShader(ring.buildOrThrow());
    }

    private static void edge(BufferBuilder buffer, Matrix4f m, int step, float radius, Vec3 c, float alpha) {
        float a = step * Mth.TWO_PI / RING_STEPS;
        buffer.addVertex(m, Mth.cos(a) * radius, DISTANCE * 0.8f, Mth.sin(a) * radius).setColor((float) c.x, (float) c.y, (float) c.z, alpha);
    }
}
