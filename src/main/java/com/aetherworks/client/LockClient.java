package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.research.ClientResearch;
import com.aetherworks.research.Entry;
import com.aetherworks.research.Journal;
import com.aetherworks.research.LockNoticePayload;
import com.aetherworks.research.ResearchLocks;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** The padlock on the result slot of a refused recipe, and the line in the tooltips of items that need research. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class LockClient {
    public static final int PADLOCK_WIDTH = 8, PADLOCK_HEIGHT = 10;
    private static final int BOLT = 0xFF4A4A4A, BODY = 0xFFE0A83A, BODY_DARK = 0xFFA8741C, KEYHOLE = 0xFF3A2A10;

    /** Null until somebody asks. Tooltips may be made by another thread, for searches, so a finished map is put here and never changed. */
    @Nullable private static volatile Map<Item, Entry> products;

    // ---- What is locked ----

    /** The entry that this client's player still needs for the recipe or ritual, or null. The server decides; this is only for showing. */
    @Nullable
    public static Entry missing(ResourceLocation recipe) {
        Entry lock = Journal.lockOf(recipe);
        return lock != null && isMissing(lock, Minecraft.getInstance().player) ? lock : null;
    }

    /** Whether this world has no locks. The entries then unlock nothing. */
    static boolean isOff() {
        return AetherConfig.SERVER_SPEC.isLoaded() && !AetherConfig.RESEARCH_LOCKS.get();
    }

    private static boolean isMissing(Entry lock, @Nullable Player player) {
        return player != null && !player.isCreative() && AetherConfig.SERVER_SPEC.isLoaded() && AetherConfig.RESEARCH_LOCKS.get() && !ClientResearch.book.done().contains(lock.id());
    }

    @SubscribeEvent
    static void recipes(RecipesUpdatedEvent event) {
        products = null;
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        products = null;
    }

    // ---- Showing it ----

    /** Small padlock, 8 by 10. */
    public static void padlock(GuiGraphics g, int x, int y) {
        g.fill(x + 2, y, x + 6, y + 1, BOLT);
        g.fill(x + 1, y + 1, x + 3, y + 4, BOLT);
        g.fill(x + 5, y + 1, x + 7, y + 4, BOLT);
        g.fill(x, y + 4, x + PADLOCK_WIDTH, y + PADLOCK_HEIGHT, BODY);
        g.fill(x, y + 9, x + PADLOCK_WIDTH, y + PADLOCK_HEIGHT, BODY_DARK);
        g.fill(x + 3, y + 6, x + 5, y + 8, KEYHOLE);
    }

    /** The entry that this window says is missing, or null. The server says when the notice ends. A notice of a window that was closed meanwhile has another number. */
    @Nullable
    private static Entry noticed(AbstractContainerScreen<?> screen) {
        LockNoticePayload notice = ClientResearch.notice;
        return notice.entry().isEmpty() || screen.getMenu().containerId != notice.containerId() ? null : Journal.get(notice.entry());
    }

    /** The empty result slot that carries the padlock, or null. */
    @Nullable
    private static Slot markedSlot(AbstractContainerScreen<?> screen) {
        for (Slot slot : screen.getMenu().slots)
            if (slot.container instanceof ResultContainer) return slot.isActive() && !slot.hasItem() ? slot : null;
        return null;
    }

    private static boolean pointsAt(AbstractContainerScreen<?> screen, Slot slot, double mouseX, double mouseY) {
        double x = mouseX - screen.getGuiLeft() - slot.x, y = mouseY - screen.getGuiTop() - slot.y;
        return x >= -1 && x < 17 && y >= -1 && y < 17 && screen.getMenu().getCarried().isEmpty();
    }

    @SubscribeEvent
    static void slotMark(ContainerScreenEvent.Render.Foreground event) {
        var screen = event.getContainerScreen();
        Entry entry = noticed(screen);
        Slot slot = entry == null ? null : markedSlot(screen);
        if (slot == null) return;
        // The corner of the window is the origin here, but not for the mouse.
        padlock(event.getGuiGraphics(), slot.x + (16 - PADLOCK_WIDTH) / 2, slot.y + (16 - PADLOCK_HEIGHT) / 2);
        if (pointsAt(screen, slot, event.getMouseX(), event.getMouseY()))
            screen.setTooltipForNextRenderPass(Component.translatable("tooltip.aetherworks.research_first", entry.title(), JournalClient.JOURNAL.getTranslatedKeyMessage()));
    }

    /** The key that the tooltip of the padlock names. It works only while that tooltip shows, and never while a search box takes the letters. */
    @SubscribeEvent
    static void key(ScreenEvent.KeyPressed.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen) || !JournalClient.JOURNAL.matches(event.getKeyCode(), event.getScanCode())) return;
        Entry entry = noticed(screen);
        Slot slot = entry == null ? null : markedSlot(screen);
        Minecraft minecraft = screen.getMinecraft();
        if (slot == null || minecraft.player == null) return;
        double scale = minecraft.getWindow().getGuiScale();
        if (!pointsAt(screen, slot, minecraft.mouseHandler.xpos() / scale, minecraft.mouseHandler.ypos() / scale)) return;
        // Closed properly, so that the server gives the ingredients back.
        minecraft.player.closeContainer();
        minecraft.setScreen(JournalScreen.openAt(entry.id()));
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void tooltip(ItemTooltipEvent event) {
        Player player = event.getEntity();
        if (player == null || !player.level().isClientSide) return;
        Map<Item, Entry> known = products;
        if (known == null) products = known = ResearchLocks.products(player.level().getRecipeManager(), player.level().registryAccess());
        Entry entry = known.get(event.getItemStack().getItem());
        if (entry != null && isMissing(entry, player))
            event.getToolTip().add(Component.translatable("tooltip.aetherworks.research_needed", entry.title()).withStyle(ChatFormatting.GOLD));
    }

    private LockClient() {}
}
