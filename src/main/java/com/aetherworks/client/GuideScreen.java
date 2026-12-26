package com.aetherworks.client;

import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideBook.Chapter;
import com.aetherworks.guide.GuideBook.Element;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.guide.PageFlow;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.fluids.FluidStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The guide book. Its text is laid out for the space there is, so nothing runs off the page at any GUI scale. */
public final class GuideScreen extends Screen {
    private static final int MAX_WIDTH = 304, MAX_HEIGHT = 232, MARGIN = 10;
    private static final int TAB = 20, FOOTER = 16, SLOT = 18, LINE = 10;
    private static final int COVER = 0xFF2B2F38, COVER_LIGHT = 0xFF444B58, BRASS = 0xFFC9973B, BRASS_LIGHT = 0xFFF0CF7A, BRASS_DARK = 0xFF7D5A20;
    private static final int PAPER = 0xFFF1E7CF, PAPER_EDGE = 0xFFD9C9A3, INK = 0xFF35291E, FADED = 0xFF7A6A52, ACCENT = 0xFF14716B;
    private static final int CELL = 0xFFDFD0AD, CELL_DARK = 0xFFB9A578;
    private static final int CRAFT_WIDTH = 3 * SLOT + 14 + SLOT + 2, CRAFT_GAP = 8;

    /** Where the reader was, so the book opens there again. */
    private static String lastChapter = "";
    private static int lastPage;

    /** Something drawn at a place chosen by the page flow. */
    private record Block(int height, int gap, boolean keepWithNext, Painter painter) implements PageFlow.Block {}

    @FunctionalInterface
    private interface Painter {
        void paint(GuiGraphics g, int x, int y, int mouseX, int mouseY);
    }

    private final List<Chapter> chapters;
    private int chapter, page;
    private List<List<Block>> pages = List.of();
    private int tabRows;
    private int left, top, panelWidth, panelHeight, bodyX, bodyY, bodyWidth, bodyHeight;
    private PageButton back, forward;
    /** Tooltip of whatever slot the mouse is over, found while drawing. */
    private List<Component> hovered = List.of();

    public GuideScreen() {
        super(Component.translatable("item.aetherworks.aether_guide"));
        chapters = GuideBook.chapters(Minecraft.getInstance().level.getRecipeManager());
        for (int i = 0; i < chapters.size(); i++) if (chapters.get(i).id().equals(lastChapter)) chapter = i;
        page = lastPage;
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
        tabRows = room / count < SLOT ? 2 : 1;
        int perRow = Math.ceilDiv(count, tabRows), step = Math.min(TAB + 2, room / perRow);
        bodyY = top + 6 + tabRows * TAB + 18;
        bodyHeight = Math.max(LINE, top + panelHeight - FOOTER - 8 - bodyY);

        int tabsLeft = left + (panelWidth - step * perRow) / 2;
        for (int i = 0; i < count; i++) addRenderableWidget(new Tab(tabsLeft + i % perRow * step, top + 5 + i / perRow * TAB, Math.min(TAB, step), i));
        int footerY = top + panelHeight - FOOTER - 5;
        back = addRenderableWidget(new PageButton(bodyX, footerY, false, b -> turn(-1), true));
        forward = addRenderableWidget(new PageButton(bodyX + bodyWidth - 23, footerY, true, b -> turn(1), true));
        layOut();
    }

