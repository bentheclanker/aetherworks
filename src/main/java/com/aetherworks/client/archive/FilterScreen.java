package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.KeyFilter;
import com.aetherworks.archive.block.FilterMenu;
import com.aetherworks.archive.block.FilterPayload;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

/** A window with a row of nine samples and buttons that show their setting. */
public abstract class FilterScreen<T extends FilterMenu> extends AbstractContainerScreen<T> {
    private final int filterY;
    /** What depends on the settings is worked out again every tick. */
    private final List<Runnable> updates = new ArrayList<>();

    FilterScreen(T menu, Inventory inventory, Component title, int filterY, int inventoryY) {
        super(menu, inventory, title);
        this.filterY = filterY;
        imageHeight = inventoryY + 82;
        inventoryLabelY = inventoryY - 10;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("gui.aetherworks.archive." + key, args);
    }

    // ---- Buttons ----

    @Override
    protected void init() {
        super.init();
        updates.clear();
        buttons();
        updates.forEach(Runnable::run);
    }

    abstract void buttons();

    void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** With an empty hint it has none. */
    void button(int x, int y, int width, String hint, Runnable press, Consumer<Button> update) {
        Button button = addRenderableWidget(Button.builder(Component.empty(), b -> press.run()).bounds(leftPos + x, topPos + y, width, 14)
                .tooltip(hint.isEmpty() ? null : Tooltip.create(text(hint + ".hint"))).build());
        updates.add(() -> update.accept(button));
    }

    /** What the samples mean. */
    void filterButtons(int y) {
        button(8, y, 79, "deny", () -> press(FilterMenu.DENY), b -> b.setMessage(text(menu.filter().deny ? "deny" : "allow")));
        button(89, y, 79, "exact", () -> press(FilterMenu.EXACT), b -> b.setMessage(text(menu.filter().exact ? "exact" : "same")));
    }

    void priorityButtons(int y, int lower, int higher, IntSupplier priority) {
        button(8, y, 20, "priority", () -> press(lower), b -> b.setMessage(Component.literal("-")));
        button(30, y, 116, "priority", () -> {}, b -> {
            b.setMessage(text("priority", priority.getAsInt()));
            b.active = false;
        });
        button(148, y, 20, "priority", () -> press(higher), b -> b.setMessage(Component.literal("+")));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updates.forEach(Runnable::run);
    }

    // ---- Samples ----

    private int sampleX(int slot) {
        return leftPos + 8 + slot * 18;
    }

    /** The sample under the mouse, or -1. */
    private int sampleAt(double x, double y) {
        if (y < topPos + filterY || y >= topPos + filterY + 16) return -1;
        for (int i = 0; i < KeyFilter.SIZE; i++) if (x >= sampleX(i) && x < sampleX(i) + 16) return i;
        return -1;
    }

    /** A click with an empty hand. Clears the sample, unless a screen does something else with it. */
    void clickSample(int slot) {
        press(FilterMenu.ITEM + slot);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int slot = button <= 1 ? sampleAt(x, y) : -1;
        if (slot < 0) return super.mouseClicked(x, y, button);
        if (menu.getCarried().isEmpty()) clickSample(slot);
        else press((button == 1 ? FilterMenu.FLUID : FilterMenu.ITEM) + slot);
        return true;
    }

    /** Draws an item or a fluid at x, y. */
    static void key(GuiGraphics g, ArchiveKey key, int x, int y) {
        if (key instanceof ItemKey item) {
            g.renderItem(item.stack(1), x, y);
            return;
        }
        var fluid = ((FluidKey) key).stack(1000);
        var look = IClientFluidTypeExtensions.of(fluid.getFluid());
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(look.getStillTexture(fluid));
        int tint = look.getTintColor(fluid);
        g.blit(x, y, 0, 16, 16, sprite, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1f);
    }

    /** Drawn over a sample. */
    void overSample(GuiGraphics g, int slot, int x, int y) {}

    /** More lines for the tooltip of a sample. */
    void describeSample(int slot, List<Component> lines) {}

    /** Shown over an empty sample. */
    String sampleHint() {
        return "sample.hint";
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
        int y = topPos + filterY;
        for (int i = 0; i < KeyFilter.SIZE; i++) {
            GuiParts.slot(g, sampleX(i), y);
            ArchiveKey key = menu.filter().get(i);
            if (key != null) key(g, key, sampleX(i), y);
            overSample(g, i, sampleX(i), y);
        }
        int hovered = sampleAt(mouseX, mouseY);
        if (hovered >= 0) renderSlotHighlight(g, sampleX(hovered), y, 0);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        int hovered = sampleAt(mouseX, mouseY);
        if (hovered < 0 || !menu.getCarried().isEmpty()) return;
        ArchiveKey key = menu.filter().get(hovered);
        if (key == null) {
            g.renderTooltip(font, font.split(text(sampleHint()), 170), mouseX, mouseY);
            return;
        }
        List<Component> lines = new ArrayList<>(key instanceof ItemKey item ? getTooltipFromItem(minecraft, item.stack(1)) : List.of(key.name()));
        describeSample(hovered, lines);
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    // ---- For JEI ----

    /** Where the sample is on the screen. */
    public Rect2i sampleArea(int slot) {
        return new Rect2i(sampleX(slot), topPos + filterY, 16, 16);
    }

    public void setSample(int slot, ArchiveKey key) {
        PacketDistributor.sendToServer(new FilterPayload(menu.containerId, slot, key));
    }
}
