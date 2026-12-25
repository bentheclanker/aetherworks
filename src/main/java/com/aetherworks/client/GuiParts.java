package com.aetherworks.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/** Vanilla-looking screen pieces drawn in code, so screens need no texture of their own. Coordinates are absolute. */
public final class GuiParts {
    public static final int TEXT = 0xFF404040, WARNING = 0xFFB02A1E;
    public static final int ARROW_WIDTH = 24, ARROW_HEIGHT = 16, FLAME_SIZE = 14;
    private static final int FACE = 0xFFC6C6C6, LIGHT = 0xFFFFFFFF, DARK = 0xFF555555, OUTLINE = 0xFF000000;
    private static final int SLOT_FACE = 0xFF8B8B8B, SLOT_DARK = 0xFF373737, WELL = 0xFF1B2126;
    private static final int TEAL_LIGHT = 0xFF9AF5E8, TEAL = 0xFF4FE3D0, TEAL_DARK = 0xFF1F8E86;
    /** Columns of the flame that are filled in each row, as first and last. */
    private static final int[][] FLAME = {{6, 6}, {6, 7}, {5, 7}, {5, 8}, {4, 8}, {3, 9}, {3, 10}, {2, 10}, {2, 11}, {2, 11}, {2, 11}, {3, 10}, {3, 10}, {5, 8}};

    /** Raised window background with rounded corners. */
    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x + 2, y, x + w - 2, y + h, OUTLINE);
        g.fill(x, y + 2, x + w, y + h - 2, OUTLINE);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, OUTLINE);
        g.fill(x + 1, y + 2, x + w - 1, y + h - 2, FACE);
        g.fill(x + 2, y + 1, x + w - 2, y + h - 1, FACE);
        g.fill(x + 2, y + 1, x + w - 3, y + 3, LIGHT);
        g.fill(x + 1, y + 2, x + 3, y + h - 3, LIGHT);
        g.fill(x + 3, y + h - 3, x + w - 2, y + h - 1, DARK);
        g.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, DARK);
    }

    /** Sunken frame around a w by h area; x and y are the area's own corner. */
    private static void sunken(GuiGraphics g, int x, int y, int w, int h, int face) {
        g.fill(x - 1, y - 1, x + w, y + h, SLOT_DARK);
        g.fill(x, y, x + w + 1, y + h + 1, LIGHT);
        g.fill(x, y, x + w, y + h, face);
    }

    /** Background for the 16x16 slot at x, y. */
    public static void slot(GuiGraphics g, int x, int y) {
        sunken(g, x, y, 16, 16, SLOT_FACE);
    }

    /** Vertical bar that fills from the bottom; fill is from 0 to 1. */
    public static void energyBar(GuiGraphics g, int x, int y, int w, int h, float fill) {
        sunken(g, x, y, w, h, WELL);
        int level = filled(h, fill);
        int top = y + h - level;
        g.fillGradient(x, top, x + w, y + h, TEAL, TEAL_DARK);
        if (level > 0) {
            g.fill(x, top, x + w, top + 1, TEAL_LIGHT);
            g.fill(x + 1, top, x + 2, y + h, TEAL_LIGHT);
        }
        // Cell divisions, so the bar reads as a gauge rather than a tank.
        for (int line = y + h - 5; line > y; line -= 5) g.fill(x, line, x + w, line + 1, 0x60000000);
    }

    /** Fluid tank with level marks, showing the fluid's own tinted texture. */
    public static void tank(GuiGraphics g, int x, int y, int w, int h, FluidStack fluid, int capacity) {
        sunken(g, x, y, w, h, WELL);
        if (!fluid.isEmpty()) {
            int top = y + h - filled(h, fluid.getAmount() / (float) capacity);
            var look = IClientFluidTypeExtensions.of(fluid.getFluid());
            TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(look.getStillTexture(fluid));
            int tint = look.getTintColor(fluid);
            g.enableScissor(x, top, x + w, y + h);
            for (int ty = y + h - 16; ty > top - 16; ty -= 16)
                for (int tx = x; tx < x + w; tx += 16)
                    g.blit(tx, ty, 0, 16, 16, sprite, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1f);
            g.disableScissor();
        }
        for (int i = 1; i < 4; i++) g.fill(x, y + h * i / 4, x + (i == 2 ? 6 : 4), y + h * i / 4 + 1, 0xA0FFFFFF);
    }

    /** Anything above empty shows at least one pixel. */
    private static int filled(int size, float fill) {
        return fill <= 0 ? 0 : Math.max(1, Math.min(size, Math.round(size * fill)));
    }

    /** Right-pointing arrow that fills from the left. */
    public static void arrow(GuiGraphics g, int x, int y, float fill) {
        arrowShape(g, x, y, ARROW_WIDTH, SLOT_FACE);
        arrowShape(g, x, y, filled(ARROW_WIDTH, fill), TEAL_DARK);
    }

    private static void arrowShape(GuiGraphics g, int x, int y, int width, int color) {
        for (int col = 0; col < width; col++) {
            // A straight shaft, then a head that narrows to its tip.
            int half = col < 14 ? 2 : Math.max(1, 8 - (col - 14) * 3 / 4);
            g.fill(x + col, y + 8 - half, x + col + 1, y + 8 + half, color);
        }
    }

    /** Flame that burns down from the top; left is the share of fuel remaining. */
    public static void flame(GuiGraphics g, int x, int y, float left) {
        int lit = filled(FLAME_SIZE, left);
        for (int row = 0; row < FLAME_SIZE; row++) {
            int first = x + FLAME[row][0], last = x + FLAME[row][1] + 1, ry = y + row;
            boolean burning = row >= FLAME_SIZE - lit;
            g.fill(first, ry, last, ry + 1, burning ? 0xFFE8842A : SLOT_FACE);
            if (burning && last - first > 3) g.fill(first + 2, ry, last - 2, ry + 1, row > 8 ? 0xFFFFF3B0 : 0xFFFFD24A);
        }
    }

    /** Small diamond, 6 by 6. */
    public static void gem(GuiGraphics g, int x, int y, int color) {
        for (int row = 0; row < 6; row++) {
            int half = row < 3 ? row + 1 : 6 - row;
            g.fill(x + 3 - half, y + row, x + 3 + half, y + row + 1, color);
        }
    }

    /** Red cross drawn over an arrow whose machine cannot run. */
    public static void cross(GuiGraphics g, int x, int y) {
        for (int i = 0; i < 10; i++) {
            g.fill(x + i, y + i, x + i + 2, y + i + 1, WARNING);
            g.fill(x + 9 - i, y + i, x + 11 - i, y + i + 1, WARNING);
        }
    }

    private GuiParts() {}
}
