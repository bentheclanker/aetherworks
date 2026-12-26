package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.node.Essence;
import com.aetherworks.node.aura.AuraLevel;
import com.aetherworks.node.aura.AuraState;
import com.aetherworks.node.aura.ClientAuras;
import com.aetherworks.node.aura.NodeAuras;
import com.aetherworks.research.ClientResearch;
import com.aetherworks.research.Perk;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.ArrayList;
import java.util.List;

/** Gems at the left edge of the screen for the node effects the player is under. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class AuraOverlay {
    private static final int LEFT = 5, GEM = 6, ROW = 11, LINE = 9, GAP = 5, TEXT_WIDTH = 150;
    private static final int DARK = 0xC0101820, RED = 0xFFE23A2E, TEXT = 0xFFE4EEF0;
    /** How long the name and effect stay beside a gem after a change. */
    private static final long TEXT_MILLIS = 4000;

    private record Row(Essence essence, AuraLevel level, List<FormattedCharSequence> text) {
        int height() {
            return Math.max(ROW, text.size() * LINE + 2);
        }
    }

    private static AuraState shown = AuraState.EMPTY;
    /** For each essence when its effect last changed. */
    private static final long[] CHANGED = new long[Essence.values().length];

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Aetherworks.id("node_effects"), AuraOverlay::render);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientAuras.state = AuraState.EMPTY;
        shown = AuraState.EMPTY;
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        AuraState state = ClientAuras.state;
        long now = Util.getMillis();
        for (Essence essence : Essence.values()) if (state.level(essence) != shown.level(essence)) CHANGED[essence.ordinal()] = now;
        shown = state;
        Minecraft minecraft = Minecraft.getInstance();
        if (state.equals(AuraState.EMPTY) || !AetherConfig.NODE_EFFECT_ICONS.get() || minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen()) return;

        Font font = minecraft.font;
        // In a small window the text must end before the crosshair and the ring around it.
        int textWidth = Math.min(TEXT_WIDTH, graphics.guiWidth() / 2 - 30);
        List<Row> rows = new ArrayList<>();
        int height = 0;
        for (Essence essence : Essence.values()) {
            AuraLevel level = state.level(essence);
            if (level == AuraLevel.NONE) continue;
            Row row = new Row(essence, level, now - CHANGED[essence.ordinal()] < TEXT_MILLIS ? font.split(text(essence, level), textWidth) : List.of());
            rows.add(row);
            height += row.height();
        }
        int y = Math.max(4, (graphics.guiHeight() - height) / 2);
        for (Row row : rows) {
            draw(graphics, font, row, y);
            y += row.height();
        }
    }

    private static Component text(Essence essence, AuraLevel level) {
        double strength = NodeAuras.harmStrength(ClientResearch.hasPerk(Perk.THICK_SKIN));
        return Component.translatable("hud.aetherworks.node_effect", Component.translatable("essence.aetherworks." + essence.id).withColor(essence.color),
                NodeAuras.describe(essence, level, strength));
    }

    /** Bright for help, dim for a weak effect, with a red rim for harm. */
    private static void draw(GuiGraphics graphics, Font font, Row row, int y) {
        if (!row.text.isEmpty()) {
            int width = 0;
            for (FormattedCharSequence line : row.text) width = Math.max(width, font.width(line));
            int x = LEFT + GEM + GAP;
            graphics.fill(x - 2, y - 1, x + width + 2, y + row.text.size() * LINE, DARK);
            for (int i = 0; i < row.text.size(); i++) graphics.drawString(font, row.text.get(i), x, y + i * LINE, TEXT);
        }
        int rim = row.level == AuraLevel.HARM ? RED : DARK;
        for (int[] side : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) GuiParts.gem(graphics, LEFT + side[0], y + 1 + side[1], rim);
        GuiParts.gem(graphics, LEFT, y + 1, 0xFF000000 | (row.level == AuraLevel.WEAK ? row.essence.color >> 1 & 0x7F7F7F : row.essence.color));
    }

    private AuraOverlay() {}
}
