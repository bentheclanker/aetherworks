package com.aetherworks.client.plant;

import com.aetherworks.client.GuiParts;
import com.aetherworks.client.MachineScreen;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.node.Essence;
import com.aetherworks.plant.Lane;
import com.aetherworks.plant.OrePlantBlockEntity;
import com.aetherworks.plant.OrePlantMenu;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipes;
import com.aetherworks.plant.Stage;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** What goes in on the left, the three lanes with their batches in the middle, sludge and two buttons on the right, and the results below. */
public class OrePlantScreen extends AbstractContainerScreen<OrePlantMenu> {
    private static final int GAUGE_Y = 17, GAUGE_HEIGHT = 60, TANK_WIDTH = 14, ENERGY_X = 8, ENERGY_WIDTH = 12;
    /** Water, two acids, lubricant, sludge. */
    private static final int[] TANK_X = {25, 42, 59, 76, 170};
    private static final String[] TANK_NAMES = {"water", "acid", "acid", "lubricant", "sludge"};
    private static final int HELD_X = 118, ARROW_X = 139, BUTTON_X = 190, STAGE_Y = 17, WAIT_Y = 39, BUTTON = 16, STATUS_Y = 124;
    private static final int TAB_X = OrePlantMenu.WIDTH - 3, TAB_Y = 10, TAB_WIDTH = 31, TAB_HEIGHT = 72;

    public OrePlantScreen(OrePlantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = OrePlantMenu.WIDTH;
        imageHeight = OrePlantMenu.INVENTORY_Y + 83;
        inventoryLabelX = OrePlantMenu.INVENTORY_X;
        inventoryLabelY = OrePlantMenu.INVENTORY_Y - 11;
    }

    private static int laneY(int lane) {
        return OrePlantMenu.LANE_Y + lane * OrePlantMenu.LANE_STEP;
    }

    /** The arrows of the lanes, for recipe viewers. */
    public static List<Rect2i> arrows() {
        return IntStream.range(0, OrePlantBlockEntity.LANES).mapToObj(lane -> new Rect2i(ARROW_X, laneY(lane), GuiParts.ARROW_WIDTH, GuiParts.ARROW_HEIGHT)).toList();
    }

    /** The part that sticks out, so that recipe viewers keep clear of it. */
    public Rect2i tabArea() {
        return new Rect2i(leftPos + imageWidth, topPos + TAB_Y, TAB_WIDTH - 3, TAB_HEIGHT);
    }

    private int capacity(int tank) {
        return menu.plant.tanks().get(tank).getCapacity();
    }

