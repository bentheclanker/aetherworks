package com.aetherworks.client.chamber;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.Mishap;
import com.aetherworks.chamber.NodeChamberBlockEntity.Cost;
import com.aetherworks.chamber.NodeChamberMenu;
import com.aetherworks.chamber.Operation;
import com.aetherworks.chamber.Order;
import com.aetherworks.chamber.Status;
import com.aetherworks.client.GuiParts;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

import static com.aetherworks.chamber.NodeChamberBlockEntity.*;

/**
 * What the chamber uses on the left, then the operations with what there is to choose for them, the jars and reagents, and
 * the result. Below, what the node will become, how likely it is to go wrong, and what that would do.
 */
public class ChamberScreen extends AbstractContainerScreen<NodeChamberMenu> {
    private static final int GAUGE_Y = 17, GAUGE_HEIGHT = 56, TANK_WIDTH = 14, ENERGY_X = 8, ENERGY_WIDTH = 12;
    private static final int[] TANK_X = {25, 42, 59};
    private static final String[] TANK_NAMES = {"liquid_aether", "stillwater", "radiance"};
    private static final int BUTTON = 16, STEP = 19, BUTTONS_X = 82, OPERATION_Y = 17, CHOICE_Y = 36, ARROW_X = 179;
    private static final int RESULT_Y = 79, RISK_Y = 90, MISHAP_Y = 101, STATUS_Y = 113, START_X = 170, START_Y = 79, START_WIDTH = 52;
    private static final int TAB_X = NodeChamberMenu.WIDTH - 3, TAB_Y = 10, TAB_WIDTH = 31, TAB_HEIGHT = 72;

    public ChamberScreen(NodeChamberMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = NodeChamberMenu.WIDTH;
        imageHeight = NodeChamberMenu.INVENTORY_Y + 83;
        inventoryLabelX = NodeChamberMenu.INVENTORY_X;
        inventoryLabelY = NodeChamberMenu.INVENTORY_Y - 11;
    }

    /** The arrow, for recipe viewers. */
    public static Rect2i arrow() {
        return new Rect2i(ARROW_X, NodeChamberMenu.SLOTS_Y, GuiParts.ARROW_WIDTH, GuiParts.ARROW_HEIGHT);
    }

    /** The part that sticks out, so that recipe viewers keep clear of it. */
    public Rect2i tabArea() {
        return new Rect2i(leftPos + imageWidth, topPos + TAB_Y, TAB_WIDTH - 3, TAB_HEIGHT);
    }

    // ---- Where things are ----

