package com.aetherworks.client.book;

import com.aetherworks.client.GuiParts;
import com.aetherworks.client.LockClient;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideBook.Element;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.guide.PageFlow;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.research.Entry;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** What the guide and the journal have in common: the look of the book, and pages made of text, slots and recipes. One is made for each layout. */
public final class BookPages {
    public static final int MAX_WIDTH = 304, MAX_HEIGHT = 232, MARGIN = 10;
    public static final int TAB = 20, FOOTER = 16, SLOT = 18, LINE = 10;
    public static final int BRASS_LIGHT = 0xFFF0CF7A;
    static final int COVER = 0xFF2B2F38, COVER_LIGHT = 0xFF444B58, BRASS = 0xFFC9973B, BRASS_DARK = 0xFF7D5A20;
    static final int PAPER = 0xFFF1E7CF;
    public static final int PAPER_EDGE = 0xFFD9C9A3, INK = 0xFF35291E, FADED = 0xFF7A6A52, ACCENT = 0xFF14716B;
    public static final int CELL = 0xFFDFD0AD, CELL_DARK = 0xFFB9A578;
    private static final int CRAFT_WIDTH = 3 * SLOT + 14 + SLOT + 2, CRAFT_GAP = 8;

    /** Something drawn at a place chosen by the page flow. */
    public record Block(int height, int gap, boolean keepWithNext, Painter painter) implements PageFlow.Block {}

    @FunctionalInterface
    public interface Painter {
        void paint(GuiGraphics g, int x, int y, int mouseX, int mouseY);
    }

    private final Minecraft minecraft = Minecraft.getInstance();
    private final Font font;
    private final int width, height;
    /** Where the page was last drawn. */
    private int top;
    /** Tooltip of whatever slot the mouse is over, found while drawing. */
    private List<Component> hovered = List.of();

    /** For pages with this much room. */
    public BookPages(Font font, int width, int height) {
        this.font = font;
        this.width = width;
        this.height = height;
    }

    // ---- The book itself ----

    /** Rows that this many tabs need: a second one before their icons would overlap. */
    public static int tabRows(int panelWidth, int tabs) {
        return (panelWidth - 2 * MARGIN) / Math.max(1, tabs) < SLOT ? 2 : 1;
    }

    /** Where the paper begins, below the tabs. */
    public static int paperTop(int top, int tabRows) {
        return top + 6 + tabRows * TAB;
    }

    /** The cover and the paper on it. */
    public static void background(GuiGraphics g, int left, int top, int panelWidth, int panelHeight, int tabRows) {
        cover(g, left, top, left + panelWidth, top + panelHeight);
        int right = left + panelWidth, bottom = top + panelHeight, paperTop = paperTop(top, tabRows);
        g.fill(left + 5, paperTop, right - 5, bottom - 5, PAPER_EDGE);
        g.fill(left + 6, paperTop + 1, right - 6, bottom - 6, PAPER);
    }

    /** The cover alone, with its brass edge. */
    public static void cover(GuiGraphics g, int left, int top, int right, int bottom) {
        g.fill(left, top, right, bottom, BRASS_DARK);
        g.fill(left, top, right - 1, bottom - 1, BRASS_LIGHT);
        g.fill(left + 1, top + 1, right - 1, bottom - 1, BRASS);
        g.fill(left + 2, top + 2, right - 2, bottom - 2, COVER);
        g.fill(left + 2, top + 2, right - 2, top + 3, COVER_LIGHT);
    }

    // ---- Drawing a page ----

    /** Draws one page at x, y. Nothing is drawn left of from or right of to. */
    public void draw(GuiGraphics g, List<Block> page, int x, int y, int from, int to, int mouseX, int mouseY) {
        hovered = List.of();
        top = y;
        // Only matters in a window too small for one whole block.
        g.enableScissor(from, y - 1, to, y + height + 1);
        for (Block block : page) {
            block.painter.paint(g, x, y, mouseX, mouseY);
            y += block.height + block.gap;
        }
        g.disableScissor();
    }

