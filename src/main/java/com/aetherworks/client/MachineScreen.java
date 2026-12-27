package com.aetherworks.client;

import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.machine.MachineType;
import com.aetherworks.node.Essence;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** The screen of every machine. What it shows follows from the {@link MachineType}. */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private static final int GAUGE_Y = 17, GAUGE_HEIGHT = 52;
    private static final int ENERGY_X = 8, ENERGY_WIDTH = 12, TANK_WIDTH = 16;
    private static final int[] TANKS_IN = {24, 41}, TANKS_OUT = {134, 152};
    public static final int ARROW_X = 83, ARROW_Y = 35;
    /** Set when a recipe viewer opens a machine's recipes from its progress arrow. */
    public static boolean arrowShowsRecipes;
    private static final int TAB_X = 173, TAB_Y = 10, TAB_HEIGHT = 72;
    private static final int ESSENCE_X = 181, ESSENCE_Y = 59;
    /** Free space right of the input slots, for text. */
    private static final int TEXT_CENTRE = 124, TEXT_WIDTH = 88;

    private final MachineType type;

    public MachineScreen(MachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.type = menu.type;
    }

    /** Wider when the machine has the slots of a higher level. */
    private int tabWidth() {
        return menu.machine.raised() > 0 ? 49 : 31;
    }

    /** Where the tab sticks out of the window. */
    public Rect2i tabArea() {
        return new Rect2i(leftPos + imageWidth, topPos + TAB_Y, TAB_X + tabWidth() - imageWidth, TAB_HEIGHT);
    }

    private int tankX(int tank) {
        return tank < type.tanksIn ? TANKS_IN[tank] : TANKS_OUT[tank - type.tanksIn];
    }

    private int tankAt(double mouseX, double mouseY) {
        for (int i = 0; i < type.tanks(); i++) if (isHovering(tankX(i), GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    /** Taps and purifiers have no job length, so their arrow only shows whether they are running. */
    private boolean hasJobs() {
        return type.kind == MachineType.Kind.RECIPE || burnsFuel();
    }

    /** Their progress runs down instead of up. */
    private boolean burnsFuel() {
        return type.kind == MachineType.Kind.GENERATOR || type.kind == MachineType.Kind.ENGINE;
    }

    private boolean running() {
        return menu.machine.getBlockState().getValue(MachineBlock.LIT);
    }

    private boolean incomplete() {
        return type.isMultiblock() && !menu.formed();
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos + TAB_X, topPos + TAB_Y, tabWidth(), TAB_HEIGHT);
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.isActive()) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        essence(g);
        GuiParts.energyBar(g, leftPos + ENERGY_X, topPos + GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, menu.energy() / (float) menu.machine.energy.capacity);
        for (int i = 0; i < type.tanks(); i++)
            GuiParts.tank(g, leftPos + tankX(i), topPos + GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, menu.fluid(i), menu.machine.tankCapacity());

        int x = leftPos + ARROW_X, y = topPos + ARROW_Y;
        switch (type.kind) {
            case GENERATOR, ENGINE -> GuiParts.flame(g, x, y + 1, menu.progress());
            case RECIPE -> GuiParts.arrow(g, x, y, menu.progress());
            case TAP, PURIFIER -> GuiParts.arrow(g, x, y, running() ? 1 : 0);
            case BATTERY -> {}
        }
        if (incomplete()) GuiParts.cross(g, x + 6, y + 3);
    }

    /** An empty slot shows the colours of the two essences that fit. The line under it shows how much of a shard is left. */
    private void essence(GuiGraphics g) {
        int x = leftPos + ESSENCE_X, y = topPos + ESSENCE_Y;
        if (menu.slots.get(type.essenceSlot()).getItem().isEmpty()) {
            List<EssenceBonus> bonuses = EssenceBonus.of(type);
            for (int i = 0; i < bonuses.size(); i++) GuiParts.gem(g, x + 1 + i * 8, y + 5, 0x90000000 | bonuses.get(i).essence().color);
        }
        Essence active = menu.essence();
        int left = active == null ? 0 : Math.min(16, Math.ceilDiv(16 * menu.essenceUses(), Math.max(1, menu.usesPerShard())));
        g.fill(x, y + 18, x + 16, y + 20, 0xFF373737);
        if (left > 0) g.fill(x, y + 18, x + left, y + 20, 0xFF000000 | active.color);
    }

    private void essenceTooltip(List<Component> lines) {
        lines.add(Component.translatable("gui.aetherworks.essence"));
        Essence active = menu.essence();
        for (EssenceBonus bonus : EssenceBonus.of(type)) {
            lines.add(bonus.name().copy().withColor(bonus.essence().color).append(Component.literal(": ").append(bonus.text()).withStyle(ChatFormatting.GRAY)));
            if (bonus.essence() == active)
                lines.add(Component.translatable("gui.aetherworks.essence.active", EssenceBonus.describe(type, menu.essenceUses())).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("gui.aetherworks.essence.lasts", EssenceBonus.describe(type, menu.usesPerShard())).withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        if (type.kind == MachineType.Kind.BATTERY)
            centred(g, Component.translatable("gui.aetherworks.stored", number(menu.energy()), number(menu.machine.energy.capacity)), 30, GuiParts.TEXT);
        if (incomplete()) centred(g, Component.translatable("gui.aetherworks.incomplete"), 54, GuiParts.WARNING);
    }

    private void centred(GuiGraphics g, Component text, int y, int color) {
        for (FormattedCharSequence line : font.split(text, TEXT_WIDTH)) {
            g.drawString(font, line, TEXT_CENTRE - font.width(line) / 2, y, color, false);
            y += font.lineHeight;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        List<Component> lines = tooltip(mouseX, mouseY);
        if (lines.isEmpty() || !menu.getCarried().isEmpty()) return;
        // Wrapped to fit beside the mouse. A line that is too long would flip to the left and cover the slots.
        int room = Math.max(120, width - mouseX - 24);
        g.renderTooltip(font, lines.stream().flatMap(line -> font.split(line, room).stream()).toList(), mouseX, mouseY);
    }

    private List<Component> tooltip(int mouseX, int mouseY) {
        List<Component> lines = new ArrayList<>();
        int tank = tankAt(mouseX, mouseY);
        if (tank >= 0) {
            FluidStack fluid = menu.fluid(tank);
            lines.add(fluid.isEmpty() ? Component.translatable("gui.aetherworks.empty") : fluid.getHoverName());
            lines.add(Component.translatable("gui.aetherworks.millibuckets", number(fluid.getAmount()), number(menu.machine.tankCapacity())).withStyle(ChatFormatting.GRAY));
            if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ENERGY_X, GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.aetherworks.aether"));
            lines.add(Component.translatable("gui.aetherworks.amount", number(menu.energy()), number(menu.machine.energy.capacity)).withStyle(ChatFormatting.GRAY));
        } else if (type.kind != MachineType.Kind.BATTERY && isHovering(ARROW_X, ARROW_Y, GuiParts.ARROW_WIDTH, GuiParts.ARROW_HEIGHT, mouseX, mouseY)) {
            progressTooltip(lines);
            if (arrowShowsRecipes && type.kind == MachineType.Kind.RECIPE)
                lines.add(Component.translatable("gui.aetherworks.show_recipes").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ESSENCE_X, ESSENCE_Y, 16, 20, mouseX, mouseY) && (hoveredSlot == null || !hoveredSlot.hasItem())) {
            essenceTooltip(lines);
        } else if (hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index >= type.firstUpgrade() && hoveredSlot.index < type.slots() && hoveredSlot.index != type.essenceSlot()) {
            lines.add(Component.translatable("gui.aetherworks.upgrade_slot"));
            lines.add(Component.translatable("gui.aetherworks.upgrade_slot.hint" + (type.kind == MachineType.Kind.TAP ? ".tap" : burnsFuel() ? ".burner" : "")).withStyle(ChatFormatting.GRAY));
            if (menu.machine.raised() < MachineType.MAX_LEVEL) lines.add(Component.translatable("gui.aetherworks.upgrade_slot.more").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private void progressTooltip(List<Component> lines) {
        if (incomplete()) {
            lines.add(Component.translatable("gui.aetherworks.incomplete").withStyle(ChatFormatting.RED));
            lines.add(Component.translatable("gui.aetherworks.incomplete.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        float progress = menu.progress();
        if (!hasJobs() || progress <= 0) {
            lines.add(Component.translatable(running() ? "gui.aetherworks.running" : "gui.aetherworks.idle"));
            return;
        }
        boolean burning = burnsFuel();
        String seconds = "%.1f".formatted(menu.duration() * (burning ? progress : 1 - progress) / 20f);
        lines.add(burning ? Component.translatable("gui.aetherworks.fuel_left", seconds)
                : Component.translatable("gui.aetherworks.progress", Math.round(progress * 100), seconds));
        if (!running()) lines.add(Component.translatable("gui.aetherworks.paused").withStyle(ChatFormatting.GRAY));
    }

    private static String number(int value) {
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

    /** The upgrade tab sticks out of the window, but clicks on it must not throw the held item away. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && !isHovering(TAB_X, TAB_Y, tabWidth(), TAB_HEIGHT, mouseX, mouseY);
    }
}
