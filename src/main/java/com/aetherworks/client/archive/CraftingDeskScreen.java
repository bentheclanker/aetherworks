package com.aetherworks.client.archive;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.menu.CraftingDeskMenu;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskView;
import com.aetherworks.archive.menu.WritePayload;
import com.aetherworks.client.GuiParts;
import io.netty.buffer.Unpooled;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The list with a crafting grid, which can be exchanged for a sheet on which a blueprint is laid out. Nothing on the sheet is
 * real. It exists only here until it is written.
 */
public class CraftingDeskScreen extends TerminalScreen<CraftingDeskMenu> {
    private static final int GRID_X = CraftingDeskMenu.GRID_X, GRID_Y = CraftingDeskMenu.GRID_Y, OUTPUT_X = 94, SIDE_X = 132, SIDE2_X = 150;
    private static final int INPUTS = BlueprintData.MAX_INPUTS, OUTPUTS = BlueprintData.MAX_OUTPUTS;
    /** Places of the sheet: inputs, outputs, then these two. */
    public static final int CATALYST = INPUTS + OUTPUTS, MACHINE = CATALYST + 1, PLACES = MACHINE + 1;

    private boolean sheet, processing;
    private final Amount[] places = new Amount[PLACES];
    /** What the crafting table would make from the sheet. */
    @Nullable private BlueprintData.Crafting recipe;
    private IconButton kind, write, substitutes;
    private boolean pressedPlace;
    /** The last one that was shown. JEI covers it with its own screen and only knows the menu. */
    private static WeakReference<CraftingDeskScreen> last = new WeakReference<>(null);

