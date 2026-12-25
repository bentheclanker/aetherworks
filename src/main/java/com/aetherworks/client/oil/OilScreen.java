package com.aetherworks.client.oil;

import com.aetherworks.client.GuiParts;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.node.Essence;
import com.aetherworks.oil.OilMenu;
import com.aetherworks.oil.OilPlantBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** Window of a plant: aether, tanks, a drawing in the middle, a line that says what it is doing, and the tab with upgrades and essence. */
public abstract class OilScreen<M extends OilMenu<?>> extends AbstractContainerScreen<M> {
    protected static final int GAUGE_Y = 17, GAUGE_HEIGHT = 60, TANK_WIDTH = 16;
    protected static final int DRAWING_X = 68, DRAWING_WIDTH = 28;
    private static final int ENERGY_X = 8, ENERGY_WIDTH = 12, STATUS_Y = 81;
    private static final int TAB_Y = 10, TAB_WIDTH = 31, TAB_HEIGHT = 72;

    /** Where each tank is drawn, by its number. */
    private final int[] tankX;

    protected OilScreen(M menu, Inventory inventory, Component title, int width, int... tankX) {
        super(menu, inventory, title);
        this.tankX = tankX;
        imageWidth = width;
        imageHeight = 186;
        inventoryLabelX = (width - 9 * 18) / 2 + 1;
        inventoryLabelY = OilMenu.INVENTORY_Y - 11;
    }

    /** Draws the middle of the window. The corner given is on the screen. */
    protected abstract void drawing(GuiGraphics g, int x, int y);

    protected abstract void drawingTooltip(List<Component> lines);

    /** What the tank is for, shown while it is empty. */
    protected abstract Component tankName(int tank);

    /** Whether something is wrong with this tank. */
    protected boolean isStuck(int tank) {
        return false;
    }

    private int capacity(int tank) {
        return menu.plant.tanks().get(tank).getCapacity();
    }

