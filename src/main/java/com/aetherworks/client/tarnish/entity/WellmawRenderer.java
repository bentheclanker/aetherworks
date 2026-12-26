package com.aetherworks.client.tarnish.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.tarnish.Wellmaw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.EnergySwirlLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Draws the boss, its shield, and the roots that it sends out below the floor. */
class WellmawRenderer extends GlowingMobRenderer<Wellmaw, WellmawModel> {
    private static final ResourceLocation SHIELD = Aetherworks.id("textures/entity/wellmaw_shield.png");
    private static final RenderType SPIKE = RenderType.entityCutoutNoCull(Aetherworks.id("textures/entity/wellmaw_spike.png")),
            SPIKE_GLOW = RenderType.eyes(Aetherworks.id("textures/entity/wellmaw_spike_glow.png"));
    /** Blocks between two roots. */
    private static final double GAP = 1.15;

    private final ModelPart spike;

    WellmawRenderer(EntityRendererProvider.Context context) {
        super(context, new WellmawModel(context.bakeLayer(WellmawModel.LAYER)), "wellmaw", 2.6f, 5);
        spike = context.bakeLayer(RootSpikeModel.LAYER);
        WellmawModel shell = new WellmawModel(context.bakeLayer(WellmawModel.SHIELD_LAYER));
        addLayer(new EnergySwirlLayer<Wellmaw, WellmawModel>(this) {
            @Override protected float xOffset(float tick) { return tick * 0.008f; }
            @Override protected ResourceLocation getTextureLocation() { return SHIELD; }
            @Override protected EntityModel<Wellmaw> model() { return shell; }
        });
    }

    /** It sinks back into the well instead of falling over. */
    @Override
    protected float getFlipDegrees(Wellmaw boss) {
        return 0;
    }

    @Override
    public void render(Wellmaw boss, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(boss, yaw, partialTick, pose, buffers, light);
        if (!boss.isAlive()) return;
        float age = boss.attackAge(partialTick);
        if (boss.attack() != Wellmaw.Attack.ROOTS && boss.attack() != Wellmaw.Attack.RING && boss.attack() != Wellmaw.Attack.SEEK) return;
        // All of one kind first: a buffer that is asked for again after another one costs a draw call each time.
        spikes(boss, age, pose, buffers.getBuffer(SPIKE), light);
        spikes(boss, age, pose, buffers.getBuffer(SPIKE_GLOW), light);
    }

    private void spikes(Wellmaw boss, float age, PoseStack pose, VertexConsumer buffer, int light) {
        switch (boss.attack()) {
            case ROOTS -> roots(boss, age, pose, buffer, light);
            case RING -> ring(age, pose, buffer, light);
            case SEEK -> seek(boss, age, pose, buffer, light);
            default -> {}
        }
    }

    /** The tips show during the warning. Then all come up at once. */
    private static float height(float age, int windup) {
        float since = age - windup;
        return since < -1 ? 0.12f * WellmawModel.ease((since + windup) / 8)
                : Mth.lerp(WellmawModel.ease((since + 1) / 2), 0.12f, 1) * (1 - WellmawModel.ease((since - 7) / 7));
    }

    /** A bunch of roots under somebody whom the lines do not reach. */
    private void seek(Wellmaw boss, float age, PoseStack pose, VertexConsumer buffer, int light) {
        float height = height(age, Wellmaw.Attack.SEEK.windup);
        if (height <= 0.01f) return;
        Vec3 spot = boss.seekSpot();
        pose.pushPose();
        pose.translate(spot.x, spot.y, spot.z);
        for (int i = 0; i < 11; i++) {
            Vec3 at = Vec3.directionFromRotation(0, i * 137.5f).scale(Wellmaw.SEEK_RADIUS * 0.9 * Math.sqrt((i + 0.5) / 11));
            spike(pose, buffer, light, at.x, at.z, scatter(i + 7) * 360, height * (0.6f + 0.35f * scatter(i + 3)), 0.75f);
        }
        pose.popPose();
    }

    private void roots(Wellmaw boss, float age, PoseStack pose, VertexConsumer buffer, int light) {
        float height = height(age, Wellmaw.Attack.ROOTS.windup);
        if (height <= 0.01f) return;
        for (int line = 0; line < boss.rootLines(); line++) {
            float angle = boss.rootAngle(line);
            Vec3 way = Vec3.directionFromRotation(0, angle);
            int i = line * 31;
            for (double far = 3; far <= Wellmaw.ROOT_LENGTH; far += GAP, i++) {
                double aside = (scatter(i) - 0.5) * 0.9;
                spike(pose, buffer, light, way.x * far - way.z * aside, way.z * far + way.x * aside, -angle + scatter(i + 7) * 60 - 30, height * (0.75f + 0.35f * scatter(i + 3)), 0.85f);
            }
        }
    }

    private void ring(float age, PoseStack pose, VertexConsumer buffer, int light) {
        double radius = Wellmaw.ringRadius(age);
        if (radius < 0) return;
        // The front, and what sinks back behind it.
        for (int row = 0; row < 3; row++) {
            double at = radius - row * 0.9;
            if (at < Wellmaw.RING_START - 0.5) break;
            int count = Math.max(8, (int) (at * Mth.TWO_PI / 1.3));
            for (int i = 0; i < count; i++) {
                float angle = (i + row * 0.5f) * 360f / count;
                Vec3 way = Vec3.directionFromRotation(0, angle);
                spike(pose, buffer, light, way.x * at, way.z * at, 180 - angle, (0.42f - 0.13f * row) * (0.8f + 0.3f * scatter(i)), 0.6f);
            }
        }
    }

    private void spike(PoseStack pose, VertexConsumer buffer, int light, double x, double z, float turn, float height, float width) {
        pose.pushPose();
        pose.translate(x, 0, z);
        pose.mulPose(Axis.YP.rotationDegrees(turn));
        pose.scale(-width, -height, width);
        spike.render(pose, buffer, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** The same number between 0 and 1 for the same root each time. */
    private static float scatter(int i) {
        return Mth.frac(Mth.sin(i * 12.9898f) * 43758.547f);
    }
}
