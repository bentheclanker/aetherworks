package com.aetherworks.client.plant;

import com.aetherworks.Aetherworks;
import com.aetherworks.plant.OrePlantBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * The turning drums of an ore plant, seen through its windows. The blocks show a drum that stands still; this draws an
 * eight-sided shell just around it, so nothing has to be hidden. Without a window it draws nothing.
 */
public final class DrumRenderer implements BlockEntityRenderer<OrePlantBlockEntity> {
    private static final RenderType ORE = RenderType.entityCutout(Aetherworks.id("textures/block/ore_drum_shell.png")),
            SLURRY = RenderType.entityCutout(Aetherworks.id("textures/block/slurry_drum_shell.png"));
    private static final float TEXTURE_SIZE = 32;
    private static final int SIDES = 8, PICTURES = 4;
    /** From the middle of the drum to its flat sides, half as long as one of these, and the middle's height. */
    private static final float RADIUS = 6.05f / 16, HALF_SIDE = RADIUS * 0.41421356f, HEIGHT = 9 / 16f;
    /** Front and back end of the shell in its block. The ribs stand out by so much. */
    private static final float START = 1.9f / 16, END = 14.1f / 16, RIB = 0.7f / 16;
    private static final float TURN_PER_TICK = Mth.TWO_PI / 50;

    public DrumRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(OrePlantBlockEntity plant, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (plant.getLevel() == null || !plant.formed() || !plant.hasWindows()) return;
        // Wraps after an hour, which keeps the sums precise. The time since the last frame is short, or it was out of sight.
        float time = plant.getLevel().getGameTime() % 72000 + partialTick, passed = time - plant.turnedAt;
        plant.turnedAt = time;
        Direction facing = plant.getBlockState().getValue(PlantControllerBlock.FACING), right = facing.getCounterClockWise();
        BlockPos front = plant.getBlockPos().relative(facing.getOpposite());
        for (int lane = 0; lane < OrePlantBlockEntity.LANES; lane++) {
            int parts = plant.lane(lane).parts(), moving = plant.moving(lane);
            if (moving > 0 && passed > 0 && passed < 20) plant.turns[lane] = (plant.turns[lane] + passed * TURN_PER_TICK) % Mth.TWO_PI;
            BlockPos at = front.relative(right, lane - 1);
            if (parts > 0) drum(plant, at, facing, moving > 0 ? plant.turns[lane] : 0, ORE, pose, buffers);
            // The second drum goes the other way round.
            if (parts > 1) drum(plant, at.relative(facing.getOpposite()), facing, moving > 1 ? -plant.turns[lane] : 0, SLURRY, pose, buffers);
        }
    }

    private static void drum(OrePlantBlockEntity plant, BlockPos at, Direction facing, float turn, RenderType texture, PoseStack pose, MultiBufferSource buffers) {
        int light = LevelRenderer.getLightColor(plant.getLevel(), at);
        BlockPos from = plant.getBlockPos();
        VertexConsumer out = buffers.getBuffer(texture);
        pose.pushPose();
        pose.translate(at.getX() - from.getX() + 0.5, at.getY() - from.getY() + HEIGHT, at.getZ() - from.getZ() + 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.mulPose(Axis.ZP.rotation(turn));
        float z0 = START - 0.5f, z1 = END - 0.5f;
        for (int side = 0; side < SIDES; side++) {
            float v = side % PICTURES * 5, h = HALF_SIDE, r = RADIUS;
            pose.pushPose();
            pose.mulPose(Axis.ZP.rotation(Mth.TWO_PI * side / SIDES));
            PoseStack.Pose p = pose.last();
            quad(out, p, light, 0, 1, 0, -h, r, z0, 0, v, -h, r, z1, 12, v, h, r, z1, 12, v + 5, h, r, z0, 0, v + 5);
            // One wedge of each end.
            quad(out, p, light, 0, 0, 1, 0, 0, z1, 22, 6, h, r, z1, 22 + h * 15.5f, 6 - r * 15.5f, -h, r, z1, 22 - h * 15.5f, 6 - r * 15.5f, 0, 0, z1, 22, 6);
            quad(out, p, light, 0, 0, -1, 0, 0, z0, 22, 6, -h, r, z0, 22 - h * 15.5f, 6 - r * 15.5f, h, r, z0, 22 + h * 15.5f, 6 - r * 15.5f, 0, 0, z0, 22, 6);
            // Ribs on every second side, which are what one sees turning.
            if (side % 2 == 0) {
                float w = 0.6f / 16, top = r + RIB, a = z0 + 0.03f, b = z1 - 0.03f;
                quad(out, p, light, 0, 1, 0, -w, top, a, 0, 20, -w, top, b, 12, 20, w, top, b, 12, 21, w, top, a, 0, 21);
                quad(out, p, light, 1, 0, 0, w, top, a, 0, 21, w, top, b, 12, 21, w, r, b, 12, 22, w, r, a, 0, 22);
                quad(out, p, light, -1, 0, 0, -w, r, a, 0, 22, -w, r, b, 12, 22, -w, top, b, 12, 21, -w, top, a, 0, 21);
            }
            pose.popPose();
        }
        pose.popPose();
    }

    /** Four corners, each with its place in the texture in pixels, against the clock as seen from outside. */
    private static void quad(VertexConsumer out, PoseStack.Pose pose, int light, float nx, float ny, float nz, float... c) {
        for (int i = 0; i < 20; i += 5)
            out.addVertex(pose, c[i], c[i + 1], c[i + 2]).setColor(-1).setUv(c[i + 3] / TEXTURE_SIZE, c[i + 4] / TEXTURE_SIZE)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    /** The whole structure, because the controller may be out of sight while the drums are not. */
    @Override
    public AABB getRenderBoundingBox(OrePlantBlockEntity plant) {
        return AABB.of(plant.area());
    }
}
