package com.aetherworks.client.reactor;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.GuiParts;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.reactor.ReactorMenu;
import com.aetherworks.reactor.ReactorModel;
import com.aetherworks.reactor.ReactorStatus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

import static com.aetherworks.reactor.ReactorBlockEntity.*;

/** Supplies on the left, the heat beside them, then fuel, spent aetherium and plasma. Below, two sliders, the switches and a large button to shut down. */
public class ReactorScreen extends AbstractContainerScreen<ReactorMenu> {
    private static final int GAUGE_Y = 17, GAUGE_HEIGHT = 56, TANK_WIDTH = 14, ENERGY_X = 8, HEAT_X = 78, BAR_WIDTH = 12;
    private static final int[] TANK_X = {24, 41, 58, 218};
    private static final String[] TANK_NAMES = {"water", "winterbreath", "deuterium", "plasma"};
    /** One pixel for each percent of the rods. */
    private static final int SLIDER_X = 50, SLIDER_WIDTH = ReactorModel.MAX_ROD, SLIDER_HEIGHT = 8, ROD_Y = 82, TARGET_Y = 97;
    private static final int BUTTON = 16, BUTTON_Y = 111, STOP_X = 172, STOP_WIDTH = 60;
    private static final int[] BUTTON_X = {8, 27, 46};
    private static final String[] SWITCHES = {"auto", "throttle", "boost"};
    private static final int TEXT_X = 68, STATUS_Y = 111, FLOW_Y = 121, RED = 0xFFB02A1E;

    /** Which slider the mouse holds: 0 for the rods, 1 for the heat to hold, or -1. What it shows is sent when it is let go. */
    private int held = -1, wanted;

    public ReactorScreen(ReactorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = ReactorMenu.WIDTH;
        imageHeight = ReactorMenu.INVENTORY_Y + 83;
        inventoryLabelX = ReactorMenu.INVENTORY_X;
        inventoryLabelY = ReactorMenu.INVENTORY_Y - 11;
    }

    // ---- Where things are ----

