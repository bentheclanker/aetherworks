package com.aetherworks.client;

import com.aetherworks.client.book.BookButton;
import com.aetherworks.client.book.BookPages;
import com.aetherworks.client.book.BookPages.Block;
import com.aetherworks.client.book.BookRibbon;
import com.aetherworks.client.book.BookSign;
import com.aetherworks.client.book.BookTab;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideLinks;
import com.aetherworks.guide.PageFlow;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.research.Book;
import com.aetherworks.research.Chapter;
import com.aetherworks.research.ClaimPayload;
import com.aetherworks.research.ClientResearch;
import com.aetherworks.research.Entry;
import com.aetherworks.research.Goal;
import com.aetherworks.research.Journal;
import com.aetherworks.research.JournalView;
import com.aetherworks.research.JournalView.Mark;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.aetherworks.client.book.BookPages.*;

/** The journal: what to do next, what is finished, and the rewards. Entries of a chapter on the left, the page of one entry on the right. */
public final class JournalScreen extends Screen {
    /** A narrower book shows either the entries or the page. */
    private static final int BOTH = 260;
    private static final int LIST = 105, BETWEEN = 10, INDENT = 8, SCROLLBAR = 3, ARROW = 23, NUMBER = 30, SMALL = 11;
    private static final int GREEN = 0xFF3B7A2E, PINK = 0xFFB0413E, STAR = 0xFFB07F1F, CLOSED = 0xFFA3957A;

    /** What the reader last looked at, so the journal opens there again. */
    private static String lastEntry = "";
    private static int lastPage;

    private final Map<Chapter, List<Entry>> chapters = new EnumMap<>(Chapter.class);
    /** Null only if there are no entries at all. */
    @Nullable
    private Entry selected;
    /** In a narrow book, whether the page is shown and not the entries. */
    private boolean reading;
    private int page;
    private List<List<Block>> pages = List.of(List.of());
    /** The book that the pages were made from. */
    private Book book = ClientResearch.book;
    /** Rewards asked for since the last answer of the server. */
    private final Set<String> asked = new HashSet<>();

    private int left, top, panelWidth, panelHeight, tabRows, bodyY, bodyHeight, listX, pageX, pageWidth;
    private boolean narrow;
    private BookPages drawing;
    private EntryList list;
    private PageButton back, forward;
    private BookButton contents, next, claimAll, claim, guide;
    /** Buttons that stand among the text, by the space left for them. */
    private final Map<Block, BookButton> inText = new IdentityHashMap<>();

    public JournalScreen() {
        super(Component.translatable("gui.aetherworks.journal"));
        for (Chapter chapter : Chapter.values()) {
            List<Entry> entries = JournalView.of(chapter);
            if (!entries.isEmpty()) chapters.put(chapter, entries);
        }
        selected = Journal.get(lastEntry);
        page = lastPage;
        if (selected != null) return;
        selected = JournalView.next(book);
        page = 0;
        if (selected == null && !Journal.entries().isEmpty()) selected = Journal.entries().getFirst();
    }

    /** Opens at the page of this entry, or where the reader was if there is no such entry. */
    public static JournalScreen openAt(String entry) {
        JournalScreen screen = new JournalScreen();
        Entry wanted = Journal.get(entry);
        if (wanted != null) {
            screen.selected = wanted;
            screen.page = 0;
            screen.reading = true;
        }
        return screen;
    }

    /** On leaving a world, so that the next one begins at its own next step. */
    static void forget() {
        lastEntry = "";
        lastPage = 0;
    }

    // ---- Layout ----

