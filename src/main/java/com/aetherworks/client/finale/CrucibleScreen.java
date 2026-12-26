package com.aetherworks.client.finale;

import com.aetherworks.client.GuiParts;
import com.aetherworks.finale.CruciblePayloads;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Asks whether somebody wants to go to the Crucible. Closing it means no, and so does waiting too long. */
final class CrucibleScreen extends Screen {
    private static final int WIDTH = 220, HEIGHT = 116, MARGIN = 10;

    private final CruciblePayloads.Ask ask;
    private int ticks, left, top;
    private boolean answered;

    CrucibleScreen(CruciblePayloads.Ask ask, int ticks) {
        super(Component.translatable("gui.aetherworks.crucible.title"));
        this.ask = ask;
        this.ticks = ticks;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        int wide = (WIDTH - 3 * MARGIN) / 2, y = top + HEIGHT - 20 - MARGIN;
        addRenderableWidget(Button.builder(Component.translatable("gui.aetherworks.crucible.go"), b -> answer(true)).bounds(left + MARGIN, y, wide, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.aetherworks.crucible.stay"), b -> answer(false)).bounds(left + 2 * MARGIN + wide, y, wide, 20).build());
    }

    private void answer(boolean yes) {
        if (!answered) PacketDistributor.sendToServer(new CruciblePayloads.Answer(ask.fight(), yes));
        answered = true;
        minecraft.setScreen(null);
    }

    @Override
    public void tick() {
        if (--ticks <= 0) minecraft.setScreen(null);
    }

    @Override
    public void onClose() {
        answer(false);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        GuiParts.panel(g, left, top, WIDTH, HEIGHT);
        g.drawString(font, title, left + MARGIN, top + MARGIN, GuiParts.TEXT, false);
        g.drawWordWrap(font, Component.translatable("gui.aetherworks.crucible.text", (ticks + 19) / 20), left + MARGIN, top + MARGIN + 15, WIDTH - 2 * MARGIN, GuiParts.TEXT);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
