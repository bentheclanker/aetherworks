package com.aetherworks.client.oil;

import com.aetherworks.Aetherworks;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.structure.PlantControllerBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Beam, head, crank and rod of a pumpjack, made of boxes. They turn while it works and stop where they are. Distances are in
 * blocks from the wellhead's corner after turning the front to the south, so z = 1 is the front and the rest reaches back to -3.
 */
public final class PumpjackRenderer implements BlockEntityRenderer<PumpjackBlockEntity> {
    private static final RenderType TEXTURE = RenderType.entityCutout(Aetherworks.id("textures/block/pumpjack_beam.png"));
    private static final int TEXTURE_SIZE = 64;
    /** Corner of each part's picture. The first is 48 wide, the others 16. */
    private static final int[] BEAM = {0, 0, 48}, HEAD = {0, 16, 16}, DARK = {16, 16, 16}, ROD = {32, 16, 16}, WEIGHT = {48, 16, 16};
    /** Where the beam rests, the middle of the crank and how far its pin is from there, and the length of the beam behind its rest. */
    private static final float PIVOT_Y = 2.35f, PIVOT_Z = -0.5f, CRANK_Y = 1.5f, CRANK_Z = -2.3f, CRANK = 0.36f, BACK = 1.8f;
    private static final float TURN_PER_TICK = Mth.TWO_PI / 80;

    public PumpjackRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(PumpjackBlockEntity jack, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (jack.getLevel() == null || !jack.formed()) return;
        // Wraps after an hour, which keeps the sums precise. The time since the last frame is short, or it was out of sight.
        float time = jack.getLevel().getGameTime() % 72000 + partialTick, passed = time - jack.turnedAt;
        jack.turnedAt = time;
        if (jack.getBlockState().getValue(PlantControllerBlock.LIT) && passed > 0 && passed < 20) jack.turn = (jack.turn + passed * TURN_PER_TICK) % Mth.TWO_PI;
        // The wellhead itself is solid and dark inside.
        light = LevelRenderer.getLightColor(jack.getLevel(), jack.getBlockPos().above());

        float lift = CRANK * Mth.sin(jack.turn), tilt = (float) Math.asin(lift / BACK);
        Direction facing = jack.getBlockState().getValue(PlantControllerBlock.FACING);
        VertexConsumer out = buffers.getBuffer(TEXTURE);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, 0, -0.5);

        // What stands still: rests for the beam, and the gearbox with its shaft.
        box(out, pose, light, DARK, 0.25f, 2, PIVOT_Z - 0.14f, 0.36f, PIVOT_Y + 0.06f, PIVOT_Z + 0.14f);
        box(out, pose, light, DARK, 0.64f, 2, PIVOT_Z - 0.14f, 0.75f, PIVOT_Y + 0.06f, PIVOT_Z + 0.14f);
        box(out, pose, light, DARK, 0.38f, 1, CRANK_Z - 0.25f, 0.62f, CRANK_Y + 0.12f, CRANK_Z + 0.25f);
        box(out, pose, light, ROD, 0.16f, CRANK_Y - 0.06f, CRANK_Z - 0.06f, 0.84f, CRANK_Y + 0.06f, CRANK_Z + 0.06f);
        box(out, pose, light, DARK, 0.36f, 1, 0.36f, 0.64f, 1.22f, 0.64f);

        // Up at the back is down at the front.
        pose.pushPose();
        pose.translate(0.5, PIVOT_Y, PIVOT_Z);
        pose.mulPose(Axis.XP.rotation(tilt));
        box(out, pose, light, BEAM, -0.12f, -0.12f, -BACK - 0.15f, 0.12f, 0.14f, 0.82f);
        box(out, pose, light, ROD, -0.27f, -0.05f, -0.05f, 0.27f, 0.05f, 0.05f);
        box(out, pose, light, HEAD, -0.15f, -0.42f, 0.8f, 0.15f, 0.3f, 1.04f);
        box(out, pose, light, ROD, -0.34f, -0.06f, -BACK - 0.06f, 0.34f, 0.06f, -BACK + 0.06f);
        pose.popPose();

