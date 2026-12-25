package com.aetherworks.client.belt;

import com.aetherworks.belt.GhostMenu;
import com.aetherworks.belt.GhostSlotPayload;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A window with sample slots and buttons that show their setting. */
public abstract class GhostScreen<T extends GhostMenu> extends AbstractContainerScreen<T> {
    /** What depends on the settings is worked out again every tick. */
    private final List<Runnable> updates = new ArrayList<>();

    GhostScreen(T menu, Inventory inventory, Component title, int inventoryY) {
        super(menu, inventory, title);
        imageHeight = inventoryY + 82;
        inventoryLabelY = inventoryY - 10;
    }

    @Override
    protected void init() {
        super.init();
        updates.clear();
        buttons();
        updates.forEach(Runnable::run);
    }

    abstract void buttons();

    static Component text(String key, Object... args) {
        return Component.translatable("gui.aetherworks.belt." + key, args);
    }

    void button(int x, int y, int width, int id, String hint, Consumer<Button> update) {
        Button button = addRenderableWidget(Button.builder(Component.empty(), b -> {
            if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }).bounds(leftPos + x, topPos + y, width, 14).tooltip(Tooltip.create(text(hint + ".hint"))).build());
        updates.add(() -> update.accept(button));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updates.forEach(Runnable::run);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && hoveredSlot != null && hoveredSlot.index < menu.samples().size() && !hoveredSlot.hasItem())
            g.renderTooltip(font, font.split(text("sample.hint"), 170), mouseX, mouseY);
    }

    // ---- For JEI ----

    /** Where the sample slot is on the screen. */
    public Rect2i sampleArea(int slot) {
        return new Rect2i(leftPos + menu.getSlot(slot).x, topPos + menu.getSlot(slot).y, 16, 16);
    }

    public void setSample(int slot, ItemStack stack) {
        PacketDistributor.sendToServer(new GhostSlotPayload(menu.containerId, slot, stack.copyWithCount(1)));
    }
}
