package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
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
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws a node as layered glows that always face the camera, and its half of each ley line. Glows are drawn
 * additively, so they need no sorting and look bright against dark places.
 */
public final class NodeRenderer implements BlockEntityRenderer<NodeBlockEntity> {
    private static final RenderType GLOW = glow("glow"), RAYS = glow("rays"), RING = glow("ring"), SPARKS = glow("sparks"), LEY = glow("ley");
    private static final RenderType CORE = solid("core"), BLIGHT = solid("blight"), MAW = solid("maw");
    private static final int VIEW_DISTANCE = 64, LENS_VIEW_DISTANCE = 128, BEAM_SEGMENTS = 10;
    private static final float BEAM_WIDTH = 0.07f;

    NodeRenderer(BlockEntityRendererProvider.Context context) {}

    private static RenderType glow(String name) {
        return RenderType.EYES.apply(Aetherworks.id("textures/node/" + name + ".png"), RenderStateShard.LIGHTNING_TRANSPARENCY);
    }

    private static RenderType solid(String name) {
        return RenderType.entityTranslucentEmissive(Aetherworks.id("textures/node/" + name + ".png"), false);
    }

    @Override
    public void render(NodeBlockEntity node, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (node.getLevel() == null) return;
        NodeContents contents = node.contents();
        // Wraps after an hour, which keeps the sums precise.
        float time = node.getLevel().getGameTime() % 72000 + partialTick + (node.getBlockPos().hashCode() & 255);
        float clarity = NodeClient.clarity(partialTick);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        if (clarity > 0) for (BlockPos link : node.links()) drawLeyLine(node, link, time, clarity, pose, buffers);
        pose.mulPose(Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation());
        float fill = (float) contents.aether() / contents.capacity();
        float size = Mth.sqrt(contents.capacity() / 800f) * (0.65f + 0.35f * fill);
        pose.scale(size, size, size);
        drawNode(contents, time, Mth.lerp(clarity, 0.35f, 1f), pose, buffers);
        pose.popPose();
    }

    /** Around the origin, on a plane that already faces the camera. Strength from 0 to 1. */
    public static void drawNode(NodeContents node, float time, float strength, PoseStack pose, MultiBufferSource buffers) {
        int color = node.color();
        float pulse = 1 + 0.08f * Mth.sin(time * 0.06f);
        switch (node.type()) {
            case STABLE -> {
                quad(buffers.getBuffer(GLOW), pose, 1.5f * pulse, 0, color, 0.6f * strength);
                quad(buffers.getBuffer(RING), pose, 1.15f, time * 0.8f, color, 0.7f * strength);
                quad(buffers.getBuffer(CORE), pose, 0.42f * pulse, 0, color, 0.95f * strength);
            }
            case BRIGHT -> {
                quad(buffers.getBuffer(GLOW), pose, 2.1f * pulse, 0, color, 0.75f * strength);
                quad(buffers.getBuffer(RAYS), pose, 1.9f, time * 0.6f, color, 0.8f * strength);
                quad(buffers.getBuffer(RAYS), pose, 1.4f * pulse, -time * 0.9f, 0xFFF6D0, 0.7f * strength);
                quad(buffers.getBuffer(CORE), pose, 0.55f * pulse, 0, color, strength);
            }
            case FADING -> {
                // Two waves that rarely line up look like a guttering candle.
                float flicker = 0.45f + 0.3f * Mth.sin(time * 0.05f) * Mth.sin(time * 0.137f);
                quad(buffers.getBuffer(GLOW), pose, 0.95f, 0, mix(color, 0x8A98A0, 0.5f), flicker * strength);
                quad(buffers.getBuffer(CORE), pose, 0.3f * pulse, 0, mix(color, 0x8A98A0, 0.4f), (0.35f + flicker) * strength);
            }
            case VOLATILE -> {
                // Jumps to a new pose five times a second.
                int beat = (int) (time / 4);
                float jump = Mth.frac(Mth.sin(beat * 12.9898f) * 43758.547f);
                quad(buffers.getBuffer(GLOW), pose, 1.4f + 0.25f * jump, 0, color, 0.6f * strength);
                quad(buffers.getBuffer(SPARKS), pose, 1.2f + 0.6f * jump, jump * 360, mix(color, 0xFFFFFF, 0.5f), (0.4f + 0.6f * jump) * strength);
                quad(buffers.getBuffer(SPARKS), pose, 0.9f + 0.3f * jump, -jump * 720, color, 0.8f * strength);
                quad(buffers.getBuffer(CORE), pose, 0.36f + 0.1f * jump, jump * 90, color, strength);
            }
            case TAINTED -> {
                float writhe = Mth.sin(time * 0.04f);
                quad(buffers.getBuffer(GLOW), pose, 1.6f * pulse, 0, mix(color, 0x8A2FB0, 0.6f), 0.6f * strength);
                quad(buffers.getBuffer(BLIGHT), pose, 1.3f + 0.12f * writhe, 25 * writhe, 0xFFFFFF, 0.85f * strength);
                quad(buffers.getBuffer(BLIGHT), pose, 0.95f - 0.1f * writhe, 140 - 35 * writhe, 0xFFFFFF, 0.85f * strength);
                quad(buffers.getBuffer(CORE), pose, 0.34f * pulse, 0, mix(color, 0xB45CFF, 0.6f), strength);
            }
            case RAVENOUS -> {
                quad(buffers.getBuffer(GLOW), pose, 1.9f * pulse, 0, mix(color, 0xC01830, 0.6f), 0.7f * strength);
                quad(buffers.getBuffer(MAW), pose, 0.8f * pulse, time * 2, 0xFFFFFF, Math.min(1, strength + 0.3f));
                // Rings shrink into the maw one after another.
                for (int i = 0; i < 3; i++) {
                    float fall = Mth.frac(time / 45f + i / 3f);
                    quad(buffers.getBuffer(RING), pose, Mth.lerp(fall, 2.1f, 0.6f), time * 3 + i * 120, mix(color, 0xFF4040, 0.5f), fall * strength);
                }
            }
        }
        drawWisps(node, time, strength, pose, buffers.getBuffer(GLOW));
    }

