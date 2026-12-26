package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskView.Entry;
import com.aetherworks.archive.menu.TerminalMenu;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.LongConsumer;

/** Asks for an amount: of an order, of something to keep in stock, or in a blueprint. */
class AmountScreen extends DeskPopup {
    private static final int WIDTH = 176;
    private static final int[] STEPS = {1, 10, 64};

    /** Something that can be done with the amount. */
    record Choice(Component text, LongConsumer action) {}

    private final ArchiveKey key;
    private final List<Choice> choices;
    private String typed;
    private EditBox box;
    private final Button[] buttons;

    AmountScreen(TerminalScreen<?> parent, Component title, ArchiveKey key, long amount, List<Choice> choices) {
        super(parent, title, WIDTH, 112);
        this.key = key;
        this.choices = choices;
        typed = Long.toString(amount);
        buttons = new Button[choices.size()];
    }

    static AmountScreen order(TerminalScreen<?> parent, Entry entry) {
        return new AmountScreen(parent, TerminalScreen.text("order"), entry.key, entry.key.isFluid() ? 1000 : 1, List.of(
                new Choice(TerminalScreen.text("order.next"), amount -> {
                    parent.view.plan = null;
                    parent.view.started = parent.view.lost = false;
                    parent.send(Op.PLAN, entry.number, amount);
                    parent.getMinecraft().setScreen(new PlanScreen(parent, entry.key, amount));
                }),
                new Choice(TerminalScreen.text("keep"), amount -> {
                    parent.send(Op.KEEP, entry.number, amount);
                    parent.getMinecraft().setScreen(new JobsScreen(parent, true));
                })));
    }

    @Override
    protected void init() {
        super.init();
        box = new EditBox(font, left + 58, top + 46, 60, 14, title);
        box.setMaxLength(7);
        box.setFilter(text -> text.chars().allMatch(c -> c >= '0' && c <= '9'));
        box.setValue(typed);
        box.setResponder(text -> {
            typed = text;
            check();
        });
        addRenderableWidget(box);
        setInitialFocus(box);
        // Fluids are counted in mB, so their steps are larger.
        for (int i = 0; i < STEPS.length; i++) {
            int step = key.isFluid() ? new int[]{100, 1000, 10_000}[i] : STEPS[i], x = 8 + i * 54;
            button(x, 26, 52, Component.literal("+" + VaultScreen.number(step)), () -> change(step));
            button(x, 64, 52, Component.literal("-" + VaultScreen.number(step)), () -> change(-step));
        }
        int each = (WIDTH - 16 - 2 * choices.size()) / (choices.size() + 1);
        for (int i = 0; i < choices.size(); i++) {
            Choice choice = choices.get(i);
            buttons[i] = button(8 + i * (each + 2), 88, each, choice.text, () -> choice.action.accept(amount()));
        }
        button(8 + choices.size() * (each + 2), 88, each, TerminalScreen.text("back"), this::back);
        check();
    }

    private long amount() {
        return typed.isEmpty() ? 0 : Math.min(TerminalMenu.MOST, Long.parseLong(typed));
    }

    private void change(int by) {
        // From 1 a step of 10 leads to 10, not to 11.
        long next = by > 1 && amount() == 1 ? by : amount() + by;
        box.setValue(Long.toString(Math.clamp(next, 1, TerminalMenu.MOST)));
    }

    private void check() {
        for (Button button : buttons) if (button != null) button.active = amount() > 0;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && amount() > 0) {
            choices.getFirst().action.accept(amount());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double byX, double byY) {
        change((key.isFluid() ? 100 : 1) * (int) Math.signum(byY));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        GuiParts.slot(g, left + 36, top + 45);
        FilterScreen.key(g, key, left + 36, top + 45);
        if (key.isFluid()) g.drawString(font, "mB", left + 122, top + 49, GuiParts.TEXT, false);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        if (mouseX >= left + 36 && mouseX < left + 52 && mouseY >= top + 45 && mouseY < top + 61) g.renderComponentTooltip(font, TerminalScreen.lines(key), mouseX, mouseY);
    }
}
