package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.craft.AssemblerBlockEntity;
import com.aetherworks.archive.craft.BlueprintData;
import com.aetherworks.archive.craft.Blueprints;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.craft.JobData;
import com.aetherworks.archive.menu.CraftingDeskBlockEntity;
import com.aetherworks.archive.menu.CraftingDeskMenu;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import com.aetherworks.research.Entry;
import com.aetherworks.research.Facts;
import com.aetherworks.research.Journal;
import com.aetherworks.research.LockNoticePayload;
import com.aetherworks.research.PlayerBook;
import com.aetherworks.research.Research;
import com.aetherworks.research.ResearchData;
import com.aetherworks.research.ResearchLocks;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CrafterMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** Recipes and rituals that need research: who may make them, where, and what the player is told. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class LockTests {
    private static final BlockPos TABLE = new BlockPos(4, 2, 4);
    private static final int[][] RING = {{-2, -2}, {0, -2}, {2, -2}, {2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}};
    /** Places in the windows of the crafting table and of the Crafting Archive Desk, which are the same. */
    private static final int RESULT = 0, GRID = 1;

    // ---- Helpers ----

    /** Beside the table, with a name of its own, because books are also found by name. */
    private static ServerPlayer join(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        UUID id = UUID.randomUUID();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, "lock-" + id.toString().substring(0, 8)), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(TABLE.east());
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        player.getInventory().clearContent();
        return player;
    }

    /** Does something with a new player, who leaves afterwards in any case. */
    private static void with(GameTestHelper helper, Consumer<ServerPlayer> work) {
        ServerPlayer player = join(helper);
        try {
            work.accept(player);
        } finally {
            player.closeContainer();
            WellmawTests.leave(player);
        }
    }

    private static RecipeHolder<?> recipe(GameTestHelper helper, ResourceLocation id) {
        return helper.getLevel().getRecipeManager().byKey(id).orElseThrow(() -> new IllegalStateException("no recipe " + id));
    }

    /** What to put into the nine places. */
    private static List<ItemStack> layout(CraftingRecipe recipe) {
        List<ItemStack> grid = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
        List<Ingredient> ingredients = recipe.getIngredients();
        int width = recipe instanceof ShapedRecipe shaped ? shaped.getWidth() : 3;
        for (int i = 0; i < ingredients.size(); i++) if (!ingredients.get(i).isEmpty()) grid.set(i / width * 3 + i % width, ingredients.get(i).getItems()[0].copyWithCount(1));
        return grid;
    }

    private static List<ItemStack> layout(GameTestHelper helper, String recipe) {
        return layout((CraftingRecipe) recipe(helper, Aetherworks.id(recipe)).value());
    }

    private static Item product(GameTestHelper helper, String recipe) {
        return recipe(helper, Aetherworks.id(recipe)).value().getResultItem(helper.getLevel().registryAccess()).getItem();
    }

    private static Entry lock(String recipe) {
        Entry lock = Journal.lockOf(Aetherworks.id(recipe));
        if (lock == null) throw new IllegalStateException(recipe + " needs no research");
        return lock;
    }

    /** Open windows hear of it at the end of the tick, which these tests do not wait for. {@link #anOpenWindowHearsOfTheResearch} does. */
    private static void grant(ServerPlayer player, String recipe) {
        Research.grant(player.server, player.getUUID(), lock(recipe).id());
        ResearchLocks.unlocked(player);
    }

    /** By hand, as a player would. */
    private static AbstractContainerMenu open(GameTestHelper helper, ServerPlayer player, Block block) {
        if (!helper.getBlockState(TABLE).is(block)) helper.setBlock(TABLE, block);
        BlockPos at = helper.absolutePos(TABLE);
        helper.getBlockState(TABLE).useWithoutItem(helper.getLevel(), player, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
        helper.assertTrue(player.containerMenu != player.inventoryMenu, "no window opened");
        return player.containerMenu;
    }

    private static void fill(AbstractContainerMenu menu, List<ItemStack> grid) {
        for (int i = 0; i < 9; i++) menu.getSlot(GRID + i).set(grid.get(i).copy());
        settle(menu);
    }

    /** A desk only looks at its grid once a tick. */
    private static void settle(AbstractContainerMenu menu) {
        if (menu instanceof CraftingDeskMenu desk) desk.tick();
    }

    private static void assertGrid(GameTestHelper helper, AbstractContainerMenu menu, List<ItemStack> grid, String when) {
        for (int i = 0; i < 9; i++) helper.assertTrue(ItemStack.matches(menu.getSlot(GRID + i).getItem(), grid.get(i)), "place " + i + " holds " + menu.getSlot(GRID + i).getItem() + " " + when);
    }

    private static void assertNotice(GameTestHelper helper, ServerPlayer player, String recipe, String when) {
        ResearchLocks.update(player);
        LockNoticePayload expected = recipe.isEmpty() ? LockNoticePayload.NONE : new LockNoticePayload(player.containerMenu.containerId, lock(recipe).id());
        helper.assertValueEqual(ResearchLocks.notice(player), expected, "notice " + when);
    }

    // ---- Crafting ----

    /** Test 25. */
    @GameTest(template = "arena")
    public static void lockedRecipesAreRefused(GameTestHelper helper) {
        for (Block block : List.of(Blocks.CRAFTING_TABLE, DeskContent.CRAFTING_DESK.get())) {
            for (String recipe : List.of("node_tap", "ascendant_staff")) with(helper, player -> {
                String what = recipe + " in " + block;
                AbstractContainerMenu menu = open(helper, player, block);
                List<ItemStack> grid = layout(helper, recipe);
                fill(menu, grid);
                menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                menu.clicked(RESULT, 0, ClickType.QUICK_MOVE, player);
                helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty() && menu.getCarried().isEmpty() && player.getInventory().isEmpty(), what + " was made without research");
                assertGrid(helper, menu, grid, "after " + what + " was refused");

                grant(player, recipe);
                helper.assertTrue(menu.getSlot(RESULT).getItem().is(product(helper, recipe)), "after the research there is still no " + what);
                menu.clicked(RESULT, 0, ClickType.PICKUP, player);
                helper.assertTrue(menu.getCarried().is(product(helper, recipe)) && menu.getCarried().getCount() == 1, "taken from " + what + ": " + menu.getCarried());
                assertGrid(helper, menu, Collections.nCopies(9, ItemStack.EMPTY), "after " + what + " was made");
                menu.setCarried(ItemStack.EMPTY);

                // Everything else is as ever.
                List<ItemStack> planks = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
                planks.set(4, new ItemStack(Items.OAK_LOG));
                fill(menu, planks);
                helper.assertTrue(menu.getSlot(RESULT).getItem().is(Items.OAK_PLANKS), "no planks in " + block);
                menu.getSlot(GRID + 4).set(ItemStack.EMPTY);
                settle(menu);
            });
        }
        helper.succeed();
    }

    /** Test 25. Nobody touches the window after the research. */
    @GameTest(template = "arena")
    public static void anOpenWindowHearsOfTheResearch(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Runnable end = () -> {
            for (int i = 0; i < 9 && player.containerMenu instanceof CraftingMenu menu; i++) menu.getSlot(GRID + i).set(ItemStack.EMPTY);
            player.closeContainer();
            if (WellmawTests.isOnline(player)) WellmawTests.leave(player);
        };
        helper.startSequence().thenExecute(() -> guarded(end, () -> {
            fill(open(helper, player, Blocks.CRAFTING_TABLE), layout(helper, "node_tap"));
            Research.grant(player.server, player.getUUID(), lock("node_tap").id());
        })).thenExecuteAfter(3, () -> guarded(end, () -> {
            helper.assertTrue(player.containerMenu instanceof CraftingMenu, "the window has closed");
            helper.assertTrue(player.containerMenu.getSlot(RESULT).getItem().is(product(helper, "node_tap")), "the open window still shows no result");
        })).thenExecute(end).thenSucceed();
    }

    /** Test 25. No locked recipe fits into the grid of the inventory, so its result place is asked itself. */
    @GameTest(template = "arena")
    public static void everyResultPlaceKnowsTheLocks(GameTestHelper helper) {
        with(helper, player -> {
            ServerLevel level = helper.getLevel();
            var menu = player.inventoryMenu;
            ResultContainer result = (ResultContainer) menu.getSlot(RESULT).container;
            menu.getSlot(GRID).set(new ItemStack(Items.OAK_LOG));
            helper.assertTrue(result.getItem(0).is(Items.OAK_PLANKS), "no planks in the inventory");
            int locked = 0;
            for (Entry entry : Journal.entries()) for (ResourceLocation id : entry.unlocks()) {
                RecipeHolder<?> holder = recipe(helper, id);
                if (!(holder.value() instanceof CraftingRecipe)) continue;
                locked++;
                result.setItem(0, new ItemStack(Items.OAK_PLANKS));
                helper.assertFalse(result.setRecipeUsed(level, player, holder), id + " is allowed");
                helper.assertTrue(result.isEmpty() && result.getRecipeUsed() == null, id + " leaves a result");
            }
            helper.assertTrue(locked >= 25, "only " + locked + " locked recipes");
            grant(player, "node_tap");
            helper.assertTrue(result.setRecipeUsed(level, player, recipe(helper, Aetherworks.id("node_tap"))) && result.getRecipeUsed() != null, "refused after the research");
            menu.getSlot(GRID).set(ItemStack.EMPTY);
        });
        helper.succeed();
    }

    // ---- The notice ----

    /** Test 26. */
    @GameTest(template = "arena")
    public static void theNoticeStaysAsLongAsTheRefusal(GameTestHelper helper) {
        with(helper, player -> {
            assertNotice(helper, player, "", "at the start");
            RecipeHolder<?> tap = recipe(helper, Aetherworks.id("node_tap"));
            List<ItemStack> grid = layout(helper, "node_tap");
            player.awardRecipes(List.of(tap));
            for (ItemStack stack : grid) if (!stack.isEmpty()) player.getInventory().add(stack.copy());
            CraftingMenu menu = (CraftingMenu) open(helper, player, Blocks.CRAFTING_TABLE);
            assertNotice(helper, player, "", "of an empty table");
            menu.handlePlacement(false, tap, player);
            for (int i = 0; i < 9; i++) helper.assertTrue(menu.getSlot(GRID + i).getItem().isEmpty() == grid.get(i).isEmpty(), "the recipe book did not fill place " + i);
            for (int i = 0; i < 3; i++) assertNotice(helper, player, "node_tap", "after the recipe book, look " + i);

            ItemStack taken = menu.getSlot(GRID).getItem().copy();
            menu.getSlot(GRID).set(ItemStack.EMPTY);
            assertNotice(helper, player, "", "without all ingredients");
            menu.getSlot(GRID).set(taken);
            assertNotice(helper, player, "node_tap", "with all ingredients again");
            player.closeContainer();
            assertNotice(helper, player, "", "after closing the window");
            player.getInventory().clearContent();

            // Something else that the window may make.
            AbstractContainerMenu again = open(helper, player, Blocks.CRAFTING_TABLE);
            fill(again, grid);
            assertNotice(helper, player, "node_tap", "in a new window");
            grant(player, "node_tap");
            assertNotice(helper, player, "", "after the research");
            helper.assertFalse(again.getSlot(RESULT).getItem().isEmpty(), "no result after the research");
            for (int i = 0; i < 9; i++) again.getSlot(GRID + i).set(ItemStack.EMPTY);
        });
        helper.succeed();
    }

    /** Test 26, at the desk, which fills its grid by itself. */
    @GameTest(template = "arena")
    public static void theDeskHasTheNoticeToo(GameTestHelper helper) {
        with(helper, player -> {
            TestArchive archive = new TestArchive(helper.getLevel());
            for (ItemStack stack : layout(helper, "node_tap")) if (!stack.isEmpty()) archive.insert(ArchiveKey.of(stack), 1, false);
            helper.setBlock(TABLE, DeskContent.CRAFTING_DESK.get());
            helper.<CraftingDeskBlockEntity>getBlockEntity(TABLE).connect(archive);
            CraftingDeskMenu menu = (CraftingDeskMenu) open(helper, player, DeskContent.CRAFTING_DESK.get());
            menu.fillGrid(Aetherworks.id("node_tap"), false);
            helper.assertTrue(archive.contents().isEmpty(), "not laid out: " + archive.contents());
            for (int i = 0; i < 3; i++) {
                assertNotice(helper, player, "node_tap", "at the desk, look " + i);
                menu.tick();
            }
            // Without the event of the research, as when somebody changes the setting.
            boolean before = AetherConfig.RESEARCH_LOCKS.get();
            try {
                AetherConfig.RESEARCH_LOCKS.set(false);
                assertNotice(helper, player, "", "without locks");
                helper.assertTrue(menu.getSlot(RESULT).getItem().is(product(helper, "node_tap")), "no result without locks");
            } finally {
                AetherConfig.RESEARCH_LOCKS.set(before);
            }
            helper.<CraftingDeskBlockEntity>getBlockEntity(TABLE).clearContent();
        });
        helper.succeed();
    }

    // ---- Without a player ----

    /**
     * Does something while nobody in this world has finished the entry, and then gives it back to those who had. The world of the tests is
     * kept from one run to the next, so somebody always has. Only for work that is done in one tick.
     */
    private static void whileUnknown(GameTestHelper helper, Entry entry, Runnable work) {
        List<PlayerBook> knew = ResearchData.of(helper.getLevel().getServer()).all().stream().filter(book -> book.done.remove(entry.id())).toList();
        try {
            work.run();
        } finally {
            knew.forEach(book -> book.done.add(entry.id()));
        }
    }

    /** Test 27. Asked before and after with the same ingredients, because the game remembers its answers. */
    @GameTest(template = "arena")
    public static void aCrafterWaitsForAnybody(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        String recipe = "ascendant_staff";
        List<ItemStack> grid = layout(helper, recipe);
        CraftingInput input = CraftingInput.of(3, 3, grid);
        BlockPos at = helper.absolutePos(TABLE);
        FakePlayer machine = FakePlayerFactory.getMinecraft(level);
        whileUnknown(helper, lock(recipe), () -> with(helper, player -> {
            helper.setBlock(TABLE, Blocks.CRAFTER);
            CrafterBlockEntity crafter = helper.getBlockEntity(TABLE);
            for (int i = 0; i < 9; i++) crafter.setItem(i, grid.get(i).copy());
            CrafterMenu menu = (CrafterMenu) open(helper, player, Blocks.CRAFTER);
            int preview = menu.slots.size() - 1;
            for (int i = 0; i < 2; i++) {
                helper.assertTrue(CrafterBlock.getPotentialResults(level, input).isEmpty(), recipe + " is offered without research");
                level.getBlockState(at).tick(level, at, level.random);
                for (int j = 0; j < 9; j++) helper.assertTrue(ItemStack.matches(crafter.getItem(j), grid.get(j)), "the Crafter used up " + grid.get(j));
            }
            helper.assertTrue(menu.getSlot(preview).getItem().isEmpty(), "the window shows " + menu.getSlot(preview).getItem());
            helper.assertTrue(ResearchLocks.missing(machine, Aetherworks.id(recipe)) == lock(recipe), "a machine that acts as a player may make it");

            // Somebody else, who is not even here.
            Research.grant(level.getServer(), UUID.randomUUID(), lock(recipe).id());
            helper.assertTrue(ResearchLocks.missing(player, Aetherworks.id(recipe)) != null, "the research of a stranger counts for this player");
            helper.assertTrue(ResearchLocks.missing(machine, Aetherworks.id(recipe)) == null, "a machine that acts as a player may still not make it");
            helper.assertTrue(CrafterBlock.getPotentialResults(level, input).isPresent(), "the old answer was remembered");
            ResearchLocks.unlocked(player);
            helper.assertTrue(menu.getSlot(preview).getItem().is(product(helper, recipe)), "the window does not show the result");
            level.getBlockState(at).tick(level, at, level.random);
            helper.assertTrue(crafter.isEmpty(), "the Crafter does not work after the research");
            List<ItemEntity> made = level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3), e -> e.getItem().is(product(helper, recipe)));
            helper.assertValueEqual(made.size(), 1, "things made");
            made.forEach(ItemEntity::discard);
        }));
        helper.succeed();
    }

    /** Test 28. */
    @GameTest(template = "arena")
    public static void blueprintsOfLockedRecipesAreNotWritten(GameTestHelper helper) {
        with(helper, player -> {
            CraftingDeskMenu menu = (CraftingDeskMenu) open(helper, player, DeskContent.CRAFTING_DESK.get());
            var sheets = helper.<CraftingDeskBlockEntity>getBlockEntity(TABLE).blueprints();
            menu.getSlot(CraftingDeskMenu.BLANK).set(new ItemStack(CraftContent.BLUEPRINT.get(), 2));
            BlueprintData.Crafting wish = blueprint(helper, "node_tap");
            menu.write(wish);
            helper.assertTrue(sheets.getItem(0).getCount() == 2 && sheets.getItem(1).isEmpty(), "written without research");
            // The server looks at the grid, not at the name that the client gives.
            menu.write(new BlueprintData.Crafting(ResourceLocation.withDefaultNamespace("stick"), wish.grid(), wish.result(), false));
            helper.assertTrue(sheets.getItem(0).getCount() == 2 && sheets.getItem(1).isEmpty(), "written under another name");
            grant(player, "node_tap");
            menu.write(wish);
            helper.assertTrue(sheets.getItem(0).getCount() == 1 && wish.equals(sheets.getItem(1).get(CraftContent.BLUEPRINT_DATA.get())), "not written after the research");
            helper.<CraftingDeskBlockEntity>getBlockEntity(TABLE).clearContent();
        });
        helper.succeed();
    }

    private static BlueprintData.Crafting blueprint(GameTestHelper helper, String recipe) {
        BlueprintData.Crafting data = CraftingDeskMenu.recipe(helper.getLevel(), layout(helper, recipe).stream()
                .map(stack -> Optional.ofNullable(ArchiveKey.of(stack))).toList(), false);
        if (data == null || !data.recipe().equals(Aetherworks.id(recipe))) throw new IllegalStateException("no blueprint of " + recipe + ": " + data);
        return data;
    }

    /** Test 28. A factory that was built before keeps running, and stock has no owner at all. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void oldBlueprintsStillWork(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        JobData board = (JobData) CraftContent.board(archive);
        archive.jobs = board;
        helper.setBlock(TABLE, CraftContent.ASSEMBLER.get());
        AssemblerBlockEntity assembler = helper.getBlockEntity(TABLE);
        helper.assertTrue(assembler.items().insertItem(0, Blueprints.written(blueprint(helper, "node_tap")), false).isEmpty(), "the blueprint does not fit");
        assembler.connect(archive);
        archive.providers.add(assembler);
        for (ItemStack stack : layout(helper, "node_tap")) if (!stack.isEmpty()) archive.insert(ArchiveKey.of(stack), 1, false);
        ArchiveKey tap = ArchiveKey.of(new ItemStack(product(helper, "node_tap")));
        helper.assertTrue(board.keep(tap, 1), "cannot be kept in stock");
        helper.onEachTick(() -> {
            if (helper.testInfo.isDone() || assembler.isRemoved()) return;
            assembler.connect(archive);
            board.tick();
        });
        helper.succeedWhen(() -> helper.assertValueEqual(archive.amount(tap), 1L, "node taps made"));
    }

    // ---- Rituals ----

    private static void clearNodes(GameTestHelper helper) {
        for (NodeBlockEntity node : NodeIndex.within(helper.getLevel(), helper.absolutePos(TABLE), 48))
            helper.getLevel().setBlockAndUpdate(node.getBlockPos(), Blocks.AIR.defaultBlockState());
    }

    /** An altar with everything on it, and a full node. */
    private static AltarBlockEntity altar(GameTestHelper helper, String ritual) {
        RitualRecipe recipe = (RitualRecipe) recipe(helper, Aetherworks.id(ritual)).value();
        clearNodes(helper);
        helper.setBlock(TABLE, RitualContent.ALTAR.get());
        AltarBlockEntity altar = helper.getBlockEntity(TABLE);
        altar.setItem(recipe.center().getItems()[0].copyWithCount(1));
        for (int i = 0; i < RING.length; i++) {
            BlockPos at = TABLE.offset(RING[i][0], 0, RING[i][1]);
            helper.setBlock(at, Blocks.AIR);
            if (i >= recipe.pedestals().size()) continue;
            helper.setBlock(at, RitualContent.PEDESTAL.get());
            helper.<PedestalBlockEntity>getBlockEntity(at).setItem(recipe.pedestals().get(i).getItems()[0].copyWithCount(1));
        }
        BlockPos node = TABLE.offset(0, 3, -3);
        helper.setBlock(node, BuiltInRegistries.BLOCK.get(Aetherworks.id("aether_node")));
        helper.<NodeBlockEntity>getBlockEntity(node).setContents(new NodeContents(NodeType.STABLE, Collections.nCopies(Essence.values().length, 20), 6400, 6400, false));
        return altar;
    }

    private static void assertUntouched(GameTestHelper helper, AltarBlockEntity altar, String ritual, String when) {
        int left = 0;
        for (int[] at : RING) if (helper.getLevel().getBlockEntity(altar.getBlockPos().offset(at[0], 0, at[1])) instanceof PedestalBlockEntity pedestal && !pedestal.item().isEmpty()) left++;
        helper.assertTrue(!altar.isActive() && !altar.item().isEmpty(), ritual + " began " + when);
        helper.assertValueEqual(left, ((RitualRecipe) recipe(helper, Aetherworks.id(ritual)).value()).pedestals().size(), "offerings left " + when);
        helper.assertTrue(helper.<NodeBlockEntity>getBlockEntity(TABLE.offset(0, 3, -3)).aether() == 6400, "aether was drawn " + when);
    }

    /** Test 29. */
    @GameTest(template = "arena", batch = "lock_ritual", timeoutTicks = 200)
    public static void lockedRitualsAreRefused(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        AltarBlockEntity[] altar = {altar(helper, "hollow_summoning")};
        Runnable end = () -> {
            // Ends without failing, so that no boss comes and nothing is corrupted.
            altar[0].clearContent();
            clearNodes(helper);
            if (WellmawTests.isOnline(player)) WellmawTests.leave(player);
        };
        // A new node is listed from its first tick on.
        helper.startSequence().thenExecuteAfter(5, () -> guarded(end, () -> {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
            BlockPos at = helper.absolutePos(TABLE);
            player.gameMode.useItemOn(player, player.serverLevel(), player.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            assertUntouched(helper, altar[0], "hollow_summoning", "by the wrench");
            helper.assertValueEqual(altar[0].start(player), ResearchLocks.text(lock("hollow_summoning")), "answer of the altar");
            assertUntouched(helper, altar[0], "hollow_summoning", "without research");
            // Without a player there is nobody to ask.
            String said = altar[0].start().getString();
            helper.assertTrue(altar[0].isActive(), "it does not begin without a player: " + said);
        })).thenExecuteAfter(AltarBlockEntity.DURATION / 2, () -> guarded(end, () -> {
            helper.assertTrue(ResearchLocks.missing(player, Aetherworks.id("hollow_summoning")) != null, "the player has learned it by now");
            helper.assertTrue(altar[0].isActive(), "a running ritual was interrupted");
            altar[0].clearContent();

            // Laid out right, but there is no reactor anywhere near.
            altar[0] = altar(helper, "ascend");
            altar[0].start(player);
            assertUntouched(helper, altar[0], "ascend", "without research");
            helper.assertFalse(Research.book(player).facts().contains(Facts.ritual("ascend")), "noted although it is locked");
            grant(player, "ascend");
            altar[0].start();
            helper.assertFalse(Research.book(player).facts().contains(Facts.ritual("ascend")), "noted without a player");
            altar[0].start(player);
            assertUntouched(helper, altar[0], "ascend", "without a reactor");
            helper.assertTrue(Research.book(player).facts().contains(Facts.ritual("ascend")), "the offerings were not noted");
        })).thenExecute(end).thenSucceed();
    }

    /** Tidies up when a step fails, so that the next batch starts clean. */
    private static void guarded(Runnable end, Runnable step) {
        try {
            step.run();
        } catch (RuntimeException e) {
            end.run();
            throw e;
        }
    }

    // ---- Who may ----

    /** Test 30. In one tick, because the setting is shared by every test. */
    @GameTest(template = "arena")
    public static void whoNeedsNoResearch(GameTestHelper helper) {
        List<ResourceLocation> locks = Journal.entries().stream().flatMap(entry -> entry.unlocks().stream()).toList();
        helper.assertFalse(locks.isEmpty(), "nothing is locked");
        with(helper, player -> {
            boolean before = AetherConfig.RESEARCH_LOCKS.get();
            for (ResourceLocation id : locks) helper.assertTrue(ResearchLocks.missing(player, id) == Journal.lockOf(id), id + " is free");
            helper.assertTrue(ResearchLocks.missing(player, Aetherworks.id("ritual_altar")) == null && ResearchLocks.missing(player, Aetherworks.id("node_stabilising")) == null, "the first rituals are locked");
            try {
                AetherConfig.RESEARCH_LOCKS.set(false);
                for (ResourceLocation id : locks) helper.assertTrue(ResearchLocks.missing(player, id) == null && ResearchLocks.anyoneKnows(player.server, id), id + " is locked although locks are off");
            } finally {
                AetherConfig.RESEARCH_LOCKS.set(before);
            }
            player.setGameMode(GameType.CREATIVE);
            for (ResourceLocation id : locks) helper.assertTrue(ResearchLocks.missing(player, id) == null, id + " is locked in creative mode");
            player.setGameMode(GameType.SURVIVAL);

            // Both ways to the anchor hang on one entry.
            AbstractContainerMenu menu = open(helper, player, Blocks.CRAFTING_TABLE);
            List<String> anchors = List.of("rift_anchor", "rift_anchor_from_murkite");
            for (String recipe : anchors) {
                fill(menu, layout(helper, recipe));
                helper.assertTrue(menu.getSlot(RESULT).getItem().isEmpty(), recipe + " is not locked");
            }
            grant(player, "rift_anchor");
            for (String recipe : anchors) {
                fill(menu, layout(helper, recipe));
                helper.assertTrue(menu.getSlot(RESULT).getItem().is(product(helper, "rift_anchor")), recipe + " is still locked");
            }
            for (int i = 0; i < 9; i++) menu.getSlot(GRID + i).set(ItemStack.EMPTY);
        });
        helper.succeed();
    }

    /** The tooltips need the item of every locked recipe. */
    @GameTest(template = "arena")
    public static void tooltipsKnowWhatIsLocked(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Map<Item, Entry> products = ResearchLocks.products(level.getRecipeManager(), level.registryAccess());
        for (Entry entry : Journal.entries()) for (ResourceLocation id : entry.unlocks()) {
            ItemStack made = recipe(helper, id).value().getResultItem(level.registryAccess());
            if (recipe(helper, id).value() instanceof CraftingRecipe) helper.assertFalse(made.isEmpty(), id + " makes nothing");
            if (!made.isEmpty()) helper.assertTrue(products.get(made.getItem()) == entry, made + " is not known to need " + entry.id());
        }
        helper.assertFalse(products.containsKey(Items.AIR), "air needs research");
        helper.succeed();
    }

    private LockTests() {}
}
