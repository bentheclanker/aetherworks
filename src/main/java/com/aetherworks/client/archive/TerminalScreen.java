package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.menu.DeskAction;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskSettings;
import com.aetherworks.archive.menu.DeskView;
import com.aetherworks.archive.menu.DeskView.Entry;
import com.aetherworks.archive.menu.TerminalMenu;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** The list of everything in an archive. On a high screen the window grows upwards and shows more rows. */
public class TerminalScreen<T extends TerminalMenu> extends AbstractContainerScreen<T> {
    private static final int COLUMNS = 9, CELL = 18, LIST_X = 8, LIST_Y = 23, BAR_X = 174, BAR_WIDTH = 12, HANDLE = 12;
    private static final int MOST_MORE_ROWS = 6, MARGIN = 6;

    protected final DeskView view;
    private final int baseRows;
    private int moreRows, scroll;
    private EditBox searchBox;
    private String search = "";
    private boolean draggingBar, pressedList;
    /** Mouse buttons that were pressed here and not released yet, one bit for each. */
    private int pressed;

    public TerminalScreen(T menu, Inventory inventory, Component title) {
        this(menu, inventory, title, TerminalMenu.ROWS, TerminalMenu.INVENTORY_Y);
    }

    protected TerminalScreen(T menu, Inventory inventory, Component title, int rows, int inventoryY) {
        super(menu, inventory, title);
        baseRows = rows;
        view = menu.view;
        view.setTooltips(key -> key instanceof ItemKey item
                ? getTooltipFromItem(Minecraft.getInstance(), item.stack(1)).stream().map(Component::getString).collect(Collectors.joining(" ")) : key.name().getString());
        imageWidth = 194;
        imageHeight = inventoryY + 82;
        inventoryLabelY = inventoryY - 10;
    }

    static Component text(String key, Object... args) {
        return Component.translatable("gui.aetherworks.desk." + key, args);
    }

    void send(Op op, int entry, long amount) {
        send(op, entry, amount, null);
    }

    void send(Op op, int entry, long amount, @Nullable UUID job) {
        PacketDistributor.sendToServer(new DeskAction(menu.containerId, op, entry, amount, Optional.ofNullable(job)));
    }

    // ---- Parts ----

    /** Slots keep their place in the window, so additional rows are above its corner. */
    private int top() {
        return topPos - moreRows * CELL;
    }

    private int rows() {
        return baseRows + moreRows;
    }

    @Override
    protected void init() {
        super.init();
        pressed = 0;
        moreRows = Mth.clamp((height - imageHeight - 2 * MARGIN) / CELL, 0, MOST_MORE_ROWS);
        topPos = (height - imageHeight + moreRows * CELL) / 2;
        searchBox = new EditBox(font, leftPos + LIST_X, top() + 6, 100, 13, text("search"));
        searchBox.setMaxLength(64);
        searchBox.setValue(search);
        searchBox.setHint(text("search").copy().withStyle(ChatFormatting.DARK_GRAY));
        searchBox.setResponder(value -> {
            search = value;
            scroll = 0;
            view.search(value);
        });
        addRenderableWidget(searchBox);
        icon(112, () -> "sort_" + view.settings().sort().getSerializedName(), () -> text("sort." + view.settings().sort().getSerializedName()),
                () -> change(new DeskSettings(view.settings().sort().next(), view.settings().descending(), view.settings().show())));
        icon(130, () -> view.settings().descending() ? "descending" : "ascending", () -> text(view.settings().descending() ? "descending" : "ascending"),
                () -> change(new DeskSettings(view.settings().sort(), !view.settings().descending(), view.settings().show())));
        icon(148, () -> "show_" + view.settings().show().getSerializedName(), () -> text("show." + view.settings().show().getSerializedName()),
                () -> change(new DeskSettings(view.settings().sort(), view.settings().descending(), view.settings().show().next())));
        icon(166, () -> "jobs", () -> text("jobs"), () -> {
            if (view.online()) minecraft.setScreen(new JobsScreen(this));
        });
        view.update(false);
    }

    private void icon(int x, Supplier<String> icon, Supplier<Component> hint, Runnable press) {
        addRenderableWidget(new IconButton(leftPos + x, top() + 5, icon, hint, press));
    }

    private void change(DeskSettings settings) {
        view.setSettings(settings);
        PacketDistributor.sendToServer(settings);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        // While shift is down the list holds still, so that clicking again and again meets the same thing.
        view.update(hasShiftDown() && isOverList(minecraft.mouseHandler.xpos() * width / minecraft.getWindow().getScreenWidth(),
                minecraft.mouseHandler.ypos() * height / minecraft.getWindow().getScreenHeight()));
        scrollTo(scroll);
    }

    private int lastRow() {
        return Math.max(0, Math.ceilDiv(view.shown().size(), COLUMNS) - rows());
    }

    private void scrollTo(int row) {
        scroll = Mth.clamp(row, 0, lastRow());
    }

    // ---- What is where ----

