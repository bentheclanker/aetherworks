package com.aetherworks.client.chamber;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.NodeChamberBlockEntity;
import com.aetherworks.chamber.Operation;
import com.aetherworks.client.NodeRenderer;
import com.aetherworks.node.NodeContents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

/** The nodes that float inside a chamber, and the beam between its two focuses while it works. */
public final class ChamberRenderer implements BlockEntityRenderer<NodeChamberBlockEntity> {
    private static final RenderType BEAM = RenderType.EYES.apply(Aetherworks.id("textures/node/ley.png"), RenderStateShard.LIGHTNING_TRANSPARENCY);
    /** Half the space between the floor and the ceiling. */
    private static final float HALF_HEIGHT = 1.5f;
    /** Nodes may not reach through the walls, however large they are. */
    private static final float MAX_SIZE = 1.35f;
    private static final float APART = 0.9f;

    public ChamberRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(NodeChamberBlockEntity chamber, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (chamber.getLevel() == null || !chamber.formed()) return;
        NodeChamberBlockEntity.Look look = chamber.look();
        if (look.first() == null && look.second() == null) return;
        // Wraps after an hour, which keeps the sums precise.
        float time = chamber.getLevel().getGameTime() % 72000 + partialTick, progress = chamber.progress(partialTick);
        Vec3 middle = chamber.middle().subtract(Vec3.atLowerCornerOf(chamber.getBlockPos()));
        pose.pushPose();
        pose.translate(middle.x, middle.y, middle.z);

        boolean merging = look.operation() == Operation.MERGE;
        if (look.operation() != null) beam(chamber, middle, look, time, pose, buffers);
        // Two nodes circle each other, ever closer and faster while they are merged.
        float distance = look.first() == null || look.second() == null ? 0 : APART * (merging ? 1 - progress : 1);
        float angle = time * 0.02f + (merging ? progress * progress * 40 : 0);
        float x = Mth.cos(angle) * distance, z = Mth.sin(angle) * distance;
        if (look.first() != null) node(look.first(), x, z, time, pose, buffers);
        if (look.second() != null) node(look.second(), -x, -z, time + 97, pose, buffers);
        pose.popPose();
    }

    private static void node(NodeContents node, float x, float z, float time, PoseStack pose, MultiBufferSource buffers) {
        pose.pushPose();
        pose.translate(x, 0.06f * Mth.sin(time * 0.05f), z);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        float size = Math.min(MAX_SIZE, Mth.sqrt(node.capacity() / 800f) * 0.7f);
        pose.scale(size, size, size);
        NodeRenderer.drawNode(node, time, 1, pose, buffers);
        pose.popPose();
    }

    /** An upright band through the middle that turns towards the camera. */
    private static void beam(NodeChamberBlockEntity chamber, Vec3 middle, NodeChamberBlockEntity.Look look, float time, PoseStack pose, MultiBufferSource buffers) {
        Vec3 view = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atLowerCornerOf(chamber.getBlockPos())).subtract(middle);
        double flat = Math.max(1e-3, Math.hypot(view.x, view.z));
        float width = 0.16f + 0.03f * Mth.sin(time * 0.3f), sx = (float) (-view.z / flat) * width, sz = (float) (view.x / flat) * width;
        int color = FastColor.ARGB32.color(210, look.first() == null ? 0xFFF6CC : look.first().color());
        VertexConsumer out = buffers.getBuffer(BEAM);
        float from = -time * 0.05f, to = from + 2 * HALF_HEIGHT;
        PoseStack.Pose last = pose.last();
        // Both faces, because which one the camera sees depends on where it stands.
        for (int side = 1; side >= -1; side -= 2) {
            vertex(out, last, -sx * side, -HALF_HEIGHT, -sz * side, from, 1, color);
            vertex(out, last, -sx * side, HALF_HEIGHT, -sz * side, to, 1, color);
            vertex(out, last, sx * side, HALF_HEIGHT, sz * side, to, 0, color);
            vertex(out, last, sx * side, -HALF_HEIGHT, sz * side, from, 0, color);
        }
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z, float u, float v, int color) {
        out.addVertex(pose, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    /** The whole structure, because the controller may be out of sight while the nodes are not. */
    @Override
    public AABB getRenderBoundingBox(NodeChamberBlockEntity chamber) {
        return AABB.of(chamber.area());
    }
}