    /** One small light orbits the node for every essence that makes up a fair part of it. */
    private static void drawWisps(NodeContents node, float time, float strength, PoseStack pose, VertexConsumer buffer) {
        int total = node.essences().stream().mapToInt(Integer::intValue).sum();
        for (Essence e : Essence.values()) {
            float share = total == 0 ? 0 : (float) node.essence(e) / total;
            if (share < 0.12f) continue;
            float angle = time * (0.02f + 0.004f * e.ordinal()) + e.ordinal() * Mth.TWO_PI / 6;
            float tilt = Mth.sin(time * 0.013f + e.ordinal());
            pose.pushPose();
            pose.translate(Mth.cos(angle) * 0.6f, Mth.sin(angle) * 0.6f * tilt, Mth.sin(angle) * 0.1f);
            quad(buffer, pose, 0.22f + 0.3f * share, 0, e.color, strength);
            pose.popPose();
        }
    }

    /**
     * Draws from this node to the halfway point. The other node draws the rest, so a beam stays whole when either end
     * is out of sight, and both halves share one wave because it depends only on the distance from the lower position.
     */
    private static void drawLeyLine(NodeBlockEntity node, BlockPos other, float time, float clarity, PoseStack pose, MultiBufferSource buffers) {
        BlockPos pos = node.getBlockPos();
        Vec3 span = Vec3.atLowerCornerOf(other.subtract(pos));
        float length = (float) span.length();
        if (length < 0.01f) return;
        Vec3 along = span.scale(1 / length);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(Vec3.atCenterOf(pos));
        boolean first = pos.asLong() < other.asLong();
        int near = node.contents().color();
        int far = node.getLevel().getBlockEntity(other) instanceof NodeBlockEntity partner ? partner.contents().color() : 0x4FE3D0;

        VertexConsumer buffer = buffers.getBuffer(LEY);
        Vec3 lastPoint = null, lastSide = null;
        float lastU = 0;
        int lastColor = 0;
        for (int i = 0; i <= BEAM_SEGMENTS; i++) {
            float travelled = length / 2 * i / BEAM_SEGMENTS;
            float u = first ? travelled : length - travelled;
            float wave = Mth.sin(u * 0.5f - time * 0.05f) * 0.12f * Mth.sin(Mth.PI * u / length);
            Vec3 point = along.scale(travelled).add(0, wave, 0);
            Vec3 side = along.cross(camera.subtract(point)).normalize().scale(BEAM_WIDTH);
            int color = FastColor.ARGB32.color((int) (200 * clarity), mix(near, far, 0.5f * i / BEAM_SEGMENTS));
            float scroll = u - time * 0.03f;
            if (lastPoint != null) {
                // Both faces, because which one the camera sees depends on where it stands.
                beam(buffer, pose, lastPoint, lastSide, lastU, lastColor, point, side, scroll, color);
                beam(buffer, pose, point, side, scroll, color, lastPoint, lastSide, lastU, lastColor);
            }
            lastPoint = point;
            lastSide = side;
            lastU = scroll;
            lastColor = color;
        }
    }

    private static void beam(VertexConsumer buffer, PoseStack pose, Vec3 a, Vec3 sideA, float uA, int colorA, Vec3 b, Vec3 sideB, float uB, int colorB) {
        vertex(buffer, pose.last(), a.subtract(sideA), uA, 1, colorA);
        vertex(buffer, pose.last(), b.subtract(sideB), uB, 1, colorB);
        vertex(buffer, pose.last(), b.add(sideB), uB, 0, colorB);
        vertex(buffer, pose.last(), a.add(sideA), uA, 0, colorA);
    }

    /** A square centred on the node, facing the camera and turned by the given angle in degrees. */
    private static void quad(VertexConsumer buffer, PoseStack pose, float size, float degrees, int rgb, float alpha) {
        int color = FastColor.ARGB32.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
        float h = size / 2;
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        PoseStack.Pose last = pose.last();
        vertex(buffer, last, new Vec3(-h, -h, 0), 0, 1, color);
        vertex(buffer, last, new Vec3(h, -h, 0), 1, 1, color);
        vertex(buffer, last, new Vec3(h, h, 0), 1, 0, color);
        vertex(buffer, last, new Vec3(-h, h, 0), 0, 0, color);
        pose.popPose();
    }

    /** The normal always points up, so shading does not change as the camera turns. */
    private static void vertex(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int color) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static int mix(int a, int b, float t) {
        return FastColor.ARGB32.lerp(t, FastColor.ARGB32.opaque(a), FastColor.ARGB32.opaque(b)) & 0xFFFFFF;
    }

    /** Beams can cross the view while the node itself is out of sight. */
    @Override
    public boolean shouldRenderOffScreen(NodeBlockEntity node) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return NodeClient.clarity(1) > 0 ? LENS_VIEW_DISTANCE : VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(NodeBlockEntity node) {
        AABB box = new AABB(node.getBlockPos()).inflate(1.5);
        if (NodeClient.clarity(1) > 0)
            for (BlockPos link : node.links()) box = box.minmax(new AABB(Vec3.atCenterOf(node.getBlockPos()), Vec3.atCenterOf(link)).inflate(0.3));
        return box;
    }
}
