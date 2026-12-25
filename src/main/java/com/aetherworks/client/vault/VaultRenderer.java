package com.aetherworks.client.vault;

import com.aetherworks.vault.TankVaultBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Draws what is in a giant tank as one box behind its windows. A side has at most {@link #TILES} by {@link #TILES} pictures,
 * so the largest tank costs no more than one of eight blocks. Walls without glass are left out.
 */
public final class VaultRenderer implements BlockEntityRenderer<TankVaultBlockEntity> {
    private static final int TILES = 8;
    /** Gap to the walls. Less would flicker from far away. */
    private static final float GAP = 0.03f;

    public VaultRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TankVaultBlockEntity tank, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        FluidStack fluid = tank.fluid();
        BoundingBox box = tank.box();
        if (!tank.formed() || box == null || tank.windows() == 0 || fluid.isEmpty()) {
            tank.drawnShare = -1;
            return;
        }
        float share = glide(tank, (float) Math.min(1, (double) tank.stored() / tank.capacity()), partialTick);
        var look = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(look.getStillTexture(fluid));
        int color = look.getTintColor(fluid);

        // The room inside, seen from the controller.
        BlockPos from = tank.getBlockPos();
        float x0 = box.minX() + 1 - from.getX() + GAP, y0 = box.minY() + 1 - from.getY() + GAP, z0 = box.minZ() + 1 - from.getZ() + GAP;
        float x1 = box.maxX() - from.getX() - GAP, top = box.maxY() - from.getY() - GAP, z1 = box.maxZ() - from.getZ() - GAP;
        float y1 = y0 + Math.max(0.05f, share * (top - y0));
        boolean gas = fluid.getFluidType().isLighterThanAir();
        if (gas) {
            // A gas fills all of the tank and only grows thicker.
            y1 = top;
            color = color & 0xFFFFFF | Math.round(255 * (0.15f + 0.6f * share)) << 24;
        }
        var faces = new Faces(buffers.getBuffer(Sheets.translucentCullBlockSheet()), poses.last(), sprite, color, tank.getLevel(), from,
                fluid.getFluidType().getLightLevel(fluid), overlay, x0, y0, z0, x1, y1, z1);
        for (Direction side : Direction.values()) {
            // The surface of a liquid also shows through any window that is above it.
            boolean seen = side == Direction.UP && !gas ? tank.highestWindow() + 1 - from.getY() > y1 : (tank.windows() & 1 << side.ordinal()) != 0;
            if (seen) faces.draw(side);
        }
    }

    /** The server only sends steps, twice a second at most, so the level moves smoothly between them. */
    private static float glide(TankVaultBlockEntity tank, float share, float partialTick) {
        double now = tank.getLevel().getGameTime() + partialTick;
        double passed = Math.clamp(now - tank.drawnAt, 0, 20);
        tank.drawnAt = now;
        if (tank.drawnShare < 0) tank.drawnShare = share;
        return tank.drawnShare += (share - tank.drawnShare) * (float) (1 - Math.exp(-passed / 6));
    }

    private record Faces(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, int color, Level level, BlockPos from, int glow, int overlay,
                         float x0, float y0, float z0, float x1, float y1, float z1) {
        void draw(Direction side) {
            // Right and up as seen by someone who faces this side from outside.
            Direction right = side.getAxis() == Direction.Axis.Y ? Direction.EAST : side.getCounterClockWise();
            Direction up = side == Direction.UP ? Direction.NORTH : side == Direction.DOWN ? Direction.SOUTH : Direction.UP;
            Vec3 corner = new Vec3(edge(side, right, up, Direction.Axis.X, x0, x1), edge(side, right, up, Direction.Axis.Y, y0, y1), edge(side, right, up, Direction.Axis.Z, z0, z1));
            float width = length(right), height = length(up);
            int tile = Math.max(1, (int) Math.ceil(Math.max(width, height) / TILES));
            for (float a = 0; a < width; a += tile) for (float b = 0; b < height; b += tile) {
                float a1 = Math.min(a + tile, width), b1 = Math.min(b + tile, height), u = (a1 - a) / tile, v = 1 - (b1 - b) / tile;
                int light = light(corner.add(step(right, (a + a1) / 2)).add(step(up, (b + b1) / 2)).subtract(step(side, 0.2f)));
                vertex(corner, right, a, up, b1, 0, v, side, light);
                vertex(corner, right, a, up, b, 0, 1, side, light);
                vertex(corner, right, a1, up, b, u, 1, side, light);
                vertex(corner, right, a1, up, b1, u, v, side, light);
            }
        }

        /** Where a side starts along one axis: at its lower left, or on the plane that it lies in. */
        private static double edge(Direction side, Direction right, Direction up, Direction.Axis axis, float low, float high) {
            Direction way = side.getAxis() == axis ? side.getOpposite() : right.getAxis() == axis ? right : up;
            return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? low : high;
        }

        private float length(Direction way) {
            return switch (way.getAxis()) {
                case X -> x1 - x0;
                case Y -> y1 - y0;
                case Z -> z1 - z0;
            };
        }

        private static Vec3 step(Direction way, float by) {
            return new Vec3(way.getStepX() * by, way.getStepY() * by, way.getStepZ() * by);
        }

        /** Of the space inside, next to the wall. The controller's own place is dark. */
        private int light(Vec3 at) {
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(at.x + from.getX(), at.y + from.getY(), at.z + from.getZ()));
            return LightTexture.pack(Math.max(LightTexture.block(light), glow), LightTexture.sky(light));
        }

        private void vertex(Vec3 corner, Direction right, float a, Direction up, float b, float u, float v, Direction normal, int light) {
            Vec3 at = corner.add(step(right, a)).add(step(up, b));
            out.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color).setUv(sprite.getU(u), sprite.getV(v)).setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }
    }

    @Override
    public AABB getRenderBoundingBox(TankVaultBlockEntity tank) {
        return tank.formed() && tank.box() != null ? AABB.of(tank.box()) : new AABB(tank.getBlockPos());
    }

    /** The controller may be out of sight while its fluid is not. */
    @Override
    public boolean shouldRenderOffScreen(TankVaultBlockEntity tank) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
