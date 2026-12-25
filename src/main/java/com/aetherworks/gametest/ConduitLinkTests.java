package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Conduits that meet through {@link ConduitLinks}, with a made-up portal mod in place of a real one. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ConduitLinkTests {
    /** Above the roof of the Nether, where there is only air. Also free in the test world. */
    private static final int HIGH = 200;

    /** Time for tests that load the Nether. The test server runs its ticks as fast as it can, while chunks take real time. */
    private static final int FAR = 40_000;
    private static final TicketType<ChunkPos> LOADED = TicketType.create("aetherworks_test", java.util.Comparator.comparingLong(ChunkPos::toLong));

    /** One corner of a level to build in, with the test's own x, y and z. */
    private record Site(ServerLevel level, BlockPos origin) {
        BlockPos pos(int x, int y, int z) {
            return origin.offset(x, y, z);
        }

        <T> T set(BlockPos pos, BlockState state) {
            level.setBlockAndUpdate(pos, state);
            return at(pos);
        }

        PipeBlockEntity conduit(BlockPos pos, PipeKind... kinds) {
            return conduit(pos, ConduitTier.BASIC, kinds);
        }

        PipeBlockEntity conduit(BlockPos pos, ConduitTier tier, PipeKind... kinds) {
            PipeBlockEntity bundle = set(pos, ModBlocks.conduit(kinds[0], tier).defaultBlockState());
            for (int i = 1; i < kinds.length; i++) bundle.add(kinds[i], kinds[i].hasTiers() ? tier : ConduitTier.BASIC);
            return bundle;
        }

        ChestBlockEntity chest(BlockPos pos) {
            return set(pos, Blocks.CHEST.defaultBlockState());
        }

        TankBlockEntity tank(BlockPos pos) {
            return set(pos, ModBlocks.TANK.get().defaultBlockState());
        }

        /** Takes aether from every side but the given one. */
        MachineBlockEntity battery(BlockPos pos, Direction front) {
            return set(pos, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, front));
        }

        void lever(BlockPos pos, boolean on) {
            set(pos, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, on));
        }

        /** The block entity there. */
        @SuppressWarnings("unchecked")
        <T> T at(BlockPos pos) {
            return (T) level.getBlockEntity(pos);
        }

        boolean lit(BlockPos pos) {
            return level.getBlockState(pos).getValue(RedstoneLampBlock.LIT);
        }

        boolean ready(BlockPos pos) {
            return PipeNetworks.isReady(level, pos);
        }
    }

    /** The made-up portal mod. It cleans up after the test, however that ends. */
    private static final class Portals implements ConduitLinks.Resolver, GameTestListener {
        private final ResourceLocation id;
        private final Map<Place, Place> pairs = new HashMap<>();
        private final Set<Place> closed = new HashSet<>();
        private final List<Site> forced = new ArrayList<>();
        private final List<Runnable> last = new ArrayList<>();

        Portals(GameTestHelper helper) {
            id = Aetherworks.id("test_" + helper.testInfo.getTestName().toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "_"));
            ConduitLinks.register(id, this);
            helper.testInfo.addListener(this);
        }

        @Nullable
        @Override
        public Link resolve(ServerLevel level, BlockPos pos, Direction side) {
            Place far = pairs.get(new Place(level, pos, side));
            return far == null ? null : closed.contains(far) ? Link.UNAVAILABLE : new Link(far);
        }

        /** Links a side of one block to a side of another, with a frame block at each. */
        void join(Site a, BlockPos pos, Direction side, Site b, BlockPos far, Direction face) {
            a.set(pos.relative(side), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            b.set(far.relative(face), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            Place one = new Place(a.level, pos, side), two = new Place(b.level, far, face);
            pairs.put(one, two);
            pairs.put(two, one);
            changed(one, two);
        }

        void cut(Site site, BlockPos pos, Direction side) {
            Place one = new Place(site.level, pos, side), two = pairs.remove(one);
            pairs.remove(two);
            changed(one, two);
        }

        void available(Site site, BlockPos pos, Direction side, boolean open) {
            Place one = new Place(site.level, pos, side), two = pairs.get(one);
            if (open) closed.removeAll(List.of(one, two));
            else closed.addAll(List.of(one, two));
            changed(one, two);
        }

        private static void changed(Place... places) {
            for (Place place : places) ConduitLinks.changed(place.level(), place.pos());
        }

        /** Part of the Nether, kept loaded until the test ends. Tests must not share one, so each has its own number. */
        Site nether(GameTestHelper helper, int number) {
            ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
            Site site = new Site(nether, new BlockPos(helper.absolutePos(BlockPos.ZERO).getX() + 512 * number, HIGH, 8));
            force(site, true);
            forced.add(site);
            return site;
        }

        void force(Site site, boolean on) {
            // Two chunks wide, because a test may start near the edge of one.
            for (int x = 0; x <= 15; x += 15) for (int z = 0; z <= 15; z += 15) {
                ChunkPos chunk = new ChunkPos(site.pos(x, 0, z));
                site.level.setChunkForced(chunk.x, chunk.z, on);
            }
        }

        private void end() {
            ConduitLinks.unregister(id);
            pairs.forEach((one, two) -> changed(one, two));
            last.forEach(Runnable::run);
            for (Site site : forced) force(site, false);
        }

        @Override public void testStructureLoaded(GameTestInfo info) {}
        @Override public void testPassed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { end(); }
        @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
    }

    private static Site here(GameTestHelper helper) {
        return new Site(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
    }

    private static void ticking(GameTestHelper helper, Site site) {
        helper.assertTrue(site.level.isPositionEntityTicking(site.pos(0, 0, 0)) && site.level.isPositionEntityTicking(site.pos(8, 0, 8)), "the far chunks do not tick yet");
    }

    private static int count(Item item, Container... chests) {
        int total = 0;
        for (Container chest : chests) total += chest.countItem(item);
        return total;
    }

    // ---- In one level ----

    /** Two spots in one level: a chest here, a chest there, and conduits that each touch a frame. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void linkJoinsConduitsInOneLevel(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos near = site.pos(2, 2, 1), far = site.pos(5, 2, 7);
        ChestBlockEntity from = site.chest(near.west()), to = site.chest(far.east());
        from.setItem(0, new ItemStack(Items.DIAMOND, 40));
        PipeBlockEntity start = site.conduit(near, PipeKind.ITEM), end = site.conduit(far, PipeKind.ITEM);
        start.first().setMode(Direction.WEST, Mode.EXTRACT);
        helper.assertFalse(start.first().connected(Direction.EAST), "an arm to nowhere");
        portals.join(site, near, Direction.EAST, site, far, Direction.WEST);
        helper.assertTrue(start.first().connected(Direction.EAST) && end.first().connected(Direction.WEST), "no arm to a frame");
        helper.assertTrue(PipeNetworks.get(start.first()) == PipeNetworks.get(end.first()), "two networks instead of one");
        helper.onEachTick(() -> helper.assertValueEqual(count(Items.DIAMOND, from, to), 40, "all diamonds"));
        helper.startSequence().thenIdle(80).thenExecute(() -> helper.assertValueEqual(count(Items.DIAMOND, to), 40, "diamonds delivered")).thenSucceed();
    }

    /** A chest, tank, battery or machine at the far end works like one next to the conduit, in both directions. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void linkLeadsToOtherBlocks(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos items = site.pos(1, 2, 1), farChest = site.pos(6, 2, 1), power = site.pos(1, 2, 4), farBattery = site.pos(6, 2, 4), fluid = site.pos(1, 2, 7), farTank = site.pos(6, 2, 7);
        PipeBlockEntity item = site.conduit(items, PipeKind.ITEM), energy = site.conduit(power, PipeKind.POWER), water = site.conduit(fluid, PipeKind.FLUID);
        // Before the far blocks are there, so that they have to be noticed later.
        portals.join(site, items, Direction.EAST, site, farChest, Direction.UP);
        portals.join(site, power, Direction.EAST, site, farBattery, Direction.WEST);
        portals.join(site, fluid, Direction.EAST, site, farTank, Direction.WEST);
        helper.assertTrue(item.first().connected(Direction.EAST) && energy.first().connected(Direction.EAST) && water.first().connected(Direction.EAST), "no arm to a frame");
        helper.assertValueEqual(energy.energyView(null).receiveEnergy(500, false), 0, "aether into nothing");
        ChestBlockEntity chest = site.chest(farChest), home = site.chest(items.west());
        MachineBlockEntity battery = site.battery(farBattery, Direction.EAST);
        TankBlockEntity tank = site.tank(farTank);
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            helper.assertValueEqual(energy.energyView(null).receiveEnergy(500, false), 500, "aether accepted");
            helper.assertValueEqual(battery.energy.stored(), 500, "aether delivered");
            helper.assertValueEqual(water.fluidView(null).fill(new FluidStack(Fluids.WATER, 700), FluidAction.EXECUTE), 700, "water accepted");
            helper.assertValueEqual(tank.tank.getFluidAmount(), 700, "water delivered");
            chest.setItem(3, new ItemStack(Items.EMERALD, 24));
            item.first().setMode(Direction.EAST, Mode.EXTRACT);
        }).thenIdle(60).thenExecute(() -> {
            helper.assertValueEqual(count(Items.EMERALD, home), 24, "emeralds taken from the far chest");
            helper.assertTrue(chest.isEmpty(), "emeralds were copied");
            // What comes from the far chest must not go back into it.
            helper.assertValueEqual(item.itemView(Direction.WEST).insertItem(0, new ItemStack(Items.EMERALD), true).getCount(), 1, "emeralds refused");
        }).thenSucceed();
    }

    /** East leads to up, and the two ends have different colours on their other sides. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void rotatedLinkKeepsSidesApart(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos near = site.pos(2, 2, 1), far = site.pos(5, 2, 6);
        PipeBlockEntity start = site.conduit(near, PipeKind.ITEM, PipeKind.REDSTONE), end = site.conduit(far, PipeKind.ITEM, PipeKind.REDSTONE);
        portals.join(site, near, Direction.EAST, site, far, Direction.UP);
        ChestBlockEntity from = site.chest(near.west()), to = site.chest(far.north());
        // Where the link would lead without its rotation.
        ChestBlockEntity wrong = site.chest(far.west().west());
        from.setItem(0, new ItemStack(Items.GOLD_INGOT, 10));
        start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
        start.conduit(PipeKind.REDSTONE).setMode(Direction.SOUTH, Mode.EXTRACT);
        site.lever(near.south(), true);
        site.set(far.south(), Blocks.REDSTONE_LAMP.defaultBlockState());
        helper.startSequence().thenIdle(50).thenExecute(() -> {
            helper.assertValueEqual(count(Items.GOLD_INGOT, to), 10, "gold delivered");
            helper.assertTrue(wrong.isEmpty() && from.isEmpty(), "gold in the wrong place");
            helper.assertTrue(site.lit(far.south()), "no signal through a rotated link");
            // Switching the far side off cuts the item route only.
            end.conduit(PipeKind.ITEM).setMode(Direction.UP, Mode.OFF);
            helper.assertFalse(end.conduit(PipeKind.ITEM).connected(Direction.UP), "an arm on a side that is off");
            helper.assertTrue(PipeNetworks.get(start.conduit(PipeKind.ITEM)) != PipeNetworks.get(end.conduit(PipeKind.ITEM)), "still one network");
            helper.assertTrue(PipeNetworks.get(start.conduit(PipeKind.REDSTONE)) == PipeNetworks.get(end.conduit(PipeKind.REDSTONE)), "the redstone network was cut too");
        }).thenSucceed();
    }

    /** Two conduits side by side on each end form a ring. Nothing may be counted, or limited, twice. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void parallelLanesAreOneNetwork(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        PipeBlockEntity[] near = new PipeBlockEntity[2], far = new PipeBlockEntity[2];
        for (int i = 0; i < 2; i++) {
            near[i] = site.conduit(site.pos(2, 2, 3 + i), PipeKind.POWER, PipeKind.FLUID);
            far[i] = site.conduit(site.pos(5, 2, 3 + i), PipeKind.POWER, PipeKind.FLUID);
        }
        for (int i = 0; i < 2; i++) portals.join(site, near[i].getBlockPos(), Direction.EAST, site, far[i].getBlockPos(), Direction.WEST);
        // Each touches both far conduits, or stands behind one of them.
        TankBlockEntity tank = site.tank(site.pos(6, 2, 3));
        MachineBlockEntity battery = site.battery(site.pos(6, 2, 4), Direction.EAST);
        helper.assertTrue(PipeNetworks.get(near[0].conduit(PipeKind.POWER)) == PipeNetworks.get(far[1].conduit(PipeKind.POWER)), "two networks instead of one");
        FluidStack much = new FluidStack(Fluids.WATER, TankBlockEntity.CAPACITY * 3);
        helper.assertValueEqual(near[0].fluidView(null).fill(much, FluidAction.SIMULATE), TankBlockEntity.CAPACITY, "water promised");
        helper.assertValueEqual(near[0].fluidView(null).fill(much, FluidAction.EXECUTE), TankBlockEntity.CAPACITY, "water accepted");
        int first = near[0].energyView(null).receiveEnergy(5000, false), second = near[1].energyView(null).receiveEnergy(5000, false), third = far[0].energyView(null).receiveEnergy(5000, false);
        helper.assertTrue(first == 5000 && second == PipeNetworks.CONDUIT_LIMIT - 5000 && third == 0, "moved " + first + ", " + second + " and " + third);
        helper.assertValueEqual(battery.energy.stored(), PipeNetworks.CONDUIT_LIMIT, "aether delivered");
        // One lane is enough.
        portals.cut(site, near[0].getBlockPos(), Direction.EAST);
        helper.assertTrue(PipeNetworks.get(near[0].conduit(PipeKind.POWER)) == PipeNetworks.get(far[0].conduit(PipeKind.POWER)), "cut in two although a lane is left");
        portals.cut(site, near[1].getBlockPos(), Direction.EAST);
        helper.assertTrue(PipeNetworks.get(near[0].conduit(PipeKind.POWER)) != PipeNetworks.get(far[0].conduit(PipeKind.POWER)), "joined without a lane");
        helper.runAfterDelay(1, () -> {
            helper.assertValueEqual(near[0].energyView(null).receiveEnergy(100, false), 0, "aether over a link that is gone");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void coloursAndPrioritiesCrossALink(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos near = site.pos(2, 2, 2), far = site.pos(5, 2, 6);
        PipeBlockEntity start = site.conduit(near, PipeKind.ITEM, PipeKind.POWER), end = site.conduit(far, PipeKind.ITEM, PipeKind.POWER);
        ChestBlockEntity redFrom = site.chest(near.west()), blueFrom = site.chest(near.north()), low = site.chest(near.south());
        ChestBlockEntity red = site.chest(far.east()), blue = site.chest(far.south());
        MachineBlockEntity plain = site.battery(near.above(), Direction.EAST), important = site.battery(far.above(), Direction.EAST);
        portals.join(site, near, Direction.EAST, site, far, Direction.WEST);
        Conduit from = start.conduit(PipeKind.ITEM), to = end.conduit(PipeKind.ITEM);
        from.change(Direction.WEST, s -> { s.mode = Mode.EXTRACT; s.channel = 14; });
        from.change(Direction.NORTH, s -> { s.mode = Mode.EXTRACT; s.channel = 11; });
        // Also red, and nearer, but less important than the far chest.
        from.change(Direction.SOUTH, s -> s.channel = 14);
        to.change(Direction.EAST, s -> { s.channel = 14; s.priority = 5; });
        to.change(Direction.SOUTH, s -> s.channel = 11);
        redFrom.setItem(0, new ItemStack(Items.APPLE, 16));
        blueFrom.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 16));
        end.conduit(PipeKind.POWER).change(Direction.UP, s -> s.priority = 5);
        important.energy.set(important.energy.capacity - 600);
        helper.assertValueEqual(start.energyView(null).receiveEnergy(1000, false), 1000, "aether moved");
        helper.assertTrue(important.energy.stored() == important.energy.capacity && plain.energy.stored() == 400, "the far priority was ignored");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(count(Items.APPLE, red) == 16 && low.isEmpty(), "apples went elsewhere");
            helper.assertValueEqual(count(Items.LAPIS_LAZULI, blue), 16, "lapis on the blue route");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void linkRemovedWhileInUse(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos near = site.pos(2, 2, 2), far = site.pos(5, 2, 6);
        PipeBlockEntity start = site.conduit(near, PipeKind.ITEM, PipeKind.REDSTONE), end = site.conduit(far, PipeKind.ITEM, PipeKind.REDSTONE);
        ChestBlockEntity from = site.chest(near.west()), to = site.chest(far.east());
        for (int i = 0; i < 10; i++) from.setItem(i, new ItemStack(Items.COAL, 64));
        start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
        start.conduit(PipeKind.REDSTONE).setMode(Direction.SOUTH, Mode.EXTRACT);
        site.lever(near.south(), true);
        BlockPos lamp = far.south();
        site.set(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        portals.join(site, near, Direction.EAST, site, far, Direction.WEST);
        helper.onEachTick(() -> helper.assertValueEqual(count(Items.COAL, from, to), 640, "all coal"));
        int[] moved = new int[1];
        helper.startSequence().thenIdle(35).thenExecute(() -> {
            helper.assertTrue(site.lit(lamp), "no signal through the link");
            moved[0] = count(Items.COAL, to);
            helper.assertTrue(moved[0] > 0, "nothing moved before the cut");
            portals.cut(site, near, Direction.EAST);
            helper.assertFalse(start.first().connected(Direction.EAST) || end.first().connected(Direction.WEST), "an arm to a link that is gone");
        }).thenIdle(25).thenExecute(() -> {
            helper.assertValueEqual(count(Items.COAL, to), moved[0], "coal after the cut");
            helper.assertFalse(site.lit(lamp), "the signal outlived the link");
            portals.join(site, near, Direction.EAST, site, far, Direction.WEST);
        }).thenIdle(25).thenExecute(() -> {
            moved[0] = count(Items.COAL, to) - moved[0];
            helper.assertTrue(moved[0] > 0 && site.lit(lamp), "nothing moved after joining again");
            moved[0] = count(Items.COAL, to);
            portals.available(site, near, Direction.EAST, false);
        }).thenIdle(25).thenExecute(() -> {
            helper.assertValueEqual(count(Items.COAL, to), moved[0], "coal while the far end was unavailable");
            helper.assertFalse(site.lit(lamp), "a signal from an end that is unavailable");
            helper.assertTrue(start.first().connected(Direction.EAST) && end.first().connected(Direction.WEST), "the arm vanished");
            portals.available(site, near, Direction.EAST, true);
        }).thenIdle(25).thenExecute(() -> helper.assertTrue(count(Items.COAL, to) > moved[0] && site.lit(lamp), "nothing moved once it was available again")).thenSucceed();
    }

    /** Two redstone lanes, a lamp and a lever at each end. A joined network must not keep itself on. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void redstoneThroughALinkSwitchesOff(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos nearLever = site.pos(1, 2, 3), farLever = site.pos(6, 2, 4), nearLamp = site.pos(2, 2, 5), farLamp = site.pos(5, 2, 2);
        for (int i = 0; i < 2; i++) {
            BlockPos near = site.pos(2, 2, 3 + i), far = site.pos(5, 2, 3 + i);
            PipeBlockEntity a = site.conduit(near, PipeKind.REDSTONE), b = site.conduit(far, PipeKind.REDSTONE);
            if (i == 0) a.first().setMode(Direction.WEST, Mode.EXTRACT);
            else b.first().setMode(Direction.EAST, Mode.EXTRACT);
            portals.join(site, near, Direction.EAST, site, far, Direction.WEST);
        }
        for (BlockPos lamp : List.of(nearLamp, farLamp)) site.set(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
        site.lever(nearLever, true);
        helper.startSequence().thenIdle(12).thenExecute(() -> {
            helper.assertTrue(site.lit(nearLamp) && site.lit(farLamp), "the lamps are off");
            site.set(nearLever, Blocks.AIR.defaultBlockState());
        }).thenIdle(12).thenExecute(() -> {
            helper.assertFalse(site.lit(nearLamp) || site.lit(farLamp), "a lamp stayed on after the lever was removed");
            site.lever(farLever, true);
        }).thenIdle(12).thenExecute(() -> {
            helper.assertTrue(site.lit(nearLamp) && site.lit(farLamp), "no signal in the other direction");
            // Breaking a conduit at one end is noticed at the other.
            site.set(site.pos(5, 2, 4), Blocks.AIR.defaultBlockState());
        }).thenIdle(12).thenExecute(() -> helper.assertFalse(site.lit(nearLamp) || site.lit(farLamp), "a signal from a conduit that is gone")).thenSucceed();
    }

    /** A resolver that gives different answers at the two ends is not trusted. */
    @GameTest(template = "arena")
    public static void linksThatDoNotLeadBackAreIgnored(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos near = site.pos(2, 2, 2), far = site.pos(5, 2, 6);
        PipeBlockEntity start = site.conduit(near, PipeKind.ITEM), end = site.conduit(far, PipeKind.ITEM);
        portals.pairs.put(new Place(site.level, near, Direction.EAST), new Place(site.level, far, Direction.WEST));
        portals.pairs.put(new Place(site.level, far, Direction.WEST), new Place(site.level, near, Direction.UP));
        Portals.changed(new Place(site.level, near, Direction.EAST), new Place(site.level, far, Direction.WEST));
        helper.assertTrue(ConduitLinks.find(site.level, near, Direction.EAST) == null, "the link was used");
        helper.assertTrue(PipeNetworks.get(start.first()) != PipeNetworks.get(end.first()), "joined by half a link");
        // An ordinary neighbour still works there.
        site.chest(near.east());
        helper.assertTrue(start.itemView(null).insertItem(0, new ItemStack(Items.STICK), false).isEmpty(), "the block next to it was ignored");
        helper.succeed();
    }

    /** Upgraded taps reach through links too, and notice a machine that is placed at the far end later. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void upgradedTapsUseLinks(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        BlockPos conduit = site.pos(1, 2, 2), first = site.pos(4, 2, 6), battery = site.pos(7, 2, 2);
        PipeBlockEntity start = site.conduit(conduit, PipeKind.POWER);
        MachineBlockEntity tap = site.set(first, ModBlocks.MACHINES.get(MachineType.NODE_TAP).get().defaultBlockState());
        tap.items.setStackInSlot(tap.type.firstUpgrade(), new ItemStack(ModItems.CONDUIT_UPGRADE.get()));
        portals.join(site, conduit, Direction.EAST, site, first, Direction.WEST);
        portals.join(site, first, Direction.EAST, site, battery, Direction.WEST);
        helper.assertTrue(PipeNetworks.get(start.first()) == PipeNetworks.get(tap), "the tap did not join");
        helper.assertValueEqual(start.energyView(null).receiveEnergy(300, false), 0, "aether into nothing");
        MachineBlockEntity target = site.battery(battery, Direction.EAST);
        helper.assertValueEqual(start.energyView(null).receiveEnergy(300, false), 300, "aether through the tap");
        helper.assertValueEqual(target.energy.stored(), 300, "aether delivered");
        tap.energy.set(700);
        helper.runAfterDelay(10, () -> {
            helper.assertValueEqual(tap.energy.stored(), 0, "aether left in the tap");
            helper.assertValueEqual(target.energy.stored(), 1000, "aether with that of the tap itself");
            helper.succeed();
        });
    }

    // ---- Between levels ----

    /** Every kind goes from the Overworld to the Nether through one frame block, and the whole network has one power limit. */
    @GameTest(template = "arena", timeoutTicks = FAR)
    public static void allKindsReachTheNether(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        Site nether = portals.nether(helper, 1);
        BlockPos near = site.pos(3, 3, 3), far = nether.pos(3, 3, 3);
        helper.startSequence().thenWaitUntil(() -> ticking(helper, nether)).thenExecute(() -> {
            PipeBlockEntity start = site.conduit(near, PipeKind.values()), end = nether.conduit(far, PipeKind.values());
            portals.join(site, near, Direction.EAST, nether, far, Direction.WEST);
            for (PipeKind kind : PipeKind.values()) helper.assertTrue(PipeNetworks.get(start.conduit(kind)) == PipeNetworks.get(end.conduit(kind)), kind + " did not join");
            site.chest(near.west()).setItem(0, new ItemStack(Items.DIAMOND, 16));
            start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
            start.conduit(PipeKind.REDSTONE).setMode(Direction.DOWN, Mode.EXTRACT);
            site.lever(near.below(), true);
            nether.chest(far.east());
            nether.tank(far.north());
            nether.tank(far.south());
            nether.battery(far.above(), Direction.EAST);
            nether.set(far.below(), Blocks.REDSTONE_LAMP.defaultBlockState());
            end.conduit(PipeKind.FLUID).setMode(Direction.NORTH, Mode.OFF);
            end.conduit(PipeKind.AETHER).setMode(Direction.SOUTH, Mode.OFF);
            int first = start.energyView(null).receiveEnergy(6000, false), second = end.energyView(null).receiveEnergy(6000, false);
            helper.assertTrue(first == 6000 && second == PipeNetworks.CONDUIT_LIMIT - 6000, "moved " + first + " and " + second + " in one tick");
            helper.assertValueEqual(nether.<MachineBlockEntity>at(far.above()).energy.stored(), PipeNetworks.CONDUIT_LIMIT, "aether delivered");
            helper.assertValueEqual(start.fluidView(null).fill(new FluidStack(Fluids.WATER, 900), FluidAction.EXECUTE), 900, "water accepted");
            helper.assertValueEqual(start.conduit(PipeKind.AETHER).fluidView(null).fill(ModFluids.LIQUID_AETHER.stack(800), FluidAction.EXECUTE), 800, "Liquid Aether accepted");
            helper.assertValueEqual(nether.<TankBlockEntity>at(far.south()).tank.getFluidAmount(), 900, "water delivered");
            helper.assertValueEqual(nether.<TankBlockEntity>at(far.north()).tank.getFluidAmount(), 800, "Liquid Aether delivered");
        }).thenIdle(40).thenExecute(() -> {
            helper.assertValueEqual(count(Items.DIAMOND, nether.<ChestBlockEntity>at(far.east())), 16, "diamonds delivered");
            helper.assertTrue(site.<ChestBlockEntity>at(near.west()).isEmpty(), "diamonds were copied");
            helper.assertTrue(nether.lit(far.below()), "no signal in the Nether");
            site.set(near.below(), Blocks.AIR.defaultBlockState());
        }).thenIdle(12).thenExecute(() -> {
            helper.assertFalse(nether.lit(far.below()), "the lamp stayed on after the lever was removed");
            // Removing a conduit there is noticed here, and the other way round.
            nether.set(far, Blocks.AIR.defaultBlockState());
            helper.assertValueEqual(site.<PipeBlockEntity>at(near).energyView(null).receiveEnergy(100, false), 0, "aether to a conduit that is gone");
            nether.conduit(far, PipeKind.POWER);
        }).thenIdle(3).thenExecute(() -> helper.assertValueEqual(site.<PipeBlockEntity>at(near).energyView(null).receiveEnergy(100, false), 100, "aether to a new conduit")).thenSucceed();
    }

    /** Everything stands at the same coordinates in both levels, so whatever forgets the level mixes them up. */
    @GameTest(template = "arena", timeoutTicks = FAR)
    public static void sameCoordinatesAreNotConfused(GameTestHelper helper) {
        Portals portals = new Portals(helper);
        Site nether = portals.nether(helper, 0);
        Site site = new Site(helper.getLevel(), nether.origin);
        // The test world is only loaded around the tests, so this corner has to be loaded too.
        portals.force(site, true);
        portals.forced.add(site);
        BlockPos pipe = site.pos(3, 0, 3), chest = pipe.west(), battery = pipe.north(), lamp = pipe.above(), frame = pipe.east();
        portals.last.add(() -> {
            for (BlockPos pos : List.of(pipe, chest, battery, lamp, frame, pipe.south(), pipe.south().below())) {
                if (site.level.getBlockEntity(pos) instanceof Container box) box.clearContent();
                site.set(pos, Blocks.AIR.defaultBlockState());
            }
        });
        helper.startSequence().thenWaitUntil(() -> ticking(helper, nether)).thenWaitUntil(() -> ticking(helper, site)).thenExecute(() -> {
            PipeKind[] kinds = {PipeKind.POWER, PipeKind.ITEM, PipeKind.REDSTONE};
            PipeBlockEntity start = site.conduit(pipe, kinds), end = nether.conduit(pipe, kinds);
            for (Site one : List.of(site, nether)) {
                one.chest(chest);
                one.battery(battery, Direction.NORTH);
                one.set(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            }
            portals.join(site, pipe, Direction.EAST, nether, pipe, Direction.EAST);
            for (PipeKind kind : kinds) helper.assertTrue(PipeNetworks.get(start.conduit(kind)) == PipeNetworks.get(end.conduit(kind)), kind + " did not join");
            helper.assertValueEqual(start.energyView(null).receiveEnergy(1000, false), 1000, "aether moved");
            for (Site one : List.of(site, nether)) helper.assertValueEqual(one.<MachineBlockEntity>at(battery).energy.stored(), 500, "aether in the battery of " + one.level.dimension().location());
            // From one battery into the one at the same place in the other level.
            helper.assertValueEqual(start.energyView(Direction.NORTH).receiveEnergy(100, false), 100, "aether to the other battery");
            helper.assertValueEqual(nether.<MachineBlockEntity>at(battery).energy.stored(), 600, "aether in the other battery");
            site.<ChestBlockEntity>at(chest).setItem(0, new ItemStack(Items.DIAMOND, 16));
            start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
            site.set(pipe.south().below(), Blocks.STONE.defaultBlockState());
            start.conduit(PipeKind.REDSTONE).setMode(Direction.SOUTH, Mode.EXTRACT);
            site.lever(pipe.south(), true);
        }).thenIdle(40).thenExecute(() -> {
            helper.assertValueEqual(count(Items.DIAMOND, nether.<ChestBlockEntity>at(chest)), 16, "diamonds in the other chest");
            helper.assertTrue(site.<ChestBlockEntity>at(chest).isEmpty(), "diamonds were copied");
            helper.assertTrue(site.lit(lamp) && nether.lit(lamp), "a lamp is off");
            site.set(pipe.south(), Blocks.AIR.defaultBlockState());
        }).thenIdle(12).thenExecute(() -> helper.assertFalse(site.lit(lamp) || nether.lit(lamp), "a lamp stayed on")).thenSucceed();
    }

    /** Nothing is lost or loaded while the far chunk is away, and everything works again once it is back. */
    @GameTest(template = "arena", timeoutTicks = FAR)
    public static void farChunkMayUnload(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        Site nether = portals.nether(helper, 2);
        BlockPos near = site.pos(3, 2, 3), far = nether.pos(3, 0, 3), direct = site.pos(3, 2, 6), farChest = nether.pos(3, 0, 6), lamp = near.north();
        ChestBlockEntity from = site.chest(near.west());
        int[] moved = new int[1];
        helper.startSequence().thenWaitUntil(() -> ticking(helper, nether)).thenExecute(() -> {
            PipeBlockEntity start = site.conduit(near, PipeKind.ITEM, PipeKind.REDSTONE), end = nether.conduit(far, PipeKind.ITEM, PipeKind.REDSTONE);
            site.conduit(direct, PipeKind.ITEM);
            nether.chest(far.east());
            nether.chest(farChest);
            nether.set(far.south(), Blocks.REDSTONE_BLOCK.defaultBlockState());
            site.set(lamp, Blocks.REDSTONE_LAMP.defaultBlockState());
            end.conduit(PipeKind.REDSTONE).setMode(Direction.SOUTH, Mode.EXTRACT);
            portals.join(site, near, Direction.EAST, nether, far, Direction.WEST);
            portals.join(site, direct, Direction.EAST, nether, farChest, Direction.WEST);
            for (int i = 0; i < 27; i++) from.setItem(i, new ItemStack(Items.COAL, 64));
            start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
        }).thenIdle(30).thenExecute(() -> {
            helper.assertTrue(site.lit(lamp), "no signal from the Nether");
            helper.assertTrue(count(Items.COAL, nether.<ChestBlockEntity>at(far.east())) > 0, "nothing moved");
            portals.force(nether, false);
        }).thenWaitUntil(() -> helper.assertFalse(nether.ready(far) || nether.ready(farChest), "the far chunk is still loaded")).thenIdle(15).thenExecute(() -> {
            moved[0] = 27 * 64 - count(Items.COAL, from);
            helper.assertFalse(site.lit(lamp), "a signal from a chunk that is not loaded");
        }).thenIdle(30).thenExecute(() -> {
            helper.assertFalse(nether.ready(far), "a conduit loaded the far chunk");
            helper.assertValueEqual(27 * 64 - count(Items.COAL, from), moved[0], "coal sent to a chunk that is not loaded");
            helper.assertValueEqual(site.<PipeBlockEntity>at(direct).itemView(null).insertItem(0, new ItemStack(Items.STICK), false).getCount(), 1, "sticks refused");
            for (BlockPos pos : List.of(near, direct)) helper.assertTrue(site.<PipeBlockEntity>at(pos).conduit(PipeKind.ITEM).connected(Direction.EAST), "the arm vanished");
            portals.force(nether, true);
        }).thenWaitUntil(() -> helper.assertTrue(nether.ready(far) && nether.ready(farChest), "the far chunk is not back")).thenIdle(30).thenExecute(() -> {
            int there = count(Items.COAL, nether.<ChestBlockEntity>at(far.east()));
            helper.assertTrue(there > moved[0], "nothing moves although the far chunk is back");
            helper.assertValueEqual(there + count(Items.COAL, from), 27 * 64, "all coal");
            helper.assertTrue(site.lit(lamp), "no signal although the far chunk is back");
            helper.assertTrue(site.<PipeBlockEntity>at(direct).itemView(null).insertItem(0, new ItemStack(Items.STICK), false).isEmpty(), "a stick was refused");
            helper.assertValueEqual(count(Items.STICK, nether.<ChestBlockEntity>at(farChest)), 1, "sticks delivered");
        }).thenSucceed();
    }

    /** A chunk that is only just loaded, in a level that sleeps, does not run its block entities. The near end has to notice by itself. */
    @GameTest(template = "arena", timeoutTicks = FAR)
    public static void linkWakesWithoutHelpFromTheFarEnd(GameTestHelper helper) {
        Site site = here(helper);
        Portals portals = new Portals(helper);
        Site nether = portals.nether(helper, 3);
        BlockPos near = site.pos(3, 2, 3), far = nether.pos(3, 0, 3);
        helper.startSequence().thenWaitUntil(() -> ticking(helper, nether)).thenExecute(() -> {
            nether.conduit(far, PipeKind.POWER);
            // To the south, because east of it may be another chunk, which nothing here loads.
            nether.battery(far.south(), Direction.SOUTH);
        }).thenIdle(3).thenExecute(() -> portals.force(nether, false))
                .thenWaitUntil(() -> helper.assertFalse(nether.ready(far), "the far chunk is still loaded")).thenExecute(() -> {
            PipeBlockEntity start = site.conduit(near, PipeKind.POWER);
            Place one = new Place(site.level, near, Direction.EAST), two = new Place(nether.level, far, Direction.WEST);
            portals.pairs.put(one, two);
            portals.pairs.put(two, one);
            Portals.changed(one, two);
            helper.assertFalse(nether.ready(far), "making the link loaded the far chunk");
            helper.assertTrue(start.first().connected(Direction.EAST), "no arm to a frame");
            helper.assertValueEqual(start.energyView(null).receiveEnergy(100, false), 0, "aether to a chunk that is not loaded");
            // This ticket loads the chunk but does not let it tick.
            ChunkPos chunk = new ChunkPos(far);
            nether.level.getChunkSource().addRegionTicket(LOADED, chunk, 0, chunk);
            portals.last.add(() -> nether.level.getChunkSource().removeRegionTicket(LOADED, chunk, 0, chunk));
        }).thenWaitUntil(() -> helper.assertValueEqual(site.<PipeBlockEntity>at(near).energyView(null).receiveEnergy(100, true), 100, "aether promised"))
                .thenExecute(() -> helper.assertFalse(nether.level.isPositionEntityTicking(far), "the far chunk ticks")).thenSucceed();
    }

    private ConduitLinkTests() {}
}