    /** After everything else, so that it lies on top. */
    public void drawTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (!hovered.isEmpty()) g.renderComponentTooltip(font, hovered, mouseX, mouseY);
    }

    /** Shows this tooltip if the mouse is over the area. For painters. */
    public void hover(int x, int y, int w, int h, int mouseX, int mouseY, Component text) {
        if (isOver(x, y, w, h, mouseX, mouseY)) hovered = List.of(text);
    }

    // ---- Turning elements into blocks ----

    public void add(List<Block> out, Element element) {
        switch (element) {
            case GuideBook.Heading h -> out.add(new Block(LINE + 2, 3, true, (g, x, y, mx, my) -> {
                g.drawString(font, h.text().copy().withStyle(ChatFormatting.BOLD), x, y + 1, ACCENT, false);
                g.fill(x, y + LINE + 1, x + width, y + LINE + 2, PAPER_EDGE);
            }));
            case GuideBook.Picture p -> addPicture(out, p);
            case GuideBook.Text t -> addLines(out, font.split(t.text(), width));
            case GuideBook.Entry e -> addEntry(out, e);
            case GuideBook.Crafting c -> addCrafting(out, c);
            case GuideBook.Job j -> addJob(out, j.recipe());
            case GuideBook.Layers l -> addLayers(out, l);
            case GuideBook.Ritual r -> addRitual(out, r);
        }
    }

    private void addPicture(List<Block> out, GuideBook.Picture picture) {
        float scale = Math.min(1, Math.min((width - 2f) / picture.width(), (height - 2f) / picture.height()));
        int w = Math.round(picture.width() * scale), h = Math.round(picture.height() * scale);
        out.add(new Block(h + 2, 5, false, (g, x, y, mx, my) -> {
            int at = x + (width - w) / 2;
            g.fill(at - 1, y, at + w + 1, y + h + 2, INK);
            g.blit(picture.texture(), at, y + 1, 0, 0, w, h, w, h);
        }));
    }

    /** One block for each line, so a long paragraph can continue on the next page. */
    public void addLines(List<Block> out, List<FormattedCharSequence> lines) {
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            // The first two lines stay together, and so do the last two.
            boolean keep = lines.size() > 1 && (i == 0 || i == lines.size() - 2);
            out.add(new Block(LINE, i == lines.size() - 1 ? 4 : 0, keep, (g, x, y, mx, my) -> g.drawString(font, line, x, y, INK, false)));
        }
    }

    private void addEntry(List<Block> out, GuideBook.Entry entry) {
        List<FormattedCharSequence> lines = new ArrayList<>(font.split(entry.name().copy().withStyle(ChatFormatting.BOLD), width - 22));
        lines.addAll(font.split(entry.text(), width - 22));
        out.add(new Block(Math.max(SLOT, lines.size() * LINE), 5, false, (g, x, y, mx, my) -> {
            slot(g, x, y, entry.icon(), mx, my);
            for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x + 22, y + i * LINE, INK, false);
        }));
    }

    private void addCrafting(List<Block> out, GuideBook.Crafting element) {
        List<RecipeHolder<CraftingRecipe>> recipes = new ArrayList<>();
        for (ResourceLocation id : element.recipes())
            minecraft.level.getRecipeManager().byKey(id).ifPresent(h -> {
                if (h.value() instanceof CraftingRecipe recipe) recipes.add(new RecipeHolder<>(id, recipe));
            });
        int perRow = Math.max(1, (width + CRAFT_GAP) / (CRAFT_WIDTH + CRAFT_GAP));
        for (int i = 0; i < recipes.size(); i += perRow) {
            List<RecipeHolder<CraftingRecipe>> row = recipes.subList(i, Math.min(recipes.size(), i + perRow));
            out.add(new Block(3 * SLOT, 6, false, (g, x, y, mx, my) -> {
                for (int n = 0; n < row.size(); n++) crafting(g, x + n * (CRAFT_WIDTH + CRAFT_GAP), y, row.get(n), mx, my);
            }));
        }
    }

    private void crafting(GuiGraphics g, int x, int y, RecipeHolder<CraftingRecipe> holder, int mouseX, int mouseY) {
        CraftingRecipe recipe = holder.value();
        int columns = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        List<Ingredient> ingredients = recipe.getIngredients();
        for (int cell = 0; cell < 9; cell++) {
            int column = cell % 3, index = cell / 3 * columns + column;
            ItemStack stack = column < columns && index < ingredients.size() ? cycle(ingredients.get(index).getItems()) : ItemStack.EMPTY;
            slot(g, x + column * SLOT, y + cell / 3 * SLOT, stack, mouseX, mouseY);
        }
        arrow(g, x + 3 * SLOT + 2, y + 27);
        slot(g, x + 3 * SLOT + 14, y + SLOT, recipe.getResultItem(minecraft.level.registryAccess()), mouseX, mouseY);
        lock(g, x + 3 * SLOT + 19, y + SLOT - 11, holder.id(), mouseX, mouseY);
    }

    private void addJob(List<Block> out, MachineRecipe recipe) {
        int inputs = recipe.inputs().size() + recipe.fluidInputs().size() + (recipe.catalyst().isPresent() ? 1 : 0);
        int slots = (inputs + recipe.outputs().size() + recipe.fluidOutputs().size()) * SLOT + 14;
        List<FormattedCharSequence> cost = font.split(MachineFigures.cost(recipe), Math.max(40, width - slots - 6));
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
        float scale = Math.min(1, Math.min(width / (float) (columns * SLOT), (height - LINE - 1) / (float) (rows * SLOT)));
        int across = Mth.ceil(columns * SLOT * scale), down = Mth.ceil(rows * SLOT * scale);
        // A narrow slice still needs room for its name.
        int step = Math.max(across, layers.stream().mapToInt(l -> font.width(l.name())).max().orElse(0)) + 10, perRow = Math.max(1, (width + 10) / step);
        for (int i = 0; i < layers.size(); i += perRow) {
            var row = layers.subList(i, Math.min(layers.size(), i + perRow));
            int indent = (width + 10 - row.size() * step) / 2;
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
                            hovered = Screen.getTooltipFromItem(minecraft, stack);
                    }
                    g.pose().popPose();
                }
            }));
        }
    }

    private void addRitual(List<Block> out, GuideBook.Ritual ritual) {
        RitualRecipe recipe = ritual.recipe();
        Component name = RitualContent.ritualName(ritual.id()).copy().withStyle(ChatFormatting.BOLD);
        List<FormattedCharSequence> above = font.split(name, width);
        List<FormattedCharSequence> below = font.split(Component.translatable("guide.aetherworks.rituals.cost", recipe.aether(), GuideBook.ritualEffect(recipe)), width);
        // On a narrow page the offerings take more than one row, and the result may need one too.
        int indent = SLOT + 13, offerings = recipe.pedestals().size(), perRow = Math.max(1, (width - indent) / SLOT);
        int lastRow = offerings - (offerings - 1) / perRow * perRow;
        boolean resultBelow = !recipe.result().isEmpty() && indent + lastRow * SLOT + 14 + SLOT > width;
        int rows = Math.ceilDiv(offerings, perRow) + (resultBelow ? 1 : 0);
        out.add(new Block((above.size() + below.size()) * LINE + rows * SLOT + 4, 7, false, (g, x, y, mx, my) -> {
            for (int i = 0; i < above.size(); i++) g.drawString(font, above.get(i), x, y + i * LINE, INK, false);
            int row = y + above.size() * LINE;
            lock(g, x + font.width(above.getLast()) + 4, row - LINE, ritual.id(), mx, my);
            // The altar's item is set apart from the offerings.
            slot(g, x, row, cycle(recipe.center().getItems()), mx, my);
            g.drawString(font, "+", x + SLOT + 4, row + 5, FADED, false);
            int at = x + indent;
            for (int i = 0; i < offerings; i++) at = slot(g, x + indent + i % perRow * SLOT, row + i / perRow * SLOT, cycle(recipe.pedestals().get(i).getItems()), mx, my);
            int last = row + (rows - 1) * SLOT;
            if (!recipe.result().isEmpty()) {
                if (resultBelow) at = x + indent;
                arrow(g, at + 2, last + 9);
                slot(g, at + 14, last, recipe.result(), mx, my);
            }
            for (int i = 0; i < below.size(); i++) g.drawString(font, below.get(i), x, last + SLOT + 3 + i * LINE, INK, false);
        }));
    }

    /** Draws a slot, notes its tooltip if the mouse is over it, and returns the x of the next one. */
    public int slot(GuiGraphics g, int x, int y, ItemStack stack, int mouseX, int mouseY) {
        cell(g, x, y);
        if (!stack.isEmpty()) {
            g.renderItem(stack, x + 1, y + 1);
            g.renderItemDecorations(font, stack, x + 1, y + 1);
            if (isOver(x, y, mouseX, mouseY)) hovered = Screen.getTooltipFromItem(minecraft, stack);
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
        return isOver(x, y, SLOT, SLOT, mouseX, mouseY);
    }

    private boolean isOver(int x, int y, int w, int h, int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h && mouseY >= top && mouseY < top + height;
    }

    public static void cell(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + SLOT - 1, y + SLOT - 1, CELL_DARK);
        g.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, CELL);
    }

    /** Small arrow, 10 wide, centred on y. */
    private static void arrow(GuiGraphics g, int x, int y) {
        g.fill(x, y - 1, x + 6, y + 1, FADED);
        for (int i = 0; i < 4; i++) g.fill(x + 6 + i, y - 4 + i, x + 7 + i, y + 4 - i, FADED);
    }

    /** Shows each choice for a second. */
    public static ItemStack cycle(ItemStack[] choices) {
        return choices.length == 0 ? ItemStack.EMPTY : choices[(int) (Util.getMillis() / 1000 % choices.length)];
    }

    // ---- Research ----

    /** What the recipe or ritual makes. A ritual that makes nothing is shown by the item on its altar. Empty if this world has no such recipe. */
    public static ItemStack result(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        if (level == null) return ItemStack.EMPTY;
        return level.getRecipeManager().byKey(id).map(holder -> {
            ItemStack result = holder.value() instanceof RitualRecipe ritual ? ritual.result() : holder.value().getResultItem(level.registryAccess());
            return result.isEmpty() && holder.value() instanceof RitualRecipe ritual ? cycle(ritual.center().getItems()) : result;
        }).orElse(ItemStack.EMPTY);
    }

    /** Whether this is a ritual that makes nothing, so that {@link #result} is only one of its offerings. */
    public static boolean isBareRitual(ResourceLocation id) {
        var level = Minecraft.getInstance().level;
        return level != null && level.getRecipeManager().byKey(id).map(holder -> holder.value() instanceof RitualRecipe ritual && ritual.result().isEmpty()).orElse(false);
    }

    /** A padlock, if the player cannot make this yet. */
    private void lock(GuiGraphics g, int x, int y, ResourceLocation recipe, int mouseX, int mouseY) {
        Entry entry = LockClient.missing(recipe);
        if (entry == null) return;
        BookSign.LOCK.draw(g, x, y, FADED);
        hover(x, y, BookSign.SIZE, BookSign.SIZE, mouseX, mouseY, Component.translatable("gui.aetherworks.journal.needs", entry.title()));
    }
}
