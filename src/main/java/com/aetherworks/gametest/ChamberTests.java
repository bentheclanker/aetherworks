package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.Mishap;
import com.aetherworks.chamber.NodeChamberBlockEntity;
import com.aetherworks.chamber.NodeChamberMenu;
import com.aetherworks.chamber.Operation;
import com.aetherworks.chamber.Order;
import com.aetherworks.chamber.Status;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Preset;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static com.aetherworks.chamber.NodeChamberBlockEntity.*;

/** Work on nodes in the Node Engineering Chamber. Most tests call its work themselves, many times in one tick, so that nothing around it can get in between. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ChamberTests {
    /** The controller. The floor of the chamber is one below. */
    private static final BlockPos POS = new BlockPos(8, 3, 8);
    private static final NodeContents A = new NodeContents(NodeType.STABLE, List.of(60, 0, 30, 10, 0, 20), 1000, 700, false),
            B = new NodeContents(NodeType.BRIGHT, List.of(0, 60, 0, 10, 50, 0), 500, 500, true);

    // ---- Helpers ----

    private static NodeChamberBlockEntity build(GameTestHelper helper, Direction facing) {
        for (char letter : new char[]{'C', 'F', 'G', '.'}) for (BlockPos at : PATTERN.positions(POS, facing, 0, letter))
            helper.setBlock(at, letter == 'C' ? ChamberContent.CASING.get() : letter == 'F' ? ChamberContent.FOCUS.get() : letter == 'G' ? ChamberContent.WINDOW.get() : Blocks.AIR);
        helper.setBlock(POS, ChamberContent.CHAMBER.get().defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        return helper.getBlockEntity(POS);
    }

    /** One that is whole and full of everything. */
    private static NodeChamberBlockEntity chamber(GameTestHelper helper) {
        NodeChamberBlockEntity chamber = build(helper, Direction.NORTH);
        chamber.check();
        helper.assertTrue(chamber.formed(), "did not form, missing " + chamber.missing());
        supply(chamber);
        return chamber;
    }

    private static void supply(NodeChamberBlockEntity chamber) {
        chamber.energy.set(ENERGY);
        chamber.liquidAether.setFluid(ModFluids.LIQUID_AETHER.stack(LIQUID_AETHER));
        chamber.stillwater.setFluid(ModFluids.of(AetherMaterial.STILLWATER).stack(STILLWATER));
        chamber.radiance.setFluid(ModFluids.of(AetherMaterial.RADIANCE).stack(RADIANCE));
    }

    /** Puts in the nodes and just the reagents that the order takes. */
    private static void load(NodeChamberBlockEntity chamber, Order order, NodeContents a, @Nullable NodeContents b) {
        chamber.setOrder(order);
        chamber.items.setStackInSlot(FIRST, NodeJarItem.filled(a));
        chamber.items.setStackInSlot(SECOND, b == null ? ItemStack.EMPTY : NodeJarItem.filled(b));
        List<ItemStack> reagents = order.reagents(b);
        for (int i = 0; i < REAGENT_SLOTS; i++) chamber.items.setStackInSlot(REAGENTS + i, i < reagents.size() ? reagents.get(i).copy() : ItemStack.EMPTY);
        chamber.items.setStackInSlot(RESULT, ItemStack.EMPTY);
    }

    private static void empty(NodeChamberBlockEntity chamber) {
        chamber.clearContent();
    }

    private static Order merge() {
        return Order.DEFAULT;
    }

    /** Always rolls these two: whether it goes wrong, from 0 to 1, and what happens then, from 0 to 99. */
    private static RandomSource rolls(double wrong, int what) {
        return new LegacyRandomSource(0) {
            @Override public double nextDouble() { return wrong; }
            @Override public int nextInt(int bound) { return what; }
        };
    }

    private static final RandomSource LUCKY = rolls(0.999999, 0);

    private static int finish(NodeChamberBlockEntity chamber, ServerLevel level, RandomSource random) {
        int ticks = 0;
        while (chamber.running() && chamber.work(level, random)) ticks++;
        return ticks;
    }

    private static boolean noReagents(NodeChamberBlockEntity chamber) {
        for (int i = REAGENTS; i < RESULT; i++) if (!chamber.items.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    private static List<ItemStack> dropped(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, helper.getBounds().inflate(2)).stream().map(ItemEntity::getItem).toList();
    }

    private static Item plate() {
        return MaterialItems.item(AetherMaterial.AETHERIUM, Form.PLATE);
    }

    // ---- Shape ----

    @GameTest(batch = "chambers", template = "arena_large", timeoutTicks = 200)
    public static void chambersFormInAllDirections(GameTestHelper helper) {
        var sequence = helper.startSequence();
        for (Direction facing : Direction.Plane.HORIZONTAL) sequence.thenExecute(() -> build(helper, facing)).thenExecuteAfter(10, () -> {
            NodeChamberBlockEntity chamber = helper.getBlockEntity(POS);
            helper.assertTrue(chamber.formed(), "does not form facing " + facing + ", missing " + chamber.missing());
            BlockPos middle = POS.relative(facing.getOpposite(), 2).above();
            helper.assertValueEqual(BlockPos.containing(chamber.middle()), helper.absolutePos(middle), "the middle facing " + facing);
            for (BlockPos at : BlockPos.betweenClosed(POS.offset(-4, -1, -4), POS.offset(4, 3, 4))) helper.setBlock(at.immutable(), Blocks.AIR);
            helper.killAllEntities();
        });
        sequence.thenSucceed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void chambersKnowWhatIsMissing(GameTestHelper helper) {
        NodeChamberBlockEntity chamber = chamber(helper);
        List<BlockPos> casings = PATTERN.positions(POS, Direction.NORTH, 0, 'C');
        for (char letter : new char[]{'F', 'G'}) {
            BlockPos at = PATTERN.positions(POS, Direction.NORTH, 0, letter).getFirst();
            var was = helper.getBlockState(at);
            helper.setBlock(at, ChamberContent.CASING.get());
            chamber.check();
            helper.assertTrue(!chamber.formed() && chamber.status() == Status.NOT_FORMED && chamber.missing().size() == 1, "casing in place of " + was);
            helper.setBlock(at, was);
        }
        for (int i = 0; i < MAX_PORTS; i++) helper.setBlock(casings.get(i * 5), ChamberContent.PORT.get());
        chamber.check();
        helper.assertTrue(chamber.formed(), "does not take six ports: " + chamber.missing());
        helper.setBlock(casings.get(MAX_PORTS * 5), ChamberContent.PORT.get());
        chamber.check();
        helper.assertFalse(chamber.formed(), "takes seven ports");
        empty(chamber);
        helper.succeed();
    }

    /** What the guide draws is what the game asks for. */
    @GameTest(batch = "chambers", template = "arena")
    public static void chamberIsDrawnInTheGuide(GameTestHelper helper) {
        var chapter = GuideBook.chapters(helper.getLevel().getRecipeManager()).stream().filter(c -> c.id().equals("chamber")).findFirst().orElseThrow();
        var layers = chapter.elements().stream().filter(e -> e instanceof GuideBook.Layers).map(e -> (GuideBook.Layers) e).findFirst().orElseThrow();
        helper.assertTrue(layers.layers().size() == 5 && layers.width() == 5 && layers.depth() == 5, "drawn as " + layers.layers().size() + " layers of " + layers.width() + " x " + layers.depth());
        helper.assertValueEqual(chapter.elements().stream().filter(e -> e instanceof GuideBook.Entry).count(), (long) Operation.values().length, "operations explained");
        helper.succeed();
    }

    // ---- What becomes of a node ----

    @GameTest(batch = "chambers", template = "arena")
    public static void operationsMakeWhatTheyPromise(GameTestHelper helper) {
        // Larger 1000 + 60% of 500, essences weighed two to one, 90% of 1200 aether, and degraded because one was.
        helper.assertValueEqual(merge().result(A, B), new NodeContents(NodeType.STABLE, List.of(40, 20, 20, 10, 17, 13), 1300, 1080, true), "A with B");
        helper.assertValueEqual(merge().result(B, A), new NodeContents(NodeType.BRIGHT, List.of(40, 20, 20, 10, 17, 13), 1300, 1080, true), "B with A");
        NodeContents big = new NodeContents(NodeType.STABLE, A.essences(), 12_000, 12_000, false);
        NodeContents both = merge().result(big, big);
        helper.assertTrue(both.capacity() == 12_800 && both.aether() == 12_800, "two large ones: " + both);

        Order grow = new Order(Operation.GROW, NodeType.STABLE, Essence.EMBER);
        helper.assertValueEqual(grow.result(A, null), new NodeContents(A.type(), A.essences(), 1200, 700, false), "grown");
        helper.assertValueEqual(grow.result(new NodeContents(A.type(), A.essences(), 12_700, 5, false), null).capacity(), 12_800, "grown to the limit");
        for (NodeType type : NodeType.values())
            helper.assertValueEqual(new Order(Operation.RESHAPE, type, Essence.EMBER).result(B, null), B.withType(type), "reshaped");
        helper.assertValueEqual(new Order(Operation.MEND, NodeType.STABLE, Essence.EMBER).result(B, null), new NodeContents(B.type(), B.essences(), 500, 500, false), "mended");

        // The others have 60, 30, 10 and 20, so they give 5, 2.5, 0.8 and 1.7. Rounded down that leaves two, which the largest fractions give.
        Order tide = new Order(Operation.SHIFT, NodeType.STABLE, Essence.TIDE);
        helper.assertValueEqual(tide.result(A, null).essences(), List.of(55, 10, 28, 9, 0, 18), "shifted to Tide");
        RandomSource random = RandomSource.create(5);
        for (int i = 0; i < 2000; i++) {
            boolean few = i % 3 == 0;
            List<Integer> mix = Stream.generate(() -> random.nextInt(few ? 4 : 90)).limit(6).toList();
            Essence to = Essence.values()[i % 6];
            Order shift = new Order(Operation.SHIFT, NodeType.STABLE, to);
            NodeContents node = new NodeContents(NodeType.STABLE, mix, 800, 800, false);
            int sum = mix.stream().mapToInt(n -> n).sum(), others = sum - node.essence(to);
            if (others == 0) {
                helper.assertValueEqual(shift.problem(node, null), Status.ONE_ESSENCE, "nothing to take");
                continue;
            }
            List<Integer> after = shift.result(node, null).essences();
            helper.assertTrue(after.stream().allMatch(n -> n >= 0) && after.stream().mapToInt(n -> n).sum() == sum, mix + " to " + after);
            helper.assertValueEqual(after.get(to.ordinal()) - node.essence(to), Math.min(10, others), "moved to " + to + " in " + mix);
        }
        helper.succeed();
    }

    @GameTest(batch = "chambers", template = "arena")
    public static void ordersThatMakeNoSenseAreRefused(GameTestHelper helper) {
        NodeContents full = new NodeContents(NodeType.STABLE, A.essences(), 12_800, 0, false), beyond = new NodeContents(NodeType.STABLE, A.essences(), 50_000, 0, false);
        helper.assertValueEqual(merge().problem(null, B), Status.NO_NODE, "no node");
        helper.assertValueEqual(merge().problem(A, null), Status.NO_SECOND, "no second node");
        helper.assertValueEqual(merge().problem(A, B.withType(NodeType.RAVENOUS)), Status.RAVENOUS, "ravenous second");
        helper.assertTrue(merge().problem(A.withType(NodeType.RAVENOUS), B) == null && merge().problem(A, B) == null, "a ravenous first node is fine");
        Order grow = new Order(Operation.GROW, NodeType.STABLE, Essence.EMBER);
        for (NodeContents large : List.of(full, beyond)) {
            helper.assertTrue(merge().problem(large, B) == Status.LARGEST && merge().problem(A, large) == Status.LARGEST && grow.problem(large, null) == Status.LARGEST, "larger than allowed");
            helper.assertValueEqual(new Order(Operation.RESHAPE, NodeType.BRIGHT, Essence.EMBER).result(large, null).capacity(), large.capacity(), "capacity of a reshaped giant");
        }
        helper.assertValueEqual(new Order(Operation.RESHAPE, NodeType.STABLE, Essence.EMBER).problem(A, null), Status.SAME_TYPE, "same type");
        helper.assertValueEqual(new Order(Operation.MEND, NodeType.STABLE, Essence.EMBER).problem(A, null), Status.NOT_DEGRADED, "nothing to mend");
        helper.assertValueEqual(Order.all().size(), 3 + 6 + 6, "orders");
        helper.succeed();
    }

    @GameTest(batch = "chambers", template = "arena")
    public static void riskFollowsItsTable(GameTestHelper helper) {
        Preset before = AetherConfig.PRESET.get();
        Order grow = new Order(Operation.GROW, NodeType.STABLE, Essence.EMBER);
        // Capacity before growing by 200, and the points for the size of the result.
        int[][] table = {{100, 0}, {1400, 0}, {2999, 0}, {3000, 3}, {4600, 6}, {12_599, 18}, {12_600, 21}};
        try {
            AetherConfig.PRESET.set(Preset.CHALLENGING);
            for (int[] row : table) {
                NodeContents node = new NodeContents(NodeType.STABLE, A.essences(), row[0], 0, false);
                helper.assertValueEqual(grow.risk(node, null), 2.0 + row[1], "risk at " + row[0]);
                helper.assertValueEqual(grow.risk(node.withType(NodeType.FADING), null), 7.0 + row[1], "troubled, at " + row[0]);
            }
            helper.assertValueEqual(merge().risk(A, B), 8.0, "merging");
            helper.assertValueEqual(new Order(Operation.RESHAPE, NodeType.BRIGHT, Essence.EMBER).risk(A, null), 6.0, "reshaping");
            helper.assertValueEqual(new Order(Operation.SHIFT, NodeType.BRIGHT, Essence.EMBER).risk(A, null), 2.0, "shifting");
            helper.assertValueEqual(new Order(Operation.MEND, NodeType.BRIGHT, Essence.EMBER).risk(A.asDegraded(), null), 0.0, "mending");
            AetherConfig.PRESET.set(Preset.RELAXED);
            helper.assertValueEqual(merge().risk(A, B), 4.0, "merging on Relaxed");
            AetherConfig.PRESET.set(Preset.HARDCORE);
            helper.assertValueEqual(merge().risk(A, B), 12.0, "merging on Hardcore");
            NodeContents worst = new NodeContents(NodeType.TAINTED, A.essences(), 12_000, 0, false);
            helper.assertValueEqual(merge().risk(worst, worst), 51.0, "the worst of all");
        } finally {
            AetherConfig.PRESET.set(before);
        }
        int[] counts = new int[Mishap.values().length];
        for (int roll = 0; roll < 100; roll++) counts[Mishap.pick(rolls(0, roll)).ordinal()]++;
        for (Mishap mishap : Mishap.values()) helper.assertValueEqual(counts[mishap.ordinal()], mishap.share, "share of " + mishap);
        helper.succeed();
    }

    // ---- Work ----

    /** Every order there is, from the first tick to the last: what it takes, and that nothing happens too early. */
    @GameTest(batch = "chambers", template = "arena_large")
    public static void everyOrderIsExact(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        for (Order order : Order.all()) {
            Operation operation = order.operation();
            NodeContents a = operation == Operation.MEND ? A.asDegraded() : order.type() == A.type() && operation == Operation.RESHAPE ? A.withType(NodeType.FADING) : A, b = operation == Operation.MERGE ? B : null;
            String what = order.toString();
            supply(chamber);
            load(chamber, order, a, b);
            ItemStack first = chamber.items.getStackInSlot(FIRST).copy();
            helper.assertTrue(chamber.start(null) && chamber.running() && noReagents(chamber), "does not start " + what + ": " + chamber.status());
            helper.assertFalse(chamber.start(null), "starts twice");
            for (int t = 1; t < operation.time; t++) {
                helper.assertTrue(chamber.work(level, LUCKY), "stops at " + t);
                if (t % 97 != 0) continue;
                helper.assertValueEqual(STILLWATER - chamber.stillwater.getFluidAmount(), operation.stillwater() * t / operation.time, "stillwater after " + t);
                helper.assertTrue(ItemStack.matches(first, chamber.items.getStackInSlot(FIRST)) && chamber.items.getStackInSlot(RESULT).isEmpty(), "the jar changed in the middle of " + what);
            }
            helper.assertTrue(chamber.running() && chamber.work(level, LUCKY) && !chamber.running() && !chamber.work(level, LUCKY), "does not end on time: " + what);
            helper.assertValueEqual(ENERGY - chamber.energy.stored(), operation.time * operation.energy, "aether for " + what);
            helper.assertValueEqual(LIQUID_AETHER - chamber.liquidAether.getFluidAmount(), operation.liquidAether, "Liquid Aether for " + what);
            helper.assertValueEqual(RADIANCE - chamber.radiance.getFluidAmount(), operation.radiance, "radiance for " + what);
            helper.assertValueEqual(STILLWATER - chamber.stillwater.getFluidAmount(), operation.stillwater(), "stillwater for " + what);
            helper.assertValueEqual(chamber.node(RESULT), order.result(a, b), "result of " + what);
            ItemStack second = chamber.items.getStackInSlot(SECOND);
            helper.assertTrue(chamber.items.getStackInSlot(FIRST).isEmpty() && (b == null ? second.isEmpty() : second.getCount() == 1 && ItemStack.matches(second, new ItemStack(NodeFeatureContent.JAR.get()))),
                    "jars after " + what + ": " + second);
            helper.assertValueEqual(chamber.comparatorLevel(), 15, "comparator with a result");
        }
        empty(chamber);
        helper.succeed();
    }

    /** One thing after the other is missing. Nothing may start or be used. */
    @GameTest(batch = "chambers", template = "arena_large")
    public static void workNeedsEverything(GameTestHelper helper) {
        NodeChamberBlockEntity chamber = chamber(helper);
        Order order = new Order(Operation.RESHAPE, NodeType.RAVENOUS, Essence.EMBER);
        for (Status missing : List.of(Status.NO_NODE, Status.RESULT_FULL, Status.NO_REAGENTS, Status.NO_LIQUID_AETHER, Status.NO_RADIANCE, Status.NO_STILLWATER, Status.NO_AETHER, Status.READY)) {
            supply(chamber);
            load(chamber, order, A, null);
            switch (missing) {
                case NO_NODE -> chamber.items.setStackInSlot(FIRST, new ItemStack(NodeFeatureContent.JAR.get()));
                case RESULT_FULL -> chamber.items.setStackInSlot(RESULT, NodeJarItem.filled(B));
                case NO_REAGENTS -> chamber.items.setStackInSlot(REAGENTS + 1, ItemStack.EMPTY);
                case NO_LIQUID_AETHER -> chamber.liquidAether.setFluid(ModFluids.LIQUID_AETHER.stack(1_999));
                case NO_RADIANCE -> chamber.radiance.setFluid(ModFluids.of(AetherMaterial.RADIANCE).stack(999));
                case NO_STILLWATER -> chamber.stillwater.setFluid(ModFluids.of(AetherMaterial.STILLWATER).stack(1_499));
                case NO_AETHER -> chamber.energy.set(1_999);
                default -> {}
            }
            CompoundTag before = chamber.saveWithoutMetadata(helper.getLevel().registryAccess());
            helper.assertValueEqual(chamber.status(), missing, "status");
            if (missing == Status.READY) break;
            helper.assertFalse(chamber.start(null) || chamber.running(), "starts with " + missing);
            helper.assertValueEqual(chamber.saveWithoutMetadata(helper.getLevel().registryAccess()), before, "used something with " + missing);
        }
        // 500 capacity need two plates, and one is not enough.
        load(chamber, merge(), A, B);
        helper.assertValueEqual(chamber.items.getStackInSlot(REAGENTS).getCount(), 2, "plates for 500 capacity");
        chamber.items.setStackInSlot(REAGENTS, new ItemStack(plate(), 1));
        helper.assertValueEqual(chamber.status(), Status.NO_REAGENTS, "with one plate");
        chamber.items.setStackInSlot(REAGENTS, new ItemStack(plate(), 5));
        helper.assertTrue(chamber.start(null) && chamber.items.getStackInSlot(REAGENTS).getCount() == 3, "takes more than its plates");
        empty(chamber);
        helper.succeed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void mishapsNeverCostANode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        NodeContents clean = new NodeContents(NodeType.BRIGHT, B.essences(), 500, 500, false), good = merge().result(A, clean);
        // 8 in 100, and what is rolled for the mishap.
        double[][] table = {{0.0801, 0}, {0.0799, 0}, {0.0799, 59}, {0.0799, 60}, {0.0799, 89}, {0.0799, 90}, {0, 99}};
        List<NodeContents> expected = List.of(good, good.asDegraded(), good.asDegraded(), good.withType(NodeType.VOLATILE), good.withType(NodeType.VOLATILE), good.withType(NodeType.TAINTED), good.withType(NodeType.TAINTED));
        for (int i = 0; i < table.length; i++) {
            supply(chamber);
            load(chamber, merge(), A, clean);
            Corruption.set(level, chamber.getBlockPos(), 0);
            chamber.items.setStackInSlot(chamber.firstUpgrade(), i == 6 ? new ItemStack(PartItems.WARD_UPGRADE.get()) : ItemStack.EMPTY);
            helper.assertTrue(chamber.start(null) && chamber.cost().risk() == 8, "risk " + chamber.cost().risk());
            finish(chamber, level, rolls(table[i][0], (int) table[i][1]));
            helper.assertValueEqual(chamber.node(RESULT), expected.get(i), "after rolls " + table[i][0] + " and " + table[i][1]);
            float corruption = i == 0 ? 0 : i == 6 ? 24 : 40;
            helper.assertTrue(Math.abs(Corruption.get(level, chamber.getBlockPos()) - corruption) < 0.01, "corruption " + Corruption.get(level, chamber.getBlockPos()) + ", not " + corruption);
        }
        Corruption.set(level, chamber.getBlockPos(), 0);
        empty(chamber);
        helper.succeed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void essencesAndUpgradesHelpAChamber(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        int slot = chamber.essenceSlot();
        helper.assertFalse(chamber.items.isItemValid(slot, new ItemStack(ModItems.essenceShard(Essence.EMBER))), "takes an essence of no use");
        chamber.items.setStackInSlot(slot, new ItemStack(ModItems.essenceShard(Essence.LUMEN), 2));

        // Mending cannot go wrong, so no Lumen is spent on it.
        load(chamber, new Order(Operation.MEND, NodeType.STABLE, Essence.EMBER), A.asDegraded(), null);
        helper.assertTrue(chamber.start(null) && chamber.items.getStackInSlot(slot).getCount() == 2 && chamber.essence.uses() == 0, "Lumen was wasted");
        finish(chamber, level, LUCKY);

        load(chamber, merge(), A, B);
        helper.assertTrue(chamber.cost().risk() == 3 && chamber.items.getStackInSlot(slot).getCount() == 2, "Lumen before the start");
        helper.assertTrue(chamber.start(null) && chamber.cost().risk() == 3 && chamber.items.getStackInSlot(slot).getCount() == 1 && chamber.essence.uses() == 1, "Lumen after the start");
        finish(chamber, level, LUCKY);
        supply(chamber);
        load(chamber, merge(), A, B);
        helper.assertTrue(chamber.start(null) && chamber.items.getStackInSlot(slot).getCount() == 1 && chamber.essence.uses() == 0, "the second use of a shard");
        finish(chamber, level, LUCKY);

        chamber.items.setStackInSlot(slot, new ItemStack(ModItems.essenceShard(Essence.UMBRA)));
        chamber.items.setStackInSlot(chamber.firstUpgrade(), new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
        supply(chamber);
        load(chamber, merge(), A, B);
        helper.assertTrue(chamber.cost().risk() == 13 && chamber.start(null), "risk with Umbra: " + chamber.cost().risk());
        // Upgrades that change later do not matter to this work.
        chamber.items.setStackInSlot(chamber.firstUpgrade(), ItemStack.EMPTY);
        helper.assertValueEqual(finish(chamber, level, LUCKY), 300, "ticks with two Speed Upgrades");
        helper.assertValueEqual(ENERGY - chamber.energy.stored(), 300 * (int) Math.round(2_000 * 2.4 * 0.75), "aether with Umbra");
        helper.assertValueEqual(LIQUID_AETHER - chamber.liquidAether.getFluidAmount(), 3_000, "Liquid Aether with Umbra");
        helper.assertValueEqual(STILLWATER - chamber.stillwater.getFluidAmount(), 1_125, "stillwater with Umbra");
        helper.assertTrue(noReagents(chamber), "reagents with Umbra");
        empty(chamber);
        helper.succeed();
    }

    /** Cheaper than a catalyst, which mends without a chamber and improves the node as well. */
    @GameTest(batch = "chambers", template = "arena_large")
    public static void mendingTakesAPlate(GameTestHelper helper) {
        NodeChamberBlockEntity chamber = chamber(helper);
        Order mend = new Order(Operation.MEND, NodeType.STABLE, Essence.EMBER);
        List<ItemStack> reagents = mend.reagents(null);
        helper.assertTrue(reagents.size() == 1 && reagents.getFirst().is(plate()) && reagents.getFirst().getCount() == 1 && Operation.MEND.liquidAether == 4_000, "mending takes " + reagents);
        ItemStack catalyst = new ItemStack(NodeFeatureContent.CATALYST.get());
        helper.assertFalse(chamber.items.isItemValid(REAGENTS, catalyst), "takes a catalyst that nothing uses");
        load(chamber, mend, A.asDegraded(), null);
        // As one that was put in before, which stays and can be taken out.
        chamber.items.setStackInSlot(REAGENTS, catalyst.copy());
        helper.assertValueEqual(chamber.status(), Status.NO_REAGENTS, "with a catalyst");
        helper.assertTrue(chamber.items.extractItem(REAGENTS, 1, false).is(catalyst.getItem()), "the catalyst is stuck");
        chamber.items.setStackInSlot(REAGENTS, new ItemStack(plate(), 3));
        helper.assertTrue(chamber.start(null) && chamber.items.getStackInSlot(REAGENTS).getCount() == 2, "plates left: " + chamber.items.getStackInSlot(REAGENTS));
        finish(chamber, helper.getLevel(), LUCKY);
        helper.assertValueEqual(chamber.node(RESULT), A, "mended");
        empty(chamber);
        helper.succeed();
    }

    /** What counts is what was in when the work began, also after loading. The screen says how much that is. */
    @GameTest(batch = "chambers", template = "arena_large")
    public static void wardUpgradesCountFromTheStart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        var registries = level.registryAccess();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        int slot = chamber.firstUpgrade();
        ItemStack ward = new ItemStack(PartItems.WARD_UPGRADE.get()), none = ItemStack.EMPTY;
        // In at the start, in at the end, whether the note is missing as in older worlds, and the corruption.
        record Case(ItemStack before, ItemStack after, boolean old, float corruption) {}
        for (Case each : List.of(new Case(none, ward, false, 40), new Case(ward, none, false, 24), new Case(ward, ward, false, 24), new Case(none, none, true, 40), new Case(ward, ward, true, 40))) {
            supply(chamber);
            load(chamber, merge(), A, B);
            Corruption.set(level, chamber.getBlockPos(), 0);
            chamber.items.setStackInSlot(slot, each.before.copy());
            helper.assertTrue(Math.abs(chamber.corruption() - (each.before.isEmpty() ? 40 : 24)) < 0.01, "foreseen before the start: " + chamber.corruption());
            helper.assertTrue(chamber.start(null), "does not start: " + chamber.status());
            chamber.items.setStackInSlot(slot, each.after.copy());
            for (int i = 0; i < 100; i++) chamber.work(level, LUCKY);
            CompoundTag saved = chamber.saveWithFullMetadata(registries);
            if (each.old) saved.getCompound("Job").remove("Corruption");
            chamber.loadWithComponents(saved, registries);
            helper.assertTrue(Math.abs(chamber.corruption() - each.corruption) < 0.01, "foreseen " + chamber.corruption() + " for " + each);
            finish(chamber, level, rolls(0, 0));
            helper.assertTrue(Math.abs(Corruption.get(level, chamber.getBlockPos()) - each.corruption) < 0.01, "corruption " + Corruption.get(level, chamber.getBlockPos()) + " for " + each);
        }
        // With the settings of the world.
        Preset before = AetherConfig.PRESET.get();
        boolean on = AetherConfig.CORRUPTION.get();
        try {
            for (Preset preset : Preset.values()) {
                if (preset == Preset.CUSTOM) continue;
                AetherConfig.PRESET.set(preset);
                chamber.items.setStackInSlot(slot, none);
                supply(chamber);
                load(chamber, merge(), A, B);
                Corruption.set(level, chamber.getBlockPos(), 0);
                double said = shown(helper, chamber, player);
                helper.assertTrue(chamber.start(null), "does not start: " + chamber.status());
                helper.assertTrue(Math.abs(shown(helper, chamber, player) - said) < 0.01, "the screen changes its mind");
                while (chamber.running()) {
                    // Hard settings take more aether than fits in.
                    chamber.energy.set(ENERGY);
                    helper.assertTrue(chamber.work(level, rolls(0, 0)), "stops: " + chamber.status());
                }
                helper.assertTrue(Math.abs(Corruption.get(level, chamber.getBlockPos()) - said) < 0.06, preset + ": " + Corruption.get(level, chamber.getBlockPos()) + ", not " + said);
            }
            AetherConfig.CORRUPTION.set(false);
            helper.assertValueEqual(shown(helper, chamber, player), 0.0, "shown without corruption");
        } finally {
            AetherConfig.CORRUPTION.set(on);
            AetherConfig.PRESET.set(before);
        }
        Corruption.set(level, chamber.getBlockPos(), 0);
        empty(chamber);
        helper.succeed();
    }

    /** What the screen would say, which only knows the numbers of its menu. */
    private static double shown(GameTestHelper helper, NodeChamberBlockEntity chamber, Player player) {
        return new NodeChamberMenu(1, player.getInventory(), chamber).corruption();
    }

    // ---- Interrupted ----

    @GameTest(batch = "chambers", template = "arena_large", timeoutTicks = 200)
    public static void workWaitsAndGoesOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        BlockPos wall = PATTERN.positions(POS, Direction.NORTH, 0, 'G').getFirst();
        load(chamber, merge(), A, B);
        chamber.start(null);
        for (int i = 0; i < 100; i++) chamber.work(level, LUCKY);
        FluidStack coolant = chamber.stillwater.getFluid().copy();
        int power = chamber.energy.stored();
        chamber.stillwater.setFluid(FluidStack.EMPTY);
        // The coolant for the next ticks is less than 1 mB in some of them, but never for long.
        int more = 0;
        while (chamber.work(level, LUCKY)) more++;
        helper.assertTrue(more <= 1 && chamber.status() == Status.NO_STILLWATER, "goes on without stillwater: " + more);
        chamber.stillwater.setFluid(coolant);
        chamber.energy.set(1_999);
        helper.assertTrue(!chamber.work(level, LUCKY) && chamber.status() == Status.NO_AETHER && chamber.energy.stored() == 1_999, "goes on without aether");
        chamber.energy.set(power - more * 2_000);
        int tick = chamber.tick();
        // Now over real ticks: with a hole in the wall, the block entity itself must leave the work alone.
        helper.setBlock(wall, Blocks.AIR);
        chamber.check();
        helper.assertTrue(!chamber.formed() && chamber.status() == Status.NOT_FORMED && chamber.running() && chamber.isLocked(FIRST) && chamber.isLocked(SECOND), "with a hole in the wall");
        helper.startSequence().thenExecuteAfter(20, () -> {
            helper.assertTrue(chamber.tick() == tick && A.equals(chamber.node(FIRST)) && B.equals(chamber.node(SECOND)), "works with a hole in the wall");
            helper.setBlock(wall, ChamberContent.WINDOW.get());
            chamber.check();
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(chamber.tick() > tick, "does not go on by itself");
            finish(chamber, level, LUCKY);
            helper.assertValueEqual(chamber.node(RESULT), merge().result(A, B), "result after the pauses");
            helper.assertTrue(ENERGY - chamber.energy.stored() == 1_200_000 && STILLWATER - chamber.stillwater.getFluidAmount() == 1_500, "sums after the pauses: " + chamber.energy.stored() + ", " + chamber.stillwater.getFluidAmount());
            empty(chamber);
        }).thenSucceed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void brokenChambersGiveTheNodesBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        // Given up first: both nodes stay, the plates do not.
        load(chamber, merge(), A, B);
        chamber.start(null);
        for (int i = 0; i < 599; i++) chamber.work(level, LUCKY);
        chamber.stop();
        helper.assertTrue(!chamber.running() && A.equals(chamber.node(FIRST)) && B.equals(chamber.node(SECOND)) && noReagents(chamber) && chamber.items.getStackInSlot(RESULT).isEmpty() && !chamber.isLocked(FIRST), "after giving up");

        // Then the controller breaks, one tick before the end.
        supply(chamber);
        load(chamber, merge(), A, B);
        chamber.start(null);
        for (int i = 0; i < 599; i++) chamber.work(level, LUCKY);
        helper.assertTrue(chamber.running(), "ends too early");
        chamber.tanks().forEach(tank -> tank.setFluid(FluidStack.EMPTY));
        helper.killAllEntities();
        helper.setBlock(POS, Blocks.AIR);
        List<ItemStack> dropped = dropped(helper);
        helper.assertTrue(dropped.size() == 2 && dropped.stream().anyMatch(s -> ItemStack.matches(s, NodeJarItem.filled(A))) && dropped.stream().anyMatch(s -> ItemStack.matches(s, NodeJarItem.filled(B))), "dropped " + dropped);
        helper.killAllEntities();

        // Commands clear a chamber before they replace it. Then nothing may drop.
        NodeChamberBlockEntity cleared = chamber(helper);
        load(cleared, merge(), A, B);
        cleared.start(null);
        cleared.clearContent();
        helper.assertFalse(cleared.running(), "works on nothing");
        helper.setBlock(POS, Blocks.AIR);
        helper.assertTrue(dropped(helper).isEmpty(), "a cleared chamber drops " + dropped(helper));
        helper.succeed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void chamberWorkIsSaved(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        var registries = level.registryAccess();
        load(chamber, merge(), A, B);
        chamber.start(null);
        for (int i = 0; i < 333; i++) chamber.work(level, LUCKY);
        CompoundTag saved = chamber.saveWithFullMetadata(registries);
        finish(chamber, level, LUCKY);
        chamber.loadWithComponents(saved, registries);
        helper.assertTrue(chamber.formed() && chamber.running() && chamber.tick() == 333 && chamber.cost().risk() == 8 && chamber.isLocked(SECOND) && A.equals(chamber.node(FIRST)), "the work was forgotten");
        helper.assertValueEqual(finish(chamber, level, rolls(0.0799, 0)), 267, "ticks after loading");
        helper.assertTrue(chamber.energy.stored() == ENERGY - 1_200_000 && chamber.stillwater.getFluidAmount() == STILLWATER - 1_500 && chamber.liquidAether.getFluidAmount() == LIQUID_AETHER - 4_000, "sums after loading");
        helper.assertValueEqual(chamber.node(RESULT), merge().result(A, B).asDegraded(), "result after loading");

        // Work of a kind that this version does not know leaves the nodes alone.
        CompoundTag strange = saved.copy();
        strange.getCompound("Job").getCompound("Order").putString("Operation", "fold");
        chamber.loadWithComponents(strange, registries);
        helper.assertTrue(!chamber.running() && A.equals(chamber.node(FIRST)) && B.equals(chamber.node(SECOND)), "unknown work");

        // A command swaps a jar that is being worked on.
        chamber.loadWithComponents(saved, registries);
        chamber.items.setStackInSlot(SECOND, ItemStack.EMPTY);
        helper.assertTrue(!chamber.work(level, LUCKY) && !chamber.running() && A.equals(chamber.node(FIRST)) && chamber.items.getStackInSlot(RESULT).isEmpty(), "merged with nothing");

        // What clients hear.
        chamber.loadWithComponents(saved, registries);
        CompoundTag sent = chamber.getUpdateTag(registries);
        helper.assertFalse(sent.contains("Items") || sent.contains("Energy"), "clients hear too much");
        NodeChamberBlockEntity seen = new NodeChamberBlockEntity(chamber.getBlockPos(), chamber.getBlockState());
        seen.loadWithComponents(sent, registries);
        helper.assertTrue(seen.formed() && A.equals(seen.look().first()) && B.equals(seen.look().second()) && seen.look().operation() == Operation.MERGE, "clients see " + seen.look());
        chamber.clearContent();
        seen.loadWithComponents(chamber.getUpdateTag(registries), registries);
        helper.assertTrue(seen.look().first() == null && seen.look().operation() == null, "clients still see " + seen.look());
        helper.succeed();
    }

    // ---- Ports and the screen ----

    @GameTest(batch = "chambers", template = "arena_large")
    public static void portsCannotTakeJarsDuringWork(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        BlockPos at = PATTERN.positions(POS, Direction.NORTH, 0, 'C').getFirst();
        helper.setBlock(at, ChamberContent.PORT.get());
        // The controller and the port take a moment to find each other.
        helper.startSequence().thenExecuteAfter(5, () -> {
            PortBlockEntity port = helper.getBlockEntity(at);
            var items = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), Direction.UP);
            helper.assertTrue(items != null && port.controller() == chamber, "the port does not belong to the chamber");
            chamber.setOrder(merge());

            // One jar goes to each slot, in order, and each reagent to only one slot.
            helper.assertTrue(ItemHandlerHelper.insertItem(items, NodeJarItem.filled(A), false).isEmpty() && ItemHandlerHelper.insertItem(items, NodeJarItem.filled(B), false).isEmpty(), "takes no jars");
            helper.assertFalse(ItemHandlerHelper.insertItem(items, NodeJarItem.filled(A), true).isEmpty(), "takes a third jar");
            helper.assertTrue(A.equals(chamber.node(FIRST)) && B.equals(chamber.node(SECOND)), "jars in the wrong slots");
            helper.assertFalse(ItemHandlerHelper.insertItem(items, new ItemStack(NodeFeatureContent.JAR.get()), true).isEmpty(), "takes an empty jar");
            helper.assertFalse(ItemHandlerHelper.insertItem(items, new ItemStack(Items.DIRT), true).isEmpty(), "takes dirt");
            ItemHandlerHelper.insertItem(items, new ItemStack(plate(), 64), false);
            helper.assertValueEqual(ItemHandlerHelper.insertItem(items, new ItemStack(plate(), 64), false).getCount(), 64, "plates in a second slot");
            helper.assertTrue(ItemHandlerHelper.insertItem(items, new ItemStack(Order.mote(Essence.TERRA)), false).isEmpty(), "no room for another reagent");

            for (boolean working : new boolean[]{false, true}) {
                if (working) helper.assertTrue(chamber.start(null), "does not start: " + chamber.status());
                for (PortMode mode : chamber.portModes()) for (int i = 0; i < OWN_SLOTS; i++)
                    helper.assertTrue(chamber.items(mode, null).extractItem(i, 64, false).isEmpty(), "slot " + i + " can be emptied, working: " + working);
            }
            finish(chamber, level, LUCKY);
            helper.assertTrue(chamber.items(INPUT, null).extractItem(RESULT, 1, true).isEmpty(), "results from a port for input");
            helper.assertFalse(chamber.items(RESULTS, null).insertItem(FIRST, NodeJarItem.filled(A), true).isEmpty(), "jars into a port for results");
            helper.assertTrue(chamber.items(RESULTS, null).extractItem(SECOND, 1, false).is(NodeFeatureContent.JAR.get()), "no empty jar");
            helper.assertTrue(merge().result(A, B).equals(NodeJarItem.contents(items.extractItem(RESULT, 1, false))), "no result");

            // Fluids and aether only go in.
            var fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at), Direction.UP);
            chamber.tanks().forEach(tank -> tank.setFluid(FluidStack.EMPTY));
            for (FluidStack fluid : List.of(ModFluids.LIQUID_AETHER.stack(100), ModFluids.of(AetherMaterial.STILLWATER).stack(100), ModFluids.of(AetherMaterial.RADIANCE).stack(100)))
                helper.assertValueEqual(fluids.fill(fluid, FluidAction.EXECUTE), 100, "filled with " + fluid);
            helper.assertTrue(fluids.fill(ModFluids.SLUDGE.stack(100), FluidAction.EXECUTE) == 0 && fluids.drain(100, FluidAction.EXECUTE).isEmpty(), "other fluids, or out again");
            var energy = level.getCapability(CoreEnergy.BLOCK, helper.absolutePos(at), Direction.UP);
            chamber.energy.set(0);
            helper.assertTrue(energy.insert(500, false) == 500 && energy.extract(500, false) == 0, "aether through a port");
            helper.assertTrue(chamber.fluids(PortMode.ALL, null).getTanks() == 3, "tanks");
            empty(chamber);
        }).thenSucceed();
    }

    @GameTest(batch = "chambers", template = "arena_large")
    public static void chamberScreenShowsAndLocks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeChamberBlockEntity chamber = chamber(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        NodeChamberMenu menu = new NodeChamberMenu(1, player.getInventory(), chamber);
        for (Order order : Order.all()) {
            menu.clickMenuButton(player, NodeChamberMenu.OPERATIONS + order.operation().ordinal());
            menu.clickMenuButton(player, NodeChamberMenu.TYPES + order.type().ordinal());
            menu.clickMenuButton(player, NodeChamberMenu.ESSENCES + order.essence().ordinal());
            helper.assertTrue(chamber.order().equals(order) && menu.order().equals(order), "buttons chose " + menu.order() + ", not " + order);
        }
        helper.assertFalse(menu.clickMenuButton(player, 9) || menu.clickMenuButton(player, 99) || menu.clickMenuButton(player, -1) || menu.clickMenuButton(player, NodeChamberMenu.START), "buttons that do nothing");
        helper.assertTrue(menu.energy() == ENERGY && menu.fluid(0).getAmount() == LIQUID_AETHER && menu.fluid(2).getAmount() == RADIANCE, "numbers above 16 bits");

        // Shift-clicks put jars, plates, upgrades and shards where they belong.
        menu.clickMenuButton(player, NodeChamberMenu.OPERATIONS);
        ItemStack[] held = {NodeJarItem.filled(A), NodeJarItem.filled(B), new ItemStack(plate(), 64), new ItemStack(ModItems.SPEED_UPGRADE.get()), new ItemStack(ModItems.essenceShard(Essence.LUMEN))};
        for (int i = 0; i < held.length; i++) player.getInventory().setItem(9 + i, held[i]);
        int first = chamber.essenceSlot() + 1;
        for (int i = 0; i < held.length; i++) menu.quickMoveStack(player, first + i);
        helper.assertTrue(A.equals(chamber.node(FIRST)) && B.equals(chamber.node(SECOND)) && chamber.items.getStackInSlot(REAGENTS).getCount() == 64
                && chamber.items.getStackInSlot(chamber.firstUpgrade()).getCount() == 1 && chamber.items.getStackInSlot(chamber.essenceSlot()).getCount() == 1, "shift-click");
        helper.assertTrue(merge().result(A, B).equals(menu.preview()) && menu.cost().risk() == 3 && menu.cost().time() == 400 && menu.status() == Status.READY, "the screen foresees " + menu.preview() + ", " + menu.cost());

        helper.assertTrue(menu.clickMenuButton(player, NodeChamberMenu.START) && menu.running(), "the button does not start it");
        chamber.work(level, LUCKY);
        menu.clickMenuButton(player, NodeChamberMenu.OPERATIONS + 1);
        helper.assertValueEqual(menu.order(), merge(), "the order changed during work");
        // Every way to take a stack out of a slot.
        for (int slot : new int[]{FIRST, SECOND}) {
            NodeContents before = chamber.node(slot);
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
            menu.clicked(slot, 3, ClickType.SWAP, player);
            menu.clicked(slot, 1, ClickType.THROW, player);
            menu.setCarried(NodeJarItem.filled(A));
            menu.clicked(slot, 0, ClickType.PICKUP, player);
            helper.assertTrue(before.equals(chamber.node(slot)) && A.equals(NodeJarItem.contents(menu.getCarried())), "a jar was taken during work");
            menu.setCarried(ItemStack.EMPTY);
        }
        helper.assertTrue(menu.progress() > 0 && menu.ticksLeft() == 399, "progress");
        finish(chamber, level, LUCKY);

        // A full inventory leaves the result where it is.
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        menu.quickMoveStack(player, RESULT);
        helper.assertValueEqual(chamber.node(RESULT), merge().result(A, B), "the result with a full inventory");
        player.getInventory().setItem(20, ItemStack.EMPTY);
        menu.quickMoveStack(player, RESULT);
        helper.assertTrue(chamber.items.getStackInSlot(RESULT).isEmpty() && merge().result(A, B).equals(NodeJarItem.contents(player.getInventory().getItem(20))), "the result was not taken");
        menu.clickMenuButton(player, NodeChamberMenu.EMPTY + 1);
        helper.assertTrue(chamber.stillwater.isEmpty() && !chamber.liquidAether.isEmpty(), "button for the wrong tank");
        empty(chamber);
        helper.succeed();
    }

    /** As GameTestHelper.makeMockServerPlayerInLevel, but other mods may send this player their packets. */
    private static ServerPlayer join(ServerLevel level) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "chamber-tester"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    /** Whoever started a merge gets the advancement when it goes well, and only then. */
    @GameTest(batch = "chambers", template = "arena_large")
    public static void safeHandsAreRewarded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var advancement = level.getServer().getAdvancements().get(Aetherworks.id("progress/" + ChamberContent.SAFE_HANDS));
        helper.assertTrue(advancement != null && advancement.value().criteria().keySet().equals(Set.of(ChamberContent.SAFE_HANDS)), "no such advancement");
        NodeChamberBlockEntity chamber = chamber(helper);
        ServerPlayer player = join(level);
        try {
            for (int round = 0; round < 3; round++) {
                supply(chamber);
                load(chamber, round == 1 ? new Order(Operation.GROW, NodeType.STABLE, Essence.EMBER) : merge(), A, B);
                if (round == 1) chamber.items.setStackInSlot(SECOND, ItemStack.EMPTY);
                helper.assertTrue(chamber.start(player), "does not start: " + chamber.status());
                finish(chamber, level, round == 0 ? rolls(0, 0) : LUCKY);
                helper.assertValueEqual(player.getAdvancements().getOrStartProgress(advancement).isDone(), round == 2, "earned in round " + round);
            }
        } finally {
            level.getServer().getPlayerList().remove(player);
        }
        empty(chamber);
        helper.succeed();
    }

    private ChamberTests() {}
}
