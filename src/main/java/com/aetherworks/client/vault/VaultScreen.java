package com.aetherworks.client.vault;

import com.aetherworks.client.GuiParts;
import com.aetherworks.vault.VaultMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Gauge and numbers of a giant tank or battery. */
public class VaultScreen extends AbstractContainerScreen<VaultMenu> {
    private static final int GAUGE_X = 9, GAUGE_Y = 19, GAUGE_WIDTH = 32, GAUGE_HEIGHT = 86;
    private static final int TEXT_X = 50, LINE = 11;

    public VaultScreen(VaultMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 200;
        imageHeight = 128;
    }

    public static String number(long value) {
        return "%,d".formatted(value);
    }

    /** Full while the walls are open and nobody can say how much there would be room for. */
    private float share() {
        return menu.stored() == 0 ? 0 : menu.capacity() == 0 ? 1 : (float) Math.min(1, (double) menu.stored() / menu.capacity());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        int x = leftPos + GAUGE_X, y = topPos + GAUGE_Y;
        if (menu.battery) GuiParts.energyBar(g, x, y, GAUGE_WIDTH, GAUGE_HEIGHT, share());
        else GuiParts.tank(g, x, y, GAUGE_WIDTH, GAUGE_HEIGHT, menu.fluid(), (int) Math.max(1, menu.capacity() == 0 ? menu.stored() : menu.capacity()));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiParts.TEXT, false);
        String unit = menu.battery ? "aether" : "fluid";
        List<Component> lines = new ArrayList<>();
        FluidStack fluid = menu.fluid();
        if (!menu.battery) lines.add(fluid.isEmpty() ? line("empty") : fluid.getHoverName());
        lines.add(line(unit, number(menu.stored())));
        if (menu.capacity() > 0) {
            lines.add(line("room", line(unit, number(menu.capacity()))));
            lines.add(line("size", menu.width(), menu.height(), menu.depth()));
            lines.add(line("in", number(menu.in())));
            lines.add(line("out", number(menu.out())));
            lines.add(line(menu.battery ? "terminals" : "valves", menu.ports()));
        }
        int y = GAUGE_Y;
        for (Component line : lines) {
            g.drawString(font, font.plainSubstrByWidth(line.getString(), imageWidth - TEXT_X - 6), TEXT_X, y, GuiParts.TEXT, false);
            y += LINE;
        }
        // A tank that works says enough with its numbers.
        if (menu.status().good()) return;
        y = menu.capacity() > 0 ? GAUGE_Y + GAUGE_HEIGHT + 6 : y + 4;
        int x = menu.capacity() > 0 ? GAUGE_X : TEXT_X;
        for (var line : font.split(menu.status().text(), imageWidth - x - 8)) {
            g.drawString(font, line, x, y, GuiParts.WARNING, false);
            y += LINE - 1;
        }
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("gui.aetherworks.vault." + key, args);
    }

    private boolean onGauge(double mouseX, double mouseY) {
        return isHovering(GAUGE_X, GAUGE_Y, GAUGE_WIDTH, GAUGE_HEIGHT, mouseX, mouseY);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (!onGauge(mouseX, mouseY)) return;
        List<Component> lines = new ArrayList<>();
        FluidStack fluid = menu.fluid();
        lines.add(menu.battery ? Component.translatable("gui.aetherworks.aether") : fluid.isEmpty() ? line("empty") : fluid.getHoverName());
        if (menu.capacity() > 0) lines.add(Component.literal("%.1f%%".formatted(100.0 * menu.stored() / menu.capacity())).withStyle(ChatFormatting.GRAY));
        if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && hasShiftDown() && onGauge(mouseX, mouseY) && !menu.fluid().isEmpty()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
