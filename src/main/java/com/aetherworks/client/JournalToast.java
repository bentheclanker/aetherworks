package com.aetherworks.client;

import com.aetherworks.client.book.BookPages;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.guide.GuideContent;
import com.aetherworks.research.Entry;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Note in the corner that an entry is finished, and then what it unlocks. */
public final class JournalToast implements Toast {
    /** More at once are told in one note. Joining a team can bring dozens. */
    private static final int MOST = 3;
    private static final int TEXT_X = 30, TIME = 4000, ICONS = 7, WHITE = 0xFFFFFFFF;

    private final ItemStack icon;
    private final Component heading, text;
    private final List<ItemStack> unlocks;

    private JournalToast(ItemStack icon, Component heading, Component text, List<ItemStack> unlocks) {
        this.icon = icon;
        this.heading = heading;
        this.text = text;
        this.unlocks = unlocks;
    }

    /** For entries that were finished just now. */
    static void show(List<Entry> finished) {
        if (!AetherConfig.JOURNAL_TOASTS.get()) return;
        ToastComponent toasts = Minecraft.getInstance().getToasts();
        if (finished.size() > MOST) {
            toasts.addToast(new JournalToast(new ItemStack(GuideContent.GUIDE.get()), Component.translatable("gui.aetherworks.journal"),
                    Component.translatable("gui.aetherworks.journal.toast.many", finished.size()), List.of()));
            return;
        }
        for (Entry entry : finished)
            toasts.addToast(new JournalToast(entry.icon(), Component.translatable("gui.aetherworks.journal.toast"), entry.title(),
                    LockClient.isOff() ? List.of() : entry.unlocks().stream().map(JournalToast::picture).filter(stack -> !stack.isEmpty()).limit(ICONS).toList()));
    }

    /** The altar stands for a ritual that makes nothing. What lies on it was no secret before. */
    private static ItemStack picture(ResourceLocation unlock) {
        return BookPages.isBareRitual(unlock) ? new ItemStack(RitualContent.ALTAR.get()) : BookPages.result(unlock);
    }

    @Override
    public Visibility render(GuiGraphics g, ToastComponent toasts, long time) {
        Font font = toasts.getMinecraft().font;
        double shown = TIME * toasts.getNotificationDisplayTimeMultiplier();
        BookPages.cover(g, 0, 0, width(), height());
        g.renderFakeItem(icon, 8, 8);
        if (time >= shown && !unlocks.isEmpty()) {
            g.drawString(font, Component.translatable("gui.aetherworks.journal.toast.unlocks"), TEXT_X, 4, BookPages.BRASS_LIGHT, false);
            for (int i = 0; i < unlocks.size(); i++) g.renderFakeItem(unlocks.get(i), TEXT_X + i * 18, 13);
        } else {
            List<FormattedCharSequence> lines = font.split(text, width() - TEXT_X - 6);
            // A long title needs the room of the heading.
            if (lines.size() == 1) g.drawString(font, heading, TEXT_X, 7, BookPages.BRASS_LIGHT, false);
            for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), TEXT_X, lines.size() == 1 ? 18 : 7 + i * 10, WHITE, false);
        }
        return time >= (unlocks.isEmpty() ? shown : 2 * shown) ? Visibility.HIDE : Visibility.SHOW;
    }
}
