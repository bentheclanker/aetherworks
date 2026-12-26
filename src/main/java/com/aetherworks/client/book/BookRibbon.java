package com.aetherworks.client.book;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

import static com.aetherworks.client.book.BookPages.*;

/** Ribbon at the top of the page that leads from the guide to the journal and back. */
public final class BookRibbon extends AbstractButton {
    private static final int WIDTH = 10, HEIGHT = 15;
    private final Runnable press;

    public BookRibbon(int x, int y, Component text, Runnable press) {
        super(x, y, WIDTH, HEIGHT, text);
        this.press = press;
        setTooltip(Tooltip.create(text));
    }

    @Override
    public void onPress() {
        press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int color = isHoveredOrFocused() ? BRASS : ACCENT;
        // The lower end is cut into two points.
        for (int column = 0; column < WIDTH; column++) g.fill(getX() + column, getY(), getX() + column + 1, getBottom() - Math.min(column, WIDTH - 1 - column), color);
        g.fill(getX() + 1, getY(), getX() + 2, getBottom() - 2, 0x40FFFFFF);
    }

    @Override
    public void playDownSound(SoundManager sounds) {
        sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
