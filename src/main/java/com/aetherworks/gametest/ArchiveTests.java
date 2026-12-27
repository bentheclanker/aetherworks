package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.ArchiveCommand;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.Cell;
import com.aetherworks.archive.CellItem;
import com.aetherworks.archive.CellLink;
import com.aetherworks.archive.CellStore;
import com.aetherworks.archive.HeartData;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.Store;
import com.aetherworks.archive.block.AnnexBlockEntity;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import com.aetherworks.archive.block.ConnectorBlock;
import com.aetherworks.archive.block.ConnectorBlockEntity;
import com.aetherworks.archive.block.ConnectorBlockEntity.Status;
import com.aetherworks.archive.block.ConnectorMenu;
import com.aetherworks.archive.block.DispatcherBlockEntity;
import com.aetherworks.archive.block.FilterMenu;
import com.aetherworks.archive.block.HeartBlock;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.HeartBlockEntity.State;
import com.aetherworks.archive.block.HeartMenu;
import com.aetherworks.archive.block.HeartMenu.Figure;
import com.aetherworks.archive.block.ShelfBlock;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.block.ShelfMenu;
import com.aetherworks.config.Knob;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.vault.TankVaultBlockEntity;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultControllerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.common.IOUtilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** Storing: index, memory crystals, devices on conduits, Intake, Dispatcher and Annex. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ArchiveTests {
    /** Enough for a Heart to find its devices and start. */
    private static final int START = 5;

    // ---- Building ----

    private static HeartBlockEntity heart(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ArchiveContent.HEART.get());
        HeartBlockEntity heart = helper.getBlockEntity(pos);
        charge(heart);
        return heart;
    }

    private static void charge(HeartBlockEntity heart) {
        heart.energy().insert(HeartBlockEntity.CAPACITY, false);
    }

    private static ShelfBlockEntity shelf(GameTestHelper helper, BlockPos pos, ItemStack... crystals) {
        helper.setBlock(pos, ArchiveContent.SHELF.get());
        ShelfBlockEntity shelf = helper.getBlockEntity(pos);
        for (int i = 0; i < crystals.length; i++) helper.assertTrue(shelf.crystals().insertItem(i, crystals[i], false).isEmpty(), "a crystal does not fit");
        return shelf;
    }

    private static ItemStack crystal(ItemLike item) {
        return new ItemStack(item);
    }

    /** Its front touches the block on that side. */
    private static <T extends ConnectorBlockEntity> T connector(GameTestHelper helper, Block block, BlockPos pos, Direction facing) {
        helper.setBlock(pos, block.defaultBlockState().setValue(ConnectorBlock.FACING, facing));
        return helper.getBlockEntity(pos);
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos);
    }

    private static PipeBlockEntity conduit(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.CONDUIT.get());
        return helper.getBlockEntity(pos);
    }

    private static ArchiveKey key(ItemLike item) {
        return ArchiveKey.of(new ItemStack(item));
    }

    /** One of many kinds. */
    private static ArchiveKey kind(int number) {
        ItemStack stack = new ItemStack(Items.PAPER);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(number));
        return ArchiveKey.of(stack);
    }

    private static ArchiveKey water() {
        return ArchiveKey.of(new FluidStack(Fluids.WATER, 1));
    }

    private static void running(GameTestHelper helper, HeartBlockEntity... hearts) {
        for (HeartBlockEntity heart : hearts) helper.assertTrue(heart.online(), "a Heart is " + heart.state());
    }

    private static CellStore cells(GameTestHelper helper) {
        return CellStore.of(helper.getLevel().getServer());
    }

    /** Breaks a block and picks up what it left. */
    private static List<ItemStack> broken(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        List<ItemStack> found = new ArrayList<>();
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(2))) {
            found.add(item.getItem().copy());
            item.discard();
        }
        return found;
    }

    private static ItemStack only(GameTestHelper helper, List<ItemStack> stacks, Item item) {
        List<ItemStack> found = stacks.stream().filter(s -> s.is(item)).toList();
        helper.assertValueEqual(found.size(), 1, "stacks of " + item);
        return found.getFirst();
    }

    private static void placeAsPlayer(GameTestHelper helper, ItemStack stack, BlockPos pos) {
        helper.setBlock(pos, Blocks.AIR);
        BlockPos at = helper.absolutePos(pos);
        var context = new BlockPlaceContext(helper.makeMockPlayer(GameType.CREATIVE), InteractionHand.MAIN_HAND, stack, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
        helper.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "cannot be placed");
    }

    // ---- Index ----

    /** Shelves of all sizes and an Annex, with random moves. What a simple map says must always be true. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void hundredThousandMovesMatchAMap(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.CRYSTAL_32K), crystal(ArchiveContent.FLUID_64));
        shelf(helper, new BlockPos(5, 2, 4), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.FLUID_512));
        ShelfBlockEntity last = shelf(helper, new BlockPos(4, 2, 5), crystal(ArchiveContent.CRYSTAL_262K));
        chest(helper, new BlockPos(4, 2, 2));
        connector(helper, ArchiveContent.ANNEX.get(), new BlockPos(4, 2, 3), Direction.NORTH);
        Map<ArchiveKey, Long> heard = new HashMap<>();
        // Kept in a field of the Heart, and gone with it.
        heart.listen(new Listener() {
            @Override public void changed(ArchiveKey key, long total) { heard.put(key, total); }
            @Override public void reset() {}
        });
        helper.runAfterDelay(30, () -> {
            running(helper, heart);
            press(helper, new ShelfMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), last), ShelfMenu.HIGHER, 3);
            Random random = new Random(3);
            Map<ArchiveKey, Long> expected = new HashMap<>();
            List<ArchiveKey> keys = new ArrayList<>();
            for (int i = 0; i < 150; i++) keys.add(kind(i));
            for (var item : List.of(Items.DIRT, Items.ENDER_PEARL, Items.DIAMOND_SWORD)) keys.add(key(item));
            for (var fluid : List.of(Fluids.WATER, Fluids.LAVA)) keys.add(ArchiveKey.of(new FluidStack(fluid, 1)));
            for (int i = 0; i < 100_000; i++) {
                ArchiveKey key = keys.get(random.nextInt(keys.size()));
                long amount = 1 + random.nextInt(random.nextInt(20) == 0 ? 20_000 : 300), before = expected.getOrDefault(key, 0L), moved, promised;
                if (random.nextInt(100) < 52) {
                    promised = heart.insert(key, amount, true);
                    moved = heart.insert(key, amount, false);
                    expected.put(key, before + moved);
                    helper.assertTrue(moved <= promised, "took " + moved + " of " + key + " after promising " + promised);
                } else {
                    promised = heart.extract(key, amount, true);
                    moved = heart.extract(key, amount, false);
                    expected.put(key, before - moved);
                    helper.assertValueEqual(moved, Math.min(amount, before), "taken of " + key);
                    helper.assertValueEqual(promised, moved, "promised of " + key);
                }
                if (heart.amount(key) != expected.get(key)) helper.fail("after " + i + " moves there are " + heart.amount(key) + " of " + key + " instead of " + expected.get(key));
                if (moved > 0) helper.assertValueEqual(heard.get(key), expected.get(key), "what a listener heard of " + key);
            }
            Map<ArchiveKey, Long> counted = new HashMap<>(), listed = new HashMap<>();
            for (Store store : heart.index().stores()) store.forEach((key, amount) -> counted.merge(key, amount, Long::sum));
            heart.forEach(listed::put);
            expected.values().removeIf(amount -> amount == 0);
            helper.assertValueEqual(counted, expected, "contents of all stores");
            helper.assertValueEqual(listed, expected, "contents of the index");
            helper.assertTrue(expected.size() > 100, "hardly anything is left to compare");
            helper.succeed();
        });
    }

    /** High priority fills first and empties last, and a shelf only takes what its samples allow. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void priorityAndSamplesOfShelves(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity low = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K)), high = shelf(helper, new BlockPos(5, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        ArchiveKey dirt = key(Items.DIRT), sword = key(Items.DIAMOND_SWORD);
        ItemStack worn = new ItemStack(Items.DIAMOND_SWORD);
        worn.setDamageValue(5);
        helper.runAfterDelay(START, () -> {
            running(helper, heart);
            Store lowStore = low.stores().getFirst(), highStore = high.stores().getFirst();
            ShelfMenu menu = new ShelfMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), high);
            press(helper, menu, ShelfMenu.HIGHER, 12);
            helper.assertValueEqual(high.priority(), ShelfBlockEntity.MAX_PRIORITY, "highest priority");
            helper.assertValueEqual(heart.insert(dirt, 5000, false), 5000L, "dirt stored");
            helper.assertValueEqual(highStore.amount(dirt), 4096L, "dirt in the shelf with priority");
            helper.assertValueEqual(heart.extract(dirt, 1000, false), 1000L, "dirt taken");
            helper.assertValueEqual(lowStore.amount(dirt), 0L, "dirt left in the shelf without priority");
            helper.assertValueEqual(highStore.amount(dirt), 4000L, "dirt left in the shelf with priority");
            // Now it only takes swords, and what is in it stays available.
            high.filter().set(0, sword, helper.getLevel().registryAccess());
            helper.assertValueEqual(heart.insert(dirt, 50, false), 50L, "dirt stored");
            helper.assertValueEqual(lowStore.amount(dirt), 50L, "dirt that the filter sent on");
            helper.assertValueEqual(heart.insert(ArchiveKey.of(worn), 1, false), 1L, "worn sword");
            helper.assertValueEqual(highStore.amount(ArchiveKey.of(worn)), 1L, "worn sword that counts as the same item");
            press(helper, menu, FilterMenu.EXACT, 1);
            heart.insert(ArchiveKey.of(worn), 1, false);
            helper.assertValueEqual(lowStore.amount(ArchiveKey.of(worn)), 1L, "worn sword that is no exact match");
            press(helper, menu, FilterMenu.DENY, 1);
            heart.insert(sword, 1, false);
            helper.assertValueEqual(lowStore.amount(sword), 1L, "sword that is denied");
            helper.assertValueEqual(heart.extract(dirt, 9000, false), 4050L, "all dirt");
            helper.succeed();
        });
    }

    private static void press(GameTestHelper helper, FilterMenu menu, int button, int times) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < times; i++) helper.assertTrue(menu.clickMenuButton(player, button), "button " + button + " does nothing");
    }

    // ---- Crystals ----

    /** Out of a broken shelf, through a chest, into another archive. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void crystalsKeepTheirContents(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 1);
        HeartBlockEntity first = heart(helper, new BlockPos(1, 2, 1)), second = heart(helper, new BlockPos(7, 2, 7));
        shelf(helper, at, crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.FLUID_64));
        ShelfBlockEntity other = shelf(helper, new BlockPos(6, 2, 7));
        ChestBlockEntity chest = chest(helper, new BlockPos(4, 2, 4));
        CellLink[] links = new CellLink[2];
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, first, second);
            helper.assertValueEqual(helper.getBlockState(at).getValue(ShelfBlock.CRYSTALS), 2, "crystals shown");
            helper.assertValueEqual(first.insert(key(Items.DIRT), 1000, false), 1000L, "dirt stored");
            helper.assertValueEqual(first.insert(kind(7), 5, false), 5L, "paper stored");
            helper.assertValueEqual(first.insert(water(), 2500, false), 2500L, "water stored");
            List<ItemStack> drops = broken(helper, at);
            helper.assertValueEqual(first.amount(key(Items.DIRT)), 0L, "dirt after the shelf is gone");
            helper.assertValueEqual(first.extract(key(Items.DIRT), 10, false), 0L, "dirt taken after the shelf is gone");
            ItemStack items = only(helper, drops, ArchiveContent.CRYSTAL_4K.get()), fluids = only(helper, drops, ArchiveContent.FLUID_64.get());
            only(helper, drops, ArchiveContent.SHELF.get().asItem());
            links[0] = CellItem.link(items);
            links[1] = CellItem.link(fluids);
            helper.assertTrue(links[0].kinds() == 2 && links[0].amount() == 1005 && links[1].kinds() == 1 && links[1].amount() == 2500, "wrong summaries " + links[0] + ", " + links[1]);
            // Nothing hurts one that lies around.
            var level = helper.getLevel();
            helper.assertTrue(items.getItem().components().has(net.minecraft.core.component.DataComponents.FIRE_RESISTANT) && !items.canBeHurtBy(level.damageSources().cactus())
                    && items.getEntityLifespan(level) == Integer.MAX_VALUE, "a used crystal can be destroyed");
            chest.setItem(0, items);
            chest.setItem(1, fluids);
        // The file is written in the background, which takes longer on a busy computer.
        }).thenIdle(30).thenWaitUntil(() -> {
            for (CellLink link : links) helper.assertTrue(Files.exists(cells(helper).path(link.id())), "no file for a crystal in a chest");
        }).thenExecute(() -> {
            for (int i = 0; i < 2; i++) helper.assertTrue(other.crystals().insertItem(i, chest.removeItemNoUpdate(i), false).isEmpty(), "crystal refused");
        }).thenIdle(3).thenExecute(() -> {
            helper.assertValueEqual(second.amount(key(Items.DIRT)), 1000L, "dirt in the other archive");
            helper.assertValueEqual(second.amount(kind(7)), 5L, "paper in the other archive");
            helper.assertValueEqual(second.amount(water()), 2500L, "water in the other archive");
            helper.assertValueEqual(second.extract(key(Items.DIRT), 5000, false), 1000L, "dirt taken");
            // The way of a player: through the window.
            ShelfMenu menu = new ShelfMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), other);
            menu.quickMoveStack(helper.makeMockPlayer(GameType.SURVIVAL), 0);
            helper.assertTrue(other.crystals().getStackInSlot(0).isEmpty(), "shift-click left the crystal");
            ItemStack taken = menu.slots.stream().filter(s -> s.getItem().is(ArchiveContent.CRYSTAL_4K.get())).findFirst().orElseThrow().getItem();
            helper.assertTrue(CellItem.link(taken).id().equals(links[0].id()) && CellItem.link(taken).amount() == 5, "wrong summary after moving by hand");
            helper.assertValueEqual(second.amount(kind(7)), 0L, "paper after the crystal is gone");
        }).thenSucceed();
    }

    /** Two items with one id never work at the same time, and nothing is counted twice. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void copiesWaitForTheOriginal(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity one = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K)), two = shelf(helper, new BlockPos(5, 2, 4));
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            heart.insert(key(Items.DIRT), 300, false);
            two.crystals().insertItem(0, one.crystals().getStackInSlot(0).copy(), false);
            helper.assertValueEqual(two.state(0), Cell.State.COPY, "state of the copy");
        }).thenIdle(25).thenExecute(() -> {
            helper.assertValueEqual(two.state(0), Cell.State.COPY, "state of the copy");
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 300L, "dirt");
            helper.assertValueEqual(heart.extract(key(Items.DIRT), 100, false), 100L, "dirt taken");
            // The copy goes and comes, and the original does not mind.
            ItemStack copy = two.crystals().extractItem(0, 1, false);
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 200L, "dirt without the copy");
            two.crystals().insertItem(0, copy, false);
            one.crystals().extractItem(0, 1, false);
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 0L, "dirt without the original");
        }).thenIdle(25).thenExecute(() -> {
            helper.assertValueEqual(two.state(0), Cell.State.WORKING, "state once it is the only one");
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 200L, "dirt in the copy");
            helper.assertValueEqual(CellItem.link(two.crystals().getStackInSlot(0)).amount(), 200L, "summary");
        }).thenSucceed();
    }

    /** Writes and reads real files. What a missing mod left behind stays, and what cannot be read is not touched. */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void contentsComeBackFromFiles(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.CRYSTAL_4K));
        CellStore cells = cells(helper);
        ItemStack[] stacks = new ItemStack[2];
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            heart.insert(key(Items.DIRT), 4096, false);
            heart.insert(kind(3), 20, false);
            for (int i = 0; i < 2; i++) stacks[i] = shelf.crystals().extractItem(i, 1, false);
            cells.reload(CellItem.link(stacks[0]).id());
            edit(cells.path(CellItem.link(stacks[0]).id()), data -> {
                CompoundTag item = new CompoundTag(), entry = new CompoundTag();
                item.putString("id", "gone_mod:widget");
                entry.put("Key", item);
                entry.putLong("Amount", 77);
                // In place of some dirt, because the crystal is full.
                ListTag contents = data.getList("Contents", Tag.TAG_COMPOUND);
                contents.getCompound(0).putLong("Amount", 4000);
                contents.add(entry);
            });
            shelf.crystals().insertItem(0, stacks[0].copy(), false);
            helper.assertValueEqual(shelf.state(0), Cell.State.LOADING, "state while the file is read");
        }).thenWaitUntil(() -> helper.assertValueEqual(shelf.state(0), Cell.State.WORKING, "state after reading")).thenIdle(2).thenExecute(() -> {
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 4000L, "dirt from the file");
            CellLink link = CellItem.link(shelf.crystals().getStackInSlot(0));
            helper.assertTrue(link.unknown() == 1 && link.kinds() == 2 && link.amount() == 4077, "wrong summary " + link);
            // The unknown ones take up room.
            helper.assertValueEqual(heart.insert(key(Items.DIRT), 100, false), 19L, "dirt that fits");
            shelf.crystals().extractItem(0, 1, false);
            cells.reload(link.id());
            boolean[] kept = {false};
            edit(cells.path(link.id()), data -> {
                for (Tag entry : data.getList("Contents", Tag.TAG_COMPOUND)) kept[0] |= ((CompoundTag) entry).getCompound("Key").getString("id").equals("gone_mod:widget") && ((CompoundTag) entry).getLong("Amount") == 77;
            });
            helper.assertTrue(kept[0], "what belongs to a missing mod was not saved again");
            // A file that is no longer one.
            UUID id = CellItem.link(stacks[1]).id();
            cells.reload(id);
            write(cells.path(id), new byte[]{1, 2, 3});
            shelf.crystals().insertItem(0, stacks[1].copy(), false);
            ItemStack lost = crystal(ArchiveContent.CRYSTAL_4K);
            lost.set(ArchiveContent.CELL_LINK.get(), new CellLink(new UUID(5, helper.absolutePos(BlockPos.ZERO).asLong()), 1, 64, 0));
            shelf.crystals().insertItem(1, lost, false);
        }).thenWaitUntil(() -> helper.assertTrue(shelf.state(0) != Cell.State.LOADING && shelf.state(1) != Cell.State.LOADING, "still reading")).thenExecute(() -> {
            for (int i = 0; i < 2; i++) helper.assertValueEqual(shelf.state(i), Cell.State.UNKNOWN, "state of crystal " + i);
            helper.assertValueEqual(heart.insert(key(Items.DIRT), 10, false), 0L, "dirt stored in crystals that do not work");
        }).thenIdle(220).thenExecute(() -> {
            Path file = cells.path(CellItem.link(stacks[1]).id());
            try {
                helper.assertTrue(Arrays.equals(Files.readAllBytes(file), new byte[]{1, 2, 3}), "a damaged file was written over");
                helper.assertFalse(Files.exists(cells.path(CellItem.link(shelf.crystals().getStackInSlot(1)).id())), "a file was made for an unknown crystal");
                Files.delete(file);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).thenSucceed();
    }

    private static void edit(Path file, java.util.function.Consumer<CompoundTag> change) {
        try {
            CompoundTag root = NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
            change.accept(root.getCompound("data"));
            NbtIo.writeCompressed(root, file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, byte[] bytes) {
        try {
            Files.write(file, bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The file is there soon after the first item, and again after changes, without any help from the game's own saving. */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void crystalsAreSavedSoon(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            heart.insert(key(Items.DIRT), 10, false);
            helper.assertTrue(CellItem.link(shelf.crystals().getStackInSlot(0)) != null && shelf.saveWithoutMetadata(helper.getLevel().registryAccess()).toString().contains("aetherworks:memory_crystal"), "the id is not saved with the shelf");
        }).thenWaitUntil(() -> helper.assertValueEqual(saved(helper, shelf), 10L, "items in the file")).thenExecute(() -> heart.insert(key(Items.DIRT), 15, false))
                .thenIdle(210).thenWaitUntil(() -> helper.assertValueEqual(saved(helper, shelf), 25L, "items in the file")).thenSucceed();
    }

    /** Something is in the way of the file, as with a full disk. Once that is gone, the contents are saved without another change. */
    @GameTest(batch = "save_fails", template = "arena", timeoutTicks = 40_000)
    public static void failedSavesAreTriedAgain(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        Path[] file = new Path[1];
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            heart.insert(key(Items.DIRT), 10, false);
            file[0] = cells(helper).path(CellItem.link(shelf.crystals().getStackInSlot(0)).id());
            helper.assertFalse(Files.exists(file[0]), "it is saved too early for this test");
            try {
                Files.createDirectories(file[0].resolve("in_the_way"));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).thenIdle(5).thenExecute(() -> {
            IOUtilities.waitUntilIOWorkerComplete();
            try {
                Files.delete(file[0].resolve("in_the_way"));
                Files.delete(file[0]);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }).thenWaitUntil(() -> helper.assertValueEqual(saved(helper, shelf), 10L, "items in the file")).thenSucceed();
    }

    /** After /save-off the files of the world stay as they are, and after /save-on nothing was forgotten. */
    @GameTest(batch = "save_off", template = "arena", timeoutTicks = 40_000)
    public static void nothingIsSavedDuringABackup(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            overworld.noSave = true;
            heart.insert(key(Items.DIRT), 10, false);
        }).thenIdle(20).thenExecute(() -> {
            IOUtilities.waitUntilIOWorkerComplete();
            overworld.noSave = false;
            helper.assertValueEqual(saved(helper, shelf), 0L, "items in a file that was written during the backup");
        }).thenWaitUntil(() -> helper.assertValueEqual(saved(helper, shelf), 10L, "items in the file")).thenSucceed();
    }

    private static long saved(GameTestHelper helper, ShelfBlockEntity shelf) {
        Path file = cells(helper).path(CellItem.link(shelf.crystals().getStackInSlot(0)).id());
        if (!Files.exists(file)) return 0;
        long[] sum = {0};
        try {
            for (Tag entry : NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompound("data").getList("Contents", Tag.TAG_COMPOUND)) sum[0] += ((CompoundTag) entry).getLong("Amount");
        } catch (IOException e) {
            return 0;
        }
        return sum[0];
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void lostCrystalsCanBeRestored(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_32K));
        helper.runAfterDelay(START, () -> {
            running(helper, heart);
            heart.insert(key(Items.DIAMOND), 64, false);
            ItemStack lost = shelf.crystals().extractItem(0, 1, false);
            UUID id = CellItem.link(lost).id();
            var server = helper.getLevel().getServer();
            var source = server.createCommandSourceStack().withSuppressedOutput();
            server.getCommands().performPrefixedCommand(source, "aetherworks cells list");
            helper.assertTrue(server.getCommands().getDispatcher().getRoot().getChild(Aetherworks.MODID).getChild("cells").canUse(source)
                    && !server.getCommands().getDispatcher().getRoot().getChild(Aetherworks.MODID).getChild("cells").canUse(source.withPermission(0)), "wrong permission");
            ItemStack again = ArchiveCommand.restored(cells(helper), id);
            helper.assertTrue(again != null && ItemStack.isSameItemSameComponents(again, lost), "restored " + again);
            helper.assertTrue(ArchiveCommand.restored(cells(helper), new UUID(1, 2)) == null, "restored something that never was");
            shelf.crystals().insertItem(0, again, false);
            helper.runAfterDelay(2, () -> {
                helper.assertValueEqual(heart.amount(key(Items.DIAMOND)), 64L, "diamonds");
                helper.succeed();
            });
        });
    }

    /** A used crystal is no ingredient, even when it is empty. */
    @GameTest(template = "arena")
    public static void usedCrystalsAreNoIngredients(GameTestHelper helper) {
        ItemStack used = crystal(ArchiveContent.CRYSTAL_4K);
        used.set(ArchiveContent.CELL_LINK.get(), new CellLink(new UUID(1, 1), 0, 0, 0));
        for (ItemStack last : List.of(crystal(ArchiveContent.CRYSTAL_4K), used)) {
            ItemStack none = ItemStack.EMPTY, fresh = crystal(ArchiveContent.CRYSTAL_4K);
            var input = CraftingInput.of(3, 3, List.of(none, material("mnemosite_crystal"), none, fresh, fresh, last, none, material("cobalt_ingot"), none));
            boolean works = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).filter(r -> r.value().assemble(input, helper.getLevel().registryAccess()).is(ArchiveContent.CRYSTAL_32K.get())).isPresent();
            helper.assertValueEqual(works, last != used, "recipe with " + last);
        }
        helper.succeed();
    }

    private static ItemStack material(String id) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Aetherworks.id(id)));
    }

    // ---- Heart and network ----

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void twoHeartsStopEachOther(GameTestHelper helper) {
        BlockPos second = new BlockPos(6, 2, 4);
        HeartBlockEntity one = heart(helper, new BlockPos(2, 2, 4));
        shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        conduit(helper, new BlockPos(4, 2, 4));
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, one);
            helper.assertValueEqual(one.insert(key(Items.DIRT), 100, false), 100L, "dirt stored");
            conduit(helper, new BlockPos(5, 2, 4));
            heart(helper, second);
        }).thenIdle(25).thenExecute(() -> {
            HeartBlockEntity two = helper.getBlockEntity(second);
            helper.assertTrue(one.state() == State.TWO_HEARTS && two.state() == State.TWO_HEARTS, "Hearts are " + one.state() + " and " + two.state());
            helper.assertTrue(one.other() == two && two.other() == one, "they do not know each other");
            HeartMenu menu = new HeartMenu(1, one);
            helper.assertTrue(menu.state() == State.TWO_HEARTS && menu.other().equals(helper.absolutePos(second)), "the window shows " + menu.other());
            helper.assertTrue(one.insert(key(Items.DIRT), 5, false) == 0 && one.extract(key(Items.DIRT), 5, false) == 0 && one.amount(key(Items.DIRT)) == 0, "it still works");
            helper.setBlock(second, Blocks.AIR);
        }).thenIdle(25).thenExecute(() -> {
            running(helper, one);
            helper.assertValueEqual(one.amount(key(Items.DIRT)), 100L, "dirt afterwards");
        }).thenSucceed();
    }

    /** Both archives use the same two conduits. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void coloursKeepArchivesApart(GameTestHelper helper) {
        HeartBlockEntity red = heart(helper, new BlockPos(3, 2, 3)), blue = heart(helper, new BlockPos(3, 2, 5));
        shelf(helper, new BlockPos(4, 2, 3), crystal(ArchiveContent.CRYSTAL_4K));
        shelf(helper, new BlockPos(5, 2, 4), crystal(ArchiveContent.CRYSTAL_4K));
        // The Hearts are at the first conduit, the shelves at the second.
        PipeBlockEntity start = conduit(helper, new BlockPos(3, 2, 4)), end = conduit(helper, new BlockPos(4, 2, 4));
        helper.setBlock(new BlockPos(4, 2, 3), Blocks.AIR);
        shelf(helper, new BlockPos(4, 3, 4), crystal(ArchiveContent.CRYSTAL_4K));
        start.conduit(PipeKind.POWER).change(Direction.NORTH, s -> s.channel = 14);
        start.conduit(PipeKind.POWER).change(Direction.SOUTH, s -> s.channel = 11);
        end.conduit(PipeKind.POWER).change(Direction.UP, s -> s.channel = 14);
        end.conduit(PipeKind.POWER).change(Direction.EAST, s -> s.channel = 11);
        helper.startSequence().thenIdle(25).thenExecute(() -> {
            running(helper, red, blue);
            helper.assertTrue(red.deviceCount() == 1 && blue.deviceCount() == 1, "devices: " + red.deviceCount() + " and " + blue.deviceCount());
            red.insert(key(Items.REDSTONE), 10, false);
            blue.insert(key(Items.LAPIS_LAZULI), 20, false);
            helper.assertTrue(red.amount(key(Items.LAPIS_LAZULI)) == 0 && blue.amount(key(Items.REDSTONE)) == 0, "one sees what the other has");
            // The red shelf changes sides, with its contents.
            end.conduit(PipeKind.POWER).change(Direction.UP, s -> s.channel = 11);
        }).thenIdle(45).thenExecute(() -> {
            helper.assertTrue(red.deviceCount() == 0 && blue.deviceCount() == 2, "devices: " + red.deviceCount() + " and " + blue.deviceCount());
            helper.assertTrue(red.amount(key(Items.REDSTONE)) == 0 && blue.amount(key(Items.REDSTONE)) == 10, "the contents did not go along");
        }).thenSucceed();
    }

    /** Only the Heart takes aether. Without it everything stops and nothing is lost. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void archivesNeedPower(GameTestHelper helper) {
        helper.setBlock(new BlockPos(4, 2, 4), ArchiveContent.HEART.get());
        HeartBlockEntity heart = helper.getBlockEntity(new BlockPos(4, 2, 4));
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(3, 2, 4), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.CRYSTAL_2M));
        PipeBlockEntity wire = conduit(helper, new BlockPos(5, 2, 4));
        AnnexBlockEntity annex = connector(helper, ArchiveContent.ANNEX.get(), new BlockPos(4, 2, 5), Direction.UP);
        int cost = Knob.ARCHIVE_POWER.scale(HeartBlockEntity.UPKEEP + ShelfBlockEntity.UPKEEP + ArchiveContent.CRYSTAL_4K.get().upkeep + ArchiveContent.CRYSTAL_2M.get().upkeep + AnnexBlockEntity.UPKEEP);
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            helper.assertValueEqual(heart.state(), State.NO_POWER, "state without aether");
            for (ArchiveBlockEntity device : List.of(shelf, annex)) {
                var energy = helper.getLevel().getCapability(CoreEnergy.BLOCK, device.getBlockPos(), Direction.UP);
                helper.assertTrue(energy != null && energy.insert(1000, false) == 0, "a device takes aether");
            }
            helper.assertValueEqual(heart.cost(), cost, "aether a tick");
            helper.assertValueEqual(wire.energyView(null).insert(cost * 40 - 1, false), cost * 40L - 1, "aether over a conduit");
        }).thenIdle(3).thenExecute(() -> {
            helper.assertValueEqual(heart.state(), State.NO_POWER, "state with too little to start");
            helper.assertValueEqual(heart.energy().stored(), cost * 40L - 1, "aether that it kept");
            wire.energyView(null).insert(1, false);
        }).thenIdle(3).thenExecute(() -> {
            running(helper, heart);
            helper.assertValueEqual(heart.insert(key(Items.DIRT), 100, false), 100L, "dirt stored");
        }).thenIdle(45).thenExecute(() -> {
            helper.assertValueEqual(heart.state(), State.NO_POWER, "state after the aether ran out");
            helper.assertTrue(heart.insert(key(Items.DIRT), 1, false) == 0 && heart.extract(key(Items.DIRT), 1, false) == 0 && !heart.usePower(0) && shelf.archive() == null, "it works without aether");
            helper.assertFalse(helper.getBlockState(new BlockPos(4, 2, 4)).getValue(HeartBlock.LIT), "still lit");
            charge(heart);
        }).thenIdle(3).thenExecute(() -> {
            running(helper, heart);
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 2, 4)).getValue(HeartBlock.LIT), "not lit");
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 100L, "dirt afterwards");
            long before = heart.energy().stored();
            helper.assertTrue(heart.usePower(500) && heart.energy().stored() == before - 500 && !heart.usePower(HeartBlockEntity.CAPACITY), "wrong aether for work");
        }).thenSucceed();
    }

    /** Its item keeps id and aether, and a copy becomes a Heart of its own. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void heartsKeepTheirId(GameTestHelper helper) {
        BlockPos first = new BlockPos(2, 2, 2), next = new BlockPos(6, 2, 2), copied = new BlockPos(2, 2, 6);
        HeartBlockEntity heart = heart(helper, first);
        UUID[] id = new UUID[1];
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            id[0] = heart.id();
            var level = helper.getLevel();
            helper.assertValueEqual(HeartData.of(level.getServer()).place(id[0]), GlobalPos.of(level.dimension(), helper.absolutePos(first)), "known place");
            ItemStack item = only(helper, broken(helper, first), ArchiveContent.HEART_ITEM.get());
            helper.assertTrue(id[0].equals(item.get(ArchiveContent.HEART_ID.get())) && item.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L) > 90_000, "the item forgot something");
            helper.assertTrue(HeartData.of(level.getServer()).place(id[0]) == null, "still at its old place");
            helper.assertTrue(!item.canBeHurtBy(level.damageSources().cactus()) && item.getEntityLifespan(level) == Integer.MAX_VALUE, "a used Heart can be destroyed");
            placeAsPlayer(helper, item.copy(), next);
        }).thenIdle(2).thenExecute(() -> {
            HeartBlockEntity moved = helper.getBlockEntity(next);
            helper.assertValueEqual(moved.id(), id[0], "id of the moved Heart");
            helper.assertTrue(moved.energy().stored() > 90_000, "aether of the moved Heart");
            ItemStack copy = new ItemStack(ArchiveContent.HEART_ITEM.get());
            copy.applyComponents(moved.collectComponents());
            placeAsPlayer(helper, copy, copied);
        }).thenIdle(2).thenExecute(() -> {
            HeartBlockEntity moved = helper.getBlockEntity(next), copy = helper.getBlockEntity(copied);
            helper.assertValueEqual(moved.id(), id[0], "id of the original");
            helper.assertTrue(copy.id() != null && !copy.id().equals(id[0]), "a copy has the same id");
        }).thenSucceed();
    }

    /**
     * The noted place of a Heart can be wrong, after a crash or when a command restored it. If its chunk is not loaded, the
     * file of the chunk decides, and the chunk stays unloaded.
     */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void unloadedPlacesOfHeartsAreLookedUp(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        HeartData data = HeartData.of(level.getServer());
        BlockPos empty = new BlockPos(2, 2, 2), taken = new BlockPos(6, 2, 6);
        BlockPos nothing = helper.absolutePos(empty).offset(512 * 15, 0, 0), standing = helper.absolutePos(empty).offset(512 * 17, 0, 0);
        UUID gone = UUID.randomUUID(), kept = UUID.randomUUID();
        data.put(gone, GlobalPos.of(level.dimension(), nothing));
        data.put(kept, GlobalPos.of(level.dimension(), standing));
        // The file of a chunk with a Heart, as the game would have written it.
        CompoundTag saved = new CompoundTag(), chunk = new CompoundTag();
        saved.putString("id", "aetherworks:archive_heart");
        saved.putInt("x", standing.getX());
        saved.putInt("y", standing.getY());
        saved.putInt("z", standing.getZ());
        saved.putUUID("Id", kept);
        ListTag blocks = new ListTag();
        blocks.add(saved);
        chunk.put("block_entities", blocks);
        chunk.putString("Status", "minecraft:empty");
        net.minecraft.nbt.NbtUtils.addCurrentDataVersion(chunk);
        ChunkPos far = new ChunkPos(standing);
        level.getChunkSource().chunkMap.write(far, chunk);
        for (var each : Map.of(empty, gone, taken, kept).entrySet()) {
            ItemStack item = new ItemStack(ArchiveContent.HEART_ITEM.get());
            item.set(ArchiveContent.HEART_ID.get(), each.getValue());
            placeAsPlayer(helper, item, each.getKey());
            charge(helper.getBlockEntity(each.getKey()));
        }
        HeartBlockEntity moved = helper.getBlockEntity(empty), copy = helper.getBlockEntity(taken);
        helper.startSequence().thenWaitUntil(() -> {
            helper.assertTrue(moved.jobs() != JobBoard.NONE && copy.jobs() != JobBoard.NONE, "still looking");
            running(helper, moved, copy);
        }).thenExecute(() -> {
            helper.assertValueEqual(moved.id(), gone, "id of the Heart whose old place is empty");
            helper.assertValueEqual(data.place(gone), GlobalPos.of(level.dimension(), helper.absolutePos(empty)), "its new place");
            helper.assertTrue(!copy.id().equals(kept), "a copy took the id of a Heart that is not loaded");
            helper.assertValueEqual(data.place(kept), GlobalPos.of(level.dimension(), standing), "place of the original");
            helper.assertTrue(!PipeNetworks.isReady(level, nothing) && !PipeNetworks.isReady(level, standing), "it loaded a chunk");
            data.remove(kept, GlobalPos.of(level.dimension(), standing));
            level.getChunkSource().chunkMap.write(far, new CompoundTag());
        }).thenSucceed();
    }

    /** Settings and contents survive saving. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void devicesSaveTheirSettings(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        ShelfBlockEntity shelf = shelf(helper, new BlockPos(2, 2, 2), crystal(ArchiveContent.CRYSTAL_4K));
        shelf.filter().set(4, key(Items.APPLE), registries);
        press(helper, new ShelfMenu(1, player.getInventory(), shelf), ShelfMenu.LOWER, 3);
        DispatcherBlockEntity dispatcher = connector(helper, ArchiveContent.DISPATCHER.get(), new BlockPos(4, 2, 2), Direction.UP);
        ConnectorMenu menu = new ConnectorMenu(1, player.getInventory(), dispatcher);
        menu.setCarried(new ItemStack(Items.WATER_BUCKET));
        press(helper, menu, FilterMenu.ITEM, 1);
        press(helper, menu, FilterMenu.FLUID + 1, 1);
        helper.assertTrue(key(Items.WATER_BUCKET).equals(dispatcher.filter().get(0)) && water().equals(dispatcher.filter().get(1)), "wrong samples");
        press(helper, menu, DispatcherBlockEntity.button(1, DispatcherBlockEntity.MODE), 1);
        press(helper, menu, DispatcherBlockEntity.button(1, DispatcherBlockEntity.MUCH_MORE), 1);
        press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.ORDER), 1);
        helper.assertTrue(dispatcher.kept(1) == 17_000 && dispatcher.kept(0) == 0 && dispatcher.orders(0), "wrong settings");
        press(helper, menu, ConnectorMenu.CONTROL, 1);
        dispatcher.upgrades().insertItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 2), false);
        AnnexBlockEntity annex = connector(helper, ArchiveContent.ANNEX.get(), new BlockPos(6, 2, 2), Direction.UP);
        press(helper, new ConnectorMenu(1, player.getInventory(), annex), ShelfMenu.HIGHER, 2);
        HeartBlockEntity heart = heart(helper, new BlockPos(2, 2, 6));
        helper.runAfterDelay(2, () -> {
            for (BlockEntity from : List.of(shelf, dispatcher, annex, heart)) {
                CompoundTag saved = from.saveWithFullMetadata(registries);
                BlockEntity to = BlockEntity.loadStatic(from.getBlockPos(), from.getBlockState(), saved, registries);
                helper.assertValueEqual(to.saveWithFullMetadata(registries), saved, "what " + from.getType() + " saved");
            }
            helper.assertTrue(shelf.priority() == -3 && annex.priority() == 2 && dispatcher.control == Control.WITH_SIGNAL && dispatcher.batch(false) == 256, "wrong settings");
            // A big sample is cut down to its kind of item, because it is sent to everyone nearby.
            ItemStack big = new ItemStack(Items.PAPER);
            big.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("x".repeat(3000)));
            shelf.filter().set(0, ArchiveKey.of(big), registries);
            helper.assertValueEqual(shelf.filter().get(0), key(Items.PAPER), "sample");
            helper.succeed();
        });
    }

    // ---- Intake and Dispatcher ----

    private static int count(Container chest, Item item) {
        return chest.countItem(item);
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void intakesAndDispatchersMoveThings(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        shelf(helper, new BlockPos(4, 3, 4), crystal(ArchiveContent.CRYSTAL_4K), crystal(ArchiveContent.FLUID_64));
        ChestBlockEntity from = chest(helper, new BlockPos(2, 2, 4)), to = chest(helper, new BlockPos(6, 2, 4));
        connector(helper, ArchiveContent.INTAKE.get(), new BlockPos(3, 2, 4), Direction.WEST).filter().set(0, key(Items.DIRT), helper.getLevel().registryAccess());
        DispatcherBlockEntity out = connector(helper, ArchiveContent.DISPATCHER.get(), new BlockPos(5, 2, 4), Direction.EAST);
        // Fluids go through at the other sides.
        BlockPos fullPos = new BlockPos(4, 2, 2), emptyPos = new BlockPos(4, 2, 6);
        helper.setBlock(fullPos, ModBlocks.TANK.get());
        helper.setBlock(emptyPos, ModBlocks.TANK.get());
        TankBlockEntity full = helper.getBlockEntity(fullPos), empty = helper.getBlockEntity(emptyPos);
        full.tank.fill(new FluidStack(Fluids.WATER, 9000), FluidAction.EXECUTE);
        connector(helper, ArchiveContent.INTAKE.get(), new BlockPos(4, 2, 3), Direction.NORTH);
        DispatcherBlockEntity pump = connector(helper, ArchiveContent.DISPATCHER.get(), new BlockPos(4, 2, 5), Direction.SOUTH);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        ConnectorMenu items = new ConnectorMenu(1, player.getInventory(), out), fluids = new ConnectorMenu(1, player.getInventory(), pump);
        items.setCarried(new ItemStack(Items.DIRT));
        press(helper, items, FilterMenu.ITEM, 1);
        press(helper, items, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MODE), 1);
        press(helper, items, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MORE), 6);
        fluids.setCarried(new ItemStack(Items.WATER_BUCKET));
        press(helper, fluids, FilterMenu.FLUID, 1);
        press(helper, fluids, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MODE), 1);
        for (int i = 0; i < 5; i++) from.setItem(i, new ItemStack(Items.DIRT, 64));
        from.setItem(9, new ItemStack(Items.APPLE, 3));
        helper.onEachTick(() -> {
            if (!heart.online()) return;
            helper.assertValueEqual(count(from, Items.DIRT) + count(to, Items.DIRT) + (int) heart.amount(key(Items.DIRT)), 320, "all dirt");
            helper.assertValueEqual(full.tank.getFluidAmount() + empty.tank.getFluidAmount() + (int) heart.amount(water()), 9000, "all water");
            helper.assertTrue(count(to, Items.DIRT) <= 70, "more than it should keep there");
        });
        helper.startSequence().thenIdle(130).thenExecute(() -> {
            helper.assertValueEqual(count(from, Items.DIRT), 0, "dirt left");
            helper.assertValueEqual(count(from, Items.APPLE), 3, "apples left");
            helper.assertValueEqual(count(to, Items.DIRT), 70, "dirt sent");
            helper.assertTrue(full.tank.isEmpty() && empty.tank.getFluidAmount() == 1000, "water: " + full.tank.getFluidAmount() + " and " + empty.tank.getFluidAmount());
            // Whatever is taken is replaced.
            to.removeItem(0, 30);
            from.setItem(0, new ItemStack(Items.DIRT, 30));
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(count(to, Items.DIRT), 70, "dirt sent again");
            helper.assertValueEqual(out.status(), Status.IDLE, "status with nothing to do");
        }).thenSucceed();
    }

    /** One batch every ten ticks, doubled by each upgrade, and none without the signal it waits for. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void intakesObeyRedstoneAndUpgrades(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        shelf(helper, new BlockPos(4, 3, 4), crystal(ArchiveContent.CRYSTAL_4K));
        ChestBlockEntity from = chest(helper, new BlockPos(2, 2, 4));
        for (int i = 0; i < 27; i++) from.setItem(i, new ItemStack(Items.DIRT, 64));
        BlockPos at = new BlockPos(3, 2, 4);
        ConnectorBlockEntity intake = connector(helper, ArchiveContent.INTAKE.get(), at, Direction.WEST);
        intake.control = Control.WITH_SIGNAL;
        intake.upgrades().insertItem(0, new ItemStack(ModItems.SPEED_UPGRADE.get(), 2), false);
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 0L, "dirt without a signal");
            helper.assertValueEqual(intake.status(), Status.SWITCHED_OFF, "status without a signal");
            helper.setBlock(at.below(), Blocks.REDSTONE_BLOCK);
        }).thenIdle(31).thenExecute(() -> {
            long moved = heart.amount(key(Items.DIRT));
            helper.assertTrue(moved == 3 * 256 || moved == 4 * 256, moved + " moved in 31 ticks");
            // Broken at work: everything is in one place or the other.
            List<ItemStack> drops = broken(helper, at);
            helper.assertValueEqual(only(helper, drops, ModItems.SPEED_UPGRADE.get()).getCount(), 2, "upgrades dropped");
            only(helper, drops, ArchiveContent.INTAKE.get().asItem());
            helper.assertValueEqual(moved + count(from, Items.DIRT), 27L * 64, "all dirt");
        }).thenSucceed();
    }

    /** What does not fit stays where it is. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fullStorageTakesNoMore(GameTestHelper helper) {
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        shelf(helper, new BlockPos(4, 3, 4), crystal(ArchiveContent.CRYSTAL_4K));
        ChestBlockEntity from = chest(helper, new BlockPos(2, 2, 4));
        ConnectorBlockEntity intake = connector(helper, ArchiveContent.INTAKE.get(), new BlockPos(3, 2, 4), Direction.WEST);
        helper.startSequence().thenIdle(START).thenExecute(() -> {
            running(helper, heart);
            helper.assertValueEqual(heart.insert(key(Items.STONE), 4000, false), 4000L, "stone stored");
            for (int i = 0; i < 3; i++) from.setItem(i, new ItemStack(Items.DIRT, 64));
        }).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(heart.amount(key(Items.DIRT)) == 96 && count(from, Items.DIRT) == 96, "dirt: " + heart.amount(key(Items.DIRT)) + " and " + count(from, Items.DIRT));
            helper.assertValueEqual(intake.status(), Status.FULL, "status");
            helper.assertValueEqual(heart.insert(key(Items.APPLE), 64, false), 0L, "apples stored");
            // The most kinds is a limit of its own.
            heart.extract(key(Items.STONE), 4000, false);
            from.clearContent();
            int kinds = 0;
            for (int i = 0; i < 100; i++) kinds += (int) heart.insert(kind(i), 1, false);
            helper.assertValueEqual(kinds, ArchiveContent.CRYSTAL_4K.get().kinds - 1, "other kinds that fit beside dirt");
        }).thenSucceed();
    }

    /** Plans at once, and makes nothing by itself. */
    private static final class TestBoard implements JobBoard {
        private final Map<ArchiveKey, Long> planned = new HashMap<>();
        private final List<Job> jobs = new ArrayList<>();
        private PlanState answer = PlanState.MISSING;
        private int plans, started;
        /** Whether it promises to take things and then does not. */
        private boolean liar;
        private ArchiveKey key;

        @Override public Set<ArchiveKey> craftable() { return Set.of(key(Items.TORCH)); }
        @Override public UUID plan(@Nullable UUID owner, ArchiveKey key, long amount) { this.key = key; planned.put(key, amount); return new UUID(0, ++plans); }
        @Override public Plan plan(UUID plan) { return new Plan(plan, key, planned.get(key), answer, Map.of(), Map.of(), Map.of(), 0); }

        @Override
        public UUID start(UUID plan) {
            jobs.add(new Job(new UUID(1, ++started), null, key, planned.get(key), 0, JobState.RUNNING, List.of()));
            return jobs.getLast().id();
        }

        @Override public void discard(UUID plan) {}
        @Override public List<Job> jobs() { return List.copyOf(jobs); }
        @Override public boolean cancel(UUID job) { return false; }
        @Override public boolean abandon(UUID job) { return false; }
        @Override public Map<ArchiveKey, Long> stock() { return Map.of(); }
        @Override public boolean keep(ArchiveKey key, long amount) { return false; }
        @Override public long claim(ArchiveKey key, long amount, boolean simulate) { return liar && simulate ? amount : 0; }
        @Override public boolean isEmpty() { return true; }
        @Override public void tick() {}
    }

    /** One open order for each sample, asked for again when it is done or could not be planned. */
    @GameTest(template = "arena", timeoutTicks = 500)
    public static void dispatchersOrderWhatIsMissing(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        TestBoard board = new TestBoard();
        archive.jobs = board;
        ChestBlockEntity to = chest(helper, new BlockPos(4, 2, 2));
        DispatcherBlockEntity out = connector(helper, ArchiveContent.DISPATCHER.get(), new BlockPos(4, 2, 3), Direction.NORTH);
        ConnectorMenu menu = new ConnectorMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), out);
        menu.setCarried(new ItemStack(Items.TORCH));
        press(helper, menu, FilterMenu.ITEM, 1);
        press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MODE), 1);
        press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.ORDER), 1);
        helper.startSequence().thenIdle(1).thenExecute(() -> out.connect(archive)).thenIdle(90).thenExecute(() -> {
            helper.assertTrue(board.plans == 1 && board.started == 0, board.plans + " plans although the first had no answer yet, " + board.started + " jobs");
            board.answer = JobBoard.PlanState.READY;
        }).thenIdle(280).thenExecute(() -> {
            helper.assertTrue(board.started == 1 && board.planned.get(key(Items.TORCH)) == 64, board.started + " jobs for " + board.planned);
            // The job ends, but half of it went elsewhere.
            board.jobs.clear();
            archive.insert(key(Items.TORCH), 32, false);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(count(to, Items.TORCH), 32, "torches delivered");
            helper.assertTrue(board.started == 2 && board.planned.get(key(Items.TORCH)) == 32, board.started + " jobs for " + board.planned);
        }).thenSucceed();
    }

    /** Nobody can tell what is behind a conduit, so an amount to keep there would be sent and ordered without end. */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void dispatchersCannotCountBehindConduits(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        TestBoard board = new TestBoard();
        archive.jobs = board;
        ChestBlockEntity to = chest(helper, new BlockPos(4, 2, 1));
        helper.setBlock(new BlockPos(4, 2, 2), ModBlocks.ITEM_PIPE.get());
        DispatcherBlockEntity out = connector(helper, ArchiveContent.DISPATCHER.get(), new BlockPos(4, 2, 3), Direction.NORTH);
        ConnectorMenu menu = new ConnectorMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), out);
        menu.setCarried(new ItemStack(Items.TORCH));
        press(helper, menu, FilterMenu.ITEM, 1);
        press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MODE), 1);
        press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.ORDER), 1);
        archive.insert(key(Items.TORCH), 200, false);
        helper.startSequence().thenIdle(2).thenExecute(() -> out.connect(archive)).thenIdle(100).thenExecute(() -> {
            helper.assertValueEqual(out.status(), Status.NO_COUNT, "status");
            helper.assertTrue(count(to, Items.TORCH) == 0 && archive.amount(key(Items.TORCH)) == 200 && board.plans == 0, count(to, Items.TORCH) + " torches sent, " + board.plans + " plans");
            press(helper, menu, DispatcherBlockEntity.button(0, DispatcherBlockEntity.MODE), 1);
        }).thenIdle(100).thenExecute(() -> {
            helper.assertValueEqual(count(to, Items.TORCH), 200, "torches when they are always sent");
            helper.assertTrue(board.plans > 0, "nothing was ordered");
        }).thenSucceed();
    }

    /** An archive that takes less than it promised, and a block that takes nothing back. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void nothingIsLostBetweenTwoRefusals(GameTestHelper helper) {
        TestArchive archive = new TestArchive(helper.getLevel());
        TestBoard board = new TestBoard();
        board.liar = true;
        archive.jobs = board;
        archive.capacity = 0;
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(new BlockPos(4, 3, 4));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 12));
        ConnectorBlockEntity intake = connector(helper, ArchiveContent.INTAKE.get(), new BlockPos(4, 2, 4), Direction.UP);
        ArchiveKey iron = key(Items.IRON_INGOT);
        helper.onEachTick(() -> helper.assertValueEqual(furnace.getItem(2).getCount() + intake.rest().getOrDefault(iron, 0L) + archive.contents().getOrDefault(iron, 0L), 12L, "all iron"));
        helper.startSequence().thenIdle(1).thenExecute(() -> intake.connect(archive)).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(intake.rest().getOrDefault(iron, 0L) == 12 && intake.status() == Status.FULL, "it holds " + intake.rest() + " and is " + intake.status());
            CompoundTag saved = intake.saveWithFullMetadata(helper.getLevel().registryAccess());
            ConnectorBlockEntity again = (ConnectorBlockEntity) BlockEntity.loadStatic(intake.getBlockPos(), intake.getBlockState(), saved, helper.getLevel().registryAccess());
            helper.assertValueEqual(again.rest(), intake.rest(), "what it saved");
            archive.capacity = 1000;
            board.liar = false;
        }).thenIdle(60).thenExecute(() -> {
            helper.assertTrue(intake.rest().isEmpty() && archive.amount(iron) == 12, "it holds " + intake.rest());
        }).thenSucceed();
    }

    // ---- Annex ----

    /** Both halves of a chest are one block. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void annexesShareNoChest(GameTestHelper helper) {
        BlockPos left = new BlockPos(4, 2, 2), right = new BlockPos(5, 2, 2);
        HeartBlockEntity heart = heart(helper, new BlockPos(4, 2, 4));
        // Seen from the north, which is where it looks, its left half is in the east.
        helper.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
        helper.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
        ChestBlockEntity one = helper.getBlockEntity(left), two = helper.getBlockEntity(right);
        helper.assertTrue(ChestBlock.getConnectedDirection(one.getBlockState()) == Direction.EAST, "the halves do not belong together");
        one.setItem(0, new ItemStack(Items.DIRT, 10));
        two.setItem(0, new ItemStack(Items.DIRT, 20));
        AnnexBlockEntity first = connector(helper, ArchiveContent.ANNEX.get(), new BlockPos(4, 2, 3), Direction.NORTH), second = connector(helper, ArchiveContent.ANNEX.get(), new BlockPos(5, 2, 3), Direction.NORTH);
        ConnectorBlockEntity intake = connector(helper, ArchiveContent.INTAKE.get(), new BlockPos(5, 3, 2), Direction.DOWN);
        shelf(helper, new BlockPos(5, 3, 3), crystal(ArchiveContent.CRYSTAL_4K));
        helper.startSequence().thenIdle(30).thenExecute(() -> {
            running(helper, heart);
            helper.assertTrue(first.status() == Status.WORKING && second.status() == Status.SHARED && intake.status() == Status.SHARED, first.status() + ", " + second.status() + ", " + intake.status());
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 30L, "dirt");
            helper.assertValueEqual(heart.extract(key(Items.DIRT), 25, false), 25L, "dirt taken");
            helper.assertValueEqual(count(one, Items.DIRT) + count(two, Items.DIRT), 5, "dirt left in the chest");
            // Someone puts more in, and takes some of what the archive believes to be there.
            two.setItem(5, new ItemStack(Items.APPLE, 7));
            one.clearContent();
            two.removeItemNoUpdate(0);
            helper.assertValueEqual(heart.extract(key(Items.DIRT), 5, false), 0L, "dirt that is gone");
        }).thenIdle(210).thenExecute(() -> {
            helper.assertValueEqual(heart.amount(key(Items.APPLE)), 7L, "apples");
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 0L, "dirt");
            // The other one takes over when the first is gone.
            helper.setBlock(new BlockPos(4, 2, 3), ArchiveContent.SHELF.get());
        }).thenIdle(50).thenExecute(() -> {
            helper.assertValueEqual(second.status(), Status.WORKING, "status of the second");
            helper.assertValueEqual(heart.amount(key(Items.APPLE)), 7L, "apples of the second");
            helper.setBlock(left, Blocks.AIR);
            helper.setBlock(right, Blocks.AIR);
        }).thenIdle(30).thenExecute(() -> {
            helper.assertValueEqual(second.status(), Status.NO_TARGET, "status without a chest");
            helper.assertValueEqual(heart.amount(key(Items.APPLE)), 0L, "apples without a chest");
        }).thenSucceed();
    }

    /** From a chest to a block with fewer slots, and work in the same tick, before it could look. Then on with a wrench. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void annexesCanBeTurned(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        HeartBlockEntity heart = heart(helper, pos.west());
        ChestBlockEntity big = chest(helper, pos.north()), last = chest(helper, pos.south());
        helper.setBlock(pos.east(), Blocks.HOPPER);
        HopperBlockEntity small = helper.getBlockEntity(pos.east());
        ArchiveKey stone = key(Items.COBBLESTONE);
        big.setItem(20, new ItemStack(Items.COBBLESTONE, 10));
        small.setItem(1, new ItemStack(Items.COBBLESTONE, 3));
        last.setItem(2, new ItemStack(Items.APPLE, 7));
        AnnexBlockEntity annex = connector(helper, ArchiveContent.ANNEX.get(), pos, Direction.NORTH);
        helper.startSequence().thenIdle(30).thenExecute(() -> {
            running(helper, heart);
            helper.assertValueEqual(heart.amount(stone), 10L, "cobblestone in the chest");
            helper.setBlock(pos, helper.getBlockState(pos).setValue(ConnectorBlock.FACING, Direction.EAST));
            helper.assertValueEqual(heart.extract(stone, 10, true), 3L, "cobblestone promised after turning");
            helper.assertValueEqual(heart.extract(stone, 10, false), 3L, "cobblestone taken after turning");
            helper.assertTrue(count(big, Items.COBBLESTONE) == 10 && small.isEmpty() && heart.amount(stone) == 0, "left: " + count(big, Items.COBBLESTONE) + ", " + small.getItem(1) + " and " + heart.amount(stone));
            helper.assertValueEqual(heart.insert(stone, 5, false), 5L, "cobblestone stored after turning");
            helper.assertTrue(small.countItem(Items.COBBLESTONE) == 5 && heart.amount(stone) == 5, "stored elsewhere");
        }).thenIdle(150).thenExecute(() -> {
            var level = helper.getLevel();
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            BlockPos at = helper.absolutePos(pos);
            level.getBlockState(at).useItemOn(new ItemStack(ModItems.WRENCH.get()), level, player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.UP, at, false));
            helper.assertBlockProperty(pos, ConnectorBlock.FACING, Direction.SOUTH);
        }).thenIdle(10).thenExecute(() -> helper.assertTrue(heart.amount(key(Items.APPLE)) == 7 && heart.amount(stone) == 0, "it does not look at once after a wrench: " + annex.status())).thenSucceed();
    }

    /** One that is turned to a block of another Annex gives up the block that it had. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void refusedAnnexesFreeTheirOldBlock(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        chest(helper, pos.north());
        chest(helper, pos.east());
        AnnexBlockEntity turned = connector(helper, ArchiveContent.ANNEX.get(), pos, Direction.NORTH), other = connector(helper, ArchiveContent.ANNEX.get(), pos.east().south(), Direction.NORTH);
        Place old = new Place(helper.getLevel(), helper.absolutePos(pos.north()), Direction.SOUTH);
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            helper.assertTrue(turned.status() == Status.WORKING && other.status() == Status.WORKING && ArchiveNet.isAnnexed(PipeNetworks.owner(old)), turned.status() + " and " + other.status());
            helper.setBlock(pos, helper.getBlockState(pos).setValue(ConnectorBlock.FACING, Direction.EAST));
        }).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(turned.status() == Status.SHARED && other.status() == Status.WORKING, turned.status() + " and " + other.status());
            helper.assertFalse(ArchiveNet.isAnnexed(PipeNetworks.owner(old)), "the old chest is still taken");
            connector(helper, ArchiveContent.ANNEX.get(), pos.north(2), Direction.SOUTH);
        }).thenIdle(30).thenExecute(() -> helper.assertValueEqual(helper.<AnnexBlockEntity>getBlockEntity(pos.north(2)).status(), Status.WORKING, "status of a new one at the old chest")).thenSucceed();
    }

    /** The other half of a double chest is in a chunk that is not loaded. Asking the chest would load it. */
    @GameTest(template = "arena", timeoutTicks = 60_000)
    public static void halfLoadedChestsAreLeftAlone(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ChunkPos forced = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(0, 0, 512 * 13));
        // Around a forced chunk two more are loaded, and only the first of them works.
        BlockPos chest = new ChunkPos(forced.x + 2, forced.z).getBlockAt(15, 200, 8), half = chest.east(), at = chest.west();
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        nether.setChunkForced(forced.x, forced.z, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(nether, chest), "not loaded yet")).thenExecute(() -> {
            try {
                helper.assertFalse(PipeNetworks.isReady(nether, half), "the other chunk is loaded, so this proves nothing");
                nether.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), quiet);
                nether.setBlock(at, ArchiveContent.ANNEX.get().defaultBlockState().setValue(ConnectorBlock.FACING, Direction.EAST), quiet);
                AnnexBlockEntity annex = (AnnexBlockEntity) nether.getBlockEntity(at);
                Runnable work = () -> {
                    for (int i = 0; i < 30; i++) annex.getBlockState().getTicker(nether, ArchiveContent.ANNEX_BE.get()).tick(nether, at, annex.getBlockState(), annex);
                };
                work.run();
                helper.assertFalse(PipeNetworks.isWhole(new Place(nether, chest, Direction.WEST)), "half a chest counts as a whole one");
                helper.assertValueEqual(annex.status(), Status.NO_TARGET, "status at half a chest");
                helper.assertFalse(PipeNetworks.isReady(nether, half), "it loaded the other half");
                nether.setBlock(chest, Blocks.CHEST.defaultBlockState(), quiet);
                work.run();
                helper.assertValueEqual(annex.status(), Status.WORKING, "status at a single chest");
            } finally {
                nether.setBlock(at, Blocks.AIR.defaultBlockState(), quiet);
                nether.setBlock(chest, Blocks.AIR.defaultBlockState(), quiet);
                nether.setChunkForced(forced.x, forced.z, false);
            }
        }).thenSucceed();
    }

    /** A giant tank, a furnace that keeps what it still needs, and other parts of an archive, which are refused. */
    @GameTest(template = "arena_large", timeoutTicks = 400)
    public static void annexesOnOtherBlocks(GameTestHelper helper) {
        BlockPos low = new BlockPos(2, 2, 2);
        for (BlockPos at : BlockPos.betweenClosed(low, low.offset(2, 2, 2))) helper.setBlock(at.immutable(), at.equals(low.offset(1, 1, 1)) ? Blocks.AIR : VaultContent.VAULT_CASING.get());
        helper.setBlock(low.offset(2, 1, 1), VaultContent.VAULT_VALVE.get());
        helper.setBlock(low.offset(1, 2, 1), VaultContent.VAULT_VALVE.get());
        helper.setBlock(low.offset(1, 1, 0), VaultContent.TANK_CONTROLLER.get().defaultBlockState().setValue(VaultControllerBlock.FACING, Direction.NORTH));
        TankVaultBlockEntity tank = helper.getBlockEntity(low.offset(1, 1, 0));
        tank.check();
        helper.assertTrue(tank.formed(), "the tank does not form: " + tank.missing());

        BlockPos side = low.offset(3, 1, 1);
        AnnexBlockEntity valve = connector(helper, ArchiveContent.ANNEX.get(), side, Direction.WEST), sameTank = connector(helper, ArchiveContent.ANNEX.get(), low.offset(1, 3, 1), Direction.DOWN);
        HeartBlockEntity heart = heart(helper, side.east());
        conduit(helper, side.above());
        conduit(helper, side.above(2));
        conduit(helper, side.above(2).west());
        BlockPos furnacePos = side.east().south(2);
        helper.setBlock(furnacePos, Blocks.FURNACE);
        FurnaceBlockEntity furnace = helper.getBlockEntity(furnacePos);
        furnace.setItem(1, new ItemStack(Items.COAL, 8));
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 12));
        // From below a furnace only gives its result, so this looks up at it.
        AnnexBlockEntity below = connector(helper, ArchiveContent.ANNEX.get(), side.east().south(), Direction.SOUTH);
        AnnexBlockEntity refused = connector(helper, ArchiveContent.ANNEX.get(), side.east().east(), Direction.WEST);
        helper.startSequence().thenIdle(40).thenExecute(() -> {
            running(helper, heart);
            helper.assertTrue((valve.status() == Status.WORKING) != (sameTank.status() == Status.WORKING), "Annexes on one tank: " + valve.status() + " and " + sameTank.status());
            helper.assertValueEqual(refused.status(), Status.NO_TARGET, "status in front of a Heart");
            helper.assertValueEqual(heart.insert(water(), 5000, false), 5000L, "water stored");
            helper.assertValueEqual(heart.amount(water()), 5000L, "water");
            helper.assertValueEqual(tank.fluids(com.aetherworks.structure.PortMode.ALL, null).getFluidInTank(0).getAmount(), 5000, "water in the tank");
            helper.assertValueEqual(heart.extract(water(), 9000, false), 5000L, "water taken");
            helper.assertValueEqual(heart.insert(water(), 700, false), 700L, "water stored again");
            helper.assertValueEqual(heart.insert(ArchiveKey.of(new FluidStack(Fluids.LAVA, 1)), 700, false), 0L, "lava in a tank of water");
            // The Annex is at the side of the furnace, where nothing can be taken from its result slot.
            helper.assertValueEqual(below.status(), Status.WORKING, "status at the furnace");
            helper.assertValueEqual(heart.amount(key(Items.IRON_INGOT)), 0L, "iron that nobody can take from the side");
            helper.assertValueEqual(heart.extract(key(Items.IRON_INGOT), 5, false), 0L, "iron taken");
            helper.assertValueEqual(furnace.getItem(2).getCount(), 12, "iron in the furnace");
            // One wall less, and the tank gives nothing.
            helper.setBlock(low, Blocks.AIR);
        }).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(heart.extract(water(), 100, false) == 0 && heart.amount(water()) == 0, "water out of a tank with a hole");
            helper.setBlock(low, VaultContent.VAULT_CASING.get());
            tank.check();
        }).thenIdle(45).thenExecute(() -> helper.assertValueEqual(heart.amount(water()), 700L, "water after the repair")).thenSucceed();
    }

    // ---- Over a link of another mod, and unloaded chunks ----

    /** The made-up portal mod. It cleans up after the test, however that ends. */
    private static final class Portal implements ConduitLinks.Resolver, GameTestListener {
        private final ResourceLocation id;
        private final ServerLevel far;
        private final ChunkPos chunk;
        private final Map<Place, Place> pairs = new HashMap<>();
        private boolean open = true;

        Portal(GameTestHelper helper, ServerLevel far, BlockPos corner) {
            id = Aetherworks.id("test_archive_link");
            this.far = far;
            chunk = new ChunkPos(corner);
            force(true);
            ConduitLinks.register(id, this);
            helper.testInfo.addListener(this);
        }

        void force(boolean on) {
            far.setChunkForced(chunk.x, chunk.z, on);
        }

        void join(Place one, Place two) {
            pairs.put(one, two);
            pairs.put(two, one);
            changed();
        }

        void setOpen(boolean open) {
            this.open = open;
            changed();
        }

        private void changed() {
            for (Place place : pairs.keySet()) ConduitLinks.changed(place.level(), place.pos());
        }

        @Nullable
        @Override
        public Link resolve(ServerLevel level, BlockPos pos, Direction side) {
            Place other = pairs.get(new Place(level, pos, side));
            return other == null ? null : open ? new Link(other) : Link.UNAVAILABLE;
        }

        private void end() {
            ConduitLinks.unregister(id);
            changed();
            force(false);
        }

        @Override public void testStructureLoaded(GameTestInfo info) {}
        @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
    }

    /** A shelf in the Nether. The link closes and opens, then its chunk unloads and comes back. */
    @GameTest(template = "arena", timeoutTicks = 60_000)
    public static void archivesReachOverLinks(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        BlockPos here = helper.absolutePos(new BlockPos(4, 2, 4));
        // The middle of a chunk that no other test uses, above the roof.
        BlockPos there = new ChunkPos(here.offset(512 * 9, 0, 0)).getMiddleBlockPosition(200);
        Portal portal = new Portal(helper, nether, there);
        HeartBlockEntity heart = heart(helper, new BlockPos(3, 2, 4));
        conduit(helper, new BlockPos(4, 2, 4));
        helper.setBlock(new BlockPos(5, 2, 4), Blocks.CRYING_OBSIDIAN);
        long[] dirt = {0};
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(nether.isPositionEntityTicking(there), "the far chunk does not tick yet")).thenExecute(() -> {
            nether.setBlockAndUpdate(there.west(), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            nether.setBlockAndUpdate(there, ModBlocks.CONDUIT.get().defaultBlockState());
            nether.setBlockAndUpdate(there.east(), ArchiveContent.SHELF.get().defaultBlockState());
            ((ShelfBlockEntity) nether.getBlockEntity(there.east())).crystals().insertItem(0, crystal(ArchiveContent.CRYSTAL_4K), false);
            portal.join(new Place(helper.getLevel(), here, Direction.EAST), new Place(nether, there, Direction.WEST));
        }).thenWaitUntil(() -> {
            // The far chunk may have taken so long that the heart ran dry.
            charge(heart);
            helper.assertTrue(heart.online() && heart.deviceCount() == 1, "the shelf is not found");
        }).thenIdle(2).thenExecute(() -> {
            dirt[0] = heart.insert(key(Items.DIRT), 500, false);
            helper.assertValueEqual(dirt[0], 500L, "dirt stored");
            portal.setOpen(false);
        }).thenWaitUntil(() -> helper.assertValueEqual(heart.deviceCount(), 0, "devices over a closed link")).thenExecute(() -> {
            charge(heart);
            helper.assertTrue(heart.online() && heart.amount(key(Items.DIRT)) == 0 && heart.extract(key(Items.DIRT), 5, false) == 0, "it reaches over a closed link");
            portal.setOpen(true);
        }).thenWaitUntil(() -> helper.assertValueEqual(heart.amount(key(Items.DIRT)), 500L, "dirt after it opened")).thenExecute(() -> {
            helper.assertValueEqual(heart.extract(key(Items.DIRT), 100, false), 100L, "dirt taken");
            portal.force(false);
        }).thenWaitUntil(() -> {
            charge(heart);
            helper.assertFalse(PipeNetworks.isReady(nether, there), "the far chunk is still loaded");
        }).thenIdle(25).thenExecute(() -> {
            helper.assertTrue(heart.amount(key(Items.DIRT)) == 0 && heart.extract(key(Items.DIRT), 5, false) == 0 && heart.insert(key(Items.DIRT), 5, false) == 0, "it works with an unloaded shelf");
            helper.assertFalse(PipeNetworks.isReady(nether, there), "it loaded the chunk");
            portal.force(true);
        }).thenWaitUntil(() -> {
            charge(heart);
            helper.assertValueEqual(heart.amount(key(Items.DIRT)), 400L, "dirt after the chunk came back");
        }).thenExecute(() -> {
            for (BlockPos pos : List.of(there.east(), there, there.west())) {
                if (nether.getBlockEntity(pos) instanceof ShelfBlockEntity shelf) shelf.clearContent();
                nether.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }).thenSucceed();
    }

    // ---- Size ----

    /** Writes to the log how long a big archive takes. Alone, because saving its 200 new crystals keeps those of other tests waiting. */
    @GameTest(template = "arena_large", batch = "archive_size", timeoutTicks = 1200)
    public static void bigArchivesAreFast(GameTestHelper helper) {
        int shelves = 200, kinds = 20_000, perShelf = kinds / shelves;
        List<ShelfBlockEntity> all = new ArrayList<>();
        BlockPos heartPos = new BlockPos(1, 2, 1);
        for (int i = 1; i <= shelves; i++) all.add(shelf(helper, new BlockPos(1 + i % 10, 2 + i / 100, 1 + i / 10 % 10), crystal(ArchiveContent.CRYSTAL_2M)));
        int[] ticks = {0};
        long[] time = {0, 0};
        helper.startSequence().thenIdle(1).thenExecute(() -> {
            for (int i = 0; i < kinds; i++) helper.assertValueEqual(all.get(i / perShelf).stores().getFirst().insert(kind(i), 1 + i % 50, false), 1L + i % 50, "stored in shelf " + i / perShelf);
            heart(helper, heartPos);
            time[0] = System.nanoTime();
        }).thenWaitUntil(() -> {
            ticks[0]++;
            running(helper, helper.<HeartBlockEntity>getBlockEntity(heartPos));
        }).thenExecute(() -> {
            HeartBlockEntity heart = helper.getBlockEntity(heartPos);
            Aetherworks.LOGGER.info("An archive with {} shelves and {} kinds started after {} ticks, {} ms", shelves, kinds, ticks[0], (System.nanoTime() - time[0]) / 1_000_000);
            helper.assertTrue(heart.deviceCount() == shelves && heart.index().kinds() == kinds, heart.deviceCount() + " devices and " + heart.index().kinds() + " kinds");
            helper.assertTrue(ticks[0] <= 100, "it took " + ticks[0] + " ticks to start");
        }).thenExecuteFor(200, () -> time[1] += tick(helper, heartPos)).thenExecute(() -> {
            double average = time[1] / 200 / 1e6;
            Aetherworks.LOGGER.info("Its Heart needs {} ms a tick when nothing happens", average);
            helper.assertTrue(average < 2, "an idle Heart takes " + average + " ms a tick");
            new HeartMenu(1, helper.<HeartBlockEntity>getBlockEntity(heartPos)).get(Figure.ITEMS);
        }).thenSucceed();
    }

    /** One more tick of a Heart, and how many nanoseconds it took. */
    private static long tick(GameTestHelper helper, BlockPos pos) {
        HeartBlockEntity heart = helper.getBlockEntity(pos);
        charge(heart);
        BlockEntityTicker<HeartBlockEntity> ticker = heart.getBlockState().getTicker(helper.getLevel(), ArchiveContent.HEART_BE.get());
        long start = System.nanoTime();
        ticker.tick(helper.getLevel(), heart.getBlockPos(), heart.getBlockState(), heart);
        return System.nanoTime() - start;
    }

    private ArchiveTests() {}
}
