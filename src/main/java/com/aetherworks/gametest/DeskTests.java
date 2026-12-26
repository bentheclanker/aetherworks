package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.menu.CraftingDeskBlockEntity;
import com.aetherworks.archive.menu.CraftingDeskMenu;
import com.aetherworks.archive.menu.DeskAction;
import com.aetherworks.archive.menu.DeskAction.Op;
import com.aetherworks.archive.menu.DeskBlock;
import com.aetherworks.archive.menu.DeskBlockEntity;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.archive.menu.DeskSettings;
import com.aetherworks.archive.menu.DeskSettings.Show;
import com.aetherworks.archive.menu.DeskSettings.Sort;
import com.aetherworks.archive.menu.DeskUpdate;
import com.aetherworks.archive.menu.DeskView;
import com.aetherworks.archive.menu.DeskView.Entry;
import com.aetherworks.archive.menu.PocketArchiveItem;
import com.aetherworks.archive.menu.TerminalMenu;
import com.aetherworks.archive.menu.WritePayload;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** What the server allows the desks and the Pocket Archive to do. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class DeskTests {
    private static final BlockPos DESK = new BlockPos(4, 2, 4);

    // ---- Helpers ----

    private static ArchiveKey key(ItemLike item) {
        return ArchiveKey.of(new ItemStack(item));
    }

    private static ArchiveKey water() {
        return ArchiveKey.of(new FluidStack(Fluids.WATER, 1));
    }

    /** One of many kinds. */
    private static ArchiveKey kind(int number) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(number));
        return ArchiveKey.of(stack);
    }

    private static Player player(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(DESK).getCenter().add(1, 0, 0));
        return player;
    }

    private static <T extends DeskBlockEntity> T desk(GameTestHelper helper, boolean crafting, TestArchive archive) {
        helper.setBlock(DESK, crafting ? DeskContent.CRAFTING_DESK.get() : DeskContent.DESK.get());
        T desk = helper.getBlockEntity(DESK);
        desk.connect(archive);
        return desk;
    }

    /** An open window with what its client would know. */
    private static final class Window<M extends TerminalMenu> {
        final M menu;
        final Player player;
        final DeskView view = new DeskView(DeskSettings.DEFAULT);
        final List<DeskUpdate> sent = new ArrayList<>();

        Window(M menu, Player player) {
            this.menu = menu;
            this.player = player;
            menu.sendTo(packet -> {
                DeskUpdate update = (DeskUpdate) packet;
                sent.add(update);
                view.read(update, player.registryAccess());
            });
            tick(TerminalMenu.INTERVAL);
        }

        void tick(int times) {
            for (int i = 0; i < times; i++) menu.tick();
            view.update(false);
        }

        void act(Op op, int entry, long amount) {
            menu.act(new DeskAction(menu.containerId, op, entry, amount, Optional.empty()));
        }

        void act(Op op, ArchiveKey key, long amount) {
            act(op, view.find(key).number, amount);
        }
    }

    private static Window<TerminalMenu> open(DeskBlockEntity desk, Player player) {
        return new Window<>(new TerminalMenu(DeskContent.DESK_MENU.get(), 1, player.getInventory(), desk), player);
    }

    private static Window<CraftingDeskMenu> openCrafting(CraftingDeskBlockEntity desk, Player player) {
        return new Window<>(new CraftingDeskMenu(1, player.getInventory(), desk), player);
    }

    private static int held(Player player, ItemLike item) {
        return player.getInventory().countItem(item.asItem());
    }

    private static void carries(GameTestHelper helper, Window<?> window, ItemLike item, int count) {
        ItemStack carried = window.menu.getCarried();
        helper.assertTrue(count == 0 ? carried.isEmpty() : carried.is(item.asItem()) && carried.getCount() == count, "the hand has " + carried + ", not " + count + " " + item);
    }

    // ---- The list ----

    @GameTest(template = "arena")
    public static void aLongListArrivesInPieces(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        for (int i = 0; i < 2500; i++) archive.insert(kind(i), i + 1, false);
        archive.insert(water(), 5_000_000_000L, false);
        Player player = player(helper);
        var window = open(desk(helper, false, archive), player);
        helper.assertValueEqual(window.view.kinds(), 2501, "kinds sent");
        helper.assertFalse(window.view.loading(), "the list never ends");
        // The start, then three pieces, one in each tick, then silence.
        helper.assertValueEqual(window.sent.size(), 4, "packets");
        window.tick(20);
        helper.assertValueEqual(window.sent.size(), 4, "packets while nothing changes");
        helper.assertValueEqual(window.view.find(water()).amount(), 5_000_000_000L, "a large amount");

        Random random = new Random(7);
        int old = window.view.find(kind(5)).number;
        for (int i = 0; i < 4000; i++) {
            ArchiveKey key = kind(random.nextInt(2600));
            if (random.nextBoolean()) archive.insert(key, 1 + random.nextInt(50), false);
            else archive.extract(key, 1 + random.nextInt(2000), false);
        }
        archive.extract(kind(5), Long.MAX_VALUE, false);
        window.tick(4 * TerminalMenu.INTERVAL);
        helper.assertTrue(window.sent.size() <= 8, "changes were not collected: " + window.sent.size() + " packets");
        Map<ArchiveKey, Long> seen = new HashMap<>();
        for (Entry entry : window.view.shown()) seen.put(entry.key, entry.amount());
        helper.assertValueEqual(seen, archive.contents(), "the list after many changes");
        // A number that is gone must never mean something else.
        archive.insert(kind(5), 7, false);
        window.act(Op.TAKE_STACK, old, 0);
        carries(helper, window, Items.PAPER, 0);
        window.tick(TerminalMenu.INTERVAL);
        helper.assertTrue(window.view.find(kind(5)).number != old, "a number was used twice");

        archive.setOnline(false);
        window.tick(1);
        helper.assertTrue(!window.view.online() && window.view.kinds() == 0, "an archive without power still shows its list");
        archive.setOnline(true);
        window.tick(4);
        helper.assertValueEqual(window.view.kinds(), archive.contents().size(), "kinds after it came back");
        window.menu.removed(player);
        helper.succeed();
    }

    /** Search, order and filter must be right, and stay quick with far more kinds than anyone has. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void fiftyThousandKindsStayQuick(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        int count = 50_000;
        for (int i = 0; i < count; i++) archive.insert(kind(i), 1 + i % 977, false);
        archive.insert(key(Items.OAK_PLANKS), 40, false);
        archive.insert(key(Items.BIRCH_PLANKS), 30, false);
        archive.insert(key(ModBlocks.MACHINE_FRAME), 3, false);
        archive.insert(water(), 2500, false);
        long start = System.nanoTime();
        var window = open(desk(helper, false, archive), player(helper));
        window.tick(60);
        long list = System.nanoTime() - start;
        DeskView view = window.view;
        helper.assertValueEqual(view.shown().size(), count + 4, "kinds shown");

        // One change in the window, sent and put in order.
        view.setSettings(new DeskSettings(Sort.AMOUNT, true, Show.ALL));
        view.update(false);
        helper.assertValueEqual(view.shown().getFirst().amount(), 977L, "largest amount first");
        archive.insert(kind(3), 100_000, false);
        start = System.nanoTime();
        window.tick(TerminalMenu.INTERVAL);
        long change = System.nanoTime() - start;
        helper.assertValueEqual(view.shown().getFirst().key, kind(3), "first after a change");

        view.setTooltips(key -> key.equals(kind(123)) ? "Secret Words" : "");
        Map<String, Set<ArchiveKey>> searches = Map.of("oak PLANKS", Set.of(key(Items.OAK_PLANKS)), "@aetherworks", Set.of(key(ModBlocks.MACHINE_FRAME)),
                "#planks", Set.of(key(Items.OAK_PLANKS), key(Items.BIRCH_PLANKS)), "#planks birch", Set.of(key(Items.BIRCH_PLANKS)), "$secret", Set.of(kind(123)), "zzz", Set.of());
        long slowest = 0;
        for (var search : searches.entrySet()) {
            view.search(search.getKey());
            start = System.nanoTime();
            view.update(false);
            slowest = Math.max(slowest, System.nanoTime() - start);
            // Tooltips are read little by little.
            if (search.getKey().startsWith("$")) for (int i = 0; i < 250; i++) view.update(false);
            Set<ArchiveKey> found = new HashSet<>();
            view.shown().forEach(e -> found.add(e.key));
            // Names are only translated where the language is loaded, so they are looked for as they are.
            if (!search.getKey().contains("oak PLANKS") && !search.getKey().contains("birch") || new ItemStack(Items.OAK_PLANKS).getHoverName().getString().equals("Oak Planks"))
                helper.assertValueEqual(found, search.getValue(), "found by " + search.getKey());
        }
        view.search("");
        view.setSettings(new DeskSettings(Sort.NAME, false, Show.FLUIDS));
        view.update(false);
        helper.assertValueEqual(view.shown().stream().map(e -> e.key).toList(), List.of(water()), "fluids only");
        Aetherworks.LOGGER.info("A desk with {} kinds: whole list {} ms, one change {} ms, slowest search {} ms", count, list / 1_000_000, change / 1_000_000.0, slowest / 1_000_000.0);
        helper.assertTrue(change < 250_000_000L && slowest < 250_000_000L, "far too slow");
        helper.succeed();
    }

    /** While it is held, nothing moves under the mouse. */
    @GameTest(template = "arena")
    public static void aHeldListDoesNotMove(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        for (int i = 0; i < 20; i++) archive.insert(kind(i), 100 + i, false);
        var window = open(desk(helper, false, archive), player(helper));
        window.view.setSettings(new DeskSettings(Sort.AMOUNT, false, Show.ALL));
        window.view.update(false);
        List<Entry> before = window.view.shown();
        archive.insert(kind(0), 1000, false);
        archive.extract(kind(1), 1000, false);
        for (int i = 0; i < TerminalMenu.INTERVAL; i++) window.menu.tick();
        helper.assertFalse(window.view.update(true), "the list changed while it was held");
        helper.assertValueEqual(window.view.shown(), before, "a held list");
        window.view.update(false);
        helper.assertTrue(window.view.shown().size() == 19 && window.view.shown().getLast().key.equals(kind(0)), "the list did not catch up");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void numbersOnTheListAreShort(GameTestHelper helper) {
        Map<Long, String> expected = Map.of(0L, "0", 9999L, "9999", 10_000L, "10k", 12_345L, "12.3k", 999_999L, "999k", 4_190_000L, "4.1M", 1_000_050_000L, "1G", Long.MAX_VALUE, "9.2E");
        expected.forEach((number, text) -> helper.assertValueEqual(DeskView.shorten(number), text, "short for " + number));
        helper.assertValueEqual(DeskView.label(water(), 250), "250mB", "a little water");
        helper.assertValueEqual(DeskView.label(water(), 2500), "2.5B", "some water");
        helper.assertValueEqual(DeskView.label(water(), 64_000_000), "64kB", "much water");
        helper.succeed();
    }

    // ---- Taking and storing ----

    @GameTest(template = "arena")
    public static void takingAndStoring(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        archive.insert(key(Items.DIRT), 200, false);
        archive.insert(key(Items.ENDER_PEARL), 9, false);
        archive.insert(key(Items.DIAMOND_SWORD), 3, false);
        Player player = player(helper);
        var window = open(desk(helper, false, archive), player);
        window.act(Op.TAKE_STACK, key(Items.DIRT), 0);
        carries(helper, window, Items.DIRT, 64);
        // The hand is full of something else, or simply full.
        window.act(Op.TAKE_STACK, key(Items.ENDER_PEARL), 0);
        window.act(Op.TAKE_ONE, key(Items.DIRT), 0);
        carries(helper, window, Items.DIRT, 64);
        window.act(Op.STORE_ONE, 0, 0);
        carries(helper, window, Items.DIRT, 63);
        window.act(Op.TAKE_ONE, key(Items.DIRT), 0);
        carries(helper, window, Items.DIRT, 64);
        window.act(Op.STORE_ALL, 0, 0);
        carries(helper, window, Items.DIRT, 0);
        window.act(Op.TAKE_HALF, key(Items.ENDER_PEARL), 0);
        carries(helper, window, Items.ENDER_PEARL, 5);
        window.act(Op.STORE_ALL, 0, 0);
        window.act(Op.TAKE_STACK, key(Items.DIAMOND_SWORD), 0);
        carries(helper, window, Items.DIAMOND_SWORD, 1);
        window.act(Op.STORE_ALL, 0, 0);
        window.act(Op.TAKE_TO_INVENTORY, key(Items.DIRT), 0);
        helper.assertValueEqual(held(player, Items.DIRT), 64, "dirt in the inventory");

        // Only as much as fits.
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        player.getInventory().setItem(20, new ItemStack(Items.DIRT, 50));
        window.act(Op.TAKE_TO_INVENTORY, key(Items.DIRT), 0);
        helper.assertValueEqual(held(player, Items.DIRT), 64, "dirt in a full inventory");
        helper.assertValueEqual(archive.amount(key(Items.DIRT)), 200L - 64 - 14, "dirt left");

        // Shift-click stores, and leaves what does not fit.
        archive.capacity = archive.contents().values().stream().mapToLong(Long::longValue).sum() + 10;
        int slot = window.menu.slots.stream().filter(s -> s.getItem().is(Items.DIRT)).findFirst().orElseThrow().index;
        window.menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
        helper.assertValueEqual(held(player, Items.DIRT), 54, "dirt left in the inventory");
        window.menu.setCarried(new ItemStack(Items.GOLD_INGOT, 5));
        window.act(Op.STORE_ALL, 0, 0);
        carries(helper, window, Items.GOLD_INGOT, 5);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void bucketsAreFilledAndEmptied(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        archive.insert(water(), 2500, false);
        Player player = player(helper);
        var window = open(desk(helper, false, archive), player);
        window.menu.setCarried(new ItemStack(Items.BUCKET, 16));
        for (int i = 0; i < 4; i++) window.act(Op.FILL, water(), 0);
        // Two whole buckets were there. The rest does not fill a third.
        carries(helper, window, Items.BUCKET, 14);
        helper.assertValueEqual(held(player, Items.WATER_BUCKET), 2, "full buckets");
        helper.assertValueEqual(archive.amount(water()), 500L, "water left");

        window.menu.setCarried(new ItemStack(Items.WATER_BUCKET));
        archive.capacity = 1400;
        window.act(Op.EMPTY, 0, 0);
        carries(helper, window, Items.WATER_BUCKET, 1);
        archive.capacity = 1500;
        window.act(Op.EMPTY, 0, 0);
        carries(helper, window, Items.BUCKET, 1);
        helper.assertValueEqual(archive.amount(water()), 1500L, "water after emptying");
        // Neither with an empty hand, nor for something that holds no fluid.
        window.act(Op.EMPTY, 0, 0);
        window.menu.setCarried(new ItemStack(Items.DIRT));
        window.act(Op.FILL, water(), 0);
        window.act(Op.EMPTY, 0, 0);
        carries(helper, window, Items.DIRT, 1);
        helper.assertValueEqual(archive.amount(water()), 1500L, "water at the end");
        helper.succeed();
    }

    // ---- Hostile clients ----

    @GameTest(template = "arena")
    public static void aHostileClientGetsNothing(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel()), other = new TestArchive(helper.getLevel());
        archive.insert(key(Items.DIAMOND), 10_000, false);
        other.insert(key(Items.EMERALD), 100, false);
        Player player = player(helper);
        DeskBlockEntity desk = desk(helper, false, archive);
        var window = open(desk, player);
        int diamonds = window.view.find(key(Items.DIAMOND)).number;
        for (int number : new int[]{0, -1, 99, Integer.MAX_VALUE, Integer.MIN_VALUE}) for (Op op : Op.values()) window.act(op, number, number);
        window.tick(1);
        helper.assertValueEqual(archive.amount(key(Items.DIAMOND)), 10_000L, "after wrong numbers");

        // From too far away.
        var near = player.position();
        player.setPos(near.add(40, 0, 0));
        window.act(Op.TAKE_STACK, diamonds, 0);
        carries(helper, window, Items.DIAMOND, 0);
        player.setPos(near);

        // Thousands of packets in one tick.
        for (int i = 0; i < 5000; i++) window.act(Op.TAKE_TO_INVENTORY, diamonds, 0);
        helper.assertValueEqual(held(player, Items.DIAMOND), 64 * Math.min(36, TerminalMenu.ACTIONS_PER_TICK), "taken in one tick");
        player.getInventory().clearContent();

        // Someone who only watches.
        Player ghost = helper.makeMockPlayer(GameType.SPECTATOR);
        ghost.setPos(near);
        var watching = open(desk, ghost);
        for (Op op : Op.values()) watching.act(op, watching.view.find(key(Items.DIAMOND)).number, 1);
        helper.assertTrue(watching.menu.getCarried().isEmpty() && held(ghost, Items.DIAMOND) == 0, "a spectator took something");

        // The desk now belongs to another archive, and the client does not know it yet.
        desk.connect(other);
        window.tick(0);
        window.act(Op.TAKE_STACK, diamonds, 0);
        carries(helper, window, Items.EMERALD, 0);
        window.tick(TerminalMenu.INTERVAL);
        window.act(Op.TAKE_STACK, diamonds, 0);
        carries(helper, window, Items.EMERALD, 0);
        helper.assertTrue(window.view.find(key(Items.EMERALD)) != null && window.view.find(key(Items.DIAMOND)) == null, "the list of the wrong archive");

        archive.setOnline(false);
        desk.connect(archive);
        window.act(Op.TAKE_STACK, diamonds, 0);
        carries(helper, window, Items.DIAMOND, 0);
        // Gone in the middle of a click.
        archive.setOnline(true);
        window.tick(TerminalMenu.INTERVAL);
        helper.setBlock(DESK, Blocks.AIR);
        window.act(Op.TAKE_STACK, window.view.find(key(Items.DIAMOND)).number, 0);
        carries(helper, window, Items.DIAMOND, 0);
        helper.assertFalse(window.menu.stillValid(player), "the window outlives its desk");
        helper.succeed();
    }

    /** Whatever numbers a packet has, reading it gives something harmless. */
    @GameTest(template = "arena")
    public static void packetsSurviveTheWire(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        DeskAction action = new DeskAction(7, Op.CANCEL, 12, 5_000_000_000L, Optional.of(UUID.randomUUID()));
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        DeskAction.CODEC.encode(buffer, action);
        helper.assertValueEqual(DeskAction.CODEC.decode(buffer), action, "an action");
        buffer.clear();
        buffer.writeVarInt(7).writeVarInt(-3).writeVarInt(1).writeVarLong(1).writeBoolean(false);
        helper.assertValueEqual(DeskAction.CODEC.decode(buffer).op(), Op.NONE, "an unknown action");
        buffer.clear();
        buffer.writeVarInt(200).writeBoolean(true).writeVarInt(-9);
        helper.assertValueEqual(DeskSettings.STREAM_CODEC.decode(buffer), new DeskSettings(Sort.NAME, true, Show.ALL), "unknown settings");
        helper.succeed();
    }

    // ---- Crafting ----

    private static void put(Window<CraftingDeskMenu> window, CraftingDeskBlockEntity desk, ItemLike... items) {
        for (int i = 0; i < 9; i++) desk.grid().setItem(i, i < items.length && items[i] != null ? new ItemStack(items[i]) : ItemStack.EMPTY);
        window.tick(1);
    }

    private static ItemStack result(Window<CraftingDeskMenu> window) {
        return window.menu.getSlot(CraftingDeskMenu.RESULT).getItem();
    }

    private static void click(Window<?> window, int slot, ClickType type) {
        window.menu.clicked(slot, 0, type, window.player);
    }

    @GameTest(template = "arena")
    public static void theGridIsFilledAgain(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        archive.insert(key(Items.OAK_PLANKS), 3, false);
        archive.insert(key(Items.BIRCH_PLANKS), 100, false);
        Player player = player(helper);
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        var window = openCrafting(desk, player);
        put(window, desk, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS);
        helper.assertTrue(result(window).is(Items.STICK), "the grid makes " + result(window));
        click(window, CraftingDeskMenu.RESULT, ClickType.PICKUP);
        carries(helper, window, Items.STICK, 4);
        helper.assertValueEqual(archive.amount(key(Items.OAK_PLANKS)), 1L, "planks after the first craft");
        click(window, CraftingDeskMenu.RESULT, ClickType.PICKUP);
        carries(helper, window, Items.STICK, 8);
        // One is missing now, and other planks may not be used. A single one would make a button.
        helper.assertTrue(result(window).is(Items.OAK_BUTTON) && archive.amount(key(Items.BIRCH_PLANKS)) == 100, "other planks were used");

        window.act(Op.SUBSTITUTES, 0, 0);
        put(window, desk, Items.OAK_PLANKS, null, null, Items.OAK_PLANKS);
        window.menu.setCarried(ItemStack.EMPTY);
        archive.extract(key(Items.OAK_PLANKS), 10, false);
        click(window, CraftingDeskMenu.RESULT, ClickType.QUICK_MOVE);
        // A stack takes 16 crafts with two planks each. The first two lay there, and two are there again for the next.
        helper.assertValueEqual(held(player, Items.STICK), 64, "sticks of one shift-click");
        helper.assertValueEqual(archive.amount(key(Items.BIRCH_PLANKS)), 100L - 32, "birch planks left");
        helper.assertTrue(desk.grid().getItem(0).is(Items.BIRCH_PLANKS), "the grid has " + desk.grid().getItem(0));

        // No room for a whole craft: nothing happens.
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        player.getInventory().setItem(3, new ItemStack(Items.STICK, 62));
        click(window, CraftingDeskMenu.RESULT, ClickType.QUICK_MOVE);
        helper.assertValueEqual(held(player, Items.STICK), 62, "sticks in a full inventory");
        helper.succeed();
    }

    /** Milk buckets leave empty ones, which must make room for the next full ones. */
    @GameTest(template = "arena")
    public static void emptyBucketsMakeRoom(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        archive.insert(key(Items.MILK_BUCKET), 4, false);
        for (ItemLike item : List.of(Items.SUGAR, Items.EGG, Items.WHEAT)) archive.insert(key(item), 20, false);
        Player player = player(helper);
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        var window = openCrafting(desk, player);
        put(window, desk, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.MILK_BUCKET, Items.SUGAR, Items.EGG, Items.SUGAR, Items.WHEAT, Items.WHEAT, Items.WHEAT);
        click(window, CraftingDeskMenu.RESULT, ClickType.PICKUP);
        carries(helper, window, Items.CAKE, 1);
        helper.assertTrue(archive.amount(key(Items.MILK_BUCKET)) == 1 && archive.amount(key(Items.BUCKET)) == 3 && result(window).is(Items.CAKE), "the grid was not filled again: " + archive.contents());
        window.menu.setCarried(ItemStack.EMPTY);
        click(window, CraftingDeskMenu.RESULT, ClickType.PICKUP);
        // One bucket of milk was left. The other two places keep their empty buckets.
        int full = 0, empty = 0;
        for (ItemStack stack : desk.grid().getItems()) {
            full += stack.is(Items.MILK_BUCKET) ? stack.getCount() : 0;
            empty += stack.is(Items.BUCKET) ? stack.getCount() : 0;
        }
        helper.assertTrue(full == 1 && empty == 2 && archive.amount(key(Items.BUCKET)) == 4 && result(window).isEmpty(), full + " full and " + empty + " empty buckets in the grid, " + archive.contents());
        helper.succeed();
    }

    /** The grid belongs to the block. What one player takes out must not make a result for another. */
    @GameTest(template = "arena")
    public static void twoPlayersAtOneGrid(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        var first = openCrafting(desk, player(helper));
        var second = openCrafting(desk, player(helper));
        put(first, desk, Items.DIAMOND_BLOCK);
        second.tick(1);
        helper.assertTrue(result(first).is(Items.DIAMOND) && result(second).is(Items.DIAMOND), "both see the result");
        click(first, CraftingDeskMenu.GRID, ClickType.PICKUP);
        // In the same tick, before the second window has looked at the grid again.
        click(second, CraftingDeskMenu.RESULT, ClickType.PICKUP);
        carries(helper, first, Items.DIAMOND_BLOCK, 1);
        carries(helper, second, Items.DIAMOND, 0);
        click(first, CraftingDeskMenu.GRID, ClickType.PICKUP);
        click(second, CraftingDeskMenu.RESULT, ClickType.QUICK_MOVE);
        click(first, CraftingDeskMenu.RESULT, ClickType.QUICK_MOVE);
        helper.assertValueEqual(held(first.player, Items.DIAMOND) + held(second.player, Items.DIAMOND), 9, "diamonds from one block");
        helper.succeed();
    }

    /** As the "+" of JEI does. */
    @GameTest(template = "arena")
    public static void recipesAreLaidOut(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        archive.insert(key(Items.IRON_INGOT), 100, false);
        Player player = player(helper);
        player.getInventory().add(new ItemStack(Items.STICK, 5));
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        var window = openCrafting(desk, player);
        put(window, desk, Items.DIRT);
        ResourceLocation pickaxe = ResourceLocation.withDefaultNamespace("iron_pickaxe");
        window.menu.fillGrid(pickaxe, false);
        helper.assertTrue(result(window).is(Items.IRON_PICKAXE), "the grid makes " + result(window));
        helper.assertTrue(archive.amount(key(Items.DIRT)) == 1 && archive.amount(key(Items.IRON_INGOT)) == 97 && held(player, Items.STICK) == 3, "wrong things were used: " + archive.contents());
        // Again at once is too soon. After a moment it takes as much as there is.
        window.menu.fillGrid(pickaxe, true);
        helper.assertValueEqual(desk.grid().getItem(0).getCount(), 1, "a second time in the same tick");
        window.tick(5);
        window.menu.fillGrid(pickaxe, true);
        // Sticks were put into storage first, and are found there. Five are enough for two pickaxes.
        helper.assertTrue(desk.grid().getItem(0).getCount() == 2 && desk.grid().getItem(4).getCount() == 2, "for as many as possible: " + desk.grid().getItems());
        long iron = archive.amount(key(Items.IRON_INGOT)) + desk.grid().getItems().stream().filter(s -> s.is(Items.IRON_INGOT)).mapToInt(ItemStack::getCount).sum();
        helper.assertValueEqual(iron, 100L, "iron altogether");

        // A narrow shape, a recipe with something missing, and things that are no such recipe.
        window.tick(5);
        window.menu.fillGrid(ResourceLocation.withDefaultNamespace("torch"), false);
        helper.assertTrue(desk.grid().getItem(3).is(Items.STICK) && desk.grid().getItem(0).isEmpty(), "a torch without coal: " + desk.grid().getItems());
        for (String wrong : List.of("firework_rocket", "iron_ingot_from_smelting_raw_iron", "nothing_at_all")) {
            window.tick(5);
            window.menu.fillGrid(ResourceLocation.withDefaultNamespace(wrong), true);
            helper.assertTrue(desk.grid().getItem(3).is(Items.STICK), wrong + " changed the grid");
        }

        // Only named ingots are there, which the list of the recipe does not show.
        ItemStack named = new ItemStack(Items.IRON_INGOT);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Special"));
        archive.extract(key(Items.IRON_INGOT), 1000, false);
        archive.insert(ArchiveKey.of(named), 9, false);
        window.tick(5);
        window.menu.fillGrid(ResourceLocation.withDefaultNamespace("iron_block"), false);
        helper.assertTrue(result(window).is(Items.IRON_BLOCK), "named ingots were not found");

        // Nothing is lost when neither storage nor the player has room.
        archive.capacity = 0;
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        window.tick(5);
        window.menu.fillGrid(pickaxe, false);
        helper.assertTrue(result(window).is(Items.IRON_BLOCK), "a grid that cannot be cleared was changed");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void aDeskKeepsItsGrid(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        var window = openCrafting(desk, player(helper));
        put(window, desk, null, Items.DIAMOND);
        desk.blueprints().setItem(0, new ItemStack(CraftContent.BLUEPRINT.get(), 5));
        window.act(Op.SUBSTITUTES, 0, 0);
        window.menu.removed(window.player);
        helper.assertTrue(desk.grid().getItem(1).is(Items.DIAMOND), "closing the window emptied the grid");

        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = desk.saveWithoutMetadata(registries);
        CraftingDeskBlockEntity copy = new CraftingDeskBlockEntity(desk.getBlockPos(), desk.getBlockState());
        copy.loadWithComponents(tag, registries);
        helper.assertTrue(copy.grid().getItem(1).is(Items.DIAMOND) && copy.grid().getItem(0).isEmpty() && copy.blueprints().getItem(0).getCount() == 5 && copy.substitutes(), "not saved: " + tag);

        helper.getLevel().destroyBlock(helper.absolutePos(DESK), false);
        helper.assertTrue(desk.grid().isEmpty(), "the grid can still be used");
        Map<Object, Integer> dropped = new HashMap<>();
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(DESK)).inflate(2))) {
            dropped.merge(item.getItem().getItem(), item.getItem().getCount(), Integer::sum);
            item.discard();
        }
        helper.assertValueEqual(dropped, Map.of(Items.DIAMOND, 1, CraftContent.BLUEPRINT.get(), 5), "dropped");
        helper.succeed();
    }

    // ---- Blueprints ----

    @GameTest(template = "arena")
    public static void blueprintsAreWrittenAtTheDesk(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        CraftingDeskBlockEntity desk = desk(helper, true, archive);
        Player player = player(helper);
        var window = openCrafting(desk, player);
        List<Optional<ArchiveKey.ItemKey>> grid = new ArrayList<>(Collections.nCopies(9, Optional.empty()));
        grid.set(0, Optional.of(ArchiveKey.of(new ItemStack(Items.OAK_PLANKS))));
        grid.set(3, grid.getFirst());
        // The client claims that planks make diamonds.
        var lie = new BlueprintData.Crafting(ResourceLocation.withDefaultNamespace("diamond"), grid, new Amount(key(Items.DIAMOND), 64), true);
        window.menu.write(lie);
        helper.assertTrue(desk.blueprints().isEmpty(), "written on nothing");

        // Shift-click puts blank ones where they belong.
        player.getInventory().setItem(9, new ItemStack(CraftContent.BLUEPRINT.get(), 3));
        click(window, CraftingDeskMenu.OWN_SLOTS, ClickType.QUICK_MOVE);
        helper.assertValueEqual(desk.blueprints().getItem(0).getCount(), 3, "blank blueprints");
        window.menu.write(lie);
        ItemStack written = desk.blueprints().getItem(1);
        helper.assertTrue(written.get(CraftContent.BLUEPRINT_DATA.get()) instanceof BlueprintData.Crafting made && made.result().equals(new Amount(key(Items.STICK), 4))
                && made.recipe().equals(ResourceLocation.withDefaultNamespace("stick")) && made.substitutes(), "written: " + written.getComponentsPatch());
        helper.assertValueEqual(desk.blueprints().getItem(0).getCount(), 2, "blank ones left");

        // A second one goes onto the same sheet.
        var work = new BlueprintData.Processing(List.of(new Amount(water(), 1000), new Amount(key(Items.DIRT), 100)), List.of(new Amount(key(Items.CLAY_BALL), 3)), Optional.empty(), Optional.empty());
        window.menu.write(work);
        helper.assertValueEqual(desk.blueprints().getItem(1).get(CraftContent.BLUEPRINT_DATA.get()), work, "written anew");
        helper.assertValueEqual(desk.blueprints().getItem(0).getCount(), 2, "blank ones after writing anew");

        // No recipe, and one with far too much in it.
        window.menu.write(new BlueprintData.Crafting(ResourceLocation.withDefaultNamespace("stick"), Collections.nCopies(9, Optional.of(ArchiveKey.of(new ItemStack(Items.BEDROCK)))), new Amount(key(Items.STICK), 4), false));
        ItemStack huge = new ItemStack(Items.DIRT);
        huge.set(DataComponents.CUSTOM_NAME, Component.literal("x".repeat(65_000)));
        ItemStack more = new ItemStack(Items.STONE);
        more.set(DataComponents.CUSTOM_NAME, Component.literal("y".repeat(65_000)));
        window.menu.write(new BlueprintData.Processing(List.of(new Amount(ArchiveKey.of(huge), 1)), List.of(new Amount(ArchiveKey.of(more), 1)), Optional.empty(), Optional.empty()));
        helper.assertValueEqual(desk.blueprints().getItem(1).get(CraftContent.BLUEPRINT_DATA.get()), work, "after two bad ones");

        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        WritePayload.CODEC.encode(buffer, new WritePayload(3, work));
        helper.assertValueEqual(WritePayload.CODEC.decode(buffer), new WritePayload(3, work), "a sheet after sending");
        helper.succeed();
    }

    // ---- Orders ----

    /** Answers a plan after two looks. */
    private static final class FakeBoard implements JobBoard {
        final Map<UUID, Plan> plans = new HashMap<>();
        final Map<UUID, Integer> looks = new HashMap<>();
        final Map<ArchiveKey, Long> stock = new HashMap<>();
        List<Job> jobs = new ArrayList<>();
        PlanState answer = PlanState.READY;
        boolean refuse, full;
        int asked;

        @Override public Set<ArchiveKey> craftable() { return Set.of(key(Items.CLOCK)); }

        @Override
        public UUID plan(@Nullable UUID owner, ArchiveKey key, long amount) {
            asked++;
            UUID id = UUID.randomUUID();
            plans.put(id, new Plan(id, key, amount, answer, Map.of(key(Items.GOLD_INGOT), 4 * amount), Map.of(key, amount), answer == PlanState.MISSING ? Map.of(key(Items.REDSTONE), amount) : Map.of(), 40 * amount));
            return id;
        }

        @Override
        public Plan plan(UUID id) {
            Plan plan = plans.get(id);
            return plan == null || looks.merge(id, 1, Integer::sum) > 2 ? plan : new Plan(id, plan.key(), plan.amount(), PlanState.WORKING, Map.of(), Map.of(), Map.of(), 0);
        }

        @Override
        public UUID start(UUID id) {
            Plan plan = plans.remove(id);
            if (plan == null || refuse) return null;
            jobs.add(new Job(id, null, plan.key(), plan.amount(), 0, JobState.WAITING, List.of(new Step(plan.key(), plan.amount(), 1, Component.literal("no machine")))));
            return id;
        }

        @Override public void discard(UUID id) { plans.remove(id); }
        @Override public List<Job> jobs() { return List.copyOf(jobs); }
        @Override public boolean cancel(UUID id) { return jobs.removeIf(j -> j.id().equals(id)); }
        @Override public boolean abandon(UUID id) { return false; }
        @Override public Map<ArchiveKey, Long> stock() { return Map.copyOf(stock); }

        @Override
        public boolean keep(ArchiveKey key, long amount) {
            if (full && amount > 0) return false;
            if (amount > 0) stock.put(key, amount);
            else stock.remove(key);
            return true;
        }

        @Override public long claim(ArchiveKey key, long amount, boolean simulate) { return 0; }
        @Override public boolean isEmpty() { return jobs.isEmpty(); }
        @Override public void tick() {}
    }

    @GameTest(template = "arena")
    public static void ordersAreShownBeforeTheyStart(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        FakeBoard board = new FakeBoard();
        archive.jobs = board;
        archive.insert(key(Items.GOLD_INGOT), 100, false);
        Player player = player(helper);
        var window = open(desk(helper, false, archive), player);
        Entry clock = window.view.find(key(Items.CLOCK));
        helper.assertTrue(clock != null && clock.craftable() && clock.amount() == 0, "a clock can be ordered though there is none");
        window.act(Op.PLAN, key(Items.GOLD_INGOT), 5);
        window.act(Op.PLAN, clock.number, -5);
        window.act(Op.START, 0, 0);
        window.tick(12);
        helper.assertTrue(board.asked == 0 && board.jobs.isEmpty(), "something was planned that nobody can make");

        // Many wishes in a row make few plans, and the last one counts.
        for (int i = 1; i <= 8; i++) {
            window.act(Op.PLAN, clock.number, i);
            window.tick(1);
        }
        window.act(Op.START, 0, 0);
        window.tick(14);
        helper.assertTrue(board.asked <= 3 && board.plans.size() == 1, board.asked + " plans were made, " + board.plans.size() + " are left");
        helper.assertTrue(window.view.plan != null && window.view.plan.state() == JobBoard.PlanState.READY && window.view.plan.groups().get(1).equals(List.of(new Amount(key(Items.CLOCK), 8))),
                "the plan is " + window.view.plan);

        // Storage has changed. The desk plans again and says so.
        board.refuse = true;
        window.act(Op.START, 0, 0);
        window.tick(20);
        helper.assertTrue(board.jobs.isEmpty() && window.view.plan.changed(), "a failed start is not shown");
        board.refuse = false;
        window.act(Op.START, 0, 0);
        helper.assertTrue(window.view.started && board.jobs.size() == 1, "the order did not start");
        window.act(Op.START, 0, 0);
        helper.assertValueEqual(board.jobs.size(), 1, "jobs after a second click");

        window.act(Op.WATCH, 0, 1);
        var job = window.view.jobs.getFirst();
        helper.assertTrue(job.amount() == 8 && job.steps().getFirst().waiting().getString().equals("no machine"), "the job is shown as " + job);
        window.menu.act(new DeskAction(1, Op.CANCEL, 0, 0, Optional.of(job.id())));
        window.tick(10);
        helper.assertTrue(window.view.jobs.isEmpty() && board.jobs.isEmpty(), "the job was not cancelled");
        window.act(Op.KEEP, clock.number, 20);
        window.tick(10);
        helper.assertValueEqual(window.view.stock, Map.of(0, new Amount(key(Items.CLOCK), 20)), "stock shown");
        window.act(Op.STOP_KEEPING, 0, 7);
        window.act(Op.STOP_KEEPING, 0, -1);
        helper.assertValueEqual(board.stock.size(), 1, "stock after wrong places");
        window.act(Op.STOP_KEEPING, 0, 0);
        helper.assertTrue(board.stock.isEmpty() && window.view.stock.isEmpty(), "stock does not end");

        // Closing the window drops a plan that was never started.
        board.answer = JobBoard.PlanState.MISSING;
        window.act(Op.PLAN, clock.number, 3);
        window.tick(20);
        helper.assertTrue(window.view.plan.state() == JobBoard.PlanState.MISSING && !window.view.plan.groups().getFirst().isEmpty(), "nothing is missing");
        window.act(Op.START, 0, 0);
        helper.assertTrue(board.jobs.isEmpty(), "started although something is missing");
        window.menu.removed(player);
        helper.assertTrue(board.plans.isEmpty(), "a plan was left behind");
        helper.succeed();
    }

    private static boolean says(Window<?> window, String message) {
        return window.view.message() != null && window.view.message().toString().contains("message.aetherworks.desk." + message + "'");
    }

    /** The second click of a double click comes before the new list, and must not hit the next entry. */
    @GameTest(template = "arena")
    public static void aDoubleClickStopsOneKindOnly(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        FakeBoard board = new FakeBoard();
        archive.jobs = board;
        var window = open(desk(helper, false, archive), player(helper));
        for (ItemLike item : List.of(Items.IRON_INGOT, Items.COPPER_INGOT, Items.GOLD_INGOT)) board.stock.put(key(item), 10L);
        window.act(Op.WATCH, 0, 1);
        helper.assertValueEqual(window.view.stock.size(), 3, "kinds in stock");
        var first = window.view.stock.entrySet().iterator().next();
        for (int i = 0; i < 2; i++) window.act(Op.STOP_KEEPING, 0, first.getKey());
        window.tick(1);
        window.act(Op.STOP_KEEPING, 0, first.getKey());
        window.tick(1);
        helper.assertTrue(board.stock.size() == 2 && !board.stock.containsKey(first.getValue().key()), "still kept: " + board.stock);
        helper.assertTrue(window.view.stock.size() == 2 && !window.view.stock.containsKey(first.getKey()), "shown: " + window.view.stock);
        // Kept again it is something new.
        board.stock.put(first.getValue().key(), 10L);
        window.tick(10);
        window.act(Op.STOP_KEEPING, 0, first.getKey());
        helper.assertValueEqual(board.stock.size(), 3, "kinds after an old click");
        helper.succeed();
    }

    /** Reading a plan for a long time must not lose it. If it is lost all the same, nobody is told that storage has changed. */
    @GameTest(template = "arena")
    public static void plansWaitForTheReader(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        FakeBoard board = new FakeBoard();
        archive.jobs = board;
        var window = open(desk(helper, false, archive), player(helper));
        window.act(Op.PLAN, key(Items.CLOCK), 2);
        window.tick(20);
        UUID plan = board.plans.keySet().iterator().next();
        int looks = board.looks.get(plan);
        window.tick(1000);
        helper.assertTrue(board.looks.get(plan) >= looks + 5, "nobody has asked for the plan");
        // Pushed out by others, and noticed only at the start.
        board.plans.clear();
        window.act(Op.START, 0, 0);
        window.tick(20);
        helper.assertTrue(board.jobs.isEmpty() && window.view.plan != null && !window.view.plan.changed(), "the plan is " + window.view.plan);
        // Noticed before that.
        board.plans.clear();
        window.tick(200);
        window.act(Op.START, 0, 0);
        helper.assertValueEqual(board.jobs.size(), 1, "jobs");
        helper.succeed();
    }

    /** A window that waits for an answer gets one, and the reason can be read in it. */
    @GameTest(template = "arena")
    public static void refusalsAreShown(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        FakeBoard board = new FakeBoard();
        archive.jobs = board;
        archive.insert(key(Items.GOLD_INGOT), 100, false);
        DeskBlockEntity desk = desk(helper, false, archive);
        var window = open(desk, player(helper));
        window.act(Op.PLAN, key(Items.GOLD_INGOT), 5);
        helper.assertTrue(window.view.lost && says(window, "no_longer"), "no answer to an order: " + window.view.message());
        window.view.say(null);
        window.act(Op.KEEP, key(Items.GOLD_INGOT), 5);
        helper.assertTrue(says(window, "no_longer") && board.stock.isEmpty(), "no answer to stock");
        board.full = true;
        window.act(Op.KEEP, key(Items.CLOCK), 5);
        helper.assertTrue(says(window, "stock_full"), "a full stock is not mentioned: " + window.view.message());
        // The desk joins another archive while a plan is being made.
        window.view.lost = false;
        window.act(Op.PLAN, key(Items.CLOCK), 5);
        desk.connect(new TestArchive(helper.getLevel()));
        window.tick(2);
        helper.assertTrue(window.view.lost, "the screen waits for a plan of another archive");
        helper.succeed();
    }

    /** The lists of jobs can be long, so nobody gets them forty times in a tick. */
    @GameTest(template = "arena")
    public static void listsOfJobsAreNotRepeated(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        FakeBoard board = new FakeBoard();
        archive.jobs = board;
        for (int i = 0; i < 20; i++) board.stock.put(kind(i), 5L);
        var window = open(desk(helper, false, archive), player(helper));
        window.act(Op.WATCH, 0, 1);
        List<Integer> numbers = List.copyOf(window.view.stock.keySet());
        window.tick(1);
        window.sent.clear();
        for (int number : numbers) {
            window.act(Op.WATCH, 0, 1);
            window.act(Op.STOP_KEEPING, 0, number);
        }
        long lists = window.sent.stream().filter(u -> u.kind() == DeskUpdate.Kind.JOBS).count();
        helper.assertTrue(lists <= 1, lists + " lists in one tick");
        window.tick(1);
        helper.assertTrue(board.stock.isEmpty() && window.view.stock.isEmpty(), "the last change was not sent");
        helper.succeed();
    }

    // ---- Real archives ----

    private static HeartBlockEntity heart(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ArchiveContent.HEART.get());
        HeartBlockEntity heart = helper.getBlockEntity(pos);
        heart.energy().receiveEnergy(HeartBlockEntity.CAPACITY, false);
        return heart;
    }

    private static void shelf(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ArchiveContent.SHELF.get());
        helper.<ShelfBlockEntity>getBlockEntity(pos).crystals().insertItem(0, new ItemStack(ArchiveContent.CRYSTAL_4K.get()), false);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aDeskWorksOverConduits(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(2, 2, 4));
        shelf(helper, new BlockPos(1, 2, 4));
        helper.setBlock(new BlockPos(3, 2, 4), ModBlocks.CONDUIT.get());
        helper.setBlock(DESK, DeskContent.CRAFTING_DESK.get());
        Player player = player(helper);
        helper.runAfterDelay(30, () -> {
            CraftingDeskBlockEntity desk = helper.getBlockEntity(DESK);
            helper.assertTrue(desk.archive() == heart, "the desk has no archive");
            helper.assertTrue(helper.getBlockState(DESK).getValue(DeskBlock.LIT), "the screen is dark");
            var window = openCrafting(desk, player);
            window.menu.setCarried(new ItemStack(Items.OAK_LOG, 40));
            window.act(Op.STORE_ALL, 0, 0);
            carries(helper, window, Items.OAK_LOG, 0);
            window.tick(TerminalMenu.INTERVAL);
            window.menu.fillGrid(ResourceLocation.withDefaultNamespace("oak_planks"), false);
            click(window, CraftingDeskMenu.RESULT, ClickType.QUICK_MOVE);
            helper.assertValueEqual(held(player, Items.OAK_PLANKS), 64, "planks");
            helper.assertValueEqual(heart.amount(key(Items.OAK_LOG)), 40L - 17, "logs left");
            window.menu.removed(player);
            helper.setBlock(new BlockPos(3, 2, 4), Blocks.AIR);
        });
        helper.runAfterDelay(70, () -> {
            helper.assertTrue(helper.<DeskBlockEntity>getBlockEntity(DESK).archive() == null, "the desk still works without its conduit");
            helper.assertFalse(helper.getBlockState(DESK).getValue(DeskBlock.LIT), "the screen is still lit");
            helper.succeed();
        });
    }

    /** A player in the world, as other mods may send this one their packets. */
    private static ServerPlayer join(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "desk-tester"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        player.getInventory().clearContent();
        return player;
    }

    private static boolean opens(ServerPlayer player) {
        player.closeContainer();
        player.getMainHandItem().use(player.level(), player, InteractionHand.MAIN_HAND);
        return player.containerMenu instanceof TerminalMenu;
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void thePocketArchive(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        HeartBlockEntity heart = heart(helper, at);
        shelf(helper, at.east());
        helper.runAfterDelay(20, () -> {
            heart.insert(key(Items.DIAMOND), 100, false);
            ServerPlayer player = join(helper, helper.absolutePos(DESK));
            try {
                ItemStack pocket = new ItemStack(DeskContent.POCKET_ARCHIVE.get());
                player.setItemInHand(InteractionHand.MAIN_HAND, pocket);
                helper.assertFalse(opens(player), "opens without an archive");
                BlockPos heartPos = helper.absolutePos(at);
                var hit = new BlockHitResult(heartPos.getCenter(), Direction.UP, heartPos, false);
                helper.assertTrue(pocket.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(), "cannot be connected");
                helper.assertFalse(opens(player), "opens without aether");
                pocket.set(EquipmentContent.STORED_AETHER.get(), 1000);
                helper.assertTrue(opens(player), "does not open");

                TerminalMenu menu = (TerminalMenu) player.containerMenu;
                var window = new Window<>(menu, player);
                // Opening counts as a tick.
                helper.assertValueEqual(PocketArchiveItem.stored(pocket), 1000 - (1 + TerminalMenu.INTERVAL) * PocketArchiveItem.cost(), "aether left");
                window.act(Op.TAKE_TO_INVENTORY, key(Items.DIAMOND), 0);
                helper.assertValueEqual(held(player, Items.DIAMOND), 64, "diamonds taken");
                // It must not go into the archive that it shows, nor be taken away.
                int slot = menu.slots.stream().filter(s -> s.getItem() == pocket).findFirst().orElseThrow().index;
                click(window, slot, ClickType.QUICK_MOVE);
                click(window, slot, ClickType.PICKUP);
                helper.assertTrue(player.getMainHandItem() == pocket && menu.getCarried().isEmpty(), "the Pocket Archive left its place: " + player.getMainHandItem() + " in the hand, " + menu.getCarried() + " carried");
                helper.assertTrue(menu.stillValid(player), "the window closes with " + PocketArchiveItem.stored(pocket) + " aether left, the archive is " + heart.online() + ", " + player.position() + ", " + heartPos);

                // Too far, then with a Broadcast Upgrade.
                player.teleportTo(helper.getLevel(), player.getX() + PocketArchiveItem.RANGE + 20, player.getY(), player.getZ(), 0, 0);
                helper.assertFalse(menu.stillValid(player), "works too far away");
                window.act(Op.TAKE_TO_INVENTORY, key(Items.DIAMOND), 0);
                helper.assertValueEqual(held(player, Items.DIAMOND), 64, "diamonds taken from too far away");
                helper.assertFalse(opens(player), "opens too far away");
                pocket.set(DeskContent.BROADCAST.get(), true);
                helper.assertTrue(opens(player), "does not open with a Broadcast Upgrade");
                ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
                player.teleportTo(nether, 0, 100, 0, 0, 0);
                helper.assertTrue(opens(player), "does not open in another dimension");

                // Empty in the middle of using it.
                pocket.set(EquipmentContent.STORED_AETHER.get(), PocketArchiveItem.cost());
                var last = new Window<>((TerminalMenu) player.containerMenu, player);
                helper.assertFalse(last.menu.stillValid(player), "works without aether");
                pocket.set(EquipmentContent.STORED_AETHER.get(), 1000);
                helper.assertTrue(opens(player), "does not open with aether again");
                helper.setBlock(at, Blocks.AIR);
                helper.assertFalse(player.containerMenu.stillValid(player), "works without a Heart");
                helper.succeed();
            } finally {
                player.closeContainer();
                player.server.getPlayerList().remove(player);
            }
        });
    }

    /** With a right click in the inventory, and only once. */
    @GameTest(template = "arena")
    public static void aBroadcastUpgradeIsPutIn(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack pocket = new ItemStack(DeskContent.POCKET_ARCHIVE.get());
        player.getInventory().setItem(0, pocket);
        player.inventoryMenu.setCarried(new ItemStack(DeskContent.BROADCAST_UPGRADE.get(), 2));
        for (int i = 0; i < 2; i++) player.inventoryMenu.clicked(36, 1, ClickType.PICKUP, player);
        ItemStack inSlot = player.getInventory().getItem(0), carried = player.inventoryMenu.getCarried();
        ItemStack changed = inSlot.is(DeskContent.POCKET_ARCHIVE.get()) ? inSlot : carried, rest = changed == inSlot ? carried : inSlot;
        helper.assertTrue(PocketArchiveItem.isBroadcasting(changed) && rest.is(DeskContent.BROADCAST_UPGRADE.get()) && rest.getCount() == 1, "left are " + inSlot + " and " + carried);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void settingsStayWithThePlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL), later = helper.makeMockPlayer(GameType.SURVIVAL);
        DeskSettings settings = new DeskSettings(Sort.MOD, true, Show.CRAFTABLE);
        player.setData(DeskContent.SETTINGS.get(), settings);
        later.load(player.saveWithoutId(new CompoundTag()));
        helper.assertValueEqual(later.getData(DeskContent.SETTINGS.get()), settings, "settings after loading");
        helper.succeed();
    }

    private DeskTests() {}
}