        // Cranks with their weights on both sides, and the arms from their pins up to the beam.
        float pinZ = CRANK_Z + CRANK * Mth.cos(jack.turn), pinY = CRANK_Y + lift;
        float endZ = PIVOT_Z - BACK * Mth.cos(tilt), endY = PIVOT_Y + lift, reach = Mth.sqrt((endY - pinY) * (endY - pinY) + (endZ - pinZ) * (endZ - pinZ));
        for (int side = 0; side < 2; side++) {
            float x = side == 0 ? 0.17f : 0.75f;
            pose.pushPose();
            pose.translate(x, CRANK_Y, CRANK_Z);
            // Z towards the pin.
            pose.mulPose(Axis.XP.rotation(-jack.turn));
            box(out, pose, light, DARK, 0, -0.06f, -0.3f, 0.08f, 0.06f, CRANK + 0.06f);
            box(out, pose, light, WEIGHT, -0.02f, -0.17f, -0.42f, 0.1f, 0.17f, -0.14f);
            pose.popPose();
            pose.pushPose();
            pose.translate(side == 0 ? 0.1f : 0.83f, pinY, pinZ);
            pose.mulPose(Axis.XP.rotation((float) Math.atan2(endZ - pinZ, endY - pinY)));
            box(out, pose, light, ROD, 0, -0.05f, -0.04f, 0.07f, reach + 0.05f, 0.04f);
            pose.popPose();
        }

        // The rod hangs from the lower end of the head.
        float headY = PIVOT_Y - 0.4f * Mth.cos(tilt) - 0.98f * Mth.sin(tilt);
        box(out, pose, light, ROD, 0.47f, 1.1f, 0.47f, 0.53f, headY + 0.1f, 0.53f);
        pose.popPose();
    }

    /** A box between two corners. Each side shows as much of its picture as it is long. */
    private static void box(VertexConsumer out, PoseStack pose, int light, int[] picture, float x0, float y0, float z0, float x1, float y1, float z1) {
        float w = x1 - x0, h = y1 - y0, d = z1 - z0;
        PoseStack.Pose at = pose.last();
        quad(out, at, light, picture, d, h, 1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
        quad(out, at, light, picture, d, h, -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        quad(out, at, light, picture, w, h, 0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        quad(out, at, light, picture, w, h, 0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        quad(out, at, light, picture, d, w, 0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, true);
        quad(out, at, light, picture, d, w, 0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, true);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, int light, int[] picture, float along, float across, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
        quad(out, pose, light, picture, along, across, nx, ny, nz, ax, ay, az, bx, by, bz, cx, cy, cz, dx, dy, dz, false);
    }

    /** Corners go round against the clock, seen from outside. Turned means that the first two are the long way rather than top and bottom. */
    private static void quad(VertexConsumer out, PoseStack.Pose pose, int light, int[] picture, float along, float across, float nx, float ny, float nz,
                             float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, boolean turned) {
        float u0 = (float) picture[0] / TEXTURE_SIZE, v0 = (float) picture[1] / TEXTURE_SIZE;
        float u1 = u0 + Math.min(picture[2], along * 16) / TEXTURE_SIZE, v1 = v0 + Math.min(16, across * 16) / TEXTURE_SIZE;
        vertex(out, pose, light, ax, ay, az, u0, v0, nx, ny, nz);
        vertex(out, pose, light, bx, by, bz, turned ? u1 : u0, turned ? v0 : v1, nx, ny, nz);
        vertex(out, pose, light, cx, cy, cz, u1, v1, nx, ny, nz);
        vertex(out, pose, light, dx, dy, dz, turned ? u0 : u1, turned ? v1 : v0, nx, ny, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int light, float x, float y, float z, float u, float v, float nx, float ny, float nz) {
        out.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    /** The whole structure, because the wellhead may be out of sight while the beam is not. */
    @Override
    public AABB getRenderBoundingBox(PumpjackBlockEntity jack) {
        Direction back = jack.getBlockState().getValue(PlantControllerBlock.FACING).getOpposite();
        return new AABB(jack.getBlockPos()).expandTowards(back.getStepX() * 3, 2, back.getStepZ() * 3);
    }
}
