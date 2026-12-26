package com.aetherworks.client.archive;

import com.aetherworks.archive.craft.ForemanBlockEntity;
import com.aetherworks.archive.craft.MakerBlockEntity;
import com.aetherworks.archive.craft.MakerMenu;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Blueprints and settings of a Foreman or an Assembler. */
public class CraftScreen extends AbstractContainerScreen<MakerMenu> {
    /** What depends on the settings is worked out again every tick. */
    private final List<Runnable> updates = new ArrayList<>();

    public CraftScreen(MakerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = MakerMenu.INVENTORY_Y + 82;
        inventoryLabelY = MakerMenu.INVENTORY_Y - 10;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.aetherworks.craft." + key, args);
    }

    @Override
    protected void init() {
        super.init();
        updates.clear();
        pair(42, FilterScreen.text("priority.hint").copy().append(" ").append(text("priority.hint")), MakerMenu.LOWER, MakerMenu.HIGHER, b -> b.setMessage(FilterScreen.text("priority", menu.priority())));
        if (menu.foreman) pair(60, text("sets.hint", ForemanBlockEntity.MAX_SETS), ForemanBlockEntity.FEWER, ForemanBlockEntity.MORE, b -> b.setMessage(text("sets", menu.sets())));
        button(8, menu.foreman ? 78 : MakerMenu.UPGRADE_Y + 1, menu.foreman ? 160 : 138, FilterScreen.text("control.hint"), MakerMenu.CONTROL, b -> b.setMessage(menu.control().text()));
        updates.forEach(Runnable::run);
    }

    private void button(int x, int y, int width, Component hint, int id, Consumer<Button> update) {
        Button button = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + y, width, 14).tooltip(Tooltip.create(hint)).build());
        updates.add(() -> update.accept(button));
    }

    /** A number with a button on each side. */
    private void pair(int y, Component hint, int less, int more, Consumer<Button> update) {
        button(8, y, 20, hint, less, b -> b.setMessage(Component.literal("-")));
        button(30, y, 116, hint, less, b -> {
            update.accept(b);
            b.active = false;
        });
        button(148, y, 20, hint, more, b -> b.setMessage(Component.literal("+")));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updates.forEach(Runnable::run);
    }

    /** A blueprint without a recipe has a red line under it. */
    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        for (int i = 0; i < MakerBlockEntity.SLOTS; i++) if (menu.isBroken(i)) {
            Slot slot = menu.slots.get(i);
            g.fill(leftPos + slot.x, topPos + slot.y + 18, leftPos + slot.x + 16, topPos + slot.y + 20, GuiParts.WARNING);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Component line = !menu.isOnline() ? FilterScreen.text("status.offline") : menu.foreman ? text("machines", menu.count()) : text("time", menu.count());
        g.drawString(font, line, 8, menu.foreman ? 95 : 86, menu.isOnline() && (!menu.foreman || menu.count() > 0) ? GuiParts.TEXT : GuiParts.WARNING, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.index < MakerBlockEntity.SLOTS && menu.isBroken(hoveredSlot.index)) lines.add(text("wait.broken").copy().withColor(0xFF7060));
        return lines;
    }
}
