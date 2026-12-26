package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.ascendant.Charge;
import com.aetherworks.finale.CrucibleKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AdvancementEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** Notices what players hold, make and reach. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ResearchTicker {
    /** Ticks between two looks at everything a player carries. Only a safety net, because changes are noticed at once. */
    private static final int LOOK_INTERVAL = 40, CHECK_INTERVAL = 20;

    /** Made on first use, as the journal is. */
    private static final class Wanted {
        static final Map<Item, String> ITEMS = new IdentityHashMap<>();

        static {
            for (Item item : BuiltInRegistries.ITEM) {
                String fact = Facts.item(BuiltInRegistries.ITEM.getKey(item).toString());
                if (Journal.wants(fact)) ITEMS.put(item, fact);
            }
        }
    }

    /** Every item that an entry asks for, with its fact. */
    static Map<Item, String> wantedItems() {
        return Wanted.ITEMS;
    }

    /** Listens to one window. Two for the same player are equal, so a window never gets two. */
    private record Watcher(ServerPlayer player) implements ContainerListener {
        @Override
        public void slotChanged(AbstractContainerMenu menu, int index, ItemStack stack) {
            if (menu.getSlot(index).container == player.getInventory()) see(player, stack);
        }

        @Override public void dataChanged(AbstractContainerMenu menu, int index, int value) {}
    }

    private static void see(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        String fact = Wanted.ITEMS.get(stack.getItem());
        if (fact != null && !Research.book(player).facts().contains(fact)) Research.note(player, List.of(fact));
        if (Charge.isEverfull(stack)) Research.note(player, List.of(Facts.EVERFULL));
    }

    /** Looks at everything the player carries. */
    static void look(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) see(player, inventory.getItem(i));
        see(player, player.containerMenu.getCarried());
    }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        ResearchData data = ResearchData.of(event.getServer());
        for (ServerPlayer player : List.copyOf(event.getServer().getPlayerList().getPlayers())) {
            PlayerBook book = data.get(player.getUUID());
            if (book == null) continue;
            if (book.unlocked) {
                book.unlocked = false;
                ResearchLocks.unlocked(player);
            }
            // Not all players in the same tick.
            int turn = Math.floorMod(event.getServer().getTickCount() + player.getUUID().hashCode(), LOOK_INTERVAL);
            if (turn == 0) look(player);
            if (turn % CHECK_INTERVAL == 0) Research.check(player, book);
        }
    }

    // ---- Events ----

    @SubscribeEvent
    static void joined(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Research.login(player);
        player.inventoryMenu.addSlotListener(new Watcher(player));
    }

    /** The player has a new body, which has neither the bonuses nor the listener of the old one. */
    @SubscribeEvent
    static void respawned(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Perks.update(player);
        look(player);
        player.inventoryMenu.addSlotListener(new Watcher(player));
    }

    @SubscribeEvent
    static void opened(PlayerContainerEvent.Open event) {
        if (event.getEntity() instanceof ServerPlayer player) event.getContainer().addSlotListener(new Watcher(player));
    }

    /** For what goes straight into the next recipe and is never in a slot of the inventory. */
    @SubscribeEvent
    static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) see(player, event.getCrafting());
    }

    @SubscribeEvent
    static void advanced(AdvancementEvent.AdvancementEarnEvent event) {
        String fact = Crediting.fact(event.getAdvancement().id());
        if (fact != null && event.getEntity() instanceof ServerPlayer player) Research.note(player, List.of(fact));
    }

    @SubscribeEvent
    static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Perks.update(player);
        if (event.getTo().equals(CrucibleKeys.LEVEL)) Research.note(player, List.of(Facts.CRUCIBLE));
    }

    private ResearchTicker() {}
}