    private void layOut() {
        List<Block> blocks = new ArrayList<>();
        for (Element element : chapters.get(chapter).elements()) add(blocks, element);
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

    // ---- Turning elements into blocks ----

    private void add(List<Block> out, Element element) {
        switch (element) {
            case GuideBook.Heading h -> out.add(new Block(LINE + 2, 3, true, (g, x, y, mx, my) -> {
                g.drawString(font, h.text().copy().withStyle(ChatFormatting.BOLD), x, y + 1, ACCENT, false);
                g.fill(x, y + LINE + 1, x + bodyWidth, y + LINE + 2, PAPER_EDGE);
            }));
            case GuideBook.Picture p -> addPicture(out, p);
            case GuideBook.Text t -> addLines(out, font.split(t.text(), bodyWidth));
            case GuideBook.Entry e -> addEntry(out, e);
            case GuideBook.Crafting c -> addCrafting(out, c);
            case GuideBook.Job j -> addJob(out, j.recipe());
            case GuideBook.Layers l -> addLayers(out, l);
            case GuideBook.Ritual r -> addRitual(out, r);
        }
    }

    private void addPicture(List<Block> out, GuideBook.Picture picture) {
        float scale = Math.min(1, Math.min((bodyWidth - 2f) / picture.width(), (bodyHeight - 2f) / picture.height()));
        int w = Math.round(picture.width() * scale), h = Math.round(picture.height() * scale);
        out.add(new Block(h + 2, 5, false, (g, x, y, mx, my) -> {
            int at = x + (bodyWidth - w) / 2;
            g.fill(at - 1, y, at + w + 1, y + h + 2, INK);
            g.blit(picture.texture(), at, y + 1, 0, 0, w, h, w, h);
        }));
    }

    /** One block for each line, so a long paragraph can continue on the next page. */
    private void addLines(List<Block> out, List<FormattedCharSequence> lines) {
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            // The first two lines stay together, and so do the last two.
            boolean keep = lines.size() > 1 && (i == 0 || i == lines.size() - 2);
            out.add(new Block(LINE, i == lines.size() - 1 ? 4 : 0, keep, (g, x, y, mx, my) -> g.drawString(font, line, x, y, INK, false)));
        }
    }