    @Override
    protected void init() {
        panelWidth = Math.min(MAX_WIDTH, width - 8);
        panelHeight = Math.min(MAX_HEIGHT, height - 8);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        narrow = panelWidth < BOTH;
        int room = panelWidth - 2 * MARGIN, count = Math.max(1, chapters.size());
        tabRows = BookPages.tabRows(panelWidth, count);
        int perRow = Math.ceilDiv(count, tabRows), step = Math.min(TAB + 2, room / perRow);
        bodyY = BookPages.paperTop(top, tabRows) + 18;
        bodyHeight = Math.max(LINE, top + panelHeight - FOOTER - 8 - bodyY);
        listX = left + MARGIN + 2;
        int bodyWidth = room - 4, listWidth = narrow ? bodyWidth : LIST;
        pageX = narrow ? listX : listX + LIST + BETWEEN;
        pageWidth = narrow ? bodyWidth : bodyWidth - LIST - BETWEEN;
        drawing = new BookPages(font, pageWidth, bodyHeight);

        int tabsLeft = left + (panelWidth - step * perRow) / 2, i = 0;
        for (var chapter : chapters.entrySet()) {
            List<Entry> entries = chapter.getValue();
            addRenderableWidget(new BookTab(tabsLeft + i % perRow * step, top + 5 + i / perRow * TAB, Math.min(TAB, step), chapter.getKey().icon(), chapter.getKey().title(),
                    i / perRow == tabRows - 1, () -> selected != null && selected.chapter() == chapter.getKey(),
                    () -> entries.stream().anyMatch(this::canClaim), () -> openChapter(entries)));
            i++;
        }
        list = addRenderableWidget(new EntryList(listX, bodyY, listWidth, bodyHeight));

        int footerY = top + panelHeight - FOOTER - 5, half = (bodyWidth - 6) / 2;
        // From the left: next step, the arrows of the page, claim all. A narrow book has either the arrows or the other two.
        int arrows = narrow ? listX + bodyWidth - 2 * ARROW - NUMBER : pageX, afterArrows = arrows + 2 * ARROW + NUMBER + 6;
        next = addRenderableWidget(new BookButton(listX, footerY, narrow ? half : LIST, Component.translatable("gui.aetherworks.journal.next"), this::nextStep));
        contents = addRenderableWidget(new BookButton(listX, footerY, arrows - listX - 6, Component.translatable("gui.aetherworks.journal.contents"), () -> {
            reading = false;
            arrange();
        }));
        back = addRenderableWidget(new PageButton(arrows, footerY, false, b -> show(page - 1), true));
        forward = addRenderableWidget(new PageButton(arrows + ARROW + NUMBER, footerY, true, b -> show(page + 1), true));
        claimAll = addRenderableWidget(narrow ? new BookButton(listX + bodyWidth - half, footerY, half, Component.translatable("gui.aetherworks.journal.claim_all"), this::claimAll)
                : new BookButton(afterArrows, footerY, pageX + pageWidth - afterArrows, Component.translatable("gui.aetherworks.journal.claim_all"), this::claimAll));
        claim = addRenderableWidget(new BookButton(pageX, bodyY, Math.min(80, pageWidth), Component.translatable("gui.aetherworks.journal.claim"), this::claimOne));
        guide = addRenderableWidget(new BookButton(pageX, bodyY, Math.min(130, pageWidth), Component.translatable("gui.aetherworks.journal.guide"), () -> {
            if (selected != null) minecraft.setScreen(GuideScreen.openAt(GuideLinks.chapter(selected)));
        }));
        addRenderableWidget(new BookRibbon(left + panelWidth - 21, BookPages.paperTop(top, tabRows), Component.translatable("gui.aetherworks.journal.to_guide"), () -> minecraft.setScreen(new GuideScreen())));

        list.fill();
        layOut();
    }

    /** Writes the page of the entry anew. */
    private void layOut() {
        book = ClientResearch.book;
        inText.clear();
        List<Block> blocks = new ArrayList<>();
        if (selected == null) drawing.addLines(blocks, font.split(Component.translatable("gui.aetherworks.journal.empty"), pageWidth));
        else write(blocks, selected);
        pages = PageFlow.pages(blocks, bodyHeight);
        show(page);
    }

    private void show(int wanted) {
        page = Mth.clamp(wanted, 0, pages.size() - 1);
        lastEntry = selected == null ? "" : selected.id();
        lastPage = page;
        arrange();
    }

