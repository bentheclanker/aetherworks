package com.aetherworks.client.archive;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.block.AnnexBlockEntity;
import com.aetherworks.archive.block.ConnectorBlockEntity.Status;
import com.aetherworks.archive.block.ConnectorMenu;
import com.aetherworks.archive.block.DispatcherBlockEntity;
import com.aetherworks.archive.block.ShelfMenu;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.vault.VaultScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/** Settings of an Intake, Dispatcher or Annex. A Dispatcher has settings for each sample, and shows those of the chosen one. */
public class ConnectorScreen extends FilterScreen<ConnectorMenu> {
    private static final int CHOSEN = 0xFFF0A848;

    @Nullable private final DispatcherBlockEntity dispatcher;
    private int chosen;

    public ConnectorScreen(ConnectorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, ConnectorMenu.FILTER_Y, ConnectorMenu.INVENTORY_Y);
        dispatcher = menu.connector instanceof DispatcherBlockEntity d ? d : null;
    }

    @Override
    void buttons() {
        if (dispatcher != null) {
            button(8, 38, 160, "keep", () -> press(DispatcherBlockEntity.button(chosen, DispatcherBlockEntity.MODE)), b -> {
                b.setMessage(chosenKey() == null ? text("choose") : amount(chosen));
                b.active = chosenKey() != null;
            });
            button(8, 54, 20, "amount", () -> change(DispatcherBlockEntity.LESS, DispatcherBlockEntity.MUCH_LESS), b -> {
                b.setMessage(Component.literal("-"));
                b.active = chosenKey() != null && dispatcher.kept(chosen) > 0;
            });
            button(30, 54, 116, "order", () -> press(DispatcherBlockEntity.button(chosen, DispatcherBlockEntity.ORDER)), b -> {
                b.setMessage(text(dispatcher.orders(chosen) ? "order" : "no_order"));
                b.active = chosenKey() != null;
            });
            button(148, 54, 20, "amount", () -> change(DispatcherBlockEntity.MORE, DispatcherBlockEntity.MUCH_MORE), b -> {
                b.setMessage(Component.literal("+"));
                b.active = chosenKey() != null && dispatcher.kept(chosen) > 0;
            });
        } else filterButtons(38);
        if (menu.connector instanceof AnnexBlockEntity annex) priorityButtons(54, ShelfMenu.LOWER, ShelfMenu.HIGHER, annex::priority);
        else button(8, dispatcher == null ? 54 : 70, 160, "control", () -> press(ConnectorMenu.CONTROL), b -> b.setMessage(menu.connector.control.text()));
    }

    @Nullable
    private ArchiveKey chosenKey() {
        return menu.filter().get(chosen);
    }

    private void change(int little, int much) {
        press(DispatcherBlockEntity.button(chosen, hasShiftDown() ? much : little));
    }

    private Component amount(int slot) {
        int kept = dispatcher.kept(slot);
        return kept == 0 ? text("send_always") : text(menu.filter().get(slot).isFluid() ? "keep_fluid" : "keep", VaultScreen.number(kept));
    }

    /** The first click chooses a sample of a Dispatcher, and the second clears it. */
    @Override
    void clickSample(int slot) {
        if (dispatcher == null || slot == chosen || menu.filter().get(slot) == null) super.clickSample(slot);
        chosen = slot;
    }

    @Override
    void overSample(GuiGraphics g, int slot, int x, int y) {
        if (dispatcher != null && slot == chosen) g.renderOutline(x - 1, y - 1, 18, 18, CHOSEN);
    }

    @Override
    void describeSample(int slot, List<Component> lines) {
        if (dispatcher == null) return;
        lines.add(amount(slot).copy().withColor(0xAAAAAA));
        if (dispatcher.orders(slot)) lines.add(text("order").copy().withColor(0xAAAAAA));
    }

    @Override
    String sampleHint() {
        return dispatcher == null ? "sample.hint" : "send.hint";
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        super.renderLabels(g, mouseX, mouseY);
        Status status = menu.status();
        boolean good = status == Status.IDLE || status == Status.WORKING;
        String key = menu.connector instanceof AnnexBlockEntity && status == Status.WORKING ? "status.showing" : "status." + status.name().toLowerCase(Locale.ROOT);
        var lines = font.split(text(key), menu.connector.hasUpgrades() ? 138 : 160);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 8, 88 + i * 10, good ? GuiParts.TEXT : GuiParts.WARNING, false);
    }
}