    private void addEntry(List<Block> out, GuideBook.Entry entry) {
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(entry.name().copy().withStyle(ChatFormatting.BOLD), bodyWidth - 22));
        lines.addAll(font.split(entry.text(), bodyWidth - 22));
        out.add(new Block(Math.max(SLOT, lines.size() * LINE), 5, false, (g, x, y, mx, my) -> {
            slot(g, x, y, entry.icon(), mx, my);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 22, y + i * LINE, INK, false);
        }));
    }

    private void addCrafting(List<Block> out, GuideBook.Crafting element) {
        List<CraftingRecipe> recipes = new ArrayList<>();
        for (ResourceLocation id : element.recipes())
            minecraft.level.getRecipeManager().byKey(id).ifPresent(h -> {
                if (h.value() instanceof CraftingRecipe recipe) recipes.add(recipe);
            });
        int perRow = Math.max(1, (bodyWidth + CRAFT_GAP) / (CRAFT_WIDTH + CRAFT_GAP));
        for (int i = 0; i < recipes.size(); i += perRow) {
            List<CraftingRecipe> row = recipes.subList(i, Math.min(recipes.size(), i + perRow));
            out.add(new Block(3 * SLOT, 6, false, (g, x, y, mx, my) -> {
                for (int n = 0; n < row.size(); n++) crafting(g, x + n * (CRAFT_WIDTH + CRAFT_GAP), y, row.get(n), mx, my);
            }));
        }
    }

    private void crafting(GuiGraphics g, int x, int y, CraftingRecipe recipe, int mouseX, int mouseY) {
        int columns = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int cell = 0; cell < 9; cell++) {
            int column = cell % 3, index = cell / 3 * columns + column;
            ItemStack stack = column < columns && index < ingredients.size() ? cycle(ingredients.get(index).getItems()) : ItemStack.EMPTY;
            slot(g, x + column * SLOT, y + cell / 3 * SLOT, stack, mouseX, mouseY);
        }
        arrow(g, x + 3 * SLOT + 2, y + 27);
        slot(g, x + 3 * SLOT + 14, y + SLOT, recipe.getResultItem(minecraft.level.registryAccess()), mouseX, mouseY);
    }

    private void addJob(List<Block> out, MachineRecipe recipe) {
        int inputs = recipe.inputs().size() + recipe.fluidInputs().size() + (recipe.catalyst().isPresent() ? 1 : 0);
        int slots = (inputs + recipe.outputs().size() + recipe.fluidOutputs().size()) * SLOT + 14;
        List<FormattedCharSequence> cost = font.split(MachineFigures.cost(recipe), Math.max(40, bodyWidth - slots - 6));
        out.add(new Block(SLOT, 3, false, (g, x, y, mx, my) -> {
            int at = x;
            for (var input : recipe.inputs()) at = slot(g, at, y, cycle(input.getItems()), mx, my);
            if (recipe.catalyst().isPresent()) at = slot(g, at, y, cycle(recipe.catalyst().get().getItems()), mx, my);
            for (var fluid : recipe.fluidInputs()) at = fluid(g, at, y, fluid.getFluids().length == 0 ? FluidStack.EMPTY : fluid.getFluids()[0], mx, my);
            arrow(g, at + 2, y + 9);
            at += 14;
            for (ItemStack output : recipe.outputs()) at = slot(g, at, y, output, mx, my);
            for (FluidStack output : MachineFigures.fluidOutputs(recipe)) at = fluid(g, at, y, output, mx, my);
            int lineY = y + 9 - Math.min(2, cost.size()) * LINE / 2 + 1;
            for (int i = 0; i < Math.min(2, cost.size()); i++) g.drawString(font, cost.get(i), at + 6, lineY + i * LINE, FADED, false);
        }));
    }

    private void addLayers(List<Block> out, GuideBook.Layers element) {
        var layers = element.layers();
        int columns = element.width(), rows = element.depth();
        // Large slices are drawn smaller, so that one always fits the page.
        float scale = Math.min(1, Math.min(bodyWidth / (float) (columns * SLOT), (bodyHeight - LINE - 1) / (float) (rows * SLOT)));
        int across = Mth.ceil(columns * SLOT * scale), down = Mth.ceil(rows * SLOT * scale);
        // A narrow slice still needs room for its name.
        int step = Math.max(across, layers.stream().mapToInt(l -> font.width(l.name())).max().orElse(0)) + 10, perRow = Math.max(1, (bodyWidth + 10) / step);
        for (int i = 0; i < layers.size(); i += perRow) {
            var row = layers.subList(i, Math.min(layers.size(), i + perRow));
            int indent = (bodyWidth + 10 - row.size() * step) / 2;
            out.add(new Block(down + LINE + 1, 6, false, (g, x, y, mx, my) -> {
                for (int n = 0; n < row.size(); n++) {
                    int at = x + indent + n * step;
                    g.drawString(font, row.get(n).name(), at, y, FADED, false);
                    int cellsY = y + LINE + 1;
                    g.pose().pushPose();
                    g.pose().translate(at, cellsY, 0);
                    g.pose().scale(scale, scale, 1);
                    for (int cell = 0; cell < columns * rows; cell++) {
                        int cellX = cell % columns * SLOT, cellY = cell / columns * SLOT;
                        ItemStack stack = row.get(n).cells().get(cell);
                        cell(g, cellX, cellY);
                        if (stack.isEmpty()) continue;
                        g.renderItem(stack, cellX + 1, cellY + 1);
                        if (mx >= at + cellX * scale && mx < at + (cellX + SLOT) * scale && my >= cellsY + cellY * scale && my < cellsY + (cellY + SLOT) * scale)
                            hovered = getTooltipFromItem(minecraft, stack);
                    }
                    g.pose().popPose();
                }
            }));
        }
    }

    private void addRitual(List<Block> out, GuideBook.Ritual ritual) {
        RitualRecipe recipe = ritual.recipe();
        Component name = RitualContent.ritualName(ritual.id()).copy().withStyle(ChatFormatting.BOLD);
        List<FormattedCharSequence> above = font.split(name, bodyWidth);
        List<FormattedCharSequence> below = font.split(Component.translatable("guide.aetherworks.rituals.cost", recipe.aether(), GuideBook.ritualEffect(recipe)), bodyWidth);
        int height = (above.size() + below.size()) * LINE + SLOT + 4;
        out.add(new Block(height, 7, false, (g, x, y, mx, my) -> {
            for (int i = 0; i < above.size(); i++) g.drawString(font, above.get(i), x, y + i * LINE, INK, false);
            int row = y + above.size() * LINE;
            // The altar's item is set apart from the offerings.
            slot(g, x, row, cycle(recipe.center().getItems()), mx, my);
            g.drawString(font, "+", x + SLOT + 4, row + 5, FADED, false);
            int at = x + SLOT + 13;
            for (Ingredient offering : recipe.pedestals()) at = slot(g, at, row, cycle(offering.getItems()), mx, my);
            if (!recipe.result().isEmpty()) {
                arrow(g, at + 2, row + 9);
                slot(g, at + 14, row, recipe.result(), mx, my);
            }
            for (int i = 0; i < below.size(); i++) g.drawString(font, below.get(i), x, row + SLOT + 3 + i * LINE, INK, false);
        }));
    }

    // ---- Drawing ----

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(g);
        int right = left + panelWidth, bottom = top + panelHeight;
        g.fill(left, top, right, bottom, BRASS_DARK);
        g.fill(left, top, right - 1, bottom - 1, BRASS_LIGHT);
        g.fill(left + 1, top + 1, right - 1, bottom - 1, BRASS);
        g.fill(left + 2, top + 2, right - 2, bottom - 2, COVER);
        g.fill(left + 2, top + 2, right - 2, top + 3, COVER_LIGHT);
        int paperTop = top + 6 + tabRows * TAB;
        g.fill(left + 5, paperTop, right - 5, bottom - 5, PAPER_EDGE);
        g.fill(left + 6, paperTop + 1, right - 6, bottom - 6, PAPER);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        hovered = List.of();
        Chapter current = chapters.get(chapter);
        Component title = current.title().copy().withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, left + (panelWidth - font.width(title)) / 2, bodyY - 13, INK, false);

        // Only matters in a window too small for one whole block.
        g.enableScissor(left + 6, bodyY - 1, left + panelWidth - 6, bodyY + bodyHeight + 1);
        int y = bodyY;
        for (Block block : pages.get(page)) {
            block.painter.paint(g, bodyX, y, mouseX, mouseY);
            y += block.height + block.gap;
        }
        g.disableScissor();

        Component number = Component.translatable("book.pageIndicator", page + 1, pages.size());
        g.drawString(font, number, left + (panelWidth - font.width(number)) / 2, top + panelHeight - FOOTER - 2, FADED, false);
        if (!hovered.isEmpty()) g.renderComponentTooltip(font, hovered, mouseX, mouseY);
    }

    /** Draws a slot, notes its tooltip if the mouse is over it, and returns the x of the next one. */
    private int slot(GuiGraphics g, int x, int y, ItemStack stack, int mouseX, int mouseY) {
        cell(g, x, y);
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(font, stack, x + 1, y + 1);
            if (isOver(x, y, mouseX, mouseY)) hovered = getTooltipFromItem(minecraft, stack);
        }
        return x + SLOT;
    }

    private int fluid(GuiGraphics g, int x, int y, FluidStack fluid, int mouseX, int mouseY) {
        GuiParts.tank(g, x + 1, y + 1, 16, 16, fluid, fluid.getAmount());
        if (!fluid.isEmpty() && isOver(x, y, mouseX, mouseY))
            hovered = List.of(fluid.getHoverName(), Component.translatable("guide.aetherworks.amount", "%,d".formatted(fluid.getAmount())).withStyle(ChatFormatting.GRAY));
        return x + SLOT;
    }

    private boolean isOver(int x, int y, int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT && mouseY >= bodyY && mouseY < bodyY + bodyHeight;
    }

    private static void cell(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + SLOT - 1, y + SLOT - 1, CELL_DARK);
        g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, CELL);
    }

    /** Small arrow, 10 wide, centred on y. */
    private static void arrow(GuiGraphics g, int x, int y) {
        g.fill(x, y - 1, x + 6, y + 1, FADED);
        for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y - 4 + i, x + 7 + i, y + 4 - i, FADED);
    }

    /** Shows each choice for a second. */
    private static ItemStack cycle(ItemStack[] choices) {
        return choices.length == 0 ? ItemStack.EMPTY : choices[(int) (Util.getMillis() / 1000 % choices.length)];
    }

    /** Button that opens a chapter. */
    private final class Tab extends AbstractButton {
        private final int index;

        Tab(int x, int y, int width, int index) {
            super(x, y, width, TAB, chapters.get(index).title());
            this.index = index;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        public void onPress() {
            open(index, 0);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            // Only the lowest row touches the page.
            boolean open = index == chapter;
            int page = open && getBottom() >= top + 5 + tabRows * TAB ? 2 : 0;
            if (open) g.fill(getX(), getY(), getRight(), getBottom() + page, PAPER_EDGE);
            g.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() + (page > 0 ? page : -1), open ? PAPER : isHoveredOrFocused() ? BRASS : COVER_LIGHT);
            g.renderItem(chapters.get(index).icon(), getX() + (width - 16) / 2, getY() + 2);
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
}