    private int tankAt(double mouseX, double mouseY) {
        for (int i = 0; i < tankX.length; i++) if (isHovering(tankX[i], GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    private int tabX() {
        return imageWidth - 3;
    }

    /** The part that sticks out, so that recipe viewers keep clear of it. */
    public Rect2i tabArea() {
        return new Rect2i(leftPos + imageWidth, topPos + TAB_Y, TAB_WIDTH - 3, TAB_HEIGHT);
    }

    public static Rect2i drawingArea() {
        return new Rect2i(DRAWING_X, GAUGE_Y, DRAWING_WIDTH, GAUGE_HEIGHT);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos + tabX(), topPos + TAB_Y, TAB_WIDTH, TAB_HEIGHT);
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        essence(g);
        GuiParts.energyBar(g, leftPos + ENERGY_X, topPos + GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, menu.energy() / (float) menu.plant.energy.capacity);
        for (int i = 0; i < tankX.length; i++) {
            int x = leftPos + tankX[i], y = topPos + GAUGE_Y;
            if (isStuck(i)) g.fill(x - 2, y - 2, x + TANK_WIDTH + 2, y + GAUGE_HEIGHT + 2, GuiParts.WARNING);
            GuiParts.tank(g, x, y, TANK_WIDTH, GAUGE_HEIGHT, menu.fluid(i), capacity(i));
        }
        int x = leftPos + DRAWING_X, y = topPos + GAUGE_Y;
        g.fill(x - 1, y - 1, x + DRAWING_WIDTH, y + GAUGE_HEIGHT, 0xFF373737);
        g.fill(x, y, x + DRAWING_WIDTH + 1, y + GAUGE_HEIGHT + 1, 0xFFFFFFFF);
        g.fill(x, y, x + DRAWING_WIDTH, y + GAUGE_HEIGHT, 0xFF1B2126);
        g.enableScissor(x, y, x + DRAWING_WIDTH, y + GAUGE_HEIGHT);
        drawing(g, x, y);
        g.disableScissor();
    }

    /** As in the screen of a machine: the colours of the essences that fit, and a line for how much of a shard is left. */
    private void essence(GuiGraphics g) {
        Slot slot = menu.slots.get(menu.plant.essenceSlot());
        int x = leftPos + slot.x, y = topPos + slot.y;
        if (!slot.hasItem()) {
            List<EssenceBonus> bonuses = menu.plant.plant.bonuses;
            for (int i = 0; i < bonuses.size(); i++) GuiParts.gem(g, x + 1 + i * 8, y + 5, 0x90000000 | bonuses.get(i).essence().color);
        }
        Essence active = menu.essence();
        int left = active == null ? 0 : Math.min(16, Math.ceilDiv(16 * menu.essenceUses(), Math.max(1, menu.usesPerShard())));
        g.fill(x, y + 18, x + 16, y + 20, 0xFF373737);
        if (left > 0) g.fill(x, y + 18, x + left, y + 20, 0xFF000000 | active.color);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        var status = menu.status();
        String text = font.plainSubstrByWidth(status.text().getString(), imageWidth - 16);
        g.drawString(font, text, 8, STATUS_Y, status.good() ? GuiParts.TEXT : GuiParts.WARNING, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        List<Component> lines = tooltip(mouseX, mouseY);
        if (lines.isEmpty() || !menu.getCarried().isEmpty()) return;
        int room = Math.max(120, width - mouseX - 24);
        g.renderTooltip(font, lines.stream().flatMap(line -> font.split(line, room).stream()).toList(), mouseX, mouseY);
    }

    private List<Component> tooltip(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        int tank = tankAt(mouseX, mouseY);
        if (tank >= 0) {
            FluidStack fluid = menu.fluid(tank);
            lines.add(fluid.isEmpty() ? tankName(tank) : fluid.getHoverName());
            lines.add(Component.translatable("gui.aetherworks.millibuckets", count(fluid.getAmount()), count(capacity(tank))).withStyle(ChatFormatting.GRAY));
            if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ENERGY_X, GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.aetherworks.aether"));
            lines.add(Component.translatable("gui.aetherworks.amount", count(menu.energy()), count(menu.plant.energy.capacity)).withStyle(ChatFormatting.GRAY));
        } else if (isHovering(DRAWING_X, GAUGE_Y, DRAWING_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            drawingTooltip(lines);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem()) {
            if (hoveredSlot.index == menu.plant.essenceSlot()) essenceTooltip(lines);
            else if (hoveredSlot.index >= menu.plant.firstUpgrade() && hoveredSlot.index < menu.plant.essenceSlot()) {
                lines.add(Component.translatable("gui.aetherworks.upgrade_slot"));
                lines.add(Component.translatable("gui.aetherworks.oil.upgrades").withStyle(ChatFormatting.GRAY));
            } else if (hoveredSlot.index < menu.plant.ownSlots) slotTooltip(hoveredSlot.index, lines);
        }
        return lines;
    }

    protected abstract void slotTooltip(int slot, List<Component> lines);

    private void essenceTooltip(List<Component> lines) {
        lines.add(Component.translatable("gui.aetherworks.essence"));
        Essence active = menu.essence();
        for (EssenceBonus bonus : menu.plant.plant.bonuses) {
            lines.add(bonus.name().copy().withColor(bonus.essence().color).append(Component.literal(": ").append(bonus.text()).withStyle(ChatFormatting.GRAY)));
            if (bonus.essence() == active) lines.add(Component.translatable("gui.aetherworks.essence.active", spell(menu.essenceUses())).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("gui.aetherworks.essence.lasts", spell(menu.usesPerShard())).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component spell(int uses) {
        return Component.translatable("gui.aetherworks.essence.seconds", uses * OilPlantBlockEntity.ESSENCE_TICKS / 20);
    }

    protected static String count(int value) {
        return "%,d".formatted(value);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tank = tankAt(mouseX, mouseY);
        if (button == 0 && hasShiftDown() && tank >= 0 && !menu.fluid(tank).isEmpty()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, tank);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The tab sticks out of the window, but clicks on it must not throw the held item away. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && !isHovering(tabX(), TAB_Y, TAB_WIDTH, TAB_HEIGHT, mouseX, mouseY);
    }
}
