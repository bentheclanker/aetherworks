package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.belt.BeltBase;
import com.aetherworks.belt.BeltBlock;
import com.aetherworks.belt.BeltBlockEntity;
import com.aetherworks.belt.BeltContent;
import com.aetherworks.belt.BeltEngine;
import com.aetherworks.belt.BeltEvent;
import com.aetherworks.belt.BeltPath;
import com.aetherworks.belt.BeltShape;
import com.aetherworks.belt.DeviceBlockEntity;
import com.aetherworks.belt.LoaderBlockEntity;
import com.aetherworks.belt.LoaderMenu;
import com.aetherworks.belt.Pile;
import com.aetherworks.belt.SorterMenu;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.SideMode;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Conveyor belts. The first half needs no world: belts are put straight into an engine. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class BeltTests {
    private static final int GAP = 64, END = 255;

    // ---- Without a world ----

    /** Belts in an engine of their own. */
    private static final class Line {
        final BeltEngine engine;
        final List<BeltBlockEntity> belts = new ArrayList<>();

        Line(BeltEngine engine) {
            this.engine = engine;
        }

        Line() {
            this(new BeltEngine(null, false, null));
        }

        BeltBlockEntity put(Block block, int x, int y, int z, Direction facing, BeltShape shape) {
            var state = block.defaultBlockState().setValue(BeltBase.FACING, facing);
            if (block instanceof BeltBlock) state = state.setValue(BeltBlock.SHAPE, shape);
            BlockPos pos = new BlockPos(x, y, z);
            BeltBlockEntity belt = block instanceof BeltBlock ? new BeltBlockEntity(pos, state) : new DeviceBlockEntity(pos, state);
            engine.add(belt);
            belts.add(belt);
            return belt;
        }

        BeltBlockEntity put(int x, int z, Direction facing) {
            return put(BeltContent.BELT.get(), x, 0, z, facing, BeltShape.STRAIGHT);
        }

        Line east(Block block, int length) {
            for (int x = 0; x < length; x++) put(block, x, 0, 0, Direction.EAST, BeltShape.STRAIGHT);
            return this;
        }

        BeltBlockEntity last() {
            return belts.getLast();
        }

        void run(int ticks) {
            for (int i = 0; i < ticks; i++) engine.tick();
        }

        int count() {
            return belts.stream().mapToInt(BeltBlockEntity::count).sum();
        }

        /** Distance from the start of the first belt, for belts in one line. */
        List<Integer> places() {
            List<Integer> places = new ArrayList<>();
            for (int i = 0; i < belts.size(); i++) for (Pile pile : belts.get(i).piles()) places.add(i * BeltPath.LENGTH + pile.pos());
            return places.stream().sorted().toList();
        }

        /** Takes the pile that has arrived at the end of a belt. */
        @Nullable
        ItemStack takeArrived(BeltBlockEntity belt) {
            Pile first = belt.piles().isEmpty() ? null : belt.piles().getFirst();
            return first == null || first.pos() < END ? null : engine.take(belt, first, first.stack.getCount());
        }
    }

    private static ItemStack stones(int count) {
        return new ItemStack(Items.COBBLESTONE, count);
    }

    @GameTest(template = "arena")
    public static void pilesTravelAtTheSpeedOfTheBelt(GameTestHelper helper) {
        for (BeltBlock block : List.of(BeltContent.BELT.get(), BeltContent.FAST_BELT.get())) {
            Line line = new Line().east(block, 12);
            line.engine.drop(line.belts.getFirst(), stones(16));
            int ticks = 10 * BeltPath.LENGTH / block.speed;
            line.run(ticks);
            helper.assertValueEqual(line.places(), List.of(10 * BeltPath.LENGTH + BeltPath.MIDDLE), "place after " + ticks + " ticks");
        }
        helper.succeed();
    }

    /** Points on neighbouring belts have to meet, whatever their shapes are. */
    @GameTest(template = "arena")
    public static void pathsJoin(GameTestHelper helper) {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (BeltShape shape : BeltShape.values()) {
            Vec3 middle = new Vec3(0.5, BeltPath.SURFACE, 0.5);
            Vec3 in = Vec3.atLowerCornerOf(BeltPath.entry(shape, facing).getNormal()).scale(-0.5), out = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5);
            Vec3 start = middle.add(in).add(0, shape == BeltShape.DOWN ? 1 : 0, 0), end = middle.add(out).add(0, shape == BeltShape.UP ? 1 : 0, 0);
            helper.assertTrue(BeltPath.point(shape, facing, 0).distanceTo(start) < 1e-6, shape + " towards " + facing + " starts in the wrong place");
            helper.assertTrue(BeltPath.point(shape, facing, BeltPath.LENGTH).distanceTo(end) < 1e-6, shape + " towards " + facing + " ends in the wrong place");
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void fullLinesMoveTogetherAndJammedOnesSleep(GameTestHelper helper) {
        Line line = new Line().east(BeltContent.BELT.get(), 10);
        for (int i = 0; i < 1000; i++) {
            line.engine.drop(line.belts.getFirst(), stones(16));
            line.run(1);
        }
        // Belt 1 on is full; the first one takes nothing behind its middle.
        List<Integer> jammed = line.places();
        helper.assertValueEqual(jammed.size(), 4 * 9 + 2, "piles in a jam");
        for (int i = 0; i < jammed.size(); i++) helper.assertValueEqual(jammed.get(i), 10 * BeltPath.LENGTH - 1 - (jammed.size() - 1 - i) * GAP, "place of pile " + i);
        line.run(1);
        helper.assertValueEqual(line.engine.awake(), 0, "chains awake in a jam");

        // Without the first pile, all others move on in the same tick.
        line.takeArrived(line.last());
        for (int step = 1; step <= GAP / BeltBlock.SPEED; step++) {
            line.run(1);
            List<Integer> now = line.places();
            for (int i = 0; i < now.size(); i++) helper.assertValueEqual(now.get(i), jammed.get(i) + step * BeltBlock.SPEED, "place of pile " + i + " in step " + step);
        }
        line.run(1);
        helper.assertValueEqual(line.engine.awake(), 0, "chains awake after closing up");
        helper.assertValueEqual(line.count(), 16 * (jammed.size() - 1), "items");
        helper.succeed();
    }

    /** A full belt gives up a pile every four ticks: 80 items a second, and 160 on the fast one. */
    @GameTest(template = "arena")
    public static void beltsCarryWhatTheGuideSays(GameTestHelper helper) {
        for (BeltBlock block : List.of(BeltContent.BELT.get(), BeltContent.FAST_BELT.get())) {
            Line line = new Line().east(block, 40);
            for (int i = 0; i < 40; i++) {
                for (BeltBlockEntity belt : line.belts) line.engine.drop(belt, stones(16));
                line.run(10);
            }
            int arrived = 0;
            for (int i = 0; i < 100; i++) {
                line.run(1);
                ItemStack out = line.takeArrived(line.last());
                if (out != null) arrived += out.getCount();
            }
            int expected = 5 * 20 * block.speed / GAP * 16;
            helper.assertTrue(Math.abs(arrived - expected) <= 16, arrived + " items in 5 seconds instead of " + expected);
        }
        helper.succeed();
    }

    /** What is dropped on a moving belt starts on whole ticks, so some of the gaps stay a little wider than they need to be. */
    @GameTest(template = "arena")
    public static void feedingAnOpenLineKeepsItNearlyFull(GameTestHelper helper) {
        for (BeltBlock block : List.of(BeltContent.BELT.get(), BeltContent.FAST_BELT.get())) {
            Line line = new Line().east(block, 8);
            int arrived = 0;
            for (int i = 0; i < 900; i++) {
                line.engine.drop(line.belts.getFirst(), stones(16));
                line.run(1);
                ItemStack out = line.takeArrived(line.last());
                if (out != null && i >= 500) arrived += out.getCount();
            }
            int expected = 20 * 20 * block.speed / GAP * 16;
            helper.assertTrue(arrived <= expected + 16 && arrived >= expected * 0.98, arrived + " items in 20 seconds of at most " + expected);
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void ringsKeepTurning(GameTestHelper helper) {
        Line ring = new Line();
        BeltBlock belt = BeltContent.BELT.get();
        ring.put(belt, 0, 0, 0, Direction.EAST, BeltShape.RIGHT);
        ring.put(belt, 1, 0, 0, Direction.SOUTH, BeltShape.RIGHT);
        ring.put(belt, 1, 0, 1, Direction.WEST, BeltShape.RIGHT);
        ring.put(belt, 0, 0, 1, Direction.NORTH, BeltShape.RIGHT);
        for (int i = 0; i < 400; i++) {
            for (BeltBlockEntity each : ring.belts) ring.engine.drop(each, stones(16));
            ring.run(1);
        }
        int items = ring.count();
        helper.assertTrue(items >= 8 * 16, "only " + items + " items on the ring");
        List<Integer> before = ring.places();
        for (int i = 0; i < 300; i++) {
            ring.run(1);
            helper.assertValueEqual(ring.count(), items, "items on the ring");
        }
        helper.assertValueEqual(ring.engine.awake(), 1, "chains awake");
        ring.run(3);
        helper.assertFalse(ring.places().equals(before) && ring.engine.awake() == 0, "the ring stands still");
        helper.succeed();
    }

    /** Two full belts that join share the way on, whether one comes from the side or both do. */
    @GameTest(template = "arena")
    public static void sideFeedingIsFair(GameTestHelper helper) {
        for (boolean behind : new boolean[]{true, false}) {
            Line line = new Line();
            BeltBlockEntity left = line.put(0, -4, Direction.SOUTH), main = null;
            for (int z = -3; z < 0; z++) line.put(0, z, Direction.SOUTH);
            BeltBlockEntity other = behind ? line.put(-4, 0, Direction.EAST) : line.put(0, 4, Direction.NORTH);
            for (int i = 3; i > 0; i--) {
                if (behind) line.put(-i, 0, Direction.EAST);
                else line.put(0, i, Direction.NORTH);
            }
            for (int x = 0; x < 4; x++) main = line.put(x, 0, Direction.EAST);
            Map<Item, Integer> arrived = new HashMap<>();
            for (int i = 0; i < 2000; i++) {
                line.engine.drop(left, stones(1));
                line.engine.drop(other, new ItemStack(Items.DIRT));
                line.run(1);
                ItemStack out = line.takeArrived(main);
                if (out != null && i > 400) arrived.merge(out.getItem(), 1, Integer::sum);
            }
            int a = arrived.getOrDefault(Items.COBBLESTONE, 0), b = arrived.getOrDefault(Items.DIRT, 0);
            helper.assertTrue(a + b > 300, "only " + (a + b) + " piles arrived");
            helper.assertTrue(Math.abs(a - b) <= (a + b) / 10, a + " piles from the side and " + b + (behind ? " from behind" : " from the other side"));
        }
        helper.succeed();
    }

    /** A chain that is due to run in the tick in which it gets a pile must not go to sleep over it. */
    @GameTest(template = "arena")
    public static void pilesThatArriveWhileAChainRunsMoveOn(GameTestHelper helper) {
        Line line = new Line();
        for (int x = 0; x < 3; x++) line.put(x, 0, Direction.EAST);
        BeltBlockEntity side = line.put(1, -1, Direction.SOUTH);
        line.engine.remove(side);
        line.engine.add(side);
        line.engine.drop(side, stones(5));
        line.run(20);
        // Joined again with the pile at its end: this belt runs first, then the line it feeds.
        for (int i = 0; i < 2; i++) {
            line.engine.remove(side);
            if (i == 0) line.engine.drop(line.belts.getFirst(), stones(1));
            line.run(60);
            line.engine.add(side);
            if (side.piles().isEmpty()) line.engine.drop(side, stones(5));
            line.run(60);
            helper.assertTrue(side.piles().isEmpty(), "a pile is stuck at the side");
        }
        List<Pile> end = line.belts.get(2).piles();
        for (int i = 0; i < end.size(); i++) helper.assertValueEqual(end.get(i).pos(), END - i * GAP, "place of pile " + i);
        helper.assertValueEqual(line.belts.get(0).count() + line.belts.get(1).count(), 0, "items that did not reach the end");
        helper.succeed();
    }

    /** A belt that is gone for a while, like one in a chunk that is not loaded, stops the line and loses nothing. */
    @GameTest(template = "arena")
    public static void missingBeltsStopTheLine(GameTestHelper helper) {
        Line line = new Line().east(BeltContent.BELT.get(), 8);
        for (int i = 0; i < 60; i++) {
            line.engine.drop(line.belts.getFirst(), stones(2));
            line.run(1);
        }
        int items = line.count();
        BeltBlockEntity gone = line.belts.get(4);
        line.engine.remove(gone);
        int there = gone.count();
        line.run(300);
        helper.assertValueEqual(gone.count(), there, "items on the belt that is not loaded");
        helper.assertValueEqual(line.belts.get(3).piles().getFirst().pos(), END, "place of the first pile before the hole");
        line.engine.add(gone);
        line.run(300);
        helper.assertValueEqual(line.count(), items, "items");
        helper.assertValueEqual(line.last().piles().getFirst().pos(), END, "place of the first pile at the end");
        helper.succeed();
    }

    /** Runs a server and a client side by side, with messages that arrive some ticks late, and compares them. */
    @GameTest(template = "arena")
    public static void clientsSeeWhatTheServerSees(GameTestHelper helper) {
        List<BeltEvent> sent = new ArrayList<>();
        Line server = new Line(new BeltEngine(null, false, new BeltEngine.Listener() {
            @Override public boolean listens() { return true; }
            @Override public void on(BeltEvent event, BlockPos pos, @Nullable BlockPos also) { sent.add(event); }
            @Override public void flush() {}
        })), client = new Line(new BeltEngine(null, true, null));
        for (Line line : List.of(server, client)) {
            // Across a chunk border, with a corner, a feeder at the side and slopes.
            for (int x = 10; x < 20; x++) line.put(x, 0, Direction.EAST);
            line.put(BeltContent.FAST_BELT.get(), 20, 0, 0, Direction.EAST, BeltShape.UP);
            line.put(BeltContent.FAST_BELT.get(), 21, 1, 0, Direction.EAST, BeltShape.STRAIGHT);
            line.put(BeltContent.BELT.get(), 22, 0, 0, Direction.EAST, BeltShape.DOWN);
            line.put(BeltContent.BELT.get(), 23, 0, 0, Direction.SOUTH, BeltShape.RIGHT);
            for (int z = 1; z < 4; z++) line.put(23, z, Direction.SOUTH);
            for (int z = -4; z < 0; z++) line.put(14, z, Direction.SOUTH);
        }
        BeltBlockEntity end = server.belts.get(16), side = server.belts.get(17);
        Deque<List<BeltEvent>> late = new ArrayDeque<>();
        for (int i = 0; i < 3; i++) late.add(List.of());
        Random random = new Random(7);
        for (int i = 0; i < 1000; i++) {
            if (random.nextInt(6) == 0) server.engine.drop(server.belts.getFirst(), stones(1 + random.nextInt(16)));
            if (random.nextInt(8) == 0) server.engine.drop(side, new ItemStack(Items.DIRT, 5));
            if (random.nextInt(5) == 0) server.takeArrived(end);
            server.run(1);
            late.add(List.copyOf(sent));
            sent.clear();
            client.run(1);
            client.engine.apply(late.remove());
        }
        helper.assertTrue(server.count() > 100, "nothing on the belts");
        // Then everything comes to rest.
        for (int i = 0; i < 600; i++) {
            server.run(1);
            late.add(List.copyOf(sent));
            sent.clear();
            client.run(1);
            client.engine.apply(late.remove());
        }
        for (int i = 0; i < server.belts.size(); i++) helper.assertValueEqual(describe(client.belts.get(i)), describe(server.belts.get(i)), "piles on belt " + i);
        helper.succeed();
    }

    /** A player has only the first of two chunks. Piles that go from a belt or a splitter there onto one in the next chunk must leave at once. */
    @GameTest(template = "arena")
    public static void pilesLeaveForChunksThatAClientDoesNotHave(GameTestHelper helper) {
        for (Block last : List.of(BeltContent.BELT.get(), BeltContent.SPLITTER.get())) {
            long near = ChunkPos.asLong(0, 0);
            List<BeltEvent> sent = new ArrayList<>();
            Line server = new Line(new BeltEngine(null, false, new BeltEngine.Listener() {
                @Override public boolean listens() { return true; }
                @Override public void on(BeltEvent event, BlockPos pos, @Nullable BlockPos also) {
                    if (ChunkPos.asLong(pos) == near || also != null && ChunkPos.asLong(also) == near) sent.add(event);
                }
                @Override public void flush() {}
            })), client = new Line(new BeltEngine(null, true, null));
            for (Line line : List.of(server, client)) {
                for (int x = 10; x < 15; x++) line.put(x, 8, Direction.EAST);
                line.put(last, 15, 0, 8, Direction.EAST, BeltShape.STRAIGHT);
            }
            // Into the side of another line.
            for (int z = 6; z < 12; z++) server.put(16, z, Direction.SOUTH);
            int arrived = 0;
            for (int i = 0; i < 600; i++) {
                server.engine.drop(server.belts.getFirst(), stones(4));
                if (server.takeArrived(server.last()) != null) arrived++;
                server.run(1);
                client.run(1);
                client.engine.apply(List.copyOf(sent));
                sent.clear();
                for (int b = 0; b < 6; b++) {
                    List<Integer> there = server.belts.get(b).piles().stream().map(p -> p.id).toList();
                    for (int other = 0; other < 6; other++) if (Math.abs(other - b) == 1) there = java.util.stream.Stream.concat(there.stream(), server.belts.get(other).piles().stream().map(p -> p.id)).toList();
                    for (Pile pile : client.belts.get(b).piles()) helper.assertTrue(there.contains(pile.id), "after " + i + " ticks the client still sees a pile on belt " + b + " that is gone");
                }
            }
            helper.assertTrue(arrived > 60, "only " + arrived + " piles came through");
        }
        helper.succeed();
    }

    private static String describe(BeltBlockEntity belt) {
        return belt.piles().stream().map(p -> p.id + ":" + p.stack.getCount() + "@" + p.pos()).toList().toString();
    }

    /** The target is 1.5 ms a tick for 4,000 belts with 16,000 piles and next to nothing in a jam. The limits here only catch real blunders, since test machines are busy. */
    @GameTest(template = "arena")
    public static void manyBeltsAreCheap(GameTestHelper helper) {
        Line line = new Line();
        int lines = 40, length = 100;
        List<BeltBlockEntity> ends = new ArrayList<>();
        for (int z = 0; z < lines; z++) for (int x = 0; x < length; x++) {
            BeltBlockEntity belt = line.put(x, z * 2, Direction.EAST);
            if (x == length - 1) ends.add(belt);
        }
        // Every belt gets its piles where it is, then the ends are kept clear.
        for (int i = 0; i < 400; i++) {
            for (BeltBlockEntity belt : line.belts) line.engine.drop(belt, stones(16));
            line.run(1);
        }
        int piles = line.belts.stream().mapToInt(b -> b.piles().size()).sum();
        long start = System.nanoTime();
        for (int i = 0; i < 200; i++) {
            for (BeltBlockEntity end : ends) line.takeArrived(end);
            line.run(1);
        }
        double moving = (System.nanoTime() - start) / 200e6;
        line.run(1000);
        start = System.nanoTime();
        line.run(200);
        double jammed = (System.nanoTime() - start) / 200e6;
        Aetherworks.LOGGER.info("Belts: {} belts with {} piles take {} ms a tick while moving, {} ms jammed", line.belts.size(), piles, moving, jammed);
        helper.assertTrue(piles > 14_000, "only " + piles + " piles");
        helper.assertTrue(moving < 15 && jammed < 0.5, moving + " ms moving, " + jammed + " ms jammed");
        helper.succeed();
    }

    // ---- In a world ----

    private static void belt(GameTestHelper helper, BlockPos pos, Direction facing) {
        place(helper, BeltContent.BELT.get(), pos, facing, BeltShape.STRAIGHT);
    }

    private static void place(GameTestHelper helper, Block block, BlockPos pos, Direction facing, BeltShape shape) {
        var state = block.defaultBlockState().setValue(BeltBase.FACING, facing);
        helper.setBlock(pos, block instanceof BeltBlock ? state.setValue(BeltBlock.SHAPE, shape) : state);
    }

    private static BeltBlockEntity on(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    private static int drop(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        return BeltEngine.of(helper.getLevel()).drop(on(helper, pos), stack);
    }

    private static Container chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.<ChestBlockEntity>getBlockEntity(pos);
    }

    private static int count(Container container) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) total += container.getItem(i).getCount();
        return total;
    }

    /** All items in the arena: in chests, on belts, in loaders and lying about. */
    private static int everything(GameTestHelper helper) {
        AABB area = helper.getBounds();
        int total = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(area.minX, area.minY, area.minZ), BlockPos.containing(area.maxX - 0.5, area.maxY - 0.5, area.maxZ - 0.5))) {
            BlockEntity be = helper.getLevel().getBlockEntity(pos);
            if (be instanceof BeltBlockEntity belt) total += belt.count();
            else if (be instanceof LoaderBlockEntity loader) total += loader.held().getCount();
            else if (be instanceof Container container) total += count(container);
        }
        for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, area.inflate(2))) total += item.getItem().getCount();
        return total;
    }

    /** Round a corner, up a slope, over the top, down again and into a chest. 17 blocks always cross a chunk border. */
    @GameTest(template = "arena_large", timeoutTicks = 700)
    public static void cornersAndSlopesLeadToTheChest(GameTestHelper helper) {
        for (int z = 1; z < 5; z++) belt(helper, new BlockPos(1, 2, z), Direction.SOUTH);
        for (int x = 1; x < 15; x++) if (x < 5 || x > 8) belt(helper, new BlockPos(x, 2, 5), Direction.EAST);
        place(helper, BeltContent.BELT.get(), new BlockPos(5, 2, 5), Direction.EAST, BeltShape.UP);
        belt(helper, new BlockPos(6, 3, 5), Direction.EAST);
        belt(helper, new BlockPos(7, 3, 5), Direction.EAST);
        place(helper, BeltContent.BELT.get(), new BlockPos(8, 2, 5), Direction.EAST, BeltShape.DOWN);
        Container end = chest(helper, new BlockPos(15, 2, 5));
        helper.assertBlockProperty(new BlockPos(1, 2, 5), BeltBlock.SHAPE, BeltShape.LEFT);
        helper.assertBlockProperty(new BlockPos(2, 2, 5), BeltBlock.SHAPE, BeltShape.STRAIGHT);
        int[] put = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && put[0] < 100) put[0] += drop(helper, new BlockPos(1, 2, 1), stones(Math.min(10, 100 - put[0])));
            helper.assertValueEqual(everything(helper), put[0], "items in all");
        });
        helper.succeedWhen(() -> helper.assertValueEqual(count(end), 100, "items in the chest"));
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void machinesTakeOnlyWhatTheirSideAllows(GameTestHelper helper) {
        for (int x = 1; x < 4; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        BlockPos at = new BlockPos(4, 2, 4);
        helper.setBlock(at, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
        MachineBlockEntity crusher = helper.getBlockEntity(at);
        while (crusher.side(Direction.WEST) != SideMode.OFF) crusher.cycleSide(Direction.WEST);
        helper.runAfterDelay(3, () -> drop(helper, new BlockPos(1, 2, 4), new ItemStack(Items.RAW_IRON, 8)));
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(on(helper, new BlockPos(3, 2, 4)).count(), 8, "raw iron waiting in front of a closed side");
            while (crusher.side(Direction.WEST) != SideMode.INPUT) crusher.cycleSide(Direction.WEST);
        });
        helper.runAfterDelay(110, () -> {
            helper.assertValueEqual(on(helper, new BlockPos(3, 2, 4)).count(), 0, "raw iron left on the belt");
            helper.assertTrue(crusher.itemView(Direction.WEST).getStackInSlot(0).is(Items.RAW_IRON), "no raw iron in the crusher");
            // It has no recipe for this, and it must not vanish.
            drop(helper, new BlockPos(1, 2, 4), new ItemStack(Items.DIAMOND, 3));
        });
        helper.runAfterDelay(200, () -> {
            helper.assertValueEqual(on(helper, new BlockPos(3, 2, 4)).count(), 3, "diamonds waiting");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void fullChestsStopTheBeltUntilThereIsRoom(GameTestHelper helper) {
        for (int x = 1; x < 4; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        Container end = chest(helper, new BlockPos(4, 2, 4));
        for (int i = 1; i < 27; i++) end.setItem(i, new ItemStack(Items.DIRT, 64));
        end.setItem(0, stones(60));
        helper.runAfterDelay(3, () -> drop(helper, new BlockPos(1, 2, 4), stones(16)));
        helper.runAfterDelay(200, () -> {
            helper.assertValueEqual(end.getItem(0).getCount(), 64, "stones in the chest");
            helper.assertValueEqual(on(helper, new BlockPos(3, 2, 4)).count(), 12, "stones left on the belt");
            end.setItem(5, ItemStack.EMPTY);
            end.setChanged();
        });
        // The chest says that it changed, so there is no need to wait for the next attempt.
        helper.runAfterDelay(203, () -> {
            helper.assertValueEqual(on(helper, new BlockPos(3, 2, 4)).count(), 0, "stones on the belt after making room");
            helper.assertValueEqual(end.countItem(Items.COBBLESTONE), 76, "stones in the chest");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 500)
    public static void loadersMoveEverythingFromChestToChest(GameTestHelper helper) {
        Container from = chest(helper, new BlockPos(1, 2, 4)), to = chest(helper, new BlockPos(7, 2, 4));
        from.setItem(0, stones(64));
        from.setItem(3, new ItemStack(Items.IRON_SWORD));
        from.setItem(4, new ItemStack(Items.IRON_SWORD));
        from.setItem(20, stones(33));
        place(helper, BeltContent.LOADER.get(), new BlockPos(2, 2, 4), Direction.EAST, null);
        for (int x = 3; x < 7; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        helper.onEachTick(() -> helper.assertValueEqual(everything(helper), 99, "items in all"));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(to.countItem(Items.COBBLESTONE), 97, "stones delivered");
            helper.assertValueEqual(to.countItem(Items.IRON_SWORD), 2, "swords delivered");
        });
    }

    /** Beside a passing belt it takes only what it is meant to, and the rest passes. */
    @GameTest(template = "arena", timeoutTicks = 500)
    public static void loadersPickItemsOffABelt(GameTestHelper helper) {
        for (int x = 1; x < 7; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        Container end = chest(helper, new BlockPos(7, 2, 4)), picked = chest(helper, new BlockPos(4, 2, 6));
        BlockPos at = new BlockPos(4, 2, 5);
        place(helper, BeltContent.LOADER.get(), at, Direction.SOUTH, null);
        LoaderBlockEntity loader = helper.getBlockEntity(at);
        LoaderMenu menu = new LoaderMenu(1, helper.makeMockPlayer(GameType.SURVIVAL).getInventory(), loader);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        menu.setCarried(new ItemStack(Items.DIAMOND, 5));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertValueEqual(menu.getCarried().getCount(), 5, "diamonds held after setting a sample");
        int[] put = {0, 0};
        helper.onEachTick(() -> {
            if (helper.getTick() < 3) return;
            if (put[0] < 60) put[0] += drop(helper, new BlockPos(1, 2, 4), stones(Math.min(6, 60 - put[0])));
            if (put[1] < 60) put[1] += drop(helper, new BlockPos(2, 2, 4), new ItemStack(Items.DIAMOND, Math.min(6, 60 - put[1])));
            helper.assertValueEqual(everything(helper), put[0] + put[1], "items in all");
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(count(picked), 60, "items picked");
            helper.assertValueEqual(picked.countItem(Items.DIAMOND), 60, "diamonds picked");
            helper.assertValueEqual(end.countItem(Items.COBBLESTONE), 60, "stones at the end");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void loadersObeyRedstoneAndSize(GameTestHelper helper) {
        Container from = chest(helper, new BlockPos(1, 2, 4)), to = chest(helper, new BlockPos(3, 2, 4));
        from.setItem(0, stones(64));
        BlockPos at = new BlockPos(2, 2, 4);
        place(helper, BeltContent.LOADER.get(), at, Direction.EAST, null);
        LoaderBlockEntity loader = helper.getBlockEntity(at);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        LoaderMenu menu = new LoaderMenu(1, player.getInventory(), loader);
        menu.clickMenuButton(player, LoaderMenu.CONTROL);
        menu.clickMenuButton(player, LoaderMenu.SIZE);
        helper.assertValueEqual(loader.size, 1, "pile size");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(to.isEmpty(), "it works without a signal");
            helper.setBlock(at.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(70, () -> {
            helper.setBlock(at.above(), Blocks.AIR);
            int moved = count(to);
            helper.assertTrue(moved >= 9 && moved <= 11, moved + " items in 40 ticks, one at a time");
            helper.assertValueEqual(count(from) + moved + loader.held().getCount(), 64, "items in all");
            helper.runAfterDelay(30, () -> {
                helper.assertValueEqual(count(to), moved, "items after switching off");
                helper.succeed();
            });
        });
    }

    /** Pipes join loaders at any side, but never belts. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void pipesJoinLoadersOnly(GameTestHelper helper) {
        for (int x = 1; x < 6; x++) {
            belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
            helper.setBlock(new BlockPos(x, 2, 5), ModBlocks.ITEM_PIPE.get());
        }
        place(helper, BeltContent.SPLITTER.get(), new BlockPos(6, 2, 4), Direction.EAST, null);
        helper.setBlock(new BlockPos(6, 2, 5), ModBlocks.ITEM_PIPE.get());
        Container from = chest(helper, new BlockPos(1, 2, 6)), end = chest(helper, new BlockPos(7, 2, 4));
        from.setItem(0, stones(40));
        // A pipe leads over the belts to a loader at their start.
        for (BlockPos pos : List.of(new BlockPos(0, 2, 5), new BlockPos(0, 3, 5))) helper.setBlock(pos, ModBlocks.ITEM_PIPE.get());
        helper.setBlock(new BlockPos(0, 3, 4), ModBlocks.ITEM_PIPE.get());
        place(helper, BeltContent.LOADER.get(), new BlockPos(0, 2, 4), Direction.EAST, null);
        helper.<PipeBlockEntity>getBlockEntity(new BlockPos(1, 2, 5)).first().setMode(Direction.SOUTH, Mode.EXTRACT);
        helper.runAfterDelay(5, () -> {
            for (int x = 1; x < 7; x++) for (Direction side : Direction.values())
                helper.assertTrue(helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(new BlockPos(x, 2, 4)), side) == null, "a belt offers an inventory");
            for (int x = 1; x < 7; x++) helper.assertFalse(helper.<PipeBlockEntity>getBlockEntity(new BlockPos(x, 2, 5)).first().connected(Direction.NORTH), "a pipe joins a belt");
            helper.assertTrue(helper.<PipeBlockEntity>getBlockEntity(new BlockPos(0, 3, 4)).first().connected(Direction.DOWN), "the pipe does not join the loader");
            IItemHandler front = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(new BlockPos(0, 2, 4)), Direction.EAST);
            helper.assertValueEqual(front.insertItem(0, stones(1), false).getCount(), 1, "items refused at the front");
        });
        helper.succeedWhen(() -> helper.assertValueEqual(count(end), 40, "stones that came through the pipe and the belts"));
    }

    /** From x = 1 to a splitter or sorter at 5, with chests at its three exits. */
    private static Container[] junction(GameTestHelper helper, Block device) {
        for (int x = 1; x < 5; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        place(helper, device, new BlockPos(5, 2, 4), Direction.EAST, null);
        belt(helper, new BlockPos(5, 2, 3), Direction.NORTH);
        belt(helper, new BlockPos(5, 2, 5), Direction.SOUTH);
        belt(helper, new BlockPos(6, 2, 4), Direction.EAST);
        return new Container[]{chest(helper, new BlockPos(5, 2, 2)), chest(helper, new BlockPos(7, 2, 4)), chest(helper, new BlockPos(5, 2, 6))};
    }

    @GameTest(template = "arena", timeoutTicks = 900)
    public static void splittersShareEvenly(GameTestHelper helper) {
        Container[] out = junction(helper, BeltContent.SPLITTER.get());
        int[] put = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && put[0] < 90) put[0] += drop(helper, new BlockPos(1, 2, 4), stones(1));
        });
        helper.succeedWhen(() -> {
            for (int i = 0; i < 3; i++) helper.assertValueEqual(count(out[i]), 30, "items at exit " + i);
        });
    }

    @GameTest(template = "arena", timeoutTicks = 900)
    public static void splittersSkipABlockedExit(GameTestHelper helper) {
        Container[] out = junction(helper, BeltContent.SPLITTER.get());
        // The belt on the left leads nowhere and fills up; the front has nothing at all.
        helper.setBlock(new BlockPos(5, 2, 2), Blocks.STONE);
        helper.setBlock(new BlockPos(5, 2, 3), Blocks.STONE);
        int[] put = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && put[0] < 90) put[0] += drop(helper, new BlockPos(1, 2, 4), stones(1));
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(count(out[1]), 45, "items in front");
            helper.assertValueEqual(count(out[2]), 45, "items on the right");
        });
    }

    @GameTest(template = "arena", timeoutTicks = 900)
    public static void sortersNeverSendAnythingTheWrongWay(GameTestHelper helper) {
        Container[] out = junction(helper, BeltContent.SORTER.get());
        DeviceBlockEntity sorter = helper.getBlockEntity(new BlockPos(5, 2, 4));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SorterMenu menu = new SorterMenu(1, player.getInventory(), sorter);
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        menu.setCarried(new ItemStack(Items.IRON_INGOT));
        menu.clicked(2 * DeviceBlockEntity.SAMPLES, 0, ClickType.PICKUP, player);
        // Diamonds have only room for 20.
        for (int i = 1; i < 27; i++) out[0].setItem(i, new ItemStack(Items.DIRT, 64));
        out[0].setItem(0, new ItemStack(Items.DIAMOND, 44));
        Item[] items = {Items.IRON_INGOT, Items.COBBLESTONE, Items.DIAMOND};
        int[] put = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && put[0] < 90 && drop(helper, new BlockPos(1, 2, 4), new ItemStack(items[put[0] % 3])) > 0) put[0]++;
        });
        helper.runAfterDelay(700, () -> {
            helper.assertValueEqual(out[0].countItem(Items.DIAMOND), 64, "diamonds on the left");
            helper.assertValueEqual(count(out[1]), out[1].countItem(Items.COBBLESTONE), "stones among what went ahead");
            helper.assertValueEqual(count(out[2]), out[2].countItem(Items.IRON_INGOT), "iron among what went right");
            helper.assertTrue(sorter.piles().getFirst().stack.is(Items.DIAMOND), "the diamond without room did not wait");
            // With the sample gone, the waiting diamond may go ahead with everything else.
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(0, 0, ClickType.PICKUP, player);
        });
        helper.runAfterDelay(880, () -> {
            helper.assertValueEqual(count(out[2]), 30, "iron on the right");
            helper.assertValueEqual(out[1].countItem(Items.COBBLESTONE), 30, "stones in front");
            helper.succeed();
        });
    }

    /** A pile waits in a sorter for a gap on a busy belt. Then its exit is changed to one that is full, and the belt must not wait for it any longer. */
    @GameTest(template = "arena", timeoutTicks = 600)
    public static void sortersLetGoOfABeltTheyNoLongerWant(GameTestHelper helper) {
        for (int x = 1; x < 7; x++) belt(helper, new BlockPos(x, 2, 5), Direction.EAST);
        belt(helper, new BlockPos(3, 2, 4), Direction.EAST);
        BlockPos at = new BlockPos(4, 2, 4), end = new BlockPos(7, 2, 5);
        place(helper, BeltContent.SORTER.get(), at, Direction.EAST, null);
        Container full = chest(helper, new BlockPos(4, 2, 3));
        for (int i = 0; i < 27; i++) full.setItem(i, new ItemStack(Items.DIRT, 64));
        DeviceBlockEntity sorter = helper.getBlockEntity(at);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SorterMenu menu = new SorterMenu(1, player.getInventory(), sorter);
        menu.setCarried(new ItemStack(Items.IRON_INGOT));
        menu.clicked(DeviceBlockEntity.RIGHT * DeviceBlockEntity.SAMPLES, 0, ClickType.PICKUP, player);
        // The main belt has no end yet, so it fills up and leaves the sorter no gap.
        int[] put = {0};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && helper.getTick() < 200) put[0] += drop(helper, new BlockPos(1, 2, 5), stones(4));
        });
        helper.runAfterDelay(200, () -> helper.assertValueEqual(drop(helper, new BlockPos(3, 2, 4), new ItemStack(Items.IRON_INGOT)), 1, "iron on its way"));
        helper.runAfterDelay(260, () -> {
            helper.assertTrue(sorter.count() == 1 && on(helper, new BlockPos(4, 2, 5)).piles().size() == 4, "the iron does not wait beside a full belt");
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(DeviceBlockEntity.RIGHT * DeviceBlockEntity.SAMPLES, 0, ClickType.PICKUP, player);
            menu.setCarried(new ItemStack(Items.IRON_INGOT));
            menu.clicked(DeviceBlockEntity.LEFT * DeviceBlockEntity.SAMPLES, 0, ClickType.PICKUP, player);
        });
        helper.runAfterDelay(265, () -> chest(helper, end));
        helper.runAfterDelay(550, () -> {
            helper.assertValueEqual(count(helper.<ChestBlockEntity>getBlockEntity(end)), put[0], "stones that came past the sorter");
            helper.assertValueEqual(sorter.count(), 1, "iron in the sorter");
            helper.succeed();
        });
    }

    /**
     * Loaders in the last loaded chunk, right at its edge. One obeys redstone and gives to a chest beside it, the other would
     * give to half a double chest whose other half is in the next chunk. Neither may load that chunk, and both work once it is there.
     */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void loadersLoadNoChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from every arena. Two chunks beyond a forced one is the last that is loaded.
        ChunkPos forced = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(12_288, 0, 0)), last = new ChunkPos(forced.x + 2, forced.z);
        BlockPos edge = new BlockPos(last.getMaxBlockX(), 200, last.getMinBlockZ() + 4), beyond = edge.east(), half = edge.south(5);
        var facing = BeltContent.LOADER.get().defaultBlockState();
        // Without telling anything beside them, which would load the chunk by itself.
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        List<BlockPos> built = List.of(edge, edge.above(), edge.west(), half, half.west());
        boolean[] placed = new boolean[1];
        level.setChunkForced(forced.x, forced.z, true);
        helper.onEachTick(() -> helper.assertFalse(placed[0] && PipeNetworks.isReady(level, beyond), "a loader loaded the chunk next to it"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(level, edge), "the last chunk is not loaded yet"))
                .thenExecute(() -> {
                    helper.assertFalse(PipeNetworks.isReady(level, beyond), "the chunk beyond is loaded anyway");
                    level.setBlock(edge.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), quiet);
                    level.setBlock(edge.west(), Blocks.CHEST.defaultBlockState(), quiet);
                    level.setBlock(edge, facing.setValue(BeltBase.FACING, Direction.WEST), quiet);
                    // Its right half would be in the next chunk.
                    level.setBlock(half, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), quiet);
                    level.setBlock(half.west(), facing.setValue(BeltBase.FACING, Direction.EAST), quiet);
                    helper.assertValueEqual(ChestBlock.getConnectedDirection(level.getBlockState(half)), Direction.EAST, "where the other half is");
                    LoaderBlockEntity obeys = (LoaderBlockEntity) level.getBlockEntity(edge), gives = (LoaderBlockEntity) level.getBlockEntity(half.west());
                    obeys.control = Control.WITH_SIGNAL;
                    obeys.itemView(Direction.EAST).insertItem(0, stones(5), false);
                    gives.itemView(Direction.WEST).insertItem(0, stones(7), false);
                    placed[0] = true;
                    // A belt that keeps a gap asks this in every tick.
                    helper.assertTrue(obeys.waiting() == null, "it knows the signal although a chunk is missing");
                    helper.assertFalse(PipeNetworks.isReady(level, beyond), "asking whether it waits loads the next chunk");
                })
                .thenExecuteAfter(100, () -> {
                    helper.assertValueEqual(((LoaderBlockEntity) level.getBlockEntity(edge)).held().getCount(), 5, "stones held at the edge");
                    helper.assertValueEqual(((LoaderBlockEntity) level.getBlockEntity(half.west())).held().getCount(), 7, "stones held beside half a chest");
                    placed[0] = false;
                    level.setChunkForced(last.x, last.z, true);
                })
                .thenWaitUntil(() -> {
                    helper.assertValueEqual(count((Container) level.getBlockEntity(edge.west())), 5, "stones in the chest once the next chunk is there");
                    helper.assertValueEqual(count((Container) level.getBlockEntity(half)), 7, "stones in the half chest once the next chunk is there");
                })
                .thenExecute(() -> {
                    for (BlockPos pos : built) {
                        net.minecraft.world.Clearable.tryClear(level.getBlockEntity(pos));
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), quiet);
                    }
                    level.setChunkForced(last.x, last.z, false);
                    level.setChunkForced(forced.x, forced.z, false);
                })
                .thenSucceed();
    }

    /** The command copies a block with its contents before it takes the old one away. */
    @GameTest(template = "arena")
    public static void clonedBeltsMoveTheirItemsOnce(GameTestHelper helper) {
        BlockPos from = new BlockPos(1, 2, 1), to = new BlockPos(1, 2, 5);
        for (int x = 1; x < 4; x++) belt(helper, new BlockPos(x, 2, 1), Direction.EAST);
        place(helper, BeltContent.SORTER.get(), new BlockPos(4, 2, 1), Direction.EAST, null);
        place(helper, BeltContent.LOADER.get(), new BlockPos(6, 2, 1), Direction.EAST, null);
        helper.<LoaderBlockEntity>getBlockEntity(new BlockPos(6, 2, 1)).itemView(Direction.WEST).insertItem(0, stones(5), false);
        helper.runAfterDelay(3, () -> {
            for (int x = 1; x < 5; x++) helper.assertValueEqual(drop(helper, new BlockPos(x, 2, 1), stones(3)), 3, "stones put on a belt");
            helper.assertValueEqual(everything(helper), 17, "items before");
            clone(helper, from, new BlockPos(6, 2, 1), to);
            helper.assertBlockPresent(Blocks.AIR, from);
            helper.assertBlockPresent(BeltContent.BELT.get(), to);
            helper.assertValueEqual(on(helper, to).count(), 3, "stones on the first belt after it was moved");
            helper.assertValueEqual(helper.<LoaderBlockEntity>getBlockEntity(new BlockPos(6, 2, 5)).held().getCount(), 5, "stones in the loader after it was moved");
            helper.assertValueEqual(everything(helper), 17, "items after");
        });
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(everything(helper), 17, "items later");
            helper.succeed();
        });
    }

    static void clone(GameTestHelper helper, BlockPos from, BlockPos last, BlockPos to) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(from), b = helper.absolutePos(last), c = helper.absolutePos(to);
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withPermission(4).withSuppressedOutput(),
                "clone %d %d %d %d %d %d %d %d %d replace move".formatted(a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ(), c.getX(), c.getY(), c.getZ()));
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void droppedItemsAreTakenOnce(GameTestHelper helper) {
        for (int x = 1; x < 7; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        Container end = chest(helper, new BlockPos(7, 2, 4));
        helper.runAfterDelay(3, () -> helper.spawnItem(Items.COBBLESTONE, new Vec3(2.5, 2.8, 4.5)).setItem(stones(50)));
        helper.onEachTick(() -> {
            if (helper.getTick() > 4) helper.assertValueEqual(everything(helper), 50, "items in all");
        });
        helper.succeedWhen(() -> helper.assertValueEqual(count(end), 50, "items in the chest"));
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void beltsCarryCreatures(GameTestHelper helper) {
        for (int x = 1; x < 8; x++) belt(helper, new BlockPos(x, 2, 4), Direction.EAST);
        var stand = helper.spawn(EntityType.ARMOR_STAND, new Vec3(1.5, 2.4, 4.5));
        double[] from = {0};
        helper.runAfterDelay(20, () -> from[0] = stand.getX());
        helper.runAfterDelay(60, () -> {
            double way = stand.getX() - from[0];
            helper.assertTrue(Math.abs(way - 2.5) < 0.3, "carried " + way + " blocks in 40 ticks instead of 2.5");
            helper.succeed();
        });
    }

    /** The way a player lays belts: one on the ground, then more on top of the last one, a slope, a wrench, and a faster belt over a slow one. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void layingBelts(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(Direction.EAST.toYRot());
        player.setPos(helper.absoluteVec(new Vec3(3.5, 3, 4.5)));
        ItemStack belts = new ItemStack(BeltContent.BELT, 20);
        player.setItemInHand(InteractionHand.MAIN_HAND, belts);
        for (int x = 0; x < 5; x++) helper.setBlock(new BlockPos(x, 1, 4), Blocks.STONE);
        use(helper, player, new BlockPos(0, 1, 4), Direction.UP);
        for (int x = 0; x < 3; x++) use(helper, player, new BlockPos(x, 2, 4), Direction.UP);
        for (int x = 0; x < 4; x++) {
            helper.assertBlockPresent(BeltContent.BELT.get(), new BlockPos(x, 2, 4));
            helper.assertBlockProperty(new BlockPos(x, 2, 4), BeltBase.FACING, Direction.EAST);
        }
        helper.assertValueEqual(belts.getCount(), 16, "belts left");
        // One a block higher makes the next one a slope.
        belt(helper, new BlockPos(5, 3, 4), Direction.EAST);
        use(helper, player, new BlockPos(3, 2, 4), Direction.UP);
        helper.assertBlockProperty(new BlockPos(4, 2, 4), BeltBlock.SHAPE, BeltShape.UP);

        helper.runAfterDelay(3, () -> {
            drop(helper, new BlockPos(1, 2, 4), stones(9));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BeltContent.FAST_BELT, 2));
            use(helper, player, new BlockPos(1, 2, 4), Direction.UP);
            helper.assertBlockPresent(BeltContent.FAST_BELT.get(), new BlockPos(1, 2, 4));
            helper.assertValueEqual(on(helper, new BlockPos(1, 2, 4)).count(), 9, "items on the belt that was replaced");
            helper.assertValueEqual(player.getInventory().countItem(BeltContent.BELT.asItem()), 1, "old belts given back");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
            use(helper, player, new BlockPos(4, 2, 4), Direction.UP);
            helper.assertBlockProperty(new BlockPos(4, 2, 4), BeltBase.FACING, Direction.SOUTH);
            helper.succeed();
        });
    }

    private static void use(GameTestHelper helper, Player player, BlockPos pos, Direction face) {
        BlockPos at = helper.absolutePos(pos);
        var hit = new BlockHitResult(at.getCenter(), face, at, false);
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        if (!helper.getLevel().getBlockState(at).useItemOn(held, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit).consumesAction())
            held.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    @GameTest(template = "arena")
    public static void contentsSurviveSavingAndLoading(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        BlockPos at = new BlockPos(3, 2, 4), device = new BlockPos(5, 2, 5), loaderAt = new BlockPos(1, 2, 1);
        belt(helper, at, Direction.EAST);
        place(helper, BeltContent.SORTER.get(), device, Direction.EAST, null);
        place(helper, BeltContent.LOADER.get(), loaderAt, Direction.EAST, null);
        LoaderBlockEntity loader = helper.getBlockEntity(loaderAt);
        loader.itemView(Direction.WEST).insertItem(0, stones(7), false);
        loader.deny = true;
        loader.size = 4;
        DeviceBlockEntity sorter = helper.getBlockEntity(device);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        SorterMenu menu = new SorterMenu(1, player.getInventory(), sorter);
        menu.setCarried(new ItemStack(Items.DIAMOND));
        menu.clicked(4, 0, ClickType.PICKUP, player);
        menu.clickMenuButton(player, SorterMenu.REST);
        helper.runAfterDelay(3, () -> {
            drop(helper, at, stones(16));
            helper.runAfterDelay(20, () -> {
                drop(helper, at, new ItemStack(Items.IRON_SWORD));
                BeltBlockEntity belt = on(helper, at);
                BeltBlockEntity copy = (BeltBlockEntity) BlockEntity.loadStatic(belt.getBlockPos(), belt.getBlockState(), belt.saveWithFullMetadata(registries), registries);
                helper.assertValueEqual(copy.piles().stream().map(p -> p.stack.getItem() + " " + p.stack.getCount() + " " + p.pos()).toList(),
                        belt.piles().stream().map(p -> p.stack.getItem() + " " + p.stack.getCount() + " " + p.pos()).toList(), "piles after loading");
                helper.assertValueEqual(copy.piles().size(), 2, "piles after loading");
                LoaderBlockEntity loaded = (LoaderBlockEntity) BlockEntity.loadStatic(loader.getBlockPos(), loader.getBlockState(), loader.saveWithFullMetadata(registries), registries);
                helper.assertTrue(loaded.held().getCount() == 7 && loaded.deny && loaded.size == 4, "the loader forgot something");
                DeviceBlockEntity sorted = (DeviceBlockEntity) BlockEntity.loadStatic(sorter.getBlockPos(), sorter.getBlockState(), sorter.saveWithFullMetadata(registries), registries);
                helper.assertTrue(sorted.samples().get(4).is(Items.DIAMOND) && sorted.rest[0] && sorted.rest[1] && !sorted.rest[2], "the sorter forgot something");
                helper.succeed();
            });
        });
    }

    /** Belts, corners, a splitter and loaders in a circle, while blocks are taken away and put back at random. Nothing may appear or vanish. */
    @GameTest(template = "arena_large", timeoutTicks = 2300)
    public static void nothingIsLostWhateverHappens(GameTestHelper helper) {
        Map<BlockPos, net.minecraft.world.level.block.state.BlockState> plan = new HashMap<>();
        var state = BeltContent.BELT.get().defaultBlockState();
        for (int i = 2; i < 14; i++) {
            plan.put(new BlockPos(i, 2, 2), state.setValue(BeltBase.FACING, Direction.EAST));
            plan.put(new BlockPos(14, 2, i), BeltContent.FAST_BELT.get().defaultBlockState().setValue(BeltBase.FACING, Direction.SOUTH));
            plan.put(new BlockPos(16 - i, 2, 14), state.setValue(BeltBase.FACING, Direction.WEST));
            plan.put(new BlockPos(2, 2, 16 - i), state.setValue(BeltBase.FACING, Direction.NORTH));
            // A short cut from the splitter back into the side of the circle.
            if (i > 2) plan.put(new BlockPos(8, 2, i), state.setValue(BeltBase.FACING, Direction.SOUTH));
        }
        plan.put(new BlockPos(8, 2, 2), BeltContent.SPLITTER.get().defaultBlockState().setValue(BeltBase.FACING, Direction.EAST));
        // Out of the circle into a chest and back in.
        plan.put(new BlockPos(13, 2, 8), BeltContent.LOADER.get().defaultBlockState().setValue(BeltBase.FACING, Direction.WEST));
        plan.put(new BlockPos(11, 2, 8), BeltContent.LOADER.get().defaultBlockState().setValue(BeltBase.FACING, Direction.WEST));
        for (int x = 9; x < 11; x++) plan.put(new BlockPos(x, 2, 8), state.setValue(BeltBase.FACING, Direction.WEST));
        plan.forEach(helper::setBlock);
        chest(helper, new BlockPos(12, 2, 8));

        List<BlockPos> places = plan.keySet().stream().sorted().toList();
        Random random = new Random(helper.absolutePos(BlockPos.ZERO).asLong());
        int[] put = {0};
        BlockPos[] missing = {null};
        helper.onEachTick(() -> {
            long tick = helper.getTick();
            // A test that succeeds clears away what lies about, maybe before this runs in the same tick.
            if (tick < 3 || tick >= 2100) return;
            if (tick < 1500 && tick % 9 == 0) {
                BlockPos at = places.get(random.nextInt(places.size()));
                if (helper.getLevel().getBlockEntity(helper.absolutePos(at)) instanceof BeltBlockEntity belt && helper.getBlockState(at).getBlock() instanceof BeltBlock)
                    put[0] += BeltEngine.of(helper.getLevel()).drop(belt, new ItemStack(random.nextBoolean() ? Items.COBBLESTONE : Items.IRON_INGOT, 1 + random.nextInt(16)));
            }
            if (tick % 23 == 0 && missing[0] == null) helper.setBlock(missing[0] = places.get(random.nextInt(places.size())), Blocks.AIR);
            else if (tick % 23 == 11 && missing[0] != null) {
                helper.setBlock(missing[0], plan.get(missing[0]));
                missing[0] = null;
            }
            if (tick % 10 == 0) helper.assertValueEqual(everything(helper), put[0], "items in all after " + tick + " ticks");
        });
        helper.runAfterDelay(2100, () -> {
            helper.assertTrue(put[0] > 300, "only " + put[0] + " items were used");
            helper.assertValueEqual(everything(helper), put[0], "items in all");
            helper.succeed();
        });
    }

    private BeltTests() {}
}