    private boolean isOverList(double x, double y) {
        return x >= leftPos + LIST_X - 1 && x < leftPos + LIST_X - 1 + COLUMNS * CELL && y >= top() + LIST_Y - 1 && y < top() + LIST_Y - 1 + rows() * CELL;
    }

    private boolean isOverBar(double x, double y) {
        return x >= leftPos + BAR_X && x < leftPos + BAR_X + BAR_WIDTH && y >= top() + LIST_Y - 1 && y < top() + LIST_Y - 1 + rows() * CELL;
    }

    /** Place on the screen, counted from the left upper corner, or -1. */
    private int cellAt(double x, double y) {
        return isOverList(x, y) ? (int) (x - leftPos - LIST_X + 1) / CELL + (int) (y - top() - LIST_Y + 1) / CELL * COLUMNS : -1;
    }

    /** The entry under the mouse, or null. */
    @Nullable
    public Entry entryAt(double x, double y) {
        int cell = cellAt(x, y), index = cell + scroll * COLUMNS;
        return cell < 0 || index >= view.shown().size() ? null : view.shown().get(index);
    }

    /** Where that entry is on the screen. */
    public Rect2i areaAt(double x, double y) {
        int cell = Math.max(0, cellAt(x, y));
        return new Rect2i(leftPos + LIST_X + cell % COLUMNS * CELL, top() + LIST_Y + cell / COLUMNS * CELL, 16, 16);
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return super.hasClickedOutside(x, y, left, top, button) && !(x >= left && x < left + imageWidth && y >= top() && y < top);
    }

