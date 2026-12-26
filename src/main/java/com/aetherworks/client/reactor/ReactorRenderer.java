package com.aetherworks.client.reactor;

import com.aetherworks.Aetherworks;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

/** The plasma around the column of a reactor. Its brightness follows the rods, its colour the heat. */
public final class ReactorRenderer implements BlockEntityRenderer<ReactorBlockEntity> {
    private static final RenderType PLASMA = RenderType.EYES.apply(Aetherworks.id("textures/node/ley.png"), RenderStateShard.LIGHTNING_TRANSPARENCY);
    /** The column is five blocks high, and its corners are 0.71 from its middle. */
    private static final float HALF_HEIGHT = 2.5f, RADIUS = 0.8f;
    private static final int SIDES = 8;

    public ReactorRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(ReactorBlockEntity reactor, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (reactor.getLevel() == null || !reactor.formed()) return;
        int heat = reactor.shownHeat(), rod = reactor.shownRod();
        // A hot core glows on after a shutdown.
        float glow = Math.min(1, Math.max(rod / 100f, heat / (float) ReactorModel.MAX_HEAT));
        if (glow < 0.02f) return;
        // Wraps after an hour, which keeps the sums precise.
        float time = reactor.getLevel().getGameTime() % 72000 + partialTick, pulse = 0.85f + 0.15f * Mth.sin(time * (0.1f + 0.3f * heat / (float) ReactorModel.MAX_HEAT));
        Vec3 middle = Vec3.atCenterOf(reactor.core()).subtract(Vec3.atLowerCornerOf(reactor.getBlockPos()));
        int color = FastColor.ARGB32.color((int) (170 * glow * pulse), ReactorClient.heatColor(heat));
        VertexConsumer out = buffers.getBuffer(PLASMA);
        pose.pushPose();
        pose.translate(middle.x, middle.y, middle.z);
        // Two sleeves that turn against each other.
        for (int sleeve = 0; sleeve < 2; sleeve++) {
            float radius = RADIUS + sleeve * 0.35f * (0.6f + 0.4f * glow), turn = time * (sleeve == 0 ? 0.03f : -0.02f), scroll = time * (sleeve == 0 ? -0.04f : 0.03f);
            for (int i = 0; i < SIDES; i++) {
                float a = turn + Mth.TWO_PI * i / SIDES, b = turn + Mth.TWO_PI * (i + 1) / SIDES;
                band(out, pose.last(), Mth.cos(a) * radius, Mth.sin(a) * radius, Mth.cos(b) * radius, Mth.sin(b) * radius, scroll + i * 0.37f, color);
            }
        }
        pose.popPose();
    }

    /** Both faces, because the far side shows through the near one. */
    private static void band(VertexConsumer out, PoseStack.Pose pose, float x0, float z0, float x1, float z1, float from, int color) {
        float to = from + 2 * HALF_HEIGHT;
        vertex(out, pose, x0, -HALF_HEIGHT, z0, from, 1, color);
        vertex(out, pose, x0, HALF_HEIGHT, z0, to, 1, color);
        vertex(out, pose, x1, HALF_HEIGHT, z1, to, 0, color);
        vertex(out, pose, x1, -HALF_HEIGHT, z1, from, 0, color);
        vertex(out, pose, x1, -HALF_HEIGHT, z1, from, 0, color);
        vertex(out, pose, x1, HALF_HEIGHT, z1, to, 0, color);
        vertex(out, pose, x0, HALF_HEIGHT, z0, to, 1, color);
        vertex(out, pose, x0, -HALF_HEIGHT, z0, from, 1, color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** The whole structure, because the controller may be out of sight while the core is not. */
    @Override
    public AABB getRenderBoundingBox(ReactorBlockEntity reactor) {
        return AABB.of(reactor.area());
    }

    /** Large structures are seen from further away than single blocks. */
    @Override
    public int getViewDistance() {
        return 128;
    }
}
