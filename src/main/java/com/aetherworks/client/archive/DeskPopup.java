package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.menu.DeskView;
import com.aetherworks.client.GuiParts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A window that covers the terminal for a while, with a list of rows if it needs one. The terminal stays open on the server. */
abstract class DeskPopup extends Screen {
    static final int ROW = 20;

    final TerminalScreen<?> parent;
    final DeskView view;
    private final int panelWidth, panelHeight;
    int left, top, scroll;

    DeskPopup(TerminalScreen<?> parent, Component title, int panelWidth, int panelHeight) {
        super(title);
        this.parent = parent;
        this.view = parent.view;
        this.panelWidth = panelWidth;
        this.panelHeight = panelHeight;
    }

    @Override
    protected void init() {
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
    }

    Button button(int x, int y, int width, Component text, Runnable press) {
        return addRenderableWidget(Button.builder(text, b -> press.run()).bounds(left + x, top + y, width, 16).build());
    }

    void back() {
        minecraft.setScreen(parent);
    }

    @Override
    public void onClose() {
        back();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The server closes the terminal when the player walks away. */
    @Override
    public void tick() {
        if (minecraft.player == null || minecraft.player.containerMenu != parent.getMenu()) minecraft.setScreen(null);
        else if (!view.online()) back();
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows() - visibleRows()));
    }

    // ---- Rows ----

    int rows() { return 0; }
    void drawRow(GuiGraphics g, int row, int x, int y, int width) {}
    /** Lines to show while the mouse is over a row. */
    @Nullable List<Component> describeRow(int row, int x) { return null; }
    void clickRow(int row, int x) {}
    int listTop() { return 20; }
    int listBottom() { return panelHeight - 28; }

    private int visibleRows() {
        return (listBottom() - listTop()) / ROW;
    }

    int rowWidth() {
        return panelWidth - 16;
    }

    private int rowAt(double x, double y) {
        if (x < left + 8 || x >= left + 8 + rowWidth() || y < top + listTop() || y >= top + listTop() + visibleRows() * ROW) return -1;
        int row = scroll + (int) (y - top - listTop()) / ROW;
        return row < rows() ? row : -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int row = button == 0 ? rowAt(x, y) : -1;
        if (row >= 0) clickRow(row, (int) x - left - 8);
        return row >= 0 || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double byX, double byY) {
        scroll = Mth.clamp(scroll - (int) Math.signum(byY), 0, Math.max(0, rows() - visibleRows()));
        return true;
    }

    // ---- Drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        GuiParts.panel(g, left, top, panelWidth, panelHeight);
        g.drawString(font, title, left + 8, top + 7, GuiParts.TEXT, false);
        if (rows() == 0) return;
        g.fill(left + 7, top + listTop() - 1, left + 9 + rowWidth(), top + listTop() + visibleRows() * ROW + 1, 0xFF8B8B8B);
        for (int i = 0; i < visibleRows() && scroll + i < rows(); i++) {
            int y = top + listTop() + i * ROW;
            g.fill(left + 8, y, left + 8 + rowWidth(), y + ROW - 1, 0xFFC6C6C6);
            drawRow(g, scroll + i, left + 8, y, rowWidth());
        }
        // A thin line shows where in a long list this is.
        if (rows() > visibleRows()) {
            int height = visibleRows() * ROW, handle = Math.max(8, height * visibleRows() / rows());
            int y = top + listTop() + (height - handle) * scroll / (rows() - visibleRows());
            g.fill(left + 9 + rowWidth(), y, left + 11 + rowWidth(), y + handle, 0xFF373737);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int row = rowAt(mouseX, mouseY);
        List<Component> lines = row < 0 ? null : describeRow(row, mouseX - left - 8);
        if (lines != null) g.renderComponentTooltip(font, lines, mouseX, mouseY);
        if (view.message() == null) return;
        // Above the buttons.
        var message = font.split(view.message(), panelWidth - 24);
        g.renderTooltip(font, message, left - 4, top + panelHeight - 14 - 10 * message.size());
    }

    /** An icon with its name, cut off if it is too long, and something at the right end. */
    void drawKey(GuiGraphics g, ArchiveKey key, Component name, Component right, int x, int y, int width, int color) {
        FilterScreen.key(g, key, x + 1, y + 1);
        int end = font.width(right);
        g.drawString(font, right, x + width - end - 4, y + 5, color, false);
        g.drawString(font, font.plainSubstrByWidth(name.getString(), width - end - 30), x + 21, y + 5, color, false);
    }
}
