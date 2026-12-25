package com.aetherworks.client;

import com.aetherworks.network.Conduit;
import com.aetherworks.network.ConduitMenu;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.SideSettings;
import com.aetherworks.network.SideSettings.Control;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Settings of a conduit. Tabs on the left switch between the conduits in the block. */
public class ConduitScreen extends AbstractContainerScreen<ConduitMenu> {
    private static final int TAB_X = -25, TAB_WIDTH = 28, TAB_HEIGHT = 24, TAB_STEP = 25;
    private static final int SIDES_Y = 17, MODE_Y = 34, NUMBERS_Y = 50, CONTROL_Y = 66, TOGGLES_Y = 104;
    private static final int VALUE_X = 62, HEIGHT = 14, COLOUR_X = 132, SWATCH = 14;

    /** What depends on the settings is worked out again every frame. */
    private final List<Runnable> updates = new ArrayList<>();
    /** Buttons that show a colour, with the colour to show. */
    private record Swatch(Button button, java.util.function.IntSupplier colour) {}
    private final List<Swatch> swatches = new ArrayList<>();

    public ConduitScreen(ConduitMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = ConduitMenu.INVENTORY_Y + 82;
    }

    @Override
    protected void init() {
        super.init();
        updates.clear();
        swatches.clear();
        for (Direction side : Direction.values()) {
            Component name = text("side." + side.getName());
            button(8 + side.ordinal() * 27, SIDES_Y, 25, ConduitMenu.SIDE + side.ordinal(), b -> b.active = menu.side() != side)
                    .setMessage(name);
        }
        button(VALUE_X, MODE_Y, 106, ConduitMenu.MODE, b -> {
            b.setMessage(settings().mode.text(kind()));
            tip(b, "mode" + (kind() == PipeKind.REDSTONE ? ".redstone" : ""));
        });
        Consumer<Button> priority = b -> {
            b.visible = kind() != PipeKind.REDSTONE;
            tip(b, "priority");
        };
        button(VALUE_X, NUMBERS_Y, 14, ConduitMenu.PRIORITY_DOWN, priority.andThen(b -> b.active = settings().priority > 0)).setMessage(Component.literal("-"));
        button(VALUE_X + 28, NUMBERS_Y, 14, ConduitMenu.PRIORITY_UP, priority.andThen(b -> b.active = settings().priority < SideSettings.MAX_PRIORITY)).setMessage(Component.literal("+"));
        swatch(COLOUR_X + 22, NUMBERS_Y, ConduitMenu.CHANNEL_UP, () -> settings().channel, "channel", () -> true);
        button(VALUE_X, CONTROL_Y, 88, ConduitMenu.CONTROL, b -> {
            b.visible = kind() != PipeKind.REDSTONE;
            b.setMessage(settings().control.text());
            tip(b, "control");
        });
        // Without a redstone conduit in the block there are no colours to choose from.
        swatch(COLOUR_X + 22, CONTROL_Y, ConduitMenu.SIGNAL_UP, () -> settings().signal, "signal",
                () -> kind() != PipeKind.REDSTONE && settings().control != Control.ALWAYS && menu.bundle().conduit(PipeKind.REDSTONE) != null);
        button(8, TOGGLES_Y, 79, ConduitMenu.DENY, b -> {
            b.visible = kind().hasFilter();
            b.setMessage(text(settings().deny ? "deny" : "allow"));
            tip(b, "deny");
        });
        button(89, TOGGLES_Y, 79, ConduitMenu.EXACT, b -> {
            b.visible = kind().hasFilter();
            b.setMessage(text(settings().exact ? "exact" : "same_item"));
            tip(b, "exact");
        });
        updates.forEach(Runnable::run);
    }

    private PipeKind kind() {
        return menu.conduit().kind;
    }

    private SideSettings settings() {
        return menu.settings();
    }

    private static Component text(String key) {
        return Component.translatable("gui.aetherworks.conduit." + key);
    }

    private static void tip(Button button, String key) {
        button.setTooltip(Tooltip.create(text(key + ".hint")));
    }

    private Button button(int x, int y, int width, int id, Consumer<Button> update) {
        Button button = addRenderableWidget(Button.builder(Component.empty(), b -> press(id)).bounds(leftPos + x, topPos + y, width, HEIGHT).build());
        updates.add(() -> update.accept(button));
        return button;
    }

