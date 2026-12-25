package com.aetherworks.client;

import com.aetherworks.fluid.TankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Draws the fluid inside a portable tank. The frame and glass belong to the block model. */
final class TankRenderer implements BlockEntityRenderer<TankBlockEntity> {
    /** Just inside the glass, which sits one pixel in from each side. */
    private static final float MIN = 1.3f / 16, MAX = 1 - MIN, BOTTOM = 2f / 16, TOP = 14f / 16;

    TankRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(TankBlockEntity tank, float partialTick, PoseStack poses, MultiBufferSource buffers, int light, int overlay) {
        FluidStack fluid = tank.tank.getFluid();
        if (fluid.isEmpty()) return;
        var look = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(look.getStillTexture(fluid));
        int glow = fluid.getFluidType().getLightLevel(fluid);
        light = LightTexture.pack(Math.max(LightTexture.block(light), glow), LightTexture.sky(light));
        // Even a few drops should be visible.
        float share = Math.min(1, (float) fluid.getAmount() / TankBlockEntity.CAPACITY);
        float level = BOTTOM + Math.max(0.03f, share * (TOP - BOTTOM));
        int color = look.getTintColor(fluid);
        if (fluid.getFluidType().isLighterThanAir()) {
            // A gas fills all of the tank and only grows thicker.
            level = TOP;
            color = color & 0xFFFFFF | Math.round(255 * (0.15f + 0.6f * share)) << 24;
        }
        var quads = new Quads(buffers.getBuffer(Sheets.translucentCullBlockSheet()), poses.last(), sprite, color, light, overlay);
        for (Direction side : Direction.Plane.HORIZONTAL) quads.side(side, level);
        quads.surface(level);
    }

    private record Quads(VertexConsumer out, PoseStack.Pose pose, TextureAtlasSprite sprite, int color, int light, int overlay) {
        private void vertex(float x, float y, float z, float u, float v, Direction normal) {
            out.addVertex(pose, x, y, z).setColor(color).setUv(sprite.getU(u), sprite.getV(v)).setOverlay(overlay).setLight(light)
                    .setNormal(pose, normal.getStepX(), normal.getStepY(), normal.getStepZ());
        }

        void side(Direction side, float level) {
            // left and right are as seen by someone facing this side from outside.
            Direction right = side.getCounterClockWise();
            float lx = corner(side.getStepX() - right.getStepX()), lz = corner(side.getStepZ() - right.getStepZ());
            float rx = corner(side.getStepX() + right.getStepX()), rz = corner(side.getStepZ() + right.getStepZ());
            vertex(lx, level, lz, MIN, 1 - level, side);
            vertex(lx, BOTTOM, lz, MIN, 1 - BOTTOM, side);
            vertex(rx, BOTTOM, rz, MAX, 1 - BOTTOM, side);
            vertex(rx, level, rz, MAX, 1 - level, side);
        }

        void surface(float level) {
            vertex(MIN, level, MIN, MIN, MIN, Direction.UP);
            vertex(MIN, level, MAX, MIN, MAX, Direction.UP);
            vertex(MAX, level, MAX, MAX, MAX, Direction.UP);
            vertex(MAX, level, MIN, MAX, MIN, Direction.UP);
        }

        private static float corner(int step) {
            return step < 0 ? MIN : MAX;
        }
    }
}