    /** Shows the buttons that belong to what is open now. */
    private void arrange() {
        boolean showsPage = !narrow || reading, showsList = !narrow || !reading;
        list.visible = showsList;
        next.visible = showsList;
        next.active = JournalView.next(book) != null;
        claimAll.visible = showsList;
        claimAll.active = Journal.entries().stream().anyMatch(this::canClaim);
        contents.visible = narrow && reading;
        back.visible = showsPage && page > 0;
        forward.visible = showsPage && page < pages.size() - 1;
        claim.visible = guide.visible = false;
        if (!showsPage) return;
        claim.active = selected != null && canClaim(selected);
        int y = bodyY;
        for (Block block : pages.get(page)) {
            BookButton button = inText.get(block);
            if (button != null) {
                button.setY(y);
                button.visible = true;
            }
            y += block.height() + block.gap();
        }
    }

    @Override
    public void tick() {
        // The server answers with a whole new book.
        if (book == ClientResearch.book) return;
        asked.clear();
        layOut();
    }

    // ---- What the reader does ----

    private void select(Entry entry) {
        reading = true;
        boolean turned = selected == null || selected.chapter() != entry.chapter();
        if (entry != selected) page = 0;
        selected = entry;
        if (turned) list.fill();
        layOut();
        list.scrollToSelected();
    }

    private void openChapter(List<Entry> entries) {
        Entry start = JournalView.start(book, entries);
        if (start == null) return;
        select(start);
        // A chapter begins with its entries.
        reading = false;
        arrange();
    }

    private void nextStep() {
        Entry entry = JournalView.next(book);
        if (entry != null) select(entry);
    }

    /** To the entry before or after this one, on into the next chapter. */
    private void step(int by) {
        int to = Journal.entries().indexOf(selected) + by;
        if (selected == null || to < 0 || to >= Journal.entries().size()) return;
        select(Journal.entries().get(to));
        setFocused(list);
        triggerImmediateNarration(true);
        sound();
    }

    private void turnWithSound(int by) {
        if (narrow && !reading || page + by < 0 || page + by >= pages.size()) return;
        show(page + by);
        sound();
    }

    private void sound() {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
    }

    private boolean canClaim(Entry entry) {
        return JournalView.waits(book, entry) && !asked.contains(entry.id());
    }

    private void claimOne() {
        if (selected == null || !canClaim(selected)) return;
        PacketDistributor.sendToServer(new ClaimPayload(selected.id()));
        asked.add(selected.id());
        arrange();
    }

