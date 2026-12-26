package com.aetherworks.client.archive;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.JobBoard.JobState;
import com.aetherworks.archive.JobBoard.Step;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskView.JobEntry;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Everything that is being made, and what is kept in stock. A click on a job shows its steps. */
class JobsScreen extends DeskPopup {
    /** Width of the cross at the end of a row. */
    private static final int CROSS = 16;

    /** One of a job, a step of it, or something kept in stock. */
    private record Row(@Nullable JobEntry job, @Nullable Step step, int place, @Nullable Amount kept) {}

    private boolean stock;
    private final Set<UUID> open = new HashSet<>();
    private Button jobsTab, stockTab;
    private List<Row> rows = List.of();
    /** Hidden by a question, but still open. */
    private boolean asking;

    JobsScreen(TerminalScreen<?> parent) {
        this(parent, false);
    }

    JobsScreen(TerminalScreen<?> parent, boolean stock) {
        super(parent, TerminalScreen.text("jobs"), 250, 206);
        this.stock = stock;
    }

    @Override
    protected void init() {
        super.init();
        asking = false;
        parent.send(Op.WATCH, 0, 1);
        jobsTab = button(8, 184, 76, TerminalScreen.text("jobs"), () -> show(false));
        stockTab = button(87, 184, 76, TerminalScreen.text("stock"), () -> show(true));
        button(166, 184, 76, TerminalScreen.text("back"), this::back);
        show(stock);
    }

    private void show(boolean stock) {
        if (this.stock != stock) scroll = 0;
        this.stock = stock;
        jobsTab.active = stock;
        stockTab.active = !stock;
        update();
    }

    @Override
    public void removed() {
        if (!asking) parent.send(Op.WATCH, 0, 0);
    }

    @Override
    public void tick() {
        super.tick();
        update();
    }

    private void update() {
        List<Row> next = new ArrayList<>();
        if (stock) view.stock.forEach((place, amount) -> next.add(new Row(null, null, place, amount)));
        else for (JobEntry job : view.jobs) {
            next.add(new Row(job, null, 0, null));
            if (open.contains(job.id())) for (Step step : job.steps()) next.add(new Row(job, step, 0, null));
        }
        rows = next;
    }

    // ---- Rows ----

    @Override
    int rows() {
        return rows.size();
    }

    /** What still lies in machines and can only be given up. */
    private static boolean isStuck(JobEntry job) {
        return job.state() == JobState.CANCELLING && job.steps().stream().anyMatch(s -> s.running() > 0);
    }

    private static boolean hasCross(Row row) {
        return row.step == null && (row.job == null || row.job.state() != JobState.CANCELLING && row.job.state() != JobState.NO_ROOM || isStuck(row.job));
    }

    @Override
    void drawRow(GuiGraphics g, int index, int x, int y, int width) {
        Row row = rows.get(index);
        if (hasCross(row)) GuiParts.cross(g, x + width - 13, y + 5);
        if (row.kept != null) drawKey(g, row.kept.key(), row.kept.key().name(), TerminalScreen.amount(row.kept.key(), row.kept.amount()), x, y, width - CROSS, GuiParts.TEXT);
        else if (row.step != null) {
            Step step = row.step;
            Component right = step.waiting() != null ? TerminalScreen.text("step.waiting", VaultScreen.number(step.left())) : TerminalScreen.text("step", VaultScreen.number(step.running()), VaultScreen.number(step.left()));
            drawKey(g, step.result(), step.result().name(), right, x + 12, y, width - 12, step.waiting() != null ? GuiParts.WARNING : GuiParts.TEXT);
        } else {
            JobEntry job = row.job;
            Component right = job.state() == JobState.RUNNING ? TerminalScreen.text("job.done", VaultScreen.number(job.done()), TerminalScreen.amount(job.key(), job.amount()))
                    : TerminalScreen.text("job." + TerminalScreen.lower(job.state()));
            drawKey(g, job.key(), job.key().name(), right, x, y, width - CROSS, job.state() == JobState.RUNNING ? GuiParts.TEXT : GuiParts.WARNING);
        }
    }

    @Override
    List<Component> describeRow(int index, int x) {
        Row row = rows.get(index);
        if (hasCross(row) && x >= rowWidth() - CROSS)
            return List.of(TerminalScreen.text(row.kept != null ? "stock.stop" : isStuck(row.job) ? "job.forget" : "job.cancel"));
        List<Component> lines = new ArrayList<>();
        if (row.kept != null) {
            lines.add(row.kept.key().name());
            lines.add(TerminalScreen.grey("stock.hint"));
        } else if (row.step != null) {
            lines.add(row.step.result().name());
            if (row.step.waiting() != null) lines.add(row.step.waiting().copy().withColor(0xFF9080));
        } else {
            lines.add(row.job.key().name());
            lines.add(TerminalScreen.grey("job.done", VaultScreen.number(row.job.done()), TerminalScreen.amount(row.job.key(), row.job.amount())));
            lines.add(row.job.owner().isEmpty() ? TerminalScreen.grey("job.automatic") : TerminalScreen.grey("job.owner", row.job.owner()));
            // The first reason, so that nobody has to open the job for it.
            row.job.steps().stream().map(Step::waiting).filter(Objects::nonNull).findFirst().ifPresent(why -> lines.add(why.copy().withColor(0xFF9080)));
            lines.add(TerminalScreen.grey("job.steps"));
        }
        return lines;
    }

    @Override
    void clickRow(int index, int x) {
        Row row = rows.get(index);
        if (hasCross(row) && x >= rowWidth() - CROSS) {
            if (row.kept != null) parent.send(Op.STOP_KEEPING, 0, row.place);
            else if (isStuck(row.job)) forget(row.job);
            else parent.send(Op.CANCEL, 0, 0, row.job.id());
        } else if (row.job != null && row.step == null) {
            if (!open.remove(row.job.id())) open.add(row.job.id());
            update();
        }
    }

    /** Asks first, and names what will be given up. */
    private void forget(JobEntry job) {
        MutableComponent names = Component.empty();
        for (Step step : job.steps()) if (step.running() > 0) {
            if (!names.getSiblings().isEmpty()) names.append(", ");
            names.append(TerminalScreen.text("job.running", VaultScreen.number(step.running()), step.result().name()));
        }
        asking = true;
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) parent.send(Op.ABANDON, 0, 0, job.id());
            minecraft.setScreen(this);
        }, TerminalScreen.text("job.forget"), TerminalScreen.text("job.forget.question", names)));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        if (rows.isEmpty()) {
            int y = top + 60;
            for (var line : font.split(TerminalScreen.text(stock ? "stock.none" : "jobs.none"), 220)) {
                g.drawString(font, line, left + 125 - font.width(line) / 2, y, GuiParts.TEXT, false);
                y += 10;
            }
        } else if (!stock && view.jobCount > view.jobs.size()) {
            Component more = TerminalScreen.text("jobs.more", view.jobCount - view.jobs.size());
            g.drawString(font, more, left + 242 - font.width(more), top + 7, GuiParts.TEXT, false);
        }
    }
}