    public CraftingDeskScreen(CraftingDeskMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, CraftingDeskMenu.ROWS, CraftingDeskMenu.INVENTORY_Y);
    }

    @Override
    protected void init() {
        super.init();
        pressedPlace = false;
        last = new WeakReference<>(this);
        addRenderableWidget(new IconButton(leftPos + SIDE2_X, topPos + GRID_Y, () -> sheet ? "grid" : "sheet", () -> text(sheet ? "to_grid" : "to_sheet"), () -> showSheet(!sheet)));
        addRenderableWidget(new IconButton(leftPos + SIDE_X, topPos + GRID_Y, () -> "clear", () -> text(sheet ? "clear_sheet" : "clear_grid"), () -> {
            if (sheet) clear();
            else send(Op.CLEAR_GRID, 0, 0);
        }));
        substitutes = addRenderableWidget(new IconButton(leftPos + SIDE_X, topPos + GRID_Y + 18, () -> menu.substitutes() ? "substitutes" : "exact",
                () -> text(menu.substitutes() ? "substitutes" : "exact"), () -> send(Op.SUBSTITUTES, 0, 0)));
        kind = addRenderableWidget(new IconButton(leftPos + SIDE2_X, topPos + GRID_Y + 18, () -> processing ? "processing" : "crafting",
                () -> text(processing ? "processing" : "crafting"), () -> setProcessing(!processing)));
        write = addRenderableWidget(new IconButton(leftPos + CraftingDeskMenu.BLUEPRINT_X, topPos + GRID_Y + 18, () -> "write", () -> text("write"), this::write));
        showParts();
    }

    private void showParts() {
        menu.gridHidden = sheet;
        kind.visible = sheet;
        write.visible = sheet;
        substitutes.visible = !sheet || !processing;
    }

    /** The screen that belongs to an open menu, or null. */
    @Nullable
    public static CraftingDeskScreen of(CraftingDeskMenu menu) {
        CraftingDeskScreen screen = last.get();
        return screen != null && screen.menu == menu ? screen : null;
    }

    // ---- The sheet ----

    /** Whether the sheet lies over the grid, so that JEI fills it instead. */
    public boolean hasSheet() {
        return sheet;
    }

    /** An empty sheet begins with what lies in the grid. */
    private void showSheet(boolean sheet) {
        this.sheet = sheet;
        if (sheet && !processing && Arrays.stream(places).allMatch(p -> p == null)) {
            var keys = menu.gridKeys();
            for (int i = 0; i < INPUTS; i++) places[i] = keys.get(i).map(key -> new Amount(key, 1)).orElse(null);
        }
        changed();
        showParts();
    }

    private void setProcessing(boolean processing) {
        this.processing = processing;
        changed();
        showParts();
    }

    private void clear() {
        Arrays.fill(places, null);
        changed();
    }

    private void changed() {
        recipe = processing || !sheet ? null : CraftingDeskMenu.recipe(minecraft.level, grid(), menu.substitutes());
    }

    private List<Optional<ItemKey>> grid() {
        List<Optional<ItemKey>> keys = new ArrayList<>();
        for (int i = 0; i < INPUTS; i++) keys.add(places[i] != null && places[i].key() instanceof ItemKey item ? Optional.of(item) : Optional.empty());
        return keys;
    }

    /** Lays out a recipe of the crafting table, as JEI shows it. */
    public void lay(List<Optional<ItemKey>> grid) {
        Arrays.fill(places, null);
        for (int i = 0; i < INPUTS && i < grid.size(); i++) places[i] = grid.get(i).map(key -> new Amount(key, 1)).orElse(null);
        setProcessing(false);
    }

    /** Lays out what a machine does. More than fits is left out. */
    public void lay(List<Amount> inputs, List<Amount> outputs, @Nullable ItemKey catalyst, @Nullable ItemKey machine) {
        Arrays.fill(places, null);
        List<Amount> in = merge(inputs), out = merge(outputs);
        for (int i = 0; i < Math.min(INPUTS, in.size()); i++) places[i] = in.get(i);
        for (int i = 0; i < Math.min(OUTPUTS, out.size()); i++) places[INPUTS + i] = out.get(i);
        places[CATALYST] = catalyst == null ? null : new Amount(catalyst, 1);
        places[MACHINE] = machine == null ? null : new Amount(machine, 1);
        setProcessing(true);
    }

    /** Whether that place can hold such a thing. */
    public boolean takes(int place, ArchiveKey key) {
        if (!isShown(place)) return false;
        return processing && place < CATALYST || key instanceof ItemKey item && (place != MACHINE || item.item().value() instanceof BlockItem);
    }

    public void set(int place, ArchiveKey key, long amount) {
        if (!takes(place, key)) return;
        places[place] = new Amount(key, processing && place < CATALYST ? Math.clamp(amount, 1, BlueprintData.MAX_AMOUNT) : 1);
        changed();
    }

    private boolean isShown(int place) {
        return sheet && (processing || place < INPUTS);
    }

    /** Equal kinds become one. */
    private static List<Amount> merge(List<Amount> amounts) {
        Map<ArchiveKey, Long> sum = new LinkedHashMap<>();
        for (Amount amount : amounts) if (amount != null) sum.merge(amount.key(), amount.amount(), Long::sum);
        return sum.entrySet().stream().map(e -> new Amount(e.getKey(), Math.min(BlueprintData.MAX_AMOUNT, e.getValue()))).toList();
    }

    private void write() {
        BlueprintData data = recipe;
        if (processing) {
            ResourceLocation machine = places[MACHINE] == null ? null : BuiltInRegistries.BLOCK.getKey(((BlockItem) ((ItemKey) places[MACHINE].key()).item().value()).getBlock());
            data = new BlueprintData.Processing(merge(Arrays.asList(places).subList(0, INPUTS)), merge(Arrays.asList(places).subList(INPUTS, CATALYST)),
                    Optional.ofNullable(machine), Optional.ofNullable(places[CATALYST]).map(a -> (ItemKey) a.key()));
        } else if (data != null) data = new BlueprintData.Crafting(recipe.recipe(), recipe.grid(), recipe.result(), menu.substitutes());
        String problem = data == null || data.problem() != null ? processing ? "incomplete" : "no_recipe"
                : menu.getSlot(CraftingDeskMenu.BLANK).getItem().isEmpty() && menu.getSlot(CraftingDeskMenu.WRITTEN).getItem().isEmpty() ? "no_blueprint" : isTooLarge(data) ? "too_much_detail" : null;
        if (problem == null) PacketDistributor.sendToServer(new WritePayload(menu.containerId, data));
        view.say(problem == null ? null : Component.translatable("message.aetherworks.desk." + problem));
    }

    private boolean isTooLarge(BlueprintData data) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), minecraft.level.registryAccess(), ConnectionType.NEOFORGE);
        BlueprintData.STREAM_CODEC.encode(buffer, data);
        return buffer.writerIndex() > WritePayload.MAX_BYTES;
    }

    // ---- Places ----

    private int placeX(int place) {
        return leftPos + (place < INPUTS ? GRID_X + place % 3 * 18 : place < CATALYST ? OUTPUT_X + (place - INPUTS) % 2 * 18 : place == CATALYST ? SIDE_X : SIDE2_X);
    }

    private int placeY(int place) {
        return topPos + GRID_Y + (place < INPUTS ? place / 3 : place < CATALYST ? (place - INPUTS) / 2 : 2) * 18;
    }

    /** Where a place is on the screen, for JEI. */
    public Rect2i area(int place) {
        return new Rect2i(placeX(place), placeY(place), 16, 16);
    }

    private int placeAt(double x, double y) {
        for (int i = 0; i < PLACES; i++) if (isShown(i) && x >= placeX(i) - 1 && x < placeX(i) + 17 && y >= placeY(i) - 1 && y < placeY(i) + 17) return i;
        return -1;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        view.say(null);
        int place = placeAt(x, y);
        if (place < 0 || button > 2) return super.mouseClicked(x, y, button);
        ItemStack carried = menu.getCarried();
        Amount here = places[place];
        pressedPlace = true;
        if (carried.isEmpty()) {
            if (button == 2 && here != null && processing && place < CATALYST)
                minecraft.setScreen(new AmountScreen(this, text("amount"), here.key(), here.amount(), List.of(new AmountScreen.Choice(text("set"), amount -> {
                    set(place, here.key(), amount);
                    minecraft.setScreen(this);
                }))));
            else {
                places[place] = null;
                changed();
            }
            return true;
        }
        FluidStack fluid = button == 1 ? FluidUtil.getFluidContained(carried.copyWithCount(1)).orElse(FluidStack.EMPTY) : FluidStack.EMPTY;
        if (!fluid.isEmpty()) set(place, ArchiveKey.of(fluid), fluid.getAmount());
        else set(place, ArchiveKey.of(carried), button == 1 ? 1 : carried.getCount());
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (!pressedPlace) return super.mouseReleased(x, y, button);
        pressedPlace = false;
        return true;
    }

    /** Changes the amount of an input or output. */
    @Override
    public boolean mouseScrolled(double x, double y, double byX, double byY) {
        int place = placeAt(x, y);
        if (place < 0 || places[place] == null) return super.mouseScrolled(x, y, byX, byY);
        int step = (places[place].key().isFluid() ? 100 : 1) * (hasShiftDown() ? 10 : 1);
        set(place, places[place].key(), places[place].amount() + step * (long) Math.signum(byY));
        return true;
    }

    // ---- Drawing ----

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        super.renderBg(g, partialTick, mouseX, mouseY);
        GuiParts.arrow(g, leftPos + 66, topPos + GRID_Y + 18, 0);
        ItemStack blueprint = new ItemStack(CraftContent.BLUEPRINT.get());
        for (int slot : new int[]{CraftingDeskMenu.BLANK, CraftingDeskMenu.WRITTEN}) if (!menu.getSlot(slot).hasItem()) {
            int x = leftPos + menu.getSlot(slot).x, y = topPos + menu.getSlot(slot).y;
            g.renderFakeItem(blueprint, x, y);
            // Pale, because nothing is there.
            g.pose().pushPose();
            g.pose().translate(0, 0, 200);
            g.fill(x, y, x + 16, y + 16, 0xB08B8B8B);
            g.pose().popPose();
        }
        if (!sheet) return;
        for (int i = 0; i < PLACES; i++) if (isShown(i)) {
            int x = placeX(i), y = placeY(i);
            GuiParts.slot(g, x, y);
            // Blue like the paper, so that nobody takes it for the grid.
            g.fill(x, y, x + 16, y + 16, 0xFF5C74A8);
            if (places[i] == null) continue;
            FilterScreen.key(g, places[i].key(), x, y);
            if (places[i].amount() > 1) label(g, DeskView.label(places[i].key(), places[i].amount()), x, y);
        }
        if (!processing) {
            int x = leftPos + CraftingDeskMenu.RESULT_X, y = topPos + CraftingDeskMenu.RESULT_Y;
            GuiParts.slot(g, x, y);
            g.fill(x, y, x + 16, y + 16, 0xFF5C74A8);
            if (recipe != null) {
                FilterScreen.key(g, recipe.result().key(), x, y);
                if (recipe.result().amount() > 1) label(g, DeskView.label(recipe.result().key(), recipe.result().amount()), x, y);
            }
        }
    }

    @Override
    int messageY() {
        return GRID_Y + 30;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int place = placeAt(mouseX, mouseY);
        if (place < 0 || !menu.getCarried().isEmpty()) return;
        List<Component> lines = new ArrayList<>();
        String part = place < INPUTS ? "input" : place < CATALYST ? "output" : place == CATALYST ? "catalyst" : "machine";
        if (places[place] == null) lines.add(text("sheet." + part));
        else {
            lines.addAll(lines(places[place].key()));
            if (processing && place < CATALYST) {
                lines.add(TerminalScreen.amount(places[place].key(), places[place].amount()));
                lines.add(grey("sheet.amount"));
            }
        }
        g.renderComponentTooltip(font, lines, mouseX, mouseY);
    }
}