    private int tankAt(double mouseX, double mouseY) {
        for (int i = 0; i < TANK_X.length; i++) if (isHovering(TANK_X[i], GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    private int switchAt(double mouseX, double mouseY) {
        for (int i = 0; i < BUTTON_X.length; i++) if (isHovering(BUTTON_X[i], BUTTON_Y, BUTTON, BUTTON, mouseX, mouseY)) return i;
        return -1;
    }

    private int sliderAt(double mouseX, double mouseY) {
        return isHovering(SLIDER_X - 2, ROD_Y - 1, SLIDER_WIDTH + 5, SLIDER_HEIGHT + 2, mouseX, mouseY) ? 0
                : isHovering(SLIDER_X - 2, TARGET_Y - 1, SLIDER_WIDTH + 5, SLIDER_HEIGHT + 2, mouseX, mouseY) ? 1 : -1;
    }

    private boolean overStop(double mouseX, double mouseY) {
        return isHovering(STOP_X, BUTTON_Y, STOP_WIDTH, BUTTON, mouseX, mouseY);
    }

    private boolean isOn(int button) {
        return button == 0 ? menu.autoShutdown() : button == 1 ? menu.throttleWhenFull() : menu.boost();
    }

    /** What the rods may be set to now. */
    private int most() {
        return menu.autoShutdown() ? ReactorModel.SAFE_ROD : ReactorModel.MAX_ROD;
    }

    private int rods() {
        return held == 0 ? wanted : menu.setting();
    }

    private int target() {
        return held == 1 ? wanted : menu.target();
    }

    private int valueAt(int slider, double mouseX) {
        double share = Math.clamp((mouseX - leftPos - SLIDER_X) / SLIDER_WIDTH, 0, 1);
        return slider == 0 ? Math.min(most(), (int) Math.round(share * ReactorModel.MAX_ROD))
                : (int) Math.round(share * ReactorModel.MAX_TARGET / ReactorMenu.TARGET_STEP) * ReactorMenu.TARGET_STEP;
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        GuiParts.energyBar(g, leftPos + ENERGY_X, topPos + GAUGE_Y, BAR_WIDTH, GAUGE_HEIGHT, menu.energy() / (float) ENERGY);
        for (int i = 0; i < TANK_X.length; i++)
            GuiParts.tank(g, leftPos + TANK_X[i], topPos + GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, menu.fluid(i), menu.reactor.tanks().get(i).getCapacity());
        heat(g);

        int slider = held >= 0 ? held : sliderAt(mouseX, mouseY);
        slider(g, ROD_Y, rods(), ReactorModel.MAX_ROD, menu.rod(), 0xFF2E9C92, slider == 0);
        // What lies beyond needs the automatic shutdown to be off.
        int limit = leftPos + SLIDER_X + ReactorModel.SAFE_ROD;
        g.fill(limit + 1, topPos + ROD_Y, leftPos + SLIDER_X + SLIDER_WIDTH, topPos + ROD_Y + SLIDER_HEIGHT, menu.autoShutdown() ? 0xA0505050 : 0x60E0402C);
        g.fill(limit, topPos + ROD_Y, limit + 1, topPos + ROD_Y + SLIDER_HEIGHT, 0xFFE0402C);
        slider(g, TARGET_Y, target(), ReactorModel.MAX_TARGET, target(), 0xFF3F74B8, slider == 1);

        int hovered = switchAt(mouseX, mouseY);
        for (int i = 0; i < BUTTON_X.length; i++) {
            button(g, BUTTON_X[i], BUTTON, hovered == i, isOn(i), i == 0 && !isOn(0) ? 0xFFE58A7E : isOn(i) ? 0xFFA9BDB9 : 0xFFC6C6C6);
            g.blit(Aetherworks.id("textures/gui/reactor/" + SWITCHES[i] + ".png"), leftPos + BUTTON_X[i], topPos + BUTTON_Y, 0, 0, BUTTON, BUTTON, BUTTON, BUTTON);
        }
        boolean off = menu.setting() == 0;
        button(g, STOP_X, STOP_WIDTH, overStop(mouseX, mouseY), off, off ? 0xFFB9B9B9 : 0xFFD86A5C);
    }

    /** Fills from the bottom in the colour of its stage, with a line where each stage begins and one for the heat to hold. */
    private void heat(GuiGraphics g) {
        int x = leftPos + HEAT_X, y = topPos + GAUGE_Y;
        ReactorClient.well(g, x, y, BAR_WIDTH, GAUGE_HEIGHT);
        g.fill(x, level(menu.heat()), x + BAR_WIDTH, y + GAUGE_HEIGHT, ReactorClient.heatColor(menu.heat()));
        for (double stage : new double[]{ReactorModel.WARM, ReactorModel.ALARM, ReactorModel.CRITICAL}) g.fill(x, level(stage), x + 5, level(stage) + 1, ReactorClient.heatColor(stage));
        g.fill(x + 6, level(target()), x + BAR_WIDTH, level(target()) + 1, 0xFF9CC4FF);
    }

    private int level(double heat) {
        return topPos + GAUGE_Y + GAUGE_HEIGHT - (int) Math.round(GAUGE_HEIGHT * Math.min(1, heat / ReactorModel.MAX_HEAT));
    }

    /** Filled as far as things are, with a handle where they should be. */
    private void slider(GuiGraphics g, int top, int value, int most, int now, int color, boolean hovered) {
        int x = leftPos + SLIDER_X, y = topPos + top, at = x + SLIDER_WIDTH * value / most;
        ReactorClient.well(g, x, y, SLIDER_WIDTH, SLIDER_HEIGHT);
        g.fill(x, y, x + SLIDER_WIDTH * Math.min(now, most) / most, y + SLIDER_HEIGHT, color);
        g.fill(at - 2, y - 2, at + 3, y + SLIDER_HEIGHT + 2, hovered ? 0xFFFFFFFF : 0xFF000000);
        g.fill(at - 1, y - 1, at + 2, y + SLIDER_HEIGHT + 1, 0xFFD8D8D8);
    }

    /** Raised, or pressed in while it is on. */
    private void button(GuiGraphics g, int left, int width, boolean hovered, boolean on, int face) {
        int x = leftPos + left, y = topPos + BUTTON_Y;
        g.fill(x - 1, y - 1, x + width + 1, y + BUTTON + 1, hovered ? 0xFFFFFFFF : 0xFF000000);
        g.fill(x, y, x + width, y + BUTTON, on ? 0xFF555555 : 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + width, y + BUTTON, on ? 0xFFFFFFFF : 0xFF555555);
        g.fill(x + 1, y + 1, x + width - 1, y + BUTTON - 1, face);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        label(g, say("rods"), ROD_Y);
        label(g, say("target"), TARGET_Y);
        g.drawString(font, rods() + "%", SLIDER_X + SLIDER_WIDTH + 6, ROD_Y, rods() > ReactorModel.SAFE_ROD ? RED : GuiParts.TEXT, false);
        g.drawString(font, count(target()), SLIDER_X + SLIDER_WIDTH + 6, TARGET_Y, GuiParts.TEXT, false);
        ReactorStatus status = menu.status();
        int width = STOP_X - TEXT_X - 4;
        Component text = status == ReactorStatus.MELTDOWN ? say("meltdown", (menu.countdown() + 19) / 20) : status.text();
        g.drawString(font, font.plainSubstrByWidth(text.getString(), width), TEXT_X, STATUS_Y, status.isTrouble() ? GuiParts.WARNING : GuiParts.TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(say("flow", count(menu.power())).getString(), width), TEXT_X, FLOW_Y, GuiParts.TEXT, false);
        // Never out of sight while it is off.
        if (!menu.autoShutdown()) g.drawString(font, font.plainSubstrByWidth(say("auto_off").getString(), imageWidth - 16), 8, 131, RED, false);
        Component stop = say("stop");
        g.drawString(font, stop, STOP_X + (STOP_WIDTH - font.width(stop)) / 2, BUTTON_Y + 4, menu.setting() == 0 ? 0xFF6B6B6B : 0xFFFFFFFF, false);
    }

    private void label(GuiGraphics g, Component text, int y) {
        g.drawString(font, font.plainSubstrByWidth(text.getString(), SLIDER_X - 11), 8, y, GuiParts.TEXT, false);
    }

    private static MutableComponent say(String key, Object... args) {
        return Component.translatable("gui.aetherworks.reactor." + key, args);
    }

    private static Component grey(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }

    private static String count(int value) {
        return "%,d".formatted(value);
    }

    // ---- Tooltips ----

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        List<Component> lines = held >= 0 ? List.of() : tooltip(mouseX, mouseY);
        if (lines.isEmpty() || !menu.getCarried().isEmpty()) return;
        int room = Math.max(120, width - mouseX - 24);
        g.renderTooltip(font, lines.stream().flatMap(line -> font.split(line, room).stream()).toList(), mouseX, mouseY);
    }

    private List<Component> tooltip(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        int tank = tankAt(mouseX, mouseY), button = switchAt(mouseX, mouseY), slider = sliderAt(mouseX, mouseY);
        if (tank >= 0) {
            FluidStack fluid = menu.fluid(tank);
            lines.add(say("tank." + TANK_NAMES[tank]));
            lines.add(grey(Component.translatable("gui.aetherworks.millibuckets", count(fluid.getAmount()), count(menu.reactor.tanks().get(tank).getCapacity()))));
            lines.add(grey(say("tank." + TANK_NAMES[tank] + ".hint")));
            if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ENERGY_X, GAUGE_Y, BAR_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.aetherworks.aether"));
            lines.add(grey(Component.translatable("gui.aetherworks.amount", count(menu.energy()), count(ENERGY))));
        } else if (isHovering(HEAT_X, GAUGE_Y, BAR_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(say("heat", count(menu.heat()), count((int) ReactorModel.MAX_HEAT)));
            lines.add(grey(say("heat.gain", MachineFigures.decimal(menu.gain()))));
            lines.add(grey(say("heat.loss", MachineFigures.decimal(menu.cooling()))));
            lines.add(grey(say("heat.stages", count((int) ReactorModel.WARM), count((int) ReactorModel.ALARM), count((int) ReactorModel.CRITICAL))));
        } else if (slider == 0) {
            lines.add(say("rods.now", menu.rod()));
            lines.add(grey(say("rods.hint")));
            if (menu.autoShutdown()) lines.add(grey(say("rods.limit", ReactorModel.SAFE_ROD)));
            if (menu.remote()) lines.add(say("rods.remote").withStyle(ChatFormatting.YELLOW));
        } else if (slider == 1) {
            lines.add(say("target"));
            lines.add(grey(say("target.hint")));
        } else if (button >= 0) {
            lines.add(say(SWITCHES[button], Component.translatable(isOn(button) ? "options.on" : "options.off")));
            lines.add(grey(say(SWITCHES[button] + ".hint")));
            if (button == 0) lines.add(isOn(0) ? say("auto.warning").withStyle(ChatFormatting.RED) : say("auto.off_now").withStyle(ChatFormatting.RED));
        } else if (overStop(mouseX, mouseY)) {
            lines.add(say("stop"));
            lines.add(grey(say("stop.hint")));
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < OWN_SLOTS) {
            boolean fuel = hoveredSlot.index < SPENT;
            lines.add(say(fuel ? "slot.cell" : "slot.spent"));
            lines.add(grey(fuel ? say("slot.cell.hint", menu.workingCells()) : say("slot.spent.hint")));
        }
        return lines;
    }

    // ---- Clicks ----

    private boolean press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int tank = tankAt(mouseX, mouseY), pressed = switchAt(mouseX, mouseY), slider = sliderAt(mouseX, mouseY);
            if (tank >= 0 && hasShiftDown() && !menu.fluid(tank).isEmpty()) return press(ReactorMenu.EMPTY + tank);
            // Without it a reactor can melt down, so switching it off takes Shift as well.
            if (pressed == 0 && menu.autoShutdown() && !hasShiftDown()) return true;
            if (pressed >= 0) return press(ReactorMenu.AUTO + pressed);
            if (overStop(mouseX, mouseY)) return press(ReactorMenu.RODS);
            if (slider >= 0) {
                held = slider;
                wanted = valueAt(slider, mouseX);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (held < 0) return super.mouseDragged(mouseX, mouseY, button, dx, dy);
        wanted = valueAt(held, mouseX);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (held < 0) return super.mouseReleased(mouseX, mouseY, button);
        send(held, wanted);
        held = -1;
        return true;
    }

    /** One percent or one step at a time. */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int slider = sliderAt(mouseX, mouseY), way = (int) Math.signum(scrollY);
        if (slider < 0 || held >= 0 || way == 0) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        send(slider, slider == 0 ? Math.clamp(menu.setting() + way, 0, most()) : Math.clamp(menu.target() + way * ReactorMenu.TARGET_STEP, 0, ReactorModel.MAX_TARGET));
        return true;
    }

    private void send(int slider, int value) {
        press(slider == 0 ? ReactorMenu.RODS + value : ReactorMenu.TARGET + value / ReactorMenu.TARGET_STEP);
    }
}
