package com.aetherworks.client.everwell;

import com.aetherworks.client.GuiParts;
import com.aetherworks.everwell.EverwellBlockEntity;
import com.aetherworks.everwell.EverwellMenu;
import com.aetherworks.fluid.ModFluids;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** The tank on the left, then the numbers and the slider. */
public class EverwellScreen extends AbstractContainerScreen<EverwellMenu> {
    private static final int TANK_X = 9, TANK_Y = 19, TANK_WIDTH = 18, TANK_HEIGHT = 62;
    /** One and a half pixels for each percent. */
    private static final int SLIDER_X = 38, SLIDER_Y = 71, SLIDER_WIDTH = 150, SLIDER_HEIGHT = 10;
    private static final int LINE = 11;

    /** While the mouse holds the slider. What it shows is sent when it is let go. */
    private boolean held;
    private int wanted;

    public EverwellScreen(EverwellMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 200;
        imageHeight = 92;
    }

    private int output() {
        return held ? wanted : menu.output();
    }

    private boolean onSlider(double mouseX, double mouseY) {
        return isHovering(SLIDER_X - 2, SLIDER_Y - 2, SLIDER_WIDTH + 5, SLIDER_HEIGHT + 4, mouseX, mouseY);
    }

    private int valueAt(double mouseX) {
        return (int) Math.round(100 * Math.clamp((mouseX - leftPos - SLIDER_X) / SLIDER_WIDTH, 0, 1));
    }

    private void send(int percent) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, percent);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        FluidStack fluid = menu.fluid() == 0 ? FluidStack.EMPTY : ModFluids.LIQUID_AETHER.stack(menu.fluid());
        GuiParts.tank(g, leftPos + TANK_X, topPos + TANK_Y, TANK_WIDTH, TANK_HEIGHT, fluid, EverwellBlockEntity.FLUID_CAPACITY);
        int x = leftPos + SLIDER_X, y = topPos + SLIDER_Y, at = x + SLIDER_WIDTH * output() / 100;
        g.fill(x - 1, y - 1, x + SLIDER_WIDTH, y + SLIDER_HEIGHT, 0xFF373737);
        g.fill(x, y, x + SLIDER_WIDTH + 1, y + SLIDER_HEIGHT + 1, 0xFFFFFFFF);
        g.fill(x, y, x + SLIDER_WIDTH, y + SLIDER_HEIGHT, 0xFF1B2126);
        g.fillGradient(x, y, at, y + SLIDER_HEIGHT, 0xFFFFE9A8, 0xFFD9A800);
        g.fill(at - 2, y - 2, at + 3, y + SLIDER_HEIGHT + 2, held || onSlider(mouseX, mouseY) ? 0xFFFFFFFF : 0xFF000000);
        g.fill(at - 1, y - 1, at + 2, y + SLIDER_HEIGHT + 1, 0xFFD8D8D8);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiParts.TEXT, false);
        int y = TANK_Y;
        for (Component line : List.of(line("each_side"), line("rate", number((int) ((long) menu.full() * output() / 100)), output()), line("now"), line("given", number(menu.given())))) {
            g.drawString(font, line, SLIDER_X, y, GuiParts.TEXT, false);
            y += LINE;
        }
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("gui.aetherworks.everwell." + key, args);
    }

    private static String number(int value) {
        return "%,d".formatted(value);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (isHovering(TANK_X, TANK_Y, TANK_WIDTH, TANK_HEIGHT, mouseX, mouseY)) g.renderComponentTooltip(font, List.of(ModFluids.LIQUID_AETHER.stack(1).getHoverName(),
                line("fluid", number(menu.fluid()), number(EverwellBlockEntity.FLUID_CAPACITY)).copy().withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        else if (!held && onSlider(mouseX, mouseY)) g.renderTooltip(font, line("slider"), mouseX, mouseY);
    }

    // ---- Slider ----

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || !onSlider(mouseX, mouseY)) return super.mouseClicked(mouseX, mouseY, button);
        held = true;
        wanted = valueAt(mouseX);
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!held) return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        wanted = valueAt(mouseX);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!held || button != 0) return super.mouseReleased(mouseX, mouseY, button);
        held = false;
        send(wanted);
        return true;
    }

    /** One percent for each step of the wheel. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (held || scrollY == 0 || !onSlider(mouseX, mouseY)) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        return step(scrollY > 0 ? 1 : -1);
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (!held && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) return step(key == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
        return super.keyPressed(key, scanCode, modifiers);
    }

    private boolean step(int by) {
        send(Math.clamp(menu.output() + by, 0, 100));
        return true;
    }
}