    private void swatch(int x, int y, int id, java.util.function.IntSupplier colour, String hint, java.util.function.BooleanSupplier visible) {
        Button button = button(x, y, SWATCH, id, b -> {
            b.visible = visible.getAsBoolean();
            b.setTooltip(Tooltip.create(Component.translatable("color.minecraft." + DyeColor.byId(colour.getAsInt()).getName()).append("\n").append(text(hint + ".hint"))));
        });
        swatches.add(new Swatch(button, colour));
    }

    private void press(int id) {
        // Changes the view here at once. Settings come back from the server.
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updates.forEach(Runnable::run);
    }

    private List<Conduit> tabs() {
        return List.copyOf(menu.bundle().conduits());
    }

    public Rect2i tabArea() {
        return new Rect2i(leftPos + TAB_X, topPos + 6, -TAB_X, tabs().size() * TAB_STEP);
    }

    private int tabAt(double mouseX, double mouseY) {
        for (int i = 0; i < tabs().size(); i++) if (isHovering(TAB_X, 6 + i * TAB_STEP, TAB_WIDTH - 4, TAB_HEIGHT, mouseX, mouseY)) return i;
        return -1;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        List<Conduit> tabs = tabs();
        for (int i = 0; i < tabs.size(); i++) if (tabs.get(i) != menu.conduit()) GuiParts.panel(g, leftPos + TAB_X + 2, topPos + 6 + i * TAB_STEP, TAB_WIDTH, TAB_HEIGHT);
        GuiParts.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (int i = 0; i < tabs.size(); i++) {
            int x = leftPos + TAB_X, y = topPos + 6 + i * TAB_STEP;
            // The chosen tab joins the window.
            if (tabs.get(i) == menu.conduit()) {
                GuiParts.panel(g, x, y, TAB_WIDTH, TAB_HEIGHT);
                g.fill(leftPos, y + 2, leftPos + 4, y + TAB_HEIGHT - 2, 0xFFC6C6C6);
            }
            g.renderItem(tabs.get(i).asItem(), x + 5, y + 4);
        }
        for (Slot slot : menu.slots) if (slot.isActive()) GuiParts.slot(g, leftPos + slot.x, topPos + slot.y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        label(g, menu.conduit().asItem().getHoverName(), 8, 6);
        label(g, text("mode"), 8, MODE_Y + 3);
        if (kind() != PipeKind.REDSTONE) {
            label(g, text("priority"), 8, NUMBERS_Y + 3);
            Component value = Component.literal(Integer.toString(settings().priority));
            label(g, value, VALUE_X + 21 - font.width(value) / 2, NUMBERS_Y + 3);
            label(g, text("control"), 8, CONTROL_Y + 3);
        }
        label(g, text("channel"), COLOUR_X + 18 - font.width(text("channel")), NUMBERS_Y + 3);
    }

    private void label(GuiGraphics g, Component text, int x, int y) {
        g.drawString(font, text, x, y, GuiParts.TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        for (Swatch swatch : swatches) {
            Button b = swatch.button;
            if (b.visible) g.fill(b.getX() + 2, b.getY() + 2, b.getX() + b.getWidth() - 2, b.getY() + b.getHeight() - 2,
                    0xFF000000 | DyeColor.byId(swatch.colour.getAsInt()).getTextureDiffuseColor());
        }
        renderTooltip(g, mouseX, mouseY);
        int tab = tabAt(mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        if (tab >= 0) g.renderTooltip(font, tabs().get(tab).asItem().getHoverName(), mouseX, mouseY);
        else if (hoveredSlot != null && hoveredSlot.index < SideSettings.FILTER_SLOTS && !hoveredSlot.hasItem())
            g.renderTooltip(font, font.split(text(kind().isFluid() ? "filter.fluid.hint" : "filter.hint"), 170), mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tab = tabAt(mouseX, mouseY);
        if (tab >= 0) {
            press(ConduitMenu.KIND + tabs().get(tab).kind.ordinal());
            updates.forEach(Runnable::run);
            return true;
        }
        // Right-click goes back through the colours.
        if (button == 1) for (Swatch swatch : swatches) {
            if (!swatch.button.visible || !swatch.button.isMouseOver(mouseX, mouseY)) continue;
            press(swatch == swatches.getFirst() ? ConduitMenu.CHANNEL_DOWN : ConduitMenu.SIGNAL_DOWN);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button) && tabAt(mouseX, mouseY) < 0;
    }
}
