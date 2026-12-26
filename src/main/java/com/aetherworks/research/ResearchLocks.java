package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.menu.CraftingDeskMenu;
import com.aetherworks.config.AetherConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Which recipes a player may not use yet, and how they are told. Server thread only, apart from {@link #products}. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ResearchLocks {
    /** A recipe that a window has just refused. */
    private record Refusal(AbstractContainerMenu menu, RecipeHolder<?> recipe, Entry missing) {}

    /** What one player should see, and what their client knows of it. */
    private static final class Notice {
        /** Null if the window refuses nothing. */
        @Nullable Refusal refusal;
        LockNoticePayload sent = LockNoticePayload.NONE;
        /** The last one told by a line of text, which must not come again and again. */
        @Nullable Refusal told;
    }

    /** Only players with something to see or to forget. */
    private static final Map<UUID, Notice> NOTICES = new HashMap<>();

    // ---- The rule ----

    /** The entry still missing, or null if the player may make it. */
    @Nullable
    public static Entry missing(ServerPlayer player, ResourceLocation recipe) {
        // First, because nearly every recipe of the game ends here.
        Entry lock = Journal.lockOf(recipe);
        if (lock == null || !AetherConfig.RESEARCH_LOCKS.get()) return null;
        // Before the game mode: a machine that acts as a player follows the rule of the Crafter in any mode.
        if (player instanceof FakePlayer) return Research.anyoneFinished(player.server, lock.id()) ? null : lock;
        return player.isCreative() || Research.book(player).done().contains(lock.id()) ? null : lock;
    }

    /** Whether something without a player may make it. */
    public static boolean anyoneKnows(MinecraftServer server, ResourceLocation recipe) {
        Entry lock = Journal.lockOf(recipe);
        return lock == null || !AetherConfig.RESEARCH_LOCKS.get() || Research.anyoneFinished(server, lock.id());
    }

    /** Every item that needs an entry to be made, with that entry. For both sides and any thread. */
    public static Map<Item, Entry> products(RecipeManager recipes, HolderLookup.Provider registries) {
        Map<Item, Entry> found = new HashMap<>();
        for (Entry entry : Journal.entries()) {
            for (ResourceLocation id : entry.unlocks()) {
                ItemStack made = recipes.byKey(id).map(holder -> holder.value().getResultItem(registries)).orElse(ItemStack.EMPTY);
                if (!made.isEmpty()) found.put(made.getItem(), entry);
            }
        }
        return found;
    }

    /** The line that names the entry, for messages and the ritual page of JEI. */
    public static MutableComponent text(Entry missing) {
        return Component.translatable("message.aetherworks.research_needed", missing.title());
    }

    // ---- The notice ----

    /** Remembers why the result is empty, so that the player's window can show it. */
    public static void refuse(ServerPlayer player, RecipeHolder<?> recipe, Entry missing) {
        // A machine that acts as a player sees nothing.
        if (player instanceof FakePlayer) return;
        // Other recipes may be tried in the same tick, and the grid may still change. So the rest is done once at the end of the tick.
        NOTICES.computeIfAbsent(player.getUUID(), id -> new Notice()).refusal = new Refusal(player.containerMenu, recipe, missing);
    }

    /** The player has just finished an entry that unlocks something. An open crafting window works out its result again. */
    public static void unlocked(ServerPlayer player) {
        AbstractContainerMenu menu = player.containerMenu;
        if (menu instanceof CraftingDeskMenu desk) desk.recheck();
        else if (menu instanceof CrafterMenu crafter) crafter.slotChanged(crafter, 0, ItemStack.EMPTY);
        else {
            CraftingContainer grid = grid(menu);
            if (grid != null) menu.slotsChanged(grid);
        }
    }

    /** Looks whether the refusal still holds, and tells the client if that has changed. Every tick for each player. */
    public static void update(ServerPlayer player) {
        Notice notice = NOTICES.get(player.getUUID());
        if (notice == null) return;
        Refusal refusal = notice.refusal;
        if (refusal != null) {
            CraftingContainer grid = grid(refusal.menu);
            if (player.containerMenu != refusal.menu) notice.refusal = null;
            else if (missing(player, refusal.recipe.id()) == null) {
                // Researched by now, or the setting or the game mode is another.
                notice.refusal = null;
                unlocked(player);
            } else if (grid == null) {
                // A window of another mod. Nobody knows where its result is, nor when the ingredients are gone.
                notice.refusal = null;
                if (!refusal.equals(notice.told)) player.displayClientMessage(text(refusal.missing), true);
                notice.told = refusal;
            } else if (!(refusal.recipe.value() instanceof CraftingRecipe recipe) || !recipe.matches(grid.asCraftInput(), player.level())) notice.refusal = null;
        }
        LockNoticePayload now = notice.refusal == null ? LockNoticePayload.NONE : new LockNoticePayload(notice.refusal.menu.containerId, notice.refusal.missing.id());
        if (!now.equals(notice.sent)) {
            notice.sent = now;
            PacketDistributor.sendToPlayer(player, now);
        }
        if (notice.told != null && notice.told.menu != player.containerMenu) notice.told = null;
        if (notice.refusal == null && notice.told == null) NOTICES.remove(player.getUUID());
    }

    /** What the player's client was last told. */
    public static LockNoticePayload notice(ServerPlayer player) {
        Notice notice = NOTICES.get(player.getUUID());
        return notice == null ? LockNoticePayload.NONE : notice.sent;
    }

    /** The place for the ingredients in this window, or null if it has none that is known. */
    @Nullable
    private static CraftingContainer grid(AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) if (slot.container instanceof CraftingContainer grid) return grid;
        return null;
    }

    // ---- Events ----

    @SubscribeEvent
    static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) update(player);
    }

    /** Another client knows nothing. */
    @SubscribeEvent
    static void left(PlayerEvent.PlayerLoggedOutEvent event) {
        NOTICES.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        NOTICES.clear();
    }

    private ResearchLocks() {}
}
