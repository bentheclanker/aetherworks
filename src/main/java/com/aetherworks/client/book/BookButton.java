package com.aetherworks.client.book;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import static com.aetherworks.client.book.BookPages.*;

/** Button with a word on it, in the colours of the book. */
public final class BookButton extends AbstractButton {
    public static final int HEIGHT = 13;
    private static final int PADDING = 4;
    private final Runnable press;

    public BookButton(int x, int y, int width, Component text, Runnable press) {
        super(x, y, width, HEIGHT, text);
        this.press = press;
    }

    @Override
    public void onPress() {
        press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(getX(), getY(), getRight(), getBottom(), active ? BRASS_DARK : PAPER_EDGE);
        g.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, !active ? PAPER : isHoveredOrFocused() ? BRASS_LIGHT : CELL);
        // Vanilla moves a text that is too long to and fro, but always draws it with a shadow, for which only white is readable.
        Font font = Minecraft.getInstance().font;
        int room = width - 2 * PADDING, wide = font.width(getMessage());
        if (wide > room) renderScrollingString(g, font, PADDING, 0xFFFFFFFF);
        else g.drawString(font, getMessage(), getX() + (width - wide) / 2, getY() + 3, active ? INK : CELL_DARK, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