    private void claimAll() {
        PacketDistributor.sendToServer(new ClaimPayload(""));
        Journal.entries().stream().filter(this::canClaim).forEach(entry -> asked.add(entry.id()));
        arrange();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0) return true;
        if (list.visible && (narrow || mouseX < pageX - BETWEEN / 2)) list.scroll(-(int) Math.round(scrollY * 2 * LINE));
        else turnWithSound(scrollY > 0 ? -1 : 1);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scanCode, int modifiers) {
        // Before the usual handling, which would use the arrows to move between buttons.
        switch (key) {
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_PAGE_UP -> turnWithSound(-1);
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_PAGE_DOWN -> turnWithSound(1);
            case GLFW.GLFW_KEY_UP -> step(-1);
            case GLFW.GLFW_KEY_DOWN -> step(1);
            default -> {
                if (super.keyPressed(key, scanCode, modifiers)) return true;
                if (!minecraft.options.keyInventory.matches(key, scanCode) && !JournalClient.JOURNAL.matches(key, scanCode)) return false;
                onClose();
            }
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---- The page of an entry ----

    private static MutableComponent say(String key, Object... args) {
        return Component.translatable("gui.aetherworks.journal." + key, args);
    }

    private void write(List<Block> out, Entry entry) {
        Mark mark = JournalView.mark(book, entry);
        boolean done = book.done().contains(entry.id());
        Component state = switch (mark) {
            case GIFT, DONE -> say("done").withColor(GREEN);
            case OPEN -> say("open").withColor(STAR);
            case LOCKED -> say("first", missingParents(entry)).withColor(FADED);
        };
        drawing.add(out, new GuideBook.Entry(entry.icon(), entry.title(), state));
        text(out, entry.text());

        heading(out, "goals");
        for (Goal goal : entry.goals()) addGoal(out, goal, done);

        ItemStack item = entry.reward().item();
        if (!item.isEmpty() || entry.reward().experience() > 0) {
            heading(out, "reward");
            if (!item.isEmpty()) addItem(out, item, say("reward_item", item.getCount(), item.getHoverName()));
            if (entry.reward().experience() > 0) text(out, say("reward_experience", entry.reward().experience()));
            if (JournalView.waits(book, entry)) addButton(out, claim);
            else if (done) text(out, say("claimed").withColor(FADED));
        }
        if (entry.perk() != null) {
            heading(out, "bonus");
            text(out, entry.perk().text());
        }
        if (!entry.unlocks().isEmpty()) addUnlocks(out, entry.unlocks(), done);
        if (done) {
            heading(out, "notes");
            text(out, entry.notes());
        }
        addButton(out, guide);
    }

    private Component missingParents(Entry entry) {
        List<Component> titles = new ArrayList<>();
        for (String id : entry.parents()) {
            Entry parent = Journal.get(id);
            if (parent != null && !book.done().contains(id)) titles.add(parent.title());
        }
        return ComponentUtils.formatList(titles, Component.literal(", "));
    }

    private void heading(List<Block> out, String key) {
        drawing.add(out, new GuideBook.Heading(say(key)));
    }

    private void text(List<Block> out, Component text) {
        drawing.add(out, new GuideBook.Text(text));
    }

    private void addButton(List<Block> out, BookButton button) {
        Block space = new Block(BookButton.HEIGHT, 5, false, (g, x, y, mx, my) -> {});
        inText.put(space, button);
        out.add(space);
    }

    private void addItem(List<Block> out, ItemStack stack, Component text) {
        List<FormattedCharSequence> lines = font.split(text, pageWidth - SLOT - 4);
        out.add(new Block(Math.max(SLOT, lines.size() * LINE), 4, false, (g, x, y, mx, my) -> {
            drawing.slot(g, x, y, stack, mx, my);
            drawBeside(g, lines, x + SLOT + 4, y);
        }));
    }

    /** Lines beside a slot, a single one at half its height. */
    private void drawBeside(GuiGraphics g, List<FormattedCharSequence> lines, int x, int y) {
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + (lines.size() == 1 ? 5 : i * LINE), INK, false);
    }

    /** A box for the tick, the item and the text. A list of which several are needed also shows what was found of it. */
    private void addGoal(List<Block> out, Goal goal, boolean done) {
        boolean met = done || goal.met(book.facts());
        ItemStack[] icons;
        Component text;
        List<Goal.Fact> found = List.of();
        switch (goal) {
            case Goal.Fact fact -> {
                icons = new ItemStack[]{fact.icon()};
                text = fact.text();
            }
            case Goal.Some some -> {
                icons = some.facts().stream().map(Goal.Fact::icon).toArray(ItemStack[]::new);
                if (some.needed() > 1) {
                    text = say("count", some.text(), done ? some.needed() : Math.min(some.needed(), some.count(book.facts())), some.needed());
                    found = some.facts().stream().filter(fact -> fact.met(book.facts())).toList();
                } else text = some.text();
            }
        }
        int indent = BookSign.SIZE + 4 + SLOT + 4, perRow = Math.max(1, (pageWidth - indent) / SMALL);
        List<FormattedCharSequence> lines = font.split(text, pageWidth - indent);
        List<Goal.Fact> shown = found;
        int textHeight = Math.max(SLOT, lines.size() * LINE);
        out.add(new Block(textHeight + Math.ceilDiv(shown.size(), perRow) * SMALL, 4, false, (g, x, y, mx, my) -> {
            int box = y + 3;
            g.fill(x, box, x + 11, box + 11, CELL_DARK);
            g.fill(x + 1, box + 1, x + 10, box + 10, CELL);
            if (met) BookSign.TICK.draw(g, x + 1, box + 2, GREEN);
            drawing.slot(g, x + BookSign.SIZE + 4, y, BookPages.cycle(icons), mx, my);
            drawBeside(g, lines, x + indent, y);
            for (int i = 0; i < shown.size(); i++) {
                int at = x + indent + i % perRow * SMALL, row = y + textHeight + i / perRow * SMALL;
                g.pose().pushPose();
                g.pose().translate(at, row, 0);
                g.pose().scale(10 / 16f, 10 / 16f, 1);
                g.renderItem(shown.get(i).icon(), 0, 0);
                g.pose().popPose();
                drawing.hover(at, row, SMALL, SMALL, mx, my, shown.get(i).text());
            }
        }));
    }

    /** The items alone at first, and the whole recipes once the player may use them. */
    private void addUnlocks(List<Block> out, List<ResourceLocation> unlocks, boolean done) {
        // Without locks the same recipes are merely useful now.
        heading(out, LockClient.isOff() ? "recipes" : "unlocks");
        if (!done) {
            int perRow = Math.max(1, pageWidth / SLOT);
            for (int i = 0; i < unlocks.size(); i += perRow) {
                List<ResourceLocation> ids = unlocks.subList(i, Math.min(unlocks.size(), i + perRow));
                List<ItemStack> row = ids.stream().map(BookPages::result).toList();
                // The name of a ritual says more than that of the item on its altar.
                List<Optional<Component>> rituals = ids.stream().map(id -> BookPages.isBareRitual(id) ? Optional.of(RitualContent.ritualName(id)) : Optional.<Component>empty()).toList();
                out.add(new Block(SLOT, 4, false, (g, x, y, mx, my) -> {
                    for (int n = 0; n < row.size(); n++) {
                        int at = x + n * SLOT;
                        drawing.slot(g, at, y, row.get(n), mx, my);
                        rituals.get(n).ifPresent(name -> drawing.hover(at, y, SLOT, SLOT, mx, my, name));
                    }
                }));
            }
            return;
        }
        for (ResourceLocation id : unlocks)
            minecraft.level.getRecipeManager().byKey(id).ifPresent(holder -> {
                if (holder.value() instanceof CraftingRecipe) drawing.add(out, new GuideBook.Crafting(List.of(id)));
                else if (holder.value() instanceof RitualRecipe ritual) drawing.add(out, new GuideBook.Ritual(id, ritual));
            });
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
        MutableComponent title = getTitle().copy();
        if (selected != null) {
            List<Entry> entries = chapters.get(selected.chapter());
            title = selected.chapter().title().withStyle(ChatFormatting.BOLD)
                    .append(say("finished", entries.stream().filter(e -> book.done().contains(e.id())).count(), entries.size()).withStyle(s -> s.withBold(false).withColor(FADED)));
        }
        g.drawString(font, title, left + (panelWidth - font.width(title)) / 2, bodyY - 13, INK, false);
        if (!narrow) g.fill(pageX - BETWEEN / 2, bodyY, pageX - BETWEEN / 2 + 1, bodyY + bodyHeight, PAPER_EDGE);
        if (narrow && !reading) return;

        drawing.draw(g, pages.get(page), pageX, bodyY, narrow ? left + 6 : pageX - BETWEEN / 2 + 1, left + panelWidth - 6, mouseX, mouseY);
        if (pages.size() > 1) {
            Component number = say("page", page + 1, pages.size());
            g.drawString(font, number, back.getRight() + (NUMBER - font.width(number)) / 2, top + panelHeight - FOOTER - 2, FADED, false);
        }
        drawing.drawTooltip(g, mouseX, mouseY);
    }

    /** The entries of the open chapter, which scroll if there are too many. */
    private final class EntryList extends AbstractWidget {
        /** @param y from the top of the first row */
        private record Row(Entry entry, List<FormattedCharSequence> lines, int y, int height) {}

        private List<Row> rows = List.of();
        private int total, offset;
        private boolean dragging;

        EntryList(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
        }

        void fill() {
            List<Row> made = new ArrayList<>();
            int y = 0;
            for (Entry entry : selected == null ? List.<Entry>of() : chapters.get(selected.chapter())) {
                List<FormattedCharSequence> lines = font.split(entry.title(), width - textIndent(entry) - SCROLLBAR - 2);
                int height = lines.size() * LINE + 3;
                made.add(new Row(entry, lines, y, height));
                y += height;
            }
            rows = made;
            total = y;
            offset = 0;
            scrollToSelected();
        }

        private static int textIndent(Entry entry) {
            return (entry.side() ? INDENT : 0) + BookSign.SIZE + 5;
        }

        void scroll(int by) {
            offset = Mth.clamp(offset + by, 0, Math.max(0, total - height));
        }

        void scrollToSelected() {
            for (Row row : rows) {
                if (row.entry != selected) continue;
                if (row.y < offset) offset = row.y;
                else if (row.y + row.height > offset + height) offset = row.y + row.height - height;
            }
            scroll(0);
        }

        @Nullable
        private Row at(double mouseX, double mouseY) {
            if (!isMouseOver(mouseX, mouseY)) return null;
            double y = mouseY - getY() + offset;
            for (Row row : rows) if (y >= row.y && y < row.y + row.height) return row;
            return null;
        }

        private int barHeight() {
            return Math.max(8, height * height / Math.max(1, total));
        }

        private void dragTo(double mouseY) {
            int bar = barHeight();
            offset = (int) Math.round((mouseY - getY() - bar / 2.0) / Math.max(1, height - bar) * (total - height));
            scroll(0);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !isMouseOver(mouseX, mouseY)) return false;
            dragging = total > height && mouseX >= getRight() - SCROLLBAR - 1;
            if (dragging) {
                dragTo(mouseY);
                return true;
            }
            Row row = at(mouseX, mouseY);
            if (row == null) return false;
            select(row.entry);
            playDownSound(Minecraft.getInstance().getSoundManager());
            return true;
        }

        @Override
        protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
            if (dragging) dragTo(mouseY);
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            dragging = false;
        }

        @Override
        public void playDownSound(SoundManager sounds) {
            sounds.play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1f));
        }

        @Nullable
        @Override
        public ComponentPath nextFocusPath(FocusNavigationEvent event) {
            return null; // The arrow keys work without choosing the list first.
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            Row over = at(mouseX, mouseY);
            g.enableScissor(getX(), getY(), getRight(), getBottom());
            for (Row row : rows) {
                int y = getY() + row.y - offset;
                if (y + row.height <= getY() || y >= getBottom()) continue;
                if (row.entry == selected) g.fill(getX(), y, getRight() - SCROLLBAR - 1, y + row.height - 1, PAPER_EDGE);
                else if (row == over) g.fill(getX(), y, getRight() - SCROLLBAR - 1, y + row.height - 1, CELL);
                Mark mark = JournalView.mark(book, row.entry);
                int x = getX() + 2 + (row.entry.side() ? INDENT : 0);
                switch (mark) {
                    case GIFT -> BookSign.GIFT.draw(g, x, y + 1, PINK);
                    case DONE -> BookSign.TICK.draw(g, x, y + 2, GREEN);
                    case OPEN -> BookSign.STAR.draw(g, x, y + 1, STAR);
                    case LOCKED -> BookSign.LOCK.draw(g, x, y + 1, CLOSED);
                }
                int color = mark == Mark.LOCKED ? CLOSED : row.entry.side() ? FADED : INK;
                for (int i = 0; i < row.lines.size(); i++) g.drawString(font, row.lines.get(i), getX() + textIndent(row.entry), y + 2 + i * LINE, color, false);
            }
            g.disableScissor();
            if (total <= height) return;
            int bar = barHeight(), y = getY() + (height - bar) * offset / (total - height);
            g.fill(getRight() - SCROLLBAR, getY(), getRight(), getBottom(), CELL);
            g.fill(getRight() - SCROLLBAR, y, getRight(), y + bar, CELL_DARK);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            if (selected != null) output.add(NarratedElementType.TITLE, selected.title(), say("mark." + JournalView.mark(book, selected).name().toLowerCase(java.util.Locale.ROOT)));
        }
    }
}