    private int tankAt(double mouseX, double mouseY) {
        for (int i = 0; i < TANK_X.length; i++) if (isHovering(TANK_X[i], GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    private boolean overStage(double mouseX, double mouseY) {
        return isHovering(BUTTON_X, STAGE_Y, BUTTON, BUTTON, mouseX, mouseY);
    }

    private boolean overWait(double mouseX, double mouseY) {
        return isHovering(BUTTON_X, WAIT_Y, BUTTON, BUTTON, mouseX, mouseY);
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos + TAB_X, topPos + TAB_Y, TAB_WIDTH, TAB_HEIGHT);
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        essence(g);
        GuiParts.energyBar(g, leftPos + ENERGY_X, topPos + GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, menu.energy() / (float) menu.plant.energy.capacity);
        for (int i = 0; i < TANK_X.length; i++) GuiParts.tank(g, leftPos + TANK_X[i], topPos + GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, menu.fluid(i), capacity(i));
        for (int lane = 0; lane < OrePlantBlockEntity.LANES; lane++) {
            int y = topPos + laneY(lane);
            ItemStack held = menu.held(lane);
            if (!held.isEmpty()) {
                g.renderItem(held, leftPos + HELD_X, y);
                g.renderItemDecorations(font, held, leftPos + HELD_X, y);
            }
            GuiParts.arrow(g, leftPos + ARROW_X, y, menu.progress(lane));
            if (!menu.formed() || menu.plant.lane(lane).parts() == 0) GuiParts.cross(g, leftPos + ARROW_X + 6, y + 3);
        }

        button(g, leftPos + BUTTON_X, topPos + STAGE_Y, overStage(mouseX, mouseY), false);
        Stage stage = menu.chosenStage();
        if (stage != null) g.renderItem(icon(stage), leftPos + BUTTON_X, topPos + STAGE_Y);
        else for (int i = 0; i < 3; i++) {
            // Three steps upwards.
            int x = leftPos + BUTTON_X + 3 + i * 4;
            g.fill(x, topPos + STAGE_Y + 10 - i * 3, x + 3, topPos + STAGE_Y + 13, 0xFF1F8E86);
        }
        boolean wait = menu.waitsForFull();
        button(g, leftPos + BUTTON_X, topPos + WAIT_Y, overWait(mouseX, mouseY), wait);
        // A stack, full or with one piece.
        for (int i = 0; i < 4; i++) {
            int y = topPos + WAIT_Y + 11 - i * 3;
            g.fill(leftPos + BUTTON_X + 4, y, leftPos + BUTTON_X + 12, y + 2, wait || i == 0 ? 0xFF1F8E86 : 0x50000000);
        }
    }

    private static ItemStack icon(Stage stage) {
        return new ItemStack(switch (stage) {
            case CRUSH -> PlantContent.ORE_DRUM;
            case WASH -> PlantContent.SLURRY_DRUM;
            case LEACH -> PlantContent.LEACHING_RACK;
        });
    }

    /** Raised, or pressed in while it is on. The corner is that of its face. */
    private static void button(GuiGraphics g, int x, int y, boolean hovered, boolean on) {
        g.fill(x - 1, y - 1, x + BUTTON + 1, y + BUTTON + 1, hovered ? 0xFFFFFFFF : 0xFF000000);
        g.fill(x, y, x + BUTTON, y + BUTTON, on ? 0xFF555555 : 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + BUTTON, y + BUTTON, on ? 0xFFFFFFFF : 0xFF555555);
        g.fill(x + 1, y + 1, x + BUTTON - 1, y + BUTTON - 1, on ? 0xFFA9BDB9 : 0xFFC6C6C6);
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
        boolean trouble = !menu.formed();
        Component text = say("status.not_formed");
        if (menu.formed()) {
            // The first lane that needs something, else one that works, else one that waits for more ore.
            int shown = 0;
            for (int lane = OrePlantBlockEntity.LANES - 1; lane >= 0; lane--) if (menu.status(lane) == Lane.Status.NOT_FULL) shown = lane;
            for (int lane = OrePlantBlockEntity.LANES - 1; lane >= 0; lane--) if (menu.status(lane) == Lane.Status.WORKING) shown = lane;
            for (int lane = OrePlantBlockEntity.LANES - 1; lane >= 0; lane--) if (menu.status(lane).isTrouble()) shown = lane;
            Lane.Status status = menu.status(shown);
            trouble = status.isTrouble();
            text = trouble ? say("lane", shown + 1, need(shown)) : status == Lane.Status.NO_DRUM ? Lane.Status.NO_ORE.text() : status.text();
        }
        g.drawString(font, font.plainSubstrByWidth(text.getString(), imageWidth - 16), 8, STATUS_Y, trouble ? GuiParts.WARNING : GuiParts.TEXT, false);
    }

    private static Component say(String key, Object... args) {
        return Component.translatable("gui.aetherworks.ore_plant." + key, args);
    }

    /** The status of a lane. Names the acid if one is missing. */
    private Component need(int lane) {
        Lane.Status status = menu.status(lane);
        if (status != Lane.Status.NO_ACID) return status.text();
        ItemStack ore = menu.held(lane).isEmpty() ? menu.slots.get(lane).getItem() : menu.held(lane);
        var recipe = PlantRecipes.of(menu.plant.getLevel()).find(ore, Stage.LEACH);
        return recipe == null || recipe.value().acid().isEmpty() ? status.text() : say("needs", recipe.value().acid().getHoverName());
    }

    // ---- Tooltips ----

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
            lines.add(fluid.isEmpty() ? say("tank." + TANK_NAMES[tank]) : fluid.getHoverName());
            lines.add(grey(Component.translatable("gui.aetherworks.millibuckets", count(fluid.getAmount()), count(capacity(tank)))));
            if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ENERGY_X, GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.aetherworks.aether"));
            lines.add(grey(Component.translatable("gui.aetherworks.amount", count(menu.energy()), count(menu.plant.energy.capacity))));
        } else if (overStage(mouseX, mouseY)) {
            Stage stage = menu.chosenStage();
            lines.add(stage == null ? say("best") : say("only", stage.text()));
            lines.add(grey(say(stage == null ? "best.hint" : "only.hint")));
            lines.add(say("click").copy().withStyle(ChatFormatting.DARK_GRAY));
        } else if (overWait(mouseX, mouseY)) {
            lines.add(say(menu.waitsForFull() ? "wait_on" : "wait_off"));
            lines.add(grey(say("wait.hint", Lane.PATIENCE / 20)));
            lines.add(say("click").copy().withStyle(ChatFormatting.DARK_GRAY));
        } else if (hoveredSlot != null) {
            if (hoveredSlot.hasItem()) return lines;
            if (hoveredSlot.index == menu.plant.essenceSlot()) essenceTooltip(lines);
            else if (hoveredSlot.index < OrePlantBlockEntity.LANES) laneTooltip(lines, hoveredSlot.index);
            else if (hoveredSlot.index >= menu.plant.firstUpgrade() && hoveredSlot.index < menu.plant.essenceSlot()) {
                lines.add(Component.translatable("gui.aetherworks.upgrade_slot"));
                lines.add(grey(say("upgrades")));
            }
        } else for (int lane = 0; lane < OrePlantBlockEntity.LANES; lane++)
            if (isHovering(HELD_X, laneY(lane), ARROW_X + GuiParts.ARROW_WIDTH - HELD_X, 16, mouseX, mouseY)) {
                laneTooltip(lines, lane);
                if (MachineScreen.arrowShowsRecipes && mouseX >= leftPos + ARROW_X) lines.add(Component.translatable("gui.aetherworks.show_recipes").withStyle(ChatFormatting.DARK_GRAY));
            }
        return lines;
    }

