package com.aetherworks.client.archive;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.JobBoard.PlanState;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskView.PlanView;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** What an order needs, before it begins: what is missing, what will be made and what comes from storage. */
class PlanScreen extends DeskPopup {
    private static final String[] GROUPS = {"plan.missing", "plan.made", "plan.stored"};

    /** A heading has no amount. */
    private record Row(int group, @Nullable Amount amount) {}

    private Button start;
    private boolean done;
    @Nullable private PlanView shown;
    private List<Row> rows = List.of();

    PlanScreen(TerminalScreen<?> parent, ArchiveKey key, long amount) {
        super(parent, TerminalScreen.text("plan", TerminalScreen.amount(key, amount), key.name()), 220, 200);
    }

    @Override
    protected void init() {
        super.init();
        start = button(8, 178, 100, TerminalScreen.text("plan.start"), () -> {
            parent.send(Op.START, 0, 0);
            // Until the server has answered.
            view.plan = null;
        });
        button(112, 178, 100, TerminalScreen.text("back"), this::back);
        update();
    }

    @Override
    void back() {
        if (!done) parent.send(Op.DISCARD, 0, 0);
        done = true;
        super.back();
    }

    private void update() {
        if (shown != view.plan) {
            shown = view.plan;
            rows = new ArrayList<>();
            if (shown != null) for (int group = 0; group < GROUPS.length; group++) {
                if (shown.groups().get(group).isEmpty()) continue;
                rows.add(new Row(group, null));
                for (Amount amount : shown.groups().get(group)) rows.add(new Row(group, amount));
            }
        }
        start.active = shown != null && shown.state() == PlanState.READY;
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft.screen != this) return;
        update();
        if (!view.started && !view.lost) return;
        done = true;
        minecraft.setScreen(view.started ? new JobsScreen(parent) : parent);
        view.started = view.lost = false;
    }

    // ---- Rows ----

    @Override
    int rows() {
        return rows.size();
    }

    @Override
    int listTop() {
        return 32;
    }

    @Override
    void drawRow(GuiGraphics g, int index, int x, int y, int width) {
        Row row = rows.get(index);
        int color = row.group == 0 ? GuiParts.WARNING : GuiParts.TEXT;
        if (row.amount == null) g.drawString(font, TerminalScreen.text(GROUPS[row.group]), x + 3, y + 6, color, false);
        else drawKey(g, row.amount.key(), row.amount.key().name(), TerminalScreen.amount(row.amount.key(), row.amount.amount()), x, y, width, color);
    }

    @Override
    List<Component> describeRow(int row, int x) {
        return rows.get(row).amount == null ? null : TerminalScreen.lines(rows.get(row).amount.key());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        Component line = shown == null ? TerminalScreen.text("plan.working") : switch (shown.state()) {
            case READY -> shown.changed() ? TerminalScreen.text("plan.changed") : TerminalScreen.text("plan.aether", VaultScreen.number(shown.aether()));
            case MISSING -> TerminalScreen.text("plan.not_enough");
            case TOO_COMPLICATED -> TerminalScreen.text("plan.too_complicated");
            case WORKING -> TerminalScreen.text("plan.working");
        };
        boolean bad = shown != null && (shown.changed() || shown.state() == PlanState.MISSING || shown.state() == PlanState.TOO_COMPLICATED);
        g.drawString(font, line, left + 8, top + 19, bad ? GuiParts.WARNING : GuiParts.TEXT, false);
    }
}
