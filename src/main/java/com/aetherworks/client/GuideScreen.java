package com.aetherworks.client;

import com.aetherworks.client.book.BookPages;
import com.aetherworks.client.book.BookPages.Block;
import com.aetherworks.client.book.BookRibbon;
import com.aetherworks.client.book.BookTab;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideBook.Chapter;
import com.aetherworks.guide.GuideBook.Element;
import com.aetherworks.guide.PageFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static com.aetherworks.client.book.BookPages.*;

/** The guide book. Its text is laid out for the space there is, so nothing runs off the page at any GUI scale. */
public final class GuideScreen extends Screen {
    /** Where the reader was, so the book opens there again. */
    private static String lastChapter = "";
    private static int lastPage;

    private final List<Chapter> chapters;
    private int chapter, page;
    private List<List<Block>> pages = List.of();
    private int tabRows;
    private int left, top, panelWidth, panelHeight, bodyX, bodyY, bodyWidth, bodyHeight;
    private PageButton back, forward;
    private BookPages book;

    public GuideScreen() {
        super(Component.translatable("item.aetherworks.aether_guide"));
        chapters = GuideBook.chapters(Minecraft.getInstance().level.getRecipeManager());
        for (int i = 0; i < chapters.size(); i++) if (chapters.get(i).id().equals(lastChapter)) chapter = i;
        page = lastPage;
    }

    /** Opens at the start of this chapter, or where the reader was if there is no such chapter. */
    public static GuideScreen openAt(String chapterId) {
        GuideScreen screen = new GuideScreen();
        for (int i = 0; i < screen.chapters.size(); i++) {
            if (!screen.chapters.get(i).id().equals(chapterId)) continue;
            screen.chapter = i;
            screen.page = 0;
        }
        return screen;
    }

    // ---- Layout ----

    @Override
    protected void init() {
        panelWidth = Math.min(MAX_WIDTH, width - 8);
        panelHeight = Math.min(MAX_HEIGHT, height - 8);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        bodyX = left + MARGIN + 2;
        bodyWidth = panelWidth - 2 * MARGIN - 4;
        // Tabs share the width when there is not enough of it, and take a second row before their icons would overlap.
        int room = panelWidth - 2 * MARGIN, count = chapters.size();
        tabRows = BookPages.tabRows(panelWidth, count);
        int perRow = Math.ceilDiv(count, tabRows), step = Math.min(TAB + 2, room / perRow);
        bodyY = BookPages.paperTop(top, tabRows) + 18;
        bodyHeight = Math.max(LINE, top + panelHeight - FOOTER - 8 - bodyY);

        int tabsLeft = left + (panelWidth - step * perRow) / 2;
        for (int i = 0; i < count; i++) {
            int index = i;
            // Only the lowest row touches the page.
            addRenderableWidget(new BookTab(tabsLeft + i % perRow * step, top + 5 + i / perRow * TAB, Math.min(TAB, step), chapters.get(i).icon(), chapters.get(i).title(),
                    i / perRow == tabRows - 1, () -> index == chapter, () -> false, () -> open(index, 0)));
        }
        int footerY = top + panelHeight - FOOTER - 5;
        back = addRenderableWidget(new PageButton(bodyX, footerY, false, b -> turn(-1), true));
        forward = addRenderableWidget(new PageButton(bodyX + bodyWidth - 23, footerY, true, b -> turn(1), true));
        addRenderableWidget(new BookRibbon(left + panelWidth - 21, BookPages.paperTop(top, tabRows), Component.translatable("gui.aetherworks.journal.to_journal"), () -> minecraft.setScreen(new JournalScreen())));
        book = new BookPages(font, bodyWidth, bodyHeight);
        layOut();
    }

    private void layOut() {
        List<Block> blocks = new ArrayList<>();
        for (Element element : chapters.get(chapter).elements()) book.add(blocks, element);
        pages = PageFlow.pages(blocks, bodyHeight);
        show(page);
    }

    private void show(int wanted) {
        page = Mth.clamp(wanted, 0, pages.size() - 1);
        back.visible = page > 0 || chapter > 0;
        forward.visible = page < pages.size() - 1 || chapter < chapters.size() - 1;
        lastChapter = chapters.get(chapter).id();
        lastPage = page;
    }

    private void open(int index, int atPage) {
        chapter = index;
        page = atPage;
        layOut();
    }

    /** Runs on into the next or previous chapter. Returns false at either end of the book. */
    private boolean turn(int by) {
        if (page + by >= 0 && page + by < pages.size()) show(page + by);
        else if (chapter + by < 0 || chapter + by >= chapters.size()) return false;
        else open(chapter + by, by > 0 ? 0 : Integer.MAX_VALUE);
        return true;
    }

    private void turnWithSound(int by) {
        if (turn(by)) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    // ---- Input ----

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) turnWithSound(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        // Before the usual handling, which would use the arrows to move between buttons.
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turnWithSound(-1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turnWithSound(1);
            case GLFW.GLFW_KEY_HOME -> open(0, 0);
            default -> {
                if (super.keyPressed(key, scanCode, modifiers)) return true;
                if (!minecraft.options.keyInventory.matches(key, scanCode)) return false;
                onClose();
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- Drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
        BookPages.background(g, left, top, panelWidth, panelHeight, tabRows);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        Chapter current = chapters.get(chapter);
        Component title = current.title().copy().withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, left + (panelWidth - font.width(title)) / 2, bodyY - 13, INK, false);

        book.draw(g, pages.get(page), bodyX, bodyY, left + 6, left + panelWidth - 6, mouseX, mouseY);

        Component number = Component.translatable("book.pageIndicator", page + 1, pages.size());
        g.drawString(font, number, left + (panelWidth - font.width(number)) / 2, top + panelHeight - FOOTER - 2, FADED, false);
        book.drawTooltip(g, mouseX, mouseY);
    }
}