    private void laneTooltip(List<Component> lines, int lane) {
        Lane.Status status = menu.status(lane);
        ItemStack held = menu.held(lane);
        if (!menu.formed()) {
            lines.add(say("status.not_formed").copy().withStyle(ChatFormatting.RED));
            return;
        }
        Component doing = status == Lane.Status.WORKING ? menu.stage(lane).text() : need(lane);
        lines.add(say("lane", lane + 1, status.isTrouble() ? doing.copy().withStyle(ChatFormatting.RED) : doing));
        if (held.isEmpty()) return;
        lines.add(grey(say("batch", held.getCount(), held.getHoverName())));
        lines.add(grey(say("progress", (int) (menu.progress(lane) * 100), "%.1f".formatted(menu.ticksLeft(lane) / 20f))));
    }

    private void essenceTooltip(List<Component> lines) {
        lines.add(Component.translatable("gui.aetherworks.essence"));
        Essence active = menu.essence();
        for (EssenceBonus bonus : menu.plant.plant.bonuses) {
            lines.add(bonus.name().copy().withColor(bonus.essence().color).append(Component.literal(": ").append(bonus.text()).withStyle(ChatFormatting.GRAY)));
            if (bonus.essence() == active) lines.add(Component.translatable("gui.aetherworks.essence.active", jobs(menu.essenceUses())).withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("gui.aetherworks.essence.lasts", jobs(menu.usesPerShard())).withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component jobs(int uses) {
        return Component.translatable("gui.aetherworks.essence.jobs", uses);
    }

    private static Component grey(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }

    private static String count(int value) {
        return "%,d".formatted(value);
    }

    // ---- Clicks ----

    private void press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tank = tankAt(mouseX, mouseY);
        if (button == 0 && hasShiftDown() && tank >= 0 && !menu.fluid(tank).isEmpty()) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, tank);
            return true;
        }
        if (button <= 1 && overStage(mouseX, mouseY)) {
            press(button == 0 ? OrePlantMenu.NEXT_STAGE : OrePlantMenu.PREVIOUS_STAGE);
            return true;
        }
        if (button == 0 && overWait(mouseX, mouseY)) {
            press(OrePlantMenu.WAIT);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The tab sticks out of the window, but clicks on it must not throw the held item away. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && !isHovering(TAB_X, TAB_Y, TAB_WIDTH, TAB_HEIGHT, mouseX, mouseY);
    }
}
