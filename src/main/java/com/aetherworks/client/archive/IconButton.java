package com.aetherworks.client.archive;

import com.aetherworks.Aetherworks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/** A small button with a picture that shows its setting. Pictures are sprites in textures/gui/sprites/desk. */
final class IconButton extends AbstractButton {
    static final int SIZE = 16;

    private final Supplier<String> icon;
    private final Supplier<Component> hint;
    private final Runnable press;

    IconButton(int x, int y, Supplier<String> icon, Supplier<Component> hint, Runnable press) {
        super(x, y, SIZE, SIZE, hint.get());
        this.icon = icon;
        this.hint = hint;
        this.press = press;
    }

    @Override
    public void onPress() {
        press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Component text = hint.get();
        if (!text.equals(getMessage()) || getTooltip() == null) {
            setMessage(text);
            setTooltip(Tooltip.create(text));
        }
        int x = getX(), y = getY();
        g.fill(x, y, x + SIZE, y + SIZE, isHoveredOrFocused() ? 0xFFFFFFFF : 0xFF373737);
        g.fill(x + 1, y + 1, x + SIZE - 1, y + SIZE - 1, active ? 0xFF6B7488 : 0xFF8B8B8B);
        g.blitSprite(Aetherworks.id("desk/" + icon.get()), x + 2, y + 2, 12, 12);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
