package com.aetherworks.client.archive;

import com.aetherworks.archive.Cell;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.block.ShelfMenu;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Crystals of a shelf, what it takes and its priority. */
public class ShelfScreen extends FilterScreen<ShelfMenu> {
    public ShelfScreen(ShelfMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ShelfMenu.FILTER_Y, ShelfMenu.INVENTORY_Y);
    }

    @Override
    void buttons() {
        filterButtons(64);
        priorityButtons(80, ShelfMenu.LOWER, ShelfMenu.HIGHER, menu.shelf::priority);
    }

    private static boolean isStopped(Cell.State state) {
        return state == Cell.State.COPY || state == Cell.State.UNKNOWN;
    }

    /** A crystal that does not work has a red line under it. */
    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++)
            if (isStopped(menu.state(i))) g.fill(leftPos + ShelfMenu.CRYSTALS_X + i * 18, topPos + ShelfMenu.CRYSTALS_Y + 18, leftPos + ShelfMenu.CRYSTALS_X + i * 18 + 16, topPos + ShelfMenu.CRYSTALS_Y + 20, GuiParts.WARNING);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        if (hoveredSlot != null && hoveredSlot.index < ShelfBlockEntity.SLOTS) {
            Cell.State state = menu.state(hoveredSlot.index);
            if (isStopped(state) || state == Cell.State.LOADING)
                lines.add(text("crystal." + state.name().toLowerCase(Locale.ROOT)).copy().withColor(state == Cell.State.LOADING ? 0xAAAAAA : 0xFF7060));
        }
        return lines;
    }
}
