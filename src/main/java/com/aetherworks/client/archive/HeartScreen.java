package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.HeartBlockEntity.State;
import com.aetherworks.archive.block.HeartMenu;
import com.aetherworks.archive.block.HeartMenu.Figure;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidType;

import java.util.Locale;

/** What an archive has and what it costs. */
public class HeartScreen extends AbstractContainerScreen<HeartMenu> {
    private static final int BAR_X = 10, BAR_Y = 20, BAR_HEIGHT = 86, TEXT_X = 34;

    public HeartScreen(HeartMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 200;
        imageHeight = 116;
    }

    private static Component text(String key, Object... args) {
        return FilterScreen.text("heart." + key, args);
    }

    private String number(Figure figure) {
        return VaultScreen.number(menu.get(figure));
    }

    private String buckets(Figure figure) {
        return VaultScreen.number(menu.get(figure) / FluidType.BUCKET_VOLUME);
    }

    private Component state() {
        State state = menu.state();
        if (state != State.TWO_HEARTS) return state == State.TOO_MANY ? text("too_many", ArchiveNet.MAX_DEVICES) : text(state.name().toLowerCase(Locale.ROOT));
        return text(menu.get(Figure.OTHER_IS_FAR) != 0 ? "two_hearts_far" : "two_hearts", menu.other().toShortString());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        GuiParts.energyBar(g, leftPos + BAR_X, topPos + BAR_Y, 14, BAR_HEIGHT, menu.get(Figure.ENERGY) / (float) HeartBlockEntity.CAPACITY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiParts.TEXT, false);
        boolean good = menu.state() == State.RUNNING || menu.state() == State.STARTING;
        int y = 20;
        for (var line : font.split(state(), imageWidth - TEXT_X - 8)) {
            g.drawString(font, line, TEXT_X, y, good ? GuiParts.TEXT : GuiParts.WARNING, false);
            y += 10;
        }
        if (menu.state() == State.TWO_HEARTS || menu.state() == State.TOO_MANY) return;
        y += 4;
        Component[] lines = {text("cost", number(Figure.COST)), text("devices", number(Figure.DEVICES)), text("crystals", number(Figure.CRYSTALS)), text("kinds", number(Figure.KINDS)),
                text("items", number(Figure.ITEMS), number(Figure.ITEM_ROOM)), text("fluid", buckets(Figure.FLUID), buckets(Figure.FLUID_ROOM))};
        for (Component line : lines) {
            g.drawString(font, line, TEXT_X, y, GuiParts.TEXT, false);
            y += 11;
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (isHovering(BAR_X, BAR_Y, 14, BAR_HEIGHT, mouseX, mouseY))
            g.renderTooltip(font, text("energy", number(Figure.ENERGY), VaultScreen.number(HeartBlockEntity.CAPACITY)), mouseX, mouseY);
    }
}
