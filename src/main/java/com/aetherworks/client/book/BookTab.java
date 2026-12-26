package com.aetherworks.client.book;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

import static com.aetherworks.client.book.BookPages.*;

/** Button that opens a chapter. */
public final class BookTab extends AbstractButton {
    private final ItemStack icon;
    private final boolean touchesPage;
    private final BooleanSupplier open, dot;
    private final Runnable press;

    /** @param dot whether to mark the tab, because something waits in the chapter */
    public BookTab(int x, int y, int width, ItemStack icon, Component title, boolean touchesPage, BooleanSupplier open, BooleanSupplier dot, Runnable press) {
        super(x, y, width, TAB, title);
        this.icon = icon;
        this.touchesPage = touchesPage;
        this.open = open;
        this.dot = dot;
        this.press = press;
        setTooltip(Tooltip.create(getMessage()));
    }

    @Override
    public void onPress() {
        press.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        boolean open = this.open.getAsBoolean();
        int page = open && touchesPage ? 2 : 0;
        if (open) g.fill(getX(), getY(), getRight(), getBottom() + page, PAPER_EDGE);
        g.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() + (page > 0 ? page : -1), open ? PAPER : isHoveredOrFocused() ? BRASS : COVER_LIGHT);
        g.renderItem(icon, getX() + (width - 16) / 2, getY() + 2);
        if (!dot.getAsBoolean()) return;
        // Items are drawn in front of the page.
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(getRight() - 6, getY() + 1, getRight() - 1, getY() + 6, COVER);
        g.fill(getRight() - 5, getY() + 2, getRight() - 2, getY() + 5, BRASS_LIGHT);
        g.pose().popPose();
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