    private int tankAt(double mouseX, double mouseY) {
        for (int i = 0; i < TANK_X.length; i++) if (isHovering(TANK_X[i], GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    /** The button of a row under the mouse, or -1. */
    private int buttonAt(int y, int count, double mouseX, double mouseY) {
        for (int i = 0; i < count; i++) if (isHovering(BUTTONS_X + i * STEP, y, BUTTON, BUTTON, mouseX, mouseY)) return i;
        return -1;
    }

    private int operationAt(double mouseX, double mouseY) {
        return buttonAt(OPERATION_Y, Operation.values().length, mouseX, mouseY);
    }

    /** Only two operations have something to choose. */
    private int choices() {
        return switch (menu.order().operation()) {
            case RESHAPE -> NodeType.values().length;
            case SHIFT -> Essence.values().length;
            default -> 0;
        };
    }

    private boolean overStart(double mouseX, double mouseY) {
        return isHovering(START_X, START_Y, START_WIDTH, BUTTON, mouseX, mouseY);
    }

    /** The result, as a jar. Empty if there is none to foresee. */
    private ItemStack preview() {
        NodeContents node = menu.preview();
        return node == null ? ItemStack.EMPTY : NodeJarItem.filled(node);
    }

    /** The reagents that are not there yet, each with what is needed of it. */
    private List<ItemStack> missing() {
        List<ItemStack> missing = new ArrayList<>();
        if (!menu.running()) for (ItemStack reagent : menu.order().reagents(menu.node(SECOND))) {
            int held = 0;
            for (int i = REAGENTS; i < RESULT; i++) if (menu.slots.get(i).getItem().is(reagent.getItem())) held += menu.slots.get(i).getItem().getCount();
            if (held < reagent.getCount()) missing.add(reagent);
        }
        return missing;
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos + TAB_X, topPos + TAB_Y, TAB_WIDTH, TAB_HEIGHT);
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        ghosts(g);
        essence(g);
        GuiParts.energyBar(g, leftPos + ENERGY_X, topPos + GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, menu.energy() / (float) ENERGY);
        for (int i = 0; i < TANK_X.length; i++)
            GuiParts.tank(g, leftPos + TANK_X[i], topPos + GAUGE_Y, TANK_WIDTH, GAUGE_HEIGHT, menu.fluid(i), menu.chamber.tanks().get(i).getCapacity());

        Order order = menu.order();
        for (Operation operation : Operation.values()) {
            int i = operation.ordinal();
            button(g, BUTTONS_X + i * STEP, OPERATION_Y, BUTTON, operationAt(mouseX, mouseY) == i, order.operation() == operation);
            icon(g, operation.id, BUTTONS_X + i * STEP, OPERATION_Y);
        }
        int choices = choices(), hovered = buttonAt(CHOICE_Y, choices, mouseX, mouseY);
        for (int i = 0; i < choices; i++) {
            boolean type = order.operation() == Operation.RESHAPE;
            button(g, BUTTONS_X + i * STEP, CHOICE_Y, BUTTON, hovered == i, (type ? order.type().ordinal() : order.essence().ordinal()) == i);
            if (type) icon(g, "type_" + NodeType.values()[i].id, BUTTONS_X + i * STEP, CHOICE_Y);
            else g.renderItem(new ItemStack(Order.mote(Essence.values()[i])), leftPos + BUTTONS_X + i * STEP, topPos + CHOICE_Y);
        }
        GuiParts.arrow(g, leftPos + ARROW_X, topPos + NodeChamberMenu.SLOTS_Y, menu.progress());
        if (menu.status() == Status.NOT_FORMED) GuiParts.cross(g, leftPos + ARROW_X + 6, topPos + NodeChamberMenu.SLOTS_Y + 3);
        button(g, START_X, START_Y, START_WIDTH, overStart(mouseX, mouseY), menu.running());
    }

    /** Faint pictures of the reagents that are needed and of the jar that will come out. */
    private void ghosts(GuiGraphics g) {
        List<ItemStack> missing = missing();
        int next = 0;
        for (int i = REAGENTS; i < RESULT && next < missing.size(); i++) if (!menu.slots.get(i).hasItem()) ghost(g, menu.slots.get(i), missing.get(next++));
        if (!menu.slots.get(RESULT).hasItem()) ghost(g, menu.slots.get(RESULT), preview());
    }

    private void ghost(GuiGraphics g, Slot slot, ItemStack stack) {
        if (stack.isEmpty()) return;
        int x = leftPos + slot.x, y = topPos + slot.y;
        g.renderItem(stack, x, y);
        // Over the item, which is drawn at a depth of 150.
        g.pose().pushPose();
        g.pose().translate(0, 0, 180);
        g.fill(x, y, x + 16, y + 16, 0xA08B8B8B);
        g.pose().popPose();
        if (stack.getCount() > 1) g.renderItemDecorations(font, stack, x, y);
    }

    private void icon(GuiGraphics g, String name, int x, int y) {
        g.blit(Aetherworks.id("textures/gui/chamber/" + name + ".png"), leftPos + x, topPos + y, 0, 0, BUTTON, BUTTON, BUTTON, BUTTON);
    }

    /** Raised, or pressed in while it is on. The corner is that of its face, inside the window. */
    private void button(GuiGraphics g, int left, int top, int width, boolean hovered, boolean on) {
        int x = leftPos + left, y = topPos + top;
        g.fill(x - 1, y - 1, x + width + 1, y + BUTTON + 1, hovered ? 0xFFFFFFFF : 0xFF000000);
        g.fill(x, y, x + width, y + BUTTON, on ? 0xFF555555 : 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + width, y + BUTTON, on ? 0xFFFFFFFF : 0xFF555555);
        g.fill(x + 1, y + 1, x + width - 1, y + BUTTON - 1, on ? 0xFFA9BDB9 : 0xFFC6C6C6);
    }

    /** As in the screen of a machine: the colours of the essences that fit, and a line for how much of a shard is left. */
    private void essence(GuiGraphics g) {
        Slot slot = menu.slots.get(menu.chamber.essenceSlot());
        int x = leftPos + slot.x, y = topPos + slot.y;
        if (!slot.hasItem()) {
            List<EssenceBonus> bonuses = menu.chamber.plant.bonuses;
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
        NodeContents result = menu.preview();
        if (result != null) {
            line(g, say(result.degraded() ? "becomes_degraded" : "becomes", Component.translatable(result.type().translationKey()), count(result.capacity())), RESULT_Y, START_X - 12, GuiParts.TEXT);
            double risk = menu.cost().risk();
            line(g, risk > 0 ? say("risk", MachineFigures.decimal(risk)) : say("no_risk"), RISK_Y, START_X - 12, risk >= 20 ? GuiParts.WARNING : GuiParts.TEXT);
            if (risk > 0) line(g, say("mishaps", Mishap.DEGRADED.share, Mishap.VOLATILE.share, Mishap.TAINTED.share), MISHAP_Y, imageWidth - 16, 0xFF6B6B6B);
        }
        Status status = menu.status();
        line(g, status.text(), STATUS_Y, imageWidth - 16, status.isTrouble() ? GuiParts.WARNING : GuiParts.TEXT);
        Component start = say(menu.running() ? "stop" : "start");
        g.drawString(font, start, START_X + (START_WIDTH - font.width(start)) / 2, START_Y + 4, menu.running() || status == Status.READY ? GuiParts.TEXT : 0xFF8B8B8B, false);
    }

    private void line(GuiGraphics g, Component text, int y, int width, int color) {
        g.drawString(font, font.plainSubstrByWidth(text.getString(), width), 8, y, color, false);
    }

    private static MutableComponent say(String key, Object... args) {
        return Component.translatable("gui.aetherworks.chamber." + key, args);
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
        Order order = menu.order();
        int tank = tankAt(mouseX, mouseY), operation = operationAt(mouseX, mouseY), choice = buttonAt(CHOICE_Y, choices(), mouseX, mouseY);
        if (tank >= 0) {
            FluidStack fluid = menu.fluid(tank);
            lines.add(fluid.isEmpty() ? say("tank." + TANK_NAMES[tank]) : fluid.getHoverName());
            lines.add(grey(Component.translatable("gui.aetherworks.millibuckets", count(fluid.getAmount()), count(menu.chamber.tanks().get(tank).getCapacity()))));
            if (!fluid.isEmpty()) lines.add(Component.translatable("gui.aetherworks.empty_tank").withStyle(ChatFormatting.DARK_GRAY));
        } else if (isHovering(ENERGY_X, GAUGE_Y, ENERGY_WIDTH, GAUGE_HEIGHT, mouseX, mouseY)) {
            lines.add(Component.translatable("gui.aetherworks.aether"));
            lines.add(grey(Component.translatable("gui.aetherworks.amount", count(menu.energy()), count(ENERGY))));
        } else if (operation >= 0) {
            lines.add(Operation.values()[operation].text());
            lines.add(grey(Operation.values()[operation].hint()));
        } else if (choice >= 0) {
            if (order.operation() == Operation.RESHAPE) lines.add(NodeType.values()[choice].label());
            else lines.add(Component.translatable("essence.aetherworks." + Essence.values()[choice].id).withColor(Essence.values()[choice].color));
        } else if (overStart(mouseX, mouseY)) {
            if (menu.running()) {
                lines.add(say("stop"));
                lines.add(say("stop.hint").withStyle(ChatFormatting.RED));
            } else cost(lines, order);
        } else if (menu.preview() != null && isHovering(8, RISK_Y, imageWidth - 16, MISHAP_Y + 9 - RISK_Y, mouseX, mouseY)) {
            lines.add(say("risk.hint"));
            for (Mishap mishap : Mishap.values()) lines.add(grey(mishap.text()));
            lines.add(grey(menu.corruption() > 0 ? say("risk.always", MachineFigures.decimal(menu.corruption())) : say("risk.never")));
        } else if (menu.running() && isHovering(ARROW_X, NodeChamberMenu.SLOTS_Y, GuiParts.ARROW_WIDTH, GuiParts.ARROW_HEIGHT, mouseX, mouseY))
            lines.add(say("progress", (int) (menu.progress() * 100), MachineFigures.decimal(menu.ticksLeft() / 20.0)));
        else if (hoveredSlot != null && !hoveredSlot.hasItem()) slot(lines, hoveredSlot.index);
        return lines;
    }

    private void slot(List<Component> lines, int index) {
        if (index == menu.chamber.essenceSlot()) essenceTooltip(lines);
        else if (index >= menu.chamber.firstUpgrade() && index < menu.chamber.essenceSlot()) {
            lines.add(Component.translatable("gui.aetherworks.upgrade_slot"));
            lines.add(grey(say("upgrades")));
        } else if (index < REAGENTS) {
            lines.add(say(index == FIRST ? "slot.first" : "slot.second"));
            lines.add(grey(say(index == FIRST ? "slot.first.hint" : "slot.second.hint")));
        } else if (index < RESULT) {
            lines.add(say("slot.reagent"));
            for (ItemStack reagent : menu.order().reagents(menu.node(SECOND))) lines.add(grey(say("item", reagent.getCount(), reagent.getHoverName())));
        } else if (index == RESULT) {
            ItemStack made = preview();
            if (made.isEmpty()) lines.add(say("slot.result"));
            else lines.addAll(getTooltipFromContainerItem(made));
        }
    }

    /** What the order takes, all in all. */
    private void cost(List<Component> lines, Order order) {
        Cost cost = menu.cost();
        lines.add(order.operation().text());
        lines.add(grey(say("cost.time", MachineFigures.decimal(cost.time() / 20.0))));
        lines.add(grey(say("cost.aether", "%,d".formatted((long) cost.time() * cost.energy()), count(cost.energy()))));
        lines.add(grey(say("cost.fluid", count(cost.liquidAether()), Component.translatable("gui.aetherworks.chamber.fluid.liquid_aether"))));
        lines.add(grey(say("cost.fluid", count(cost.stillwater()), Component.translatable("gui.aetherworks.chamber.fluid.stillwater"))));
        if (cost.radiance() > 0) lines.add(grey(say("cost.fluid", count(cost.radiance()), Component.translatable("gui.aetherworks.chamber.fluid.radiance"))));
        for (ItemStack reagent : order.reagents(menu.node(SECOND))) lines.add(grey(say("item", reagent.getCount(), reagent.getHoverName())));
    }

    private void essenceTooltip(List<Component> lines) {
        lines.add(Component.translatable("gui.aetherworks.essence"));
        Essence active = menu.essence();
        for (EssenceBonus bonus : menu.chamber.plant.bonuses) {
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

    private boolean press(int button) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int tank = tankAt(mouseX, mouseY), operation = operationAt(mouseX, mouseY), choice = buttonAt(CHOICE_Y, choices(), mouseX, mouseY);
            if (tank >= 0 && hasShiftDown() && !menu.fluid(tank).isEmpty()) return press(NodeChamberMenu.EMPTY + tank);
            if (operation >= 0 && !menu.running()) return press(NodeChamberMenu.OPERATIONS + operation);
            if (choice >= 0 && !menu.running()) return press((menu.order().operation() == Operation.RESHAPE ? NodeChamberMenu.TYPES : NodeChamberMenu.ESSENCES) + choice);
            // Stopping costs what was used up, so it takes Shift as well.
            if (overStart(mouseX, mouseY) && (menu.running() ? hasShiftDown() : menu.status() == Status.READY)) return press(menu.running() ? NodeChamberMenu.STOP : NodeChamberMenu.START);
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The tab sticks out of the window, but clicks on it must not throw the held item away. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && !isHovering(TAB_X, TAB_Y, TAB_WIDTH, TAB_HEIGHT, mouseX, mouseY);
    }
}
