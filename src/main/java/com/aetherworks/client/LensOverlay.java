package com.aetherworks.client;

import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.aura.AuraLevel;
import com.aetherworks.node.aura.NodeAuras;
import com.aetherworks.research.ClientResearch;
import com.aetherworks.research.Perk;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Panel beside the crosshair that describes the node being looked at through a lens. */
final class LensOverlay {
    private static final int PADDING = 5, LINE = 10, BAR_WIDTH = 42, MIN_WIDTH = 104, MAX_TEXT = 170, ASIDE = 14, MARGIN = 4;
    private static final int BACKGROUND = 0xC0101820, BRASS = 0xFFC79A45, BRASS_DARK = 0xFF6E5122, TEXT = 0xFFE4EEF0, TROUGH = 0xFF26323A, TEAL = 0xFF4FE3D0;

    static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        NodeBlockEntity node = NodeClient.target();
        if (node == null || node.isRemoved() || node.getLevel() != minecraft.level || minecraft.options.hideGui
                || minecraft.getDebugOverlay().showDebugScreen()) return;
        Font font = minecraft.font;
        NodeContents contents = node.contents();

        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(Component.translatable("hud.aetherworks.node", contents.type().label()).getVisualOrderText());
        lines.add(Component.translatable("tooltip.aetherworks.node.aether", contents.aether(), contents.capacity()).getVisualOrderText());
        if (!node.links().isEmpty()) lines.add(Component.translatable("hud.aetherworks.links", node.links().size()).getVisualOrderText());
        if (contents.degraded()) lines.add(NodeContents.degradedText().withColor(0xFF6A5A).getVisualOrderText());
        AuraLevel level = NodeAuras.active(contents.type());
        if (level != AuraLevel.NONE) lines.addAll(font.split(effect(contents, level), textWidth(graphics)));

        int nameWidth = 0, strongest = 1;
        for (Essence e : Essence.values()) {
            nameWidth = Math.max(nameWidth, font.width(name(e)));
            strongest = Math.max(strongest, contents.essence(e));
        }
        int inner = Math.max(MIN_WIDTH, nameWidth + BAR_WIDTH + 24);
        for (FormattedCharSequence line : lines) inner = Math.max(inner, font.width(line));
        int height = PADDING * 2 + lines.size() * LINE + 7 + Essence.values().length * LINE - 2;
        int left = Math.min(graphics.guiWidth() / 2 + ASIDE, graphics.guiWidth() - inner - PADDING * 2 - MARGIN);
        int top = Math.max(4, (graphics.guiHeight() - height) / 2);
        int right = left + inner + PADDING * 2;

        graphics.fill(left, top, right, top + height, BACKGROUND);
        graphics.renderOutline(left, top, right - left, height, BRASS_DARK);
        // Brass corners tie the panel to the lens frame.
        for (int cx : new int[]{left, right - 3}) for (int cy : new int[]{top, top + height - 3}) graphics.fill(cx, cy, cx + 3, cy + 3, BRASS);

        int x = left + PADDING, y = top + PADDING;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x, y, TEXT);
            y += LINE;
        }
        bar(graphics, x, y, inner, 3, (float) contents.aether() / contents.capacity(), TEAL);
        // Marks the level below which drawing aether is risky.
        int safe = x + Math.round((float) inner * node.safeLevel() / contents.capacity());
        graphics.fill(safe, y - 1, safe + 1, y + 4, 0xFFFF6A5A);
        y += 7;
        for (Essence e : Essence.values()) {
            int amount = contents.essence(e);
            int color = 0xFF000000 | e.color;
            graphics.drawString(font, name(e), x, y, amount > 0 ? color : 0xFF6A757A);
            bar(graphics, x + nameWidth + 5, y + 2, BAR_WIDTH, 4, (float) amount / strongest, color);
            graphics.drawString(font, Integer.toString(amount), x + nameWidth + BAR_WIDTH + 9, y, TEXT);
            y += LINE;
        }
    }

    /** Narrow enough in a small window for the panel to stay beside the crosshair. */
    private static int textWidth(GuiGraphics graphics) {
        return Math.clamp(graphics.guiWidth() / 2 - ASIDE - 2 * PADDING - MARGIN, MIN_WIDTH, MAX_TEXT);
    }

    /** What the node does to those near it. */
    private static Component effect(NodeContents contents, AuraLevel level) {
        double strength = NodeAuras.harmStrength(ClientResearch.hasPerk(Perk.THICK_SKIN));
        return Component.translatable("hud.aetherworks.node_effect.nearby", NodeAuras.describe(contents.strongestEssence(), level, strength), (int) NodeAuras.range(contents))
                .withColor(level == AuraLevel.HARM ? 0xFF6A5A : level == AuraLevel.WEAK ? 0xA9B4B8 : 0x9AF5E8);
    }

    private static Component name(Essence essence) {
        return Component.translatable("essence.aetherworks." + essence.id);
    }

    private static void bar(GuiGraphics graphics, int x, int y, int width, int height, float share, int color) {
        graphics.fill(x, y, x + width, y + height, TROUGH);
        graphics.fill(x, y, x + Math.round(width * share), y + height, color);
    }

    private LensOverlay() {}
}
