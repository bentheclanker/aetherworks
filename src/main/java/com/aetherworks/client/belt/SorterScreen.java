package com.aetherworks.client.belt;

import com.aetherworks.belt.DeviceBlockEntity;
import com.aetherworks.belt.SorterMenu;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** One row for each exit of a sorter: its samples, and whether it also gets everything else. */
public class SorterScreen extends GhostScreen<SorterMenu> {
    private static final String[] EXITS = {"left", "front", "right"};

    public SorterScreen(SorterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SorterMenu.INVENTORY_Y);
    }

    @Override
    void buttons() {
        for (int i = 0; i < DeviceBlockEntity.EXITS; i++) {
            int exit = i;
            button(154, SorterMenu.ROW_Y + 1 + i * SorterMenu.ROW_STEP, 14, SorterMenu.REST + i, "rest", b -> b.setMessage(Component.literal(menu.sorter.rest[exit] ? "✔" : "")));
        }
        button(8, 82, 160, SorterMenu.EXACT, "exact", b -> b.setMessage(text(menu.samples().exact ? "exact" : "same_item")));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        for (int i = 0; i < EXITS.length; i++) g.drawString(font, text(EXITS[i]), 8, SorterMenu.ROW_Y + 4 + i * SorterMenu.ROW_STEP, GuiParts.TEXT, false);
    }
}
