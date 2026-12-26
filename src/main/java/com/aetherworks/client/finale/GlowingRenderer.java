package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Draws a creature of the Crucible, the parts of it that stay bright in the dark, and rings of light on the floor. */
abstract class GlowingRenderer<T extends Mob, M extends EntityModel<T>> extends MobRenderer<T, M> {
    private static final int RING_STEPS = 32;
    private final ResourceLocation texture;

    GlowingRenderer(EntityRendererProvider.Context context, M model, String name, float shadow) {
        super(context, model, shadow);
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
        return Math.max(9, super.getBlockLightLevel(mob, pos));
    }

    @Override
    protected float getFlipDegrees(T mob) {
        return 0;
    }

    @Override
    public ResourceLocation getTextureLocation(T mob) {
        return texture;
    }

    // ---- Light ----

    /** A flat ring round a point just above the floor, seen from both sides. Fill is how much light lies inside it. */
    static void ring(PoseStack pose, VertexConsumer buffer, double x, double y, double z, double radius, double width, int color, float alpha, float fill) {
        for (int i = 0; i < RING_STEPS; i++) {
            Vec3 a = Vec3.directionFromRotation(0, i * 360f / RING_STEPS), b = Vec3.directionFromRotation(0, (i + 1) * 360f / RING_STEPS);
            double inner = Math.max(0, radius - width);
            quad(pose, buffer, a.scale(inner).add(x, y, z), b.scale(inner).add(x, y, z), b.scale(radius).add(x, y, z), a.scale(radius).add(x, y, z), color, alpha);
            if (fill > 0 && inner > 0) quad(pose, buffer, new Vec3(x, y, z), new Vec3(x, y, z), b.scale(inner).add(x, y, z), a.scale(inner).add(x, y, z), color, fill);
        }
    }

    /** A bar of light with four sides. */
    static void bar(PoseStack pose, VertexConsumer buffer, Vec3 from, Vec3 to, double thick, int color, float alpha) {
        Vec3 way = to.subtract(from).normalize(), side = way.cross(new Vec3(0, 1, 0)).normalize().scale(thick), up = side.cross(way).normalize().scale(thick);
        Vec3[] corners = {side.add(up), side.subtract(up), side.scale(-1).subtract(up), up.subtract(side)};
        for (int i = 0; i < 4; i++) {
            Vec3 a = corners[i], b = corners[(i + 1) % 4];
            quad(pose, buffer, from.add(a), from.add(b), to.add(b), to.add(a), color, alpha);
        }
    }

    static void quad(PoseStack pose, VertexConsumer buffer, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, float alpha) {
        int argb = Mth.clamp((int) (alpha * 255), 0, 255) << 24 | color & 0xFFFFFF;
        for (Vec3 at : new Vec3[]{a, b, c, d, d, c, b, a}) buffer.addVertex(pose.last(), (float) at.x, (float) at.y, (float) at.z).setColor(argb);
    }
}