    // ---- Mouse and keys ----

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        view.say(null);
        pressed |= 1 << button;
        pressedList = isOverList(x, y);
        draggingBar = isOverBar(x, y);
        boolean overSearch = searchBox.isMouseOver(x, y);
        if (!overSearch) setFocused(null);
        if (overSearch && button == 1) searchBox.setValue("");
        if (pressedList) clickList(entryAt(x, y), button);
        else if (draggingBar) dragBar(y);
        else return super.mouseClicked(x, y, button);
        return true;
    }

    private void clickList(@Nullable Entry entry, int button) {
        ItemStack carried = menu.getCarried();
        if (!view.online() || button > 2) return;
        if (!carried.isEmpty()) {
            if (button == 2) return;
            var container = carried.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
            boolean holds = container != null && !container.drain(Integer.MAX_VALUE, FluidAction.SIMULATE).isEmpty();
            boolean takes = container != null && entry != null && entry.key instanceof FluidKey fluid && entry.amount() > 0
                    && container.fill(fluid.stack((int) Math.min(Integer.MAX_VALUE, entry.amount())), FluidAction.SIMULATE) > 0;
            if (takes) send(Op.FILL, entry.number, 0);
            else if (holds && (button == 1 || entry != null && entry.key.isFluid())) send(Op.EMPTY, 0, 0);
            else send(button == 1 ? Op.STORE_ONE : Op.STORE_ALL, 0, 0);
            return;
        }
        if (entry == null) return;
        if (entry.craftable() && (button == 2 || hasControlDown() || entry.amount() == 0)) minecraft.setScreen(AmountScreen.order(this, entry));
        else if (button != 2 && !entry.key.isFluid()) send(hasShiftDown() ? Op.TAKE_TO_INVENTORY : button == 1 ? Op.TAKE_HALF : Op.TAKE_STACK, entry.number, 0);
    }

    private void dragBar(double y) {
        double free = rows() * CELL - 2 - HANDLE;
        scrollTo((int) Math.round((y - top() - LIST_Y - HANDLE / 2.0) / free * lastRow()));
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        if (draggingBar) dragBar(y);
        return draggingBar || pressedList || super.mouseDragged(x, y, button, dragX, dragY);
    }

    /**
     * What began on the list ends there. Otherwise the item that was just taken would be put down again. The same goes for what
     * began in a window over this one, or what is in the hand would fall down where its button was.
     */
    @Override
    public boolean mouseReleased(double x, double y, int button) {
        boolean here = (pressed & 1 << button) != 0;
        pressed &= ~(1 << button);
        if (here && !pressedList && !draggingBar) return super.mouseReleased(x, y, button);
        pressedList = draggingBar = false;
        return true;
    }

    /** With shift it moves single items between the list and the hand. */
    @Override
    public boolean mouseScrolled(double x, double y, double byX, double byY) {
        if (byY == 0 || !isOverList(x, y) && !isOverBar(x, y)) return super.mouseScrolled(x, y, byX, byY);
        if (!hasShiftDown()) scrollTo(scroll - (int) Math.signum(byY));
        else if (byY > 0 && !menu.getCarried().isEmpty()) send(Op.STORE_ONE, 0, 0);
        else if (byY < 0 && entryAt(x, y) instanceof Entry entry) send(Op.TAKE_ONE, entry.number, 0);
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        // Letters belong to the search while it is being written in.
        if (!searchBox.isFocused() || key == GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(key, scan, modifiers);
        searchBox.keyPressed(key, scan, modifiers);
        return true;
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        int top = top(), listTop = top + LIST_Y, x0 = leftPos + LIST_X;
        GuiParts.panel(g, leftPos, top, imageWidth, imageHeight + moreRows * CELL);
        for (Slot slot : menu.slots) if (slot.isActive()) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);

        List<Entry> shown = view.shown();
        for (int cell = 0; cell < rows() * COLUMNS; cell++) {
            int x = x0 + cell % COLUMNS * CELL, y = listTop + cell / COLUMNS * CELL, index = cell + scroll * COLUMNS;
            GuiParts.slot(g, x, y);
            if (index >= shown.size()) continue;
            Entry entry = shown.get(index);
            FilterScreen.key(g, entry.key, x, y);
            label(g, entry.amount() == 0 && entry.craftable() ? text("make").getString() : DeskView.label(entry.key, entry.amount()), x, y);
            if (entry.craftable() && entry.amount() > 0) corner(g, "+", x, y);
        }
        if (cellAt(mouseX, mouseY) >= 0) {
            Rect2i area = areaAt(mouseX, mouseY);
            renderSlotHighlight(g, area.getX(), area.getY(), 0);
        }

        int barHeight = rows() * CELL - 2, barX = leftPos + BAR_X, last = lastRow();
        g.fill(barX - 1, listTop - 1, barX + BAR_WIDTH + 1, listTop + barHeight + 1, 0xFF373737);
        g.fill(barX, listTop, barX + BAR_WIDTH, listTop + barHeight, 0xFF6E6E6E);
        int handle = listTop + (last == 0 ? 0 : (barHeight - HANDLE) * scroll / last);
        g.fill(barX, handle, barX + BAR_WIDTH, handle + HANDLE, last == 0 ? 0xFF6E6E6E : 0xFF373737);
        g.fill(barX + 1, handle + 1, barX + BAR_WIDTH - 1, handle + HANDLE - 1, last == 0 ? 0xFF8B8B8B : 0xFFC6C6C6);

        if (view.kinds() == 0) {
            Component why = text(!view.online() ? "offline" : view.loading() ? "loading" : "empty");
            var lines = font.split(why, COLUMNS * CELL - 20);
            int y = listTop + (rows() * CELL - lines.size() * 10) / 2;
            g.fill(x0 + 4, y - 5, x0 + COLUMNS * CELL - 6, y + lines.size() * 10 + 3, 0xE0202428);
            for (var line : lines) {
                g.drawString(font, line, x0 + (COLUMNS * CELL - font.width(line)) / 2, y, view.online() ? 0xFFFFFFFF : 0xFFFF9080, false);
                y += 10;
            }
        }
    }

    private float labelScale() {
        return minecraft.getWindow().getGuiScale() >= 2 ? 0.5f : 1;
    }

    /** Small, in the lower right corner of a cell, over the item. */
    void label(GuiGraphics g, String text, int x, int y) {
        label(g, text, x + 16 - font.width(text) * labelScale(), y + 16 - 7 * labelScale());
    }

    /** The same in the upper left corner. */
    private void corner(GuiGraphics g, String text, int x, int y) {
        label(g, text, (float) x, y);
    }

    private void label(GuiGraphics g, String text, float x, float y) {
        float scale = labelScale();
        g.pose().pushPose();
        g.pose().translate(x, y, 200);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, 0xFFFFFFFF, true);
        g.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiParts.TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderTooltip(g, mouseX, mouseY);
        Entry entry = menu.getCarried().isEmpty() ? entryAt(mouseX, mouseY) : null;
        if (entry != null) g.renderComponentTooltip(font, describe(entry), mouseX, mouseY);
        if (view.message() != null) g.renderTooltip(font, font.split(view.message(), 170), leftPos - 4, topPos + messageY());
    }

    /** Where messages are shown, below the upper edge of the window. */
    int messageY() {
        return inventoryLabelY;
    }

    private List<Component> describe(Entry entry) {
        List<Component> lines = lines(entry.key);
        lines.add(grey(entry.key.isFluid() ? "stored_fluid" : "stored", VaultScreen.number(entry.amount())));
        if (entry.key.isFluid()) lines.add(grey("fluid.hint"));
        if (entry.craftable()) lines.add(grey("make.hint"));
        return lines;
    }

    /** Name and tooltip of a thing. */
    static List<Component> lines(ArchiveKey key) {
        return new ArrayList<>(key instanceof ItemKey item ? getTooltipFromItem(Minecraft.getInstance(), item.stack(1)) : List.of(key.name()));
    }

    static Component grey(String key, Object... args) {
        return text(key, args).copy().withStyle(ChatFormatting.GRAY);
    }

    /** With the unit for a fluid. */
    static Component amount(ArchiveKey key, long amount) {
        return key.isFluid() ? text("millibuckets", VaultScreen.number(amount)) : Component.literal(VaultScreen.number(amount));
    }

    static String lower(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }
}
