package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.FuelCells;
import com.aetherworks.reactor.Meltdowns;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.reactor.ReactorAlarm;
import com.aetherworks.reactor.ReactorBlock;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.reactor.ReactorIndex;
import com.aetherworks.reactor.ReactorMenu;
import com.aetherworks.reactor.ReactorModel;
import com.aetherworks.reactor.ReactorModel.Stage;
import com.aetherworks.reactor.ReactorStatus;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static com.aetherworks.reactor.ReactorBlockEntity.*;

/** Tests of the Aether Reactor in the world. Its physics are in {@link ReactorModelTests}. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ReactorTests {
    /** The core of every reactor in these tests. It fits the large arena in all directions. */
    private static final BlockPos MIDDLE = new BlockPos(8, 5, 8);
    /** Meltdowns happen so far above the arena that no other test feels them. */
    private static final int HIGH = 110;

    // ---- Helpers ----

    private static BlockPos controller(BlockPos middle, Direction facing) {
        return middle.relative(facing, 3).below();
    }

    private static ReactorBlockEntity build(GameTestHelper helper, BlockPos middle, Direction facing) {
        BlockPos pos = controller(middle, facing);
        Map<Character, Block> blocks = Map.of('C', ReactorContent.CASING.get(), 'W', ReactorContent.WINDOW.get(), 'M', ReactorContent.COIL.get(), 'O', ReactorContent.CORE.get(), 'V', ReactorContent.VENT.get(),
                '.', Blocks.AIR);
        blocks.forEach((letter, block) -> PATTERN.positions(pos, facing, 0, letter).forEach(at -> helper.setBlock(at, block)));
        helper.setBlock(pos, ReactorContent.REACTOR.get().defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        ReactorBlockEntity reactor = helper.getBlockEntity(pos);
        reactor.check();
        helper.assertTrue(reactor.formed(), "did not form, missing " + reactor.missing());
        helper.testInfo.addListener(new Cooler(reactor));
        return reactor;
    }

    /** Empties a reactor when its test fails. A hot one that stayed would melt down in the middle of a later test. */
    private record Cooler(ReactorBlockEntity reactor) implements GameTestListener {
        @Override
        public void testFailed(GameTestInfo info, GameTestRunner runner) {
            reactor.clearContent();
        }

        @Override public void testStructureLoaded(GameTestInfo info) {}
        @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
        @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
    }

    private static ReactorBlockEntity reactor(GameTestHelper helper) {
        return build(helper, MIDDLE, Direction.NORTH);
    }

    private static ItemStack cell() {
        return new ItemStack(PartItems.FUEL_CELL.get());
    }

    private static Item spentIngot() {
        return MaterialItems.item(AetherMaterial.SPENT_AETHERIUM, Form.INGOT);
    }

    private static void fuel(ReactorBlockEntity reactor, int cells) {
        for (int i = 0; i < cells; i++) reactor.items.setStackInSlot(i, cell());
    }

    private static void coolant(ReactorBlockEntity reactor) {
        reactor.water.setFluid(new FluidStack(Fluids.WATER, WATER));
        reactor.winterbreath.setFluid(ModFluids.of(AetherMaterial.WINTERBREATH).stack(WINTERBREATH));
    }

    private static void run(ReactorBlockEntity reactor, int ticks) {
        for (int i = 0; i < ticks; i++) {
            reactor.energy.set(0);
            reactor.work((ServerLevel) reactor.getLevel());
        }
    }

    /** Without the automatic shutdown and without coolant, until it is that hot. */
    private static void heat(GameTestHelper helper, ReactorBlockEntity reactor, double heat) {
        reactor.model.setAutoShutdown(false);
        reactor.model.setSetting(ReactorModel.MAX_ROD);
        for (int i = 0; i < 20_000 && reactor.model.heat() < heat; i++) run(reactor, 1);
        helper.assertTrue(reactor.model.heat() >= heat, "it only gets to " + reactor.model.heat());
    }

    private static int spentIn(ReactorBlockEntity reactor) {
        int count = 0;
        for (int i = SPENT; i < OWN_SLOTS; i++) count += reactor.items.getStackInSlot(i).getCount();
        return count;
    }

    private static AABB around(GameTestHelper helper, BlockPos middle, double range) {
        return new AABB(helper.absolutePos(middle)).inflate(range);
    }

    private static int lying(GameTestHelper helper, BlockPos middle, double range, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, around(helper, middle, range)).stream().map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    /** Takes everything away, cold, so that nothing goes on after the test. */
    private static void clear(GameTestHelper helper, BlockPos middle, int range) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(middle);
        for (BlockPos at : BlockPos.betweenClosed(center.offset(-3, -3, -3), center.offset(3, 3, 3))) if (level.getBlockEntity(at) instanceof ReactorBlockEntity reactor) reactor.clearContent();
        for (BlockPos at : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, range, range)))
            if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_KNOWN_SHAPE);
        level.getEntitiesOfClass(Entity.class, around(helper, middle, range + 16), e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    private static void done(GameTestHelper helper) {
        clear(helper, MIDDLE, 3);
        helper.succeed();
    }

    private static UseOnContext use(ServerLevel level, Player player, BlockPos pos, ItemStack stack) {
        return new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(pos.getCenter(), Direction.NORTH, pos, false));
    }

    /** Runs with these settings, and puts the corruption around the core back afterwards. */
    private static void melting(GameTestHelper helper, BlockPos middle, boolean meltdown, boolean blocks, Runnable test) {
        ServerLevel level = helper.getLevel();
        boolean melted = AetherConfig.REACTOR_MELTDOWN.get(), broke = AetherConfig.REACTOR_BLOCK_DAMAGE.get();
        BlockPos center = helper.absolutePos(middle);
        Map<BlockPos, Float> corruption = new HashMap<>();
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) corruption.put(center.offset(x * 16, 0, z * 16), Corruption.get(level, center.offset(x * 16, 0, z * 16)));
        try {
            AetherConfig.REACTOR_MELTDOWN.set(meltdown);
            AetherConfig.REACTOR_BLOCK_DAMAGE.set(blocks);
            helper.assertTrue(Meltdowns.of(level).isEmpty(), "another meltdown is going on");
            test.run();
        } finally {
            AetherConfig.REACTOR_MELTDOWN.set(melted);
            AetherConfig.REACTOR_BLOCK_DAMAGE.set(broke);
            Meltdowns.of(level).clear();
            corruption.forEach((pos, amount) -> Corruption.set(level, pos, amount));
        }
    }

    /** Runs a countdown to its end, in one tick. */
    private static void melt(GameTestHelper helper, ReactorBlockEntity reactor) {
        heat(helper, reactor, ReactorModel.MAX_HEAT);
        for (int i = 0; i < ReactorModel.COUNTDOWN && reactor.model.countdown() > 0; i++) run(reactor, 1);
        helper.assertTrue(reactor.coreRuined() && reactor.model.isCold() && reactor.cells() == 0, "no meltdown: " + reactor.status() + " at " + reactor.model.heat());
    }

    /** Listens to blasts for as long as the test runs. */
    private static void listening(Consumer<ExplosionEvent.Detonate> listener, Runnable test) {
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, listener);
        try {
            test.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    private static Map<BlockPos, BlockState> look(GameTestHelper helper, BlockPos middle, int range) {
        Map<BlockPos, BlockState> seen = new HashMap<>();
        BlockPos center = helper.absolutePos(middle);
        for (BlockPos at : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, range, range))) {
            BlockState state = helper.getLevel().getBlockState(at);
            if (!state.isAir()) seen.put(at.immutable(), state);
        }
        return seen;
    }

    // ---- Finding reactors ----

    /** The Controlled Burn is also for those who were not there when the reactor had run for long enough. */
    @GameTest(template = "arena_large", batch = "reactor_late", timeoutTicks = 100)
    public static void whoComesLaterGetsTheControlledBurn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        ServerPlayer[] late = {null};
        helper.startSequence().thenExecuteAfter(2, () -> {
            fuel(reactor, CELLS);
            coolant(reactor);
            reactor.model.setSetting(100);
            run(reactor, 700);
            helper.assertTrue(reactor.isRunning(), "it does not run steadily: " + reactor.steadyTicks());
            helper.setBlock(MIDDLE.offset(0, -3, -6), Blocks.OBSIDIAN);
            late[0] = WellmawTests.player(helper, level, Vec3.atBottomCenterOf(helper.absolutePos(MIDDLE.offset(0, -2, -6))));
            helper.assertFalse(has(late[0], ReactorContent.CONTROLLED_BURN), "it was there from the start");
            coolant(reactor);
        }).thenExecuteAfter(25, () -> {
            helper.assertTrue(reactor.isRunning(), "it stopped: " + reactor.steadyTicks() + ", " + reactor.status());
            helper.assertTrue(has(late[0], ReactorContent.CONTROLLED_BURN), "nothing for a player who came later");
            helper.setBlock(MIDDLE.offset(0, -3, -6), Blocks.AIR);
            WellmawTests.leave(late[0]);
            clear(helper, MIDDLE, 3);
        }).thenSucceed();
    }

    /** Has a batch of its own, because reactors are found from far away. */
    @GameTest(template = "arena", batch = "reactor_access")
    public static void runningReactorsAreFound(GameTestHelper helper) {
        BlockPos here = helper.absolutePos(BlockPos.ZERO);
        var level = helper.getLevel();
        try (FakeReactor near = new FakeReactor(helper, new BlockPos(20, 0, 0), 1000); FakeReactor far = new FakeReactor(helper, new BlockPos(0, 0, 48), 5000)) {
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48) == near, "the nearest was not found");
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48, 2000) == far, "one with enough aether was not found");
            helper.assertTrue(ReactorAccess.runningNear(level, here, 47, 2000) == null, "found out of reach");
            near.steady = ReactorAccess.STEADY_TICKS - 1;
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48) == far, "a reactor that has just started counts");
            helper.assertTrue(!far.takeEnergy(5001) && far.takeEnergy(5000) && far.storedEnergy() == 0, "wrong amount taken");
        }
        helper.assertTrue(ReactorAccess.runningNear(level, here, 48) == null, "found after it was gone");
        helper.succeed();
    }

    /** A real one, as the rituals of the end see it. */
    @GameTest(template = "arena_large", batch = "reactor_access_real")
    public static void realReactorsAreFound(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        // Reactors are listed from their first tick on.
        helper.runAfterDelay(2, () -> {
            BlockPos here = reactor.getBlockPos().above(8);
            fuel(reactor, CELLS);
            coolant(reactor);
            reactor.model.setSetting(100);
            run(reactor, 500);
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48) == null, "it has not run for long enough");
            run(reactor, 200);
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48) == reactor && reactor.position().equals(reactor.getBlockPos()), "not found");
            int stored = reactor.storedEnergy();
            helper.assertTrue(stored > 0 && !reactor.takeEnergy(stored + 1) && !reactor.takeEnergy(-1) && reactor.takeEnergy(stored) && reactor.storedEnergy() == 0, "wrong amount taken");
            helper.setBlock(MIDDLE.above(3).north(2), Blocks.AIR);
            reactor.check();
            helper.assertTrue(reactor.steadyTicks() == 0 && ReactorAccess.runningNear(level, here, 48) == null, "found with a hole in the shell");
            reactor.clearContent();
            helper.setBlock(controller(MIDDLE, Direction.NORTH), Blocks.AIR);
            helper.assertFalse(ReactorIndex.all(level).contains(reactor), "it is still listed");
            done(helper);
        });
    }

    /** With the settings it comes with, and nobody using its aether, it is soon full. It counts as running all the same, but not for doing nothing else. */
    @GameTest(template = "arena_large", batch = "reactor_access_full")
    public static void fullReactorsCountAsRunning(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        helper.runAfterDelay(2, () -> {
            BlockPos here = reactor.getBlockPos().above(8);
            helper.setBlock(MIDDLE.offset(0, -3, -6), Blocks.OBSIDIAN);
            ServerPlayer near = WellmawTests.player(helper, level, Vec3.atBottomCenterOf(helper.absolutePos(MIDDLE.offset(0, -2, -6))));
            fuel(reactor, CELLS);
            coolant(reactor);
            // Full, but it was never told to work at 100%.
            reactor.energy.set(ENERGY);
            reactor.model.setSetting(99);
            for (int i = 0; i < 700; i++) reactor.work(level);
            helper.assertTrue(reactor.status() == ReactorStatus.THROTTLED && ReactorAccess.runningNear(level, here, 48) == null && !has(near, ReactorContent.CONTROLLED_BURN), "it counts below 100%");
            reactor.energy.set(0);
            reactor.model.setSetting(100);
            for (int i = 0; i < 700; i++) reactor.work(level);
            helper.assertTrue(reactor.status() == ReactorStatus.THROTTLED && reactor.model.rod() == 0, "it is not full: " + reactor.energy.stored());
            helper.assertTrue(ReactorAccess.runningNear(level, here, 48, ENERGY / 2) == reactor && has(near, ReactorContent.CONTROLLED_BURN), "a full reactor does not count: " + reactor.steadyTicks());
            // No cells, or no room for what they leave: it could not work even with room for aether.
            for (int i = SPENT; i < OWN_SLOTS; i++) reactor.items.setStackInSlot(i, spent(64));
            reactor.work(level);
            helper.assertTrue(reactor.steadyTicks() == 0 && ReactorAccess.runningNear(level, here, 48) == null, "it counts without a working cell");
            helper.setBlock(MIDDLE.offset(0, -3, -6), Blocks.AIR);
            WellmawTests.leave(near);
            done(helper);
        });
    }

    // ---- Shape ----

    @GameTest(template = "arena_large", batch = "reactor", timeoutTicks = 200)
    public static void reactorsFormInAllDirections(GameTestHelper helper) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            ReactorBlockEntity reactor = build(helper, MIDDLE, facing);
            helper.assertValueEqual(reactor.core(), helper.absolutePos(MIDDLE), "the core facing " + facing);
            helper.assertTrue(reactor.area().getXSpan() == 7 && reactor.area().getYSpan() == 7 && reactor.area().getZSpan() == 7, "size " + reactor.area());
            clear(helper, MIDDLE, 3);
        }
        done(helper);
    }

    @GameTest(template = "arena_large", batch = "reactor")
    public static void reactorsKnowWhatIsMissing(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        BlockPos pos = controller(MIDDLE, Direction.NORTH);
        for (char letter : new char[]{'M', 'O', 'V', '.'}) {
            BlockPos at = PATTERN.positions(pos, Direction.NORTH, 0, letter).getFirst();
            BlockState was = helper.getBlockState(at);
            helper.setBlock(at, ReactorContent.CASING.get());
            reactor.check();
            helper.assertTrue(!reactor.formed() && reactor.missing().size() == 1 && reactor.status() == ReactorStatus.NOT_FORMED, "a casing in place of " + was);
            helper.setBlock(at, was);
        }
        // Walls may be all windows or all casing, but edges may not be glass.
        List<BlockPos> walls = PATTERN.positions(pos, Direction.NORTH, 0, 'W'), edges = PATTERN.positions(pos, Direction.NORTH, 0, 'C');
        walls.forEach(at -> helper.setBlock(at, ReactorContent.CASING.get()));
        reactor.check();
        helper.assertTrue(reactor.formed(), "does not form without windows: " + reactor.missing());
        helper.setBlock(edges.getFirst(), ReactorContent.WINDOW.get());
        reactor.check();
        helper.assertFalse(reactor.formed(), "forms with glass in a corner");
        helper.setBlock(edges.getFirst(), ReactorContent.CASING.get());
        for (int i = 0; i < MAX_PORTS; i++) helper.setBlock(i % 2 == 0 ? walls.get(i * 4) : edges.get(i * 5), ReactorContent.PORT.get());
        reactor.check();
        helper.assertTrue(reactor.formed(), "does not take eight ports: " + reactor.missing());
        helper.setBlock(walls.get(50), ReactorContent.PORT.get());
        reactor.check();
        helper.assertFalse(reactor.formed(), "takes nine ports");
        done(helper);
    }

    @GameTest(template = "arena", batch = "reactor")
    public static void reactorIsDrawnInTheGuide(GameTestHelper helper) {
        var chapter = GuideBook.chapters(helper.getLevel().getRecipeManager()).stream().filter(c -> c.id().equals("reactor")).findFirst().orElseThrow();
        var layers = chapter.elements().stream().filter(e -> e instanceof GuideBook.Layers).map(e -> (GuideBook.Layers) e).findFirst().orElseThrow();
        helper.assertTrue(layers.layers().size() == 7 && layers.width() == 7 && layers.depth() == 7, "drawn as " + layers.layers().size() + " layers of " + layers.width() + " x " + layers.depth());
        helper.assertTrue(chapter.elements().stream().anyMatch(e -> e instanceof GuideBook.Entry entry && entry.icon().is(ReactorContent.RUINED_CORE.asItem())), "the ruined core is not in the guide");
        // What happens to a hot reactor without its controller depends on the world's settings.
        for (boolean meltdown : new boolean[]{true, false}) melting(helper, BlockPos.ZERO, meltdown, true, () -> {
            var texts = GuideBook.chapters(helper.getLevel().getRecipeManager()).stream().filter(c -> c.id().equals("reactor")).findFirst().orElseThrow().elements().stream()
                    .filter(e -> e instanceof GuideBook.Text).map(e -> ((GuideBook.Text) e).text().getContents() instanceof TranslatableContents t ? t.getKey() : "").toList();
            helper.assertTrue(texts.contains("guide.aetherworks.reactor.damage_text") == meltdown && texts.contains("guide.aetherworks.reactor.damage_text_none") != meltdown, "the text on damage with meltdowns " + meltdown);
        });
        helper.succeed();
    }

    // ---- Fuel ----

    /** Aether, wear, and what is left, over the whole life of a set of cells. */
    @GameTest(template = "arena_large", batch = "reactor")
    public static void cellsGiveWhatTheyPromise(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        fuel(reactor, CELLS);
        // Nearly used up, or this would take an hour.
        for (int i = 0; i < CELLS; i++) FuelCells.setUsed(reactor.items.getStackInSlot(i), ReactorModel.CELL_LIFE - 100_000 - i * 1000);
        reactor.model.setSetting(100);
        long energy = 0;
        int ticks = 0;
        while (reactor.cells() > 0 && ticks < 5000) {
            coolant(reactor);
            reactor.energy.set(0);
            reactor.work(level);
            energy += reactor.energy.stored();
            ticks++;
            helper.assertTrue(spentIn(reactor) == (CELLS - reactor.cells()) * SPENT_PER_CELL, "cells and spent ingots do not add up");
            helper.assertTrue(reactor.plasma.getFluidAmount() <= ticks, "too much plasma");
        }
        helper.assertTrue(reactor.cells() == 0 && spentIn(reactor) == 18 && reactor.status() == ReactorStatus.NO_CELLS, "after " + ticks + " ticks: " + reactor.cells() + " cells, " + spentIn(reactor) + " spent");
        // 100 for each tick at 100%, and the rods took 50 ticks to get there. The wear was 936,000 in all.
        double promised = 936_000.0 / ReactorModel.CELL_LIFE * ReactorModel.CELL_ENERGY;
        helper.assertTrue(energy >= promised - 1 && energy < promised * 1.002, "gave " + energy + ", not " + promised);
        helper.assertTrue(reactor.plasma.getFluidAmount() > 900, "plasma: " + reactor.plasma.getFluidAmount());
        done(helper);
    }

    /** Taking a cell out again and again never makes it last longer. */
    @GameTest(template = "arena_large", batch = "reactor")
    public static void wearTravelsWithTheCell(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        coolant(reactor);
        fuel(reactor, 1);
        reactor.model.setSetting(100);
        run(reactor, 50);
        int[] before = wear(reactor);
        for (int i = 0; i < 100; i++) {
            run(reactor, 1);
            ItemStack taken = reactor.items.extractItem(0, 64, false);
            helper.assertTrue(taken.getCount() == 1, "it held " + taken);
            reactor.items.setStackInSlot(0, taken);
        }
        int[] after = wear(reactor);
        helper.assertValueEqual(after[0] - before[0], 100 * 100, "wear in 100 ticks");
        ItemStack used = cell();
        FuelCells.setUsed(used, 5);
        helper.assertTrue(FuelCells.used(used) == 5 && !ItemStack.isSameItemSameComponents(used, cell()), "a used cell stacks with a new one");
        FuelCells.setUsed(used, 0);
        helper.assertTrue(ItemStack.isSameItemSameComponents(used, cell()), "an unused cell does not stack with a new one");
        done(helper);
    }

    /** What is written on the cells and what is not yet, by slot. */
    private static int[] wear(ReactorBlockEntity reactor) {
        int[] wear = reactor.saveWithoutMetadata(reactor.getLevel().registryAccess()).getIntArray("Wear");
        for (int i = 0; i < CELLS; i++) wear[i] += FuelCells.used(reactor.items.getStackInSlot(i));
        return wear;
    }

    /** A cell only works while both of its ingots fit. */
    @GameTest(template = "arena_large", batch = "reactor")
    public static void fullSlotsStopTheCells(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        coolant(reactor);
        fuel(reactor, CELLS);
        reactor.model.setSetting(100);
        for (int i = SPENT; i < OWN_SLOTS; i++) reactor.items.setStackInSlot(i, spent(64));
        helper.assertTrue(reactor.workingCells() == 0 && reactor.status() == ReactorStatus.SPENT_FULL, "works without room");
        run(reactor, 200);
        helper.assertTrue(reactor.energy.stored() == 0 && wear(reactor)[0] == 0 && reactor.model.heat() == 0, "cells were used without room");
        reactor.items.setStackInSlot(OWN_SLOTS - 1, spent(59));
        helper.assertValueEqual(reactor.workingCells(), 2, "cells with room for five ingots");
        for (int i = 0; i < CELLS; i++) FuelCells.setUsed(reactor.items.getStackInSlot(i), ReactorModel.CELL_LIFE - 50);
        run(reactor, 200);
        helper.assertTrue(spentIn(reactor) == 8 * 64 + 63 && reactor.cells() == 7 && reactor.workingCells() == 0, spentIn(reactor) + " spent, " + reactor.cells() + " cells");
        helper.assertValueEqual(lying(helper, MIDDLE, 10, spentIngot()), 0, "dropped ingots");
        done(helper);
    }

    // ---- Ports ----

    @GameTest(template = "arena_large", batch = "reactor")
    public static void portsLetThroughWhatTheyShould(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        BlockPos at = MIDDLE.offset(1, 3, 0);
        helper.setBlock(at, ReactorContent.PORT.get());
        reactor.check();
        // The controller and the port take a moment to find each other.
        helper.runAfterDelay(5, () -> {
            PortBlockEntity port = helper.getBlockEntity(at);
            helper.assertTrue(port.controller() == reactor, "the port is not connected");
            ItemStack winter = cell();
            for (PortMode mode : reactor.portModes()) {
                port.setMode(mode);
                var items = level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(at), Direction.UP);
                var fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at), Direction.UP);
                var energy = level.getCapability(CoreEnergy.BLOCK, helper.absolutePos(at), Direction.UP);
                boolean all = mode == PortMode.ALL;
                helper.assertTrue((items != null) == (all || mode == ITEMS) && (fluids != null) == (all || mode == FLUIDS) && (energy != null) == (all || mode == AETHER), "what " + mode.id() + " lets through");
                if (items != null) {
                    reactor.items.setStackInSlot(0, ItemStack.EMPTY);
                    reactor.items.setStackInSlot(SPENT, spent(3));
                    ItemStack rest = items.insertItem(0, winter.copyWithCount(5), false);
                    helper.assertTrue(rest.getCount() == 4 && reactor.items.getStackInSlot(0).getCount() == 1, "a slot took more than one cell");
                    helper.assertTrue(items.extractItem(0, 1, false).isEmpty(), "a pipe took a cell out");
                    helper.assertTrue(items.insertItem(SPENT, spent(1), false).getCount() == 1 && items.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "it takes anything");
                    helper.assertTrue(items.extractItem(SPENT, 64, false).getCount() == 3 && spentIn(reactor) == 0, "spent ingots do not come out");
                }
                if (fluids != null) {
                    for (var tank : reactor.tanks()) tank.setFluid(FluidStack.EMPTY);
                    helper.assertTrue(fluids.fill(new FluidStack(Fluids.WATER, 100_000), FluidAction.EXECUTE) == WATER, "water");
                    helper.assertTrue(fluids.fill(ModFluids.of(AetherMaterial.WINTERBREATH).stack(100_000), FluidAction.EXECUTE) == WINTERBREATH, "winterbreath");
                    helper.assertTrue(fluids.fill(ModFluids.of(AetherMaterial.DEUTERIUM).stack(100_000), FluidAction.EXECUTE) == DEUTERIUM, "deuterium");
                    helper.assertTrue(fluids.fill(ModFluids.of(AetherMaterial.AETHER_PLASMA).stack(1000), FluidAction.EXECUTE) == 0 && fluids.drain(1000, FluidAction.EXECUTE).isEmpty(), "plasma went in or coolant came out");
                    reactor.plasma.setFluid(ModFluids.of(AetherMaterial.AETHER_PLASMA).stack(700));
                    helper.assertTrue(fluids.drain(1000, FluidAction.EXECUTE).getAmount() == 700, "plasma does not come out");
                }
                if (energy != null) {
                    reactor.energy.set(5000);
                    helper.assertTrue(energy.insert(100, false) == 0 && energy.extract(3000, false) == 3000 && reactor.energy.stored() == 2000, "aether");
                }
            }
            done(helper);
        });
    }

    /** Signals set the rods only when they change, and the alarm port and comparators speak up. */
    @GameTest(template = "arena_large", batch = "reactor", timeoutTicks = 200)
    public static void redstoneMovesTheRods(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        coolant(reactor);
        fuel(reactor, 4);
        reactor.model.setAutoShutdown(false);
        BlockPos rods = MIDDLE.offset(1, 3, 0), alarm = MIDDLE.offset(-1, 3, 0), items = MIDDLE.offset(0, 3, 2);
        for (BlockPos at : List.of(rods, alarm, items)) helper.setBlock(at, ReactorContent.PORT.get());
        reactor.check();
        helper.<PortBlockEntity>getBlockEntity(rods).setMode(RODS);
        helper.<PortBlockEntity>getBlockEntity(alarm).setMode(ALARM);
        helper.<PortBlockEntity>getBlockEntity(items).setMode(ITEMS);
        helper.setBlock(alarm.above(), Blocks.REDSTONE_LAMP);
        BlockPos pos = controller(MIDDLE, Direction.NORTH);
        reactor.model.setSetting(70);
        helper.startSequence().thenExecuteAfter(12, () -> {
            // Passing this mode with the wrench does not touch a running reactor, with or without a signal beside the port.
            helper.assertTrue(reactor.isRemote() && reactor.model.setting() == 70, "a port without a signal sets " + reactor.model.setting());
            helper.<PortBlockEntity>getBlockEntity(rods).setMode(ALARM);
        }).thenExecuteAfter(12, () -> {
            helper.assertFalse(reactor.isRemote(), "still remote");
            helper.setBlock(rods.above(), Blocks.REDSTONE_BLOCK);
            helper.<PortBlockEntity>getBlockEntity(rods).setMode(RODS);
        }).thenExecuteAfter(12, () -> {
            helper.assertTrue(reactor.isRemote() && reactor.model.setting() == 70, "a port with a signal sets " + reactor.model.setting() + " at once");
            helper.setBlock(rods.above(), Blocks.AIR);
        }).thenExecuteAfter(12, () -> {
            helper.assertValueEqual(reactor.model.setting(), 0, "setting once the signal is gone");
            helper.setBlock(rods.above(), Blocks.REDSTONE_BLOCK);
        }).thenExecuteAfter(12, () -> {
            helper.assertTrue(reactor.isRemote() && reactor.model.setting() == 150, "a full signal sets " + reactor.model.setting());
            helper.assertBlockProperty(alarm.above(), RedstoneLampBlock.LIT, false);
            helper.assertValueEqual(helper.getBlockState(items).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(items)), 4, "comparator at the items");
            // Set by hand it stays, because the signal is still the same.
            reactor.model.setSetting(40);
        }).thenExecuteAfter(40, () -> {
            helper.assertValueEqual(reactor.model.setting(), 40, "setting by hand");
            helper.assertValueEqual(helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos)), 4, "comparator at the controller");
            for (var tank : List.of(reactor.water, reactor.winterbreath)) tank.setFluid(FluidStack.EMPTY);
            helper.setBlock(rods.above(), Blocks.AIR);
        }).thenExecuteAfter(12, () -> {
            helper.assertValueEqual(reactor.model.setting(), 0, "setting without a signal");
            fuel(reactor, CELLS);
            heat(helper, reactor, ReactorModel.ALARM + 300);
            reactor.model.setSetting(0);
        }).thenExecuteAfter(12, () -> {
            helper.assertBlockProperty(alarm.above(), RedstoneLampBlock.LIT, true);
            helper.assertValueEqual(helper.getBlockState(alarm).getSignal(helper.getLevel(), helper.absolutePos(alarm), Direction.DOWN), 8, "alarm signal");
            helper.assertValueEqual(helper.getBlockState(pos).getValue(ReactorBlock.ALERT), 2, "lamps");
            heat(helper, reactor, ReactorModel.CRITICAL + 100);
            reactor.model.setSetting(0);
        }).thenExecuteAfter(2, () -> {
            helper.assertValueEqual(helper.getBlockState(alarm).getSignal(helper.getLevel(), helper.absolutePos(alarm), Direction.DOWN), 15, "critical signal");
            clear(helper, MIDDLE.above(), 4);
        }).thenSucceed();
    }

    // ---- The screen ----

    @GameTest(template = "arena_large", batch = "reactor")
    public static void screenShowsAndSetsEverything(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        coolant(reactor);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.moveTo(reactor.getBlockPos().getCenter());
        ReactorMenu menu = new ReactorMenu(1, player.getInventory(), reactor);
        helper.assertTrue(menu.stillValid(player), "closes at once");
        player.getInventory().setItem(9, cell().copyWithCount(12));
        menu.clicked(OWN_SLOTS, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(reactor.cells() == 9 && player.getInventory().countItem(PartItems.FUEL_CELL.get()) == 3, "shift-click put in " + reactor.cells());
        for (int i = 0; i < CELLS; i++) helper.assertValueEqual(reactor.items.getStackInSlot(i).getCount(), 1, "cells in a slot");
        menu.clicked(0, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(reactor.cells() == 8 && player.getInventory().countItem(PartItems.FUEL_CELL.get()) == 4, "shift-click took out " + (9 - reactor.cells()));
        player.getInventory().setItem(10, spent(5));
        menu.clicked(OWN_SLOTS + 1, 0, ClickType.QUICK_MOVE, player);
        helper.assertTrue(spentIn(reactor) == 0 && player.getInventory().countItem(spentIngot()) == 5, "spent ingots can be put in");

        ReactorModel model = reactor.model;
        menu.clickMenuButton(player, ReactorMenu.RODS + 150);
        run(reactor, 200);
        helper.assertTrue(model.rod() == 100, "above 100% with the automatic shutdown: " + model.rod());
        menu.clickMenuButton(player, ReactorMenu.AUTO);
        menu.clickMenuButton(player, ReactorMenu.THROTTLE);
        menu.clickMenuButton(player, ReactorMenu.BOOST);
        menu.clickMenuButton(player, ReactorMenu.TARGET + 45);
        menu.clickMenuButton(player, ReactorMenu.RODS + 130);
        run(reactor, 200);
        helper.assertTrue(!model.autoShutdown() && !model.throttleWhenFull() && model.boost() && model.target() == 4500 && model.rod() == 130, "buttons do nothing");
        reactor.energy.set(ENERGY);
        menu.clickMenuButton(player, ReactorMenu.EMPTY);
        helper.assertTrue(reactor.water.isEmpty(), "the tank is not emptied");
        for (int id : new int[]{-1, 151, 999, 1081, 1999, 2003, 2104, Integer.MAX_VALUE, Integer.MIN_VALUE}) helper.assertFalse(menu.clickMenuButton(player, id), "button " + id + " does something");

        // What the client reads comes through 16 bits each.
        menu.broadcastChanges();
        helper.assertTrue(menu.energy() == ENERGY && menu.power() == Math.round(model.lastEnergy()) && menu.heat() == (int) model.heat() && menu.setting() == 130 && menu.rod() == 130 && menu.target() == 4500
                && !menu.autoShutdown() && !menu.throttleWhenFull() && menu.boost() && !menu.remote() && menu.countdown() == 0 && menu.workingCells() == 8, "the screen shows something else");
        helper.assertTrue(menu.fluid(0).isEmpty() && menu.fluid(1).getAmount() == reactor.winterbreath.getFluidAmount() && menu.status() == reactor.status(), "tanks or status");
        menu.clickMenuButton(player, ReactorMenu.RODS);
        helper.assertValueEqual(model.setting(), 0, "setting after a shutdown");
        done(helper);
    }

    // ---- Saving ----

    /** At every stage: what comes back is the same, and goes on the same. */
    @GameTest(template = "arena_large", batch = "reactor")
    public static void reactorsAreSavedAtEveryStage(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ReactorBlockEntity reactor = reactor(helper);
        reactor.deuterium.setFluid(ModFluids.of(AetherMaterial.DEUTERIUM).stack(900));
        for (double stage : new double[]{0, 2000, ReactorModel.WARM, ReactorModel.ALARM, ReactorModel.CRITICAL, ReactorModel.MAX_HEAT}) {
            fuel(reactor, CELLS);
            heat(helper, reactor, stage);
            run(reactor, 7);
            Stage was = reactor.model.stage();
            CompoundTag saved = reactor.saveWithFullMetadata(registries);
            run(reactor, 60);
            CompoundTag later = reactor.saveWithFullMetadata(registries);
            reactor.loadWithComponents(saved, registries);
            helper.assertValueEqual(reactor.saveWithFullMetadata(registries), saved, "saved again at " + was);
            helper.assertValueEqual(reactor.model.stage(), was, "stage after loading");
            run(reactor, 60);
            // The second in which wear is written on cells depends on the time of the world, which does not move here.
            helper.assertValueEqual(reactor.saveWithFullMetadata(registries), later, "60 ticks after loading at " + was);
        }
        helper.assertTrue(reactor.model.countdown() > 0, "no countdown at the end");
        // What clients get does not touch what the server knows, and odd data does no harm.
        ReactorBlockEntity seen = new ReactorBlockEntity(reactor.getBlockPos(), reactor.getBlockState());
        seen.loadWithComponents(reactor.getUpdateTag(registries), registries);
        helper.assertTrue(seen.shownHeat() == (int) reactor.model.heat() && seen.shownRod() == reactor.model.rod() && seen.cells() == 0, "clients see " + seen.shownHeat());
        CompoundTag odd = reactor.saveWithFullMetadata(registries);
        odd.remove("Model");
        odd.putIntArray("Wear", new int[]{-5, Integer.MAX_VALUE});
        odd.remove("Redstone");
        seen.loadWithComponents(odd, registries);
        helper.assertTrue(seen.model.isCold() && seen.model.autoShutdown() && !seen.isRemote(), "odd data was read");
        done(helper);
    }

    // ---- Damage, warnings and how to stop it ----

    @GameTest(template = "arena_large", batch = "reactor")
    public static void holesInTheShellStopEverything(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        fuel(reactor, CELLS);
        heat(helper, reactor, 6000);
        coolant(reactor);
        int[] worn = wear(reactor);
        helper.setBlock(MIDDLE.offset(3, 0, 0), Blocks.AIR);
        reactor.check();
        double before = reactor.model.heat();
        for (int i = 0; i < 100; i++) reactor.workBroken(level);
        helper.assertTrue(reactor.model.rod() == 0 && reactor.model.lastGain() > 0 && reactor.model.heat() > before - 100 && reactor.water.getFluidAmount() == WATER && reactor.winterbreath.getFluidAmount() == WINTERBREATH, "coolant flows through a hole");
        helper.assertTrue(Arrays.equals(worn, wear(reactor)), "cells were used");
        helper.setBlock(MIDDLE.offset(3, 0, 0), ReactorContent.WINDOW.get());
        reactor.check();
        reactor.model.setSetting(0);
        run(reactor, 2000);
        helper.assertTrue(reactor.model.heat() <= ReactorModel.DEFAULT_TARGET + 1, "not cooled once mended: " + reactor.model.heat());
        done(helper);
    }

    /** With the default settings, a reactor that lost its coolant and is left alone saves itself, and nothing is lost. */
    @GameTest(template = "arena_large", batch = "reactor")
    public static void forgottenReactorsSaveThemselves(GameTestHelper helper) {
        ReactorBlockEntity reactor = reactor(helper);
        fuel(reactor, CELLS);
        helper.assertTrue(reactor.model.autoShutdown() && reactor.model.throttleWhenFull(), "not safe by default");
        reactor.model.setSetting(100);
        double most = 0;
        for (int i = 0; i < 20_000; i++) {
            run(reactor, 1);
            most = Math.max(most, reactor.model.heat());
            helper.assertTrue(reactor.model.countdown() == 0, "a countdown began");
        }
        helper.assertTrue(most >= ReactorModel.CRITICAL && reactor.model.heat() < ReactorModel.WARM && reactor.cells() == CELLS && reactor.status() == ReactorStatus.TRIPPED, "at " + reactor.model.heat() + ", " + reactor.status());
        // A full buffer stops it as well.
        coolant(reactor);
        reactor.model.setSetting(100);
        run(reactor, 100);
        int ticks = 0;
        while (reactor.model.rod() > 0 && ticks++ < 1000) reactor.work(helper.getLevel());
        helper.assertTrue(reactor.energy.stored() == ENERGY && reactor.status() == ReactorStatus.THROTTLED, "with a full buffer: " + reactor.energy.stored() + ", " + reactor.status());
        done(helper);
    }

    @GameTest(template = "arena_large", batch = "reactor")
    public static void quenchChargesSaveAReactor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        // Reactors are listed from their first tick on.
        helper.runAfterDelay(2, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            ItemStack charges = new ItemStack(ReactorContent.QUENCH_CHARGE.get(), 3);
            BlockPos wall = helper.absolutePos(MIDDLE.offset(3, 1, 1));
            fuel(reactor, CELLS);
            run(reactor, 5);
            charges.onItemUseFirst(use(level, player, wall, charges));
            helper.assertTrue(charges.getCount() == 3 && reactor.cells() == CELLS, "used on a cold reactor");
            heat(helper, reactor, ReactorModel.MAX_HEAT);
            run(reactor, 300);
            helper.assertTrue(reactor.model.countdown() > 0, "no countdown");
            helper.assertTrue(charges.onItemUseFirst(use(level, player, wall, charges)) == InteractionResult.CONSUME && charges.getCount() == 2, "not used");
            helper.assertTrue(reactor.model.heat() == 5000 && reactor.model.countdown() == 0 && reactor.cells() == 0 && spentIn(reactor) == 18 && reactor.model.rod() == 0, "after quenching: " + reactor.model.heat());
            run(reactor, 3000);
            helper.assertTrue(reactor.model.heat() < 5000 && reactor.formed(), "it heats up again");
            // What does not fit is dropped, not lost.
            for (int i = SPENT; i < OWN_SLOTS; i++) reactor.items.setStackInSlot(i, ItemStack.EMPTY);
            fuel(reactor, CELLS);
            heat(helper, reactor, 6000);
            for (int i = SPENT; i < OWN_SLOTS; i++) reactor.items.setStackInSlot(i, spent(63));
            helper.assertTrue(reactor.quench(level) && spentIn(reactor) == 9 * 64 && lying(helper, MIDDLE, 10, spentIngot()) == 9, spentIn(reactor) + " inside, " + lying(helper, MIDDLE, 10, spentIngot()) + " outside");
            ItemStack elsewhere = new ItemStack(ReactorContent.QUENCH_CHARGE.get());
            helper.setBlock(new BlockPos(1, 1, 1), ReactorContent.CASING.get());
            helper.assertTrue(elsewhere.onItemUseFirst(use(level, player, helper.absolutePos(new BlockPos(1, 1, 1)), elsewhere)) == InteractionResult.PASS && elsewhere.getCount() == 1, "used on a casing that belongs to nothing");
            helper.setBlock(new BlockPos(1, 1, 1), Blocks.AIR);
            done(helper);
        });
    }

    /** Below the alarm, breaking the controller is safe. Above it, a countdown begins that only a Quench Charge stops. */
    @GameTest(template = "arena_large", batch = "reactor_controller")
    public static void brokenControllersGiveTime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Meltdowns meltdowns = Meltdowns.of(level);
        BlockPos pos = controller(MIDDLE, Direction.NORTH);
        melting(helper, MIDDLE, true, true, () -> {
            ReactorBlockEntity warm = reactor(helper);
            fuel(warm, CELLS);
            warm.items.setStackInSlot(SPENT, spent(5));
            heat(helper, warm, 6500);
            helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
            helper.assertTrue(meltdowns.isEmpty(), "a warm reactor melts down");
            helper.assertTrue(lying(helper, MIDDLE, 10, PartItems.FUEL_CELL.get()) == CELLS && lying(helper, MIDDLE, 10, spentIngot()) == 5 && lying(helper, MIDDLE, 10, ReactorContent.REACTOR.asItem()) == 1, "contents were not dropped");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, around(helper, MIDDLE, 10)).stream().map(ItemEntity::getItem).filter(FuelCells::isCell).allMatch(s -> FuelCells.used(s) > 0), "dropped cells are as new");
            clear(helper, MIDDLE, 3);

            ReactorBlockEntity hot = reactor(helper);
            fuel(hot, CELLS);
            heat(helper, hot, ReactorModel.ALARM);
            level.destroyBlock(helper.absolutePos(pos), true);
            helper.assertTrue(!meltdowns.isEmpty() && lying(helper, MIDDLE, 10, PartItems.FUEL_CELL.get()) == 0, "nothing happens to a hot one");
            for (int i = 0; i < ReactorModel.COUNTDOWN - 1; i++) meltdowns.tick(level);
            helper.assertTrue(meltdowns.blasts() == 0 && helper.getBlockState(MIDDLE).is(ReactorContent.CORE), "it began too early");
            ItemStack charge = new ItemStack(ReactorContent.QUENCH_CHARGE.get());
            charge.onItemUseFirst(use(level, helper.makeMockPlayer(GameType.SURVIVAL), helper.absolutePos(MIDDLE.offset(3, 2, 2)), charge));
            helper.assertTrue(charge.isEmpty() && meltdowns.isEmpty() && lying(helper, MIDDLE, 10, spentIngot()) == 18, "not stopped, or " + lying(helper, MIDDLE, 10, spentIngot()) + " ingots");
            for (int i = 0; i < 1000; i++) meltdowns.tick(level);
            helper.assertBlockPresent(ReactorContent.CORE.get(), MIDDLE);
            clear(helper, MIDDLE, 3);

            // Commands that clear it leave nothing behind.
            ReactorBlockEntity cleared = reactor(helper);
            fuel(cleared, CELLS);
            heat(helper, cleared, 9000);
            cleared.clearContent();
            helper.setBlock(pos, Blocks.AIR);
            helper.assertTrue(meltdowns.isEmpty() && level.getEntitiesOfClass(ItemEntity.class, around(helper, MIDDLE, 10)).isEmpty(), "clearing left something");
        });
        done(helper);
    }

    // ---- Meltdowns ----

    /** With meltdowns switched off, only the core is ruined, and a repair kit mends it. */
    @GameTest(template = "arena_large", batch = "reactor_ruined")
    public static void withoutMeltdownsOnlyTheCoreIsRuined(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ReactorBlockEntity reactor = reactor(helper);
        BlockPos pos = controller(MIDDLE, Direction.NORTH);
        melting(helper, MIDDLE, false, true, () -> {
            fuel(reactor, CELLS);
            var before = look(helper, MIDDLE, 7);
            melt(helper, reactor);
            helper.assertTrue(reactor.model.lastEnergy() == 0 && reactor.model.lastGain() == 0 && reactor.model.lastCooling() == 0, "the screen still shows " + reactor.model.lastEnergy() + " aether");
            helper.assertTrue(Meltdowns.of(level).isEmpty() && spentIn(reactor) == 18 && lying(helper, MIDDLE, 20, spentIngot()) == 0, "more happened than should, or " + spentIn(reactor) + " ingots");
            var after = look(helper, MIDDLE, 7);
            helper.assertTrue(after.remove(helper.absolutePos(MIDDLE)).is(ReactorContent.RUINED_CORE) && before.remove(helper.absolutePos(MIDDLE)).is(ReactorContent.CORE), "the core");
            before.remove(helper.absolutePos(pos));
            after.remove(helper.absolutePos(pos));
            helper.assertValueEqual(after, before, "blocks around it");
            reactor.check();
            helper.assertTrue(!reactor.formed() && reactor.status() == ReactorStatus.RUINED, "status " + reactor.status());

            ItemStack kits = new ItemStack(ReactorContent.CORE_REPAIR.get(), 2);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            kits.onItemUseFirst(use(level, player, helper.absolutePos(pos), kits));
            reactor.check();
            helper.assertTrue(kits.getCount() == 1 && reactor.formed(), "not mended");
            helper.assertTrue(kits.onItemUseFirst(use(level, player, helper.absolutePos(pos), kits)) == InteractionResult.PASS && kits.getCount() == 1, "mended twice");
            // The same without a controller.
            fuel(reactor, 4);
            for (int i = SPENT; i < OWN_SLOTS; i++) reactor.items.setStackInSlot(i, ItemStack.EMPTY);
            heat(helper, reactor, 9000);
            level.destroyBlock(helper.absolutePos(pos), false);
            helper.assertTrue(Meltdowns.of(level).isEmpty() && helper.getBlockState(MIDDLE).is(ReactorContent.RUINED_CORE) && lying(helper, MIDDLE, 10, spentIngot()) == 8, "breaking the controller");
        });
        done(helper);
    }

    /** What stands around the reactor in the tests of its blasts: soft and hard blocks, and things that are not blocks. */
    private static void surround(GameTestHelper helper, BlockPos middle) {
        BlockPos center = helper.absolutePos(middle);
        ServerLevel level = helper.getLevel();
        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) level.setBlock(center.offset(x, -5, z), (x + z & 1) == 0 ? Blocks.STONE.defaultBlockState() : Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int i = -8; i <= 8; i += 4) {
            level.setBlock(center.offset(i, -4, 7), Blocks.GLASS.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(center.offset(i, -4, -7), Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(center.offset(7, -4, i), Blocks.BEDROCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            // Nobody can break this one, though it would not resist a blast.
            level.setBlock(center.offset(-7, -4, i), Blocks.MOVING_PISTON.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        ItemEntity item = new ItemEntity(level, center.getX() + 5.5, center.getY() - 4, center.getZ() + 0.5, new ItemStack(Items.DIAMOND, 17));
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        for (EntityType<?> type : List.of(EntityType.ARMOR_STAND, EntityType.MINECART, EntityType.COW)) {
            Entity entity = type.create(level);
            entity.moveTo(center.getX() + 0.5, center.getY() - 4, center.getZ() + 5.5);
            level.addFreshEntity(entity);
        }
    }

    private static int thingsLeft(GameTestHelper helper, BlockPos middle) {
        return helper.getLevel().getEntitiesOfClass(Entity.class, around(helper, middle, 30), e -> e instanceof ArmorStand || e.getType() == EntityType.MINECART).size();
    }

    /** With block damage off: thirteen blasts, and not one block, item or armour stand is any the worse for it. */
    @GameTest(template = "arena_large", batch = "reactor_soft")
    public static void withoutBlockDamageNothingIsLost(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH);
        ReactorBlockEntity reactor = build(helper, middle, Direction.SOUTH);
        surround(helper, middle);
        melting(helper, middle, true, false, () -> {
            fuel(reactor, CELLS);
            coolant(reactor);
            for (var tank : List.of(reactor.water, reactor.winterbreath)) tank.setFluid(FluidStack.EMPTY);
            reactor.deuterium.setFluid(ModFluids.of(AetherMaterial.DEUTERIUM).stack(500));
            var before = look(helper, middle, 26);
            Meltdowns meltdowns = Meltdowns.of(level);
            int[] blasts = {0};
            listening(e -> {
                blasts[0]++;
                helper.assertTrue(e.getAffectedBlocks().isEmpty() && e.getAffectedEntities().isEmpty(), "a blast touches something");
            }, () -> {
                melt(helper, reactor);
                for (int i = 0; i < 500 && !meltdowns.isEmpty(); i++) meltdowns.tick(level);
            });
            helper.assertTrue(meltdowns.isEmpty() && blasts[0] == Meltdowns.BLASTS, blasts[0] + " blasts");
            var after = look(helper, middle, 26);
            helper.assertTrue(after.put(helper.absolutePos(middle), ReactorContent.CORE.get().defaultBlockState()).is(ReactorContent.RUINED_CORE), "the core is not ruined");
            BlockPos controller = reactor.getBlockPos();
            helper.assertTrue(after.remove(controller).is(ReactorContent.REACTOR) && before.remove(controller) != null, "the controller is gone");
            helper.assertValueEqual(after, before, "blocks");
            helper.assertTrue(spentIn(reactor) == 18 && reactor.deuterium.getFluidAmount() == 500, "contents of the reactor");
            helper.assertTrue(lying(helper, middle, 30, Items.DIAMOND) == 17 && thingsLeft(helper, middle) == 2, "things on the ground were lost");
            helper.assertValueEqual(lying(helper, middle, 30, MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL)), 0, "crystals from a core that still stands");
            helper.assertTrue(level.getEntitiesOfClass(Cow.class, around(helper, middle, 30), Entity::isAlive).isEmpty(), "the cow was not hurt");
            helper.assertTrue(Corruption.get(level, helper.absolutePos(middle)) > 900, "corruption " + Corruption.get(level, helper.absolutePos(middle)));
        });
        clear(helper, middle, 18);
        helper.succeed();
    }

    /**
     * With block damage on, and a restart after every single blast: none is repeated or left out, what nobody can break and what a
     * claim protects stays, nothing is multiplied, and no tick takes long.
     */
    @GameTest(template = "arena_large", batch = "reactor_hard")
    public static void meltdownsSurviveRestarts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH);
        ReactorBlockEntity reactor = build(helper, middle, Direction.EAST);
        surround(helper, middle);
        BlockPos center = helper.absolutePos(middle);
        // A quarter of the land belongs to someone.
        AABB claim = new AABB(center.getX() - 40, -64, center.getZ() - 40, center.getX() - 4, 320, center.getZ() + 40);
        melting(helper, middle, true, true, () -> {
            fuel(reactor, CELLS);
            var before = look(helper, middle, 26);
            Meltdowns[] running = {Meltdowns.of(level)};
            List<Vec3> places = new ArrayList<>();
            int chunks = level.getChunkSource().getLoadedChunksCount();
            long[] longest = {0};
            listening(e -> {
                places.add(e.getExplosion().center());
                e.getAffectedBlocks().removeIf(at -> claim.contains(at.getCenter()));
                helper.assertTrue(e.getAffectedEntities().isEmpty(), "a blast hits something");
            }, () -> {
                melt(helper, reactor);
                int restarts = 0;
                for (int i = 0; i < 5000 && !running[0].isEmpty(); i++) {
                    int had = running[0].blasts();
                    long start = System.nanoTime();
                    running[0].tick(level);
                    longest[0] = Math.max(longest[0], System.nanoTime() - start);
                    if (running[0].blasts() == had) continue;
                    restarts++;
                    CompoundTag saved = running[0].save(new CompoundTag(), level.registryAccess());
                    Meltdowns.of(level).clear();
                    running[0] = Meltdowns.load(saved, level.registryAccess());
                }
                helper.assertTrue(restarts >= Meltdowns.BLASTS - 1, restarts + " restarts");
            });
            Aetherworks.LOGGER.info("The longest tick of a meltdown took {} ms", longest[0] / 1_000_000.0);
            helper.assertTrue(running[0].isEmpty() && places.size() == Meltdowns.BLASTS && new HashSet<>(places).size() == Meltdowns.BLASTS, places.size() + " blasts at " + places);
            helper.assertTrue(places.stream().allMatch(p -> p.distanceTo(center.getCenter()) < 11), "blasts far away");
            helper.assertValueEqual(level.getChunkSource().getLoadedChunksCount(), chunks, "loaded chunks");

            var after = look(helper, middle, 26);
            Map<Item, Integer> lost = new HashMap<>();
            before.forEach((at, state) -> {
                boolean kept = state.equals(after.get(at));
                if (kept || at.equals(center) || at.equals(reactor.getBlockPos())) return;
                helper.assertFalse(state.is(Blocks.BEDROCK) || state.is(Blocks.MOVING_PISTON), state + " was broken");
                helper.assertFalse(claim.contains(at.getCenter()), state + " was broken in a claim");
                lost.merge(state.getBlock().asItem(), 1, Integer::sum);
            });
            helper.assertTrue(after.keySet().stream().allMatch(before::containsKey), "new blocks appeared");
            helper.assertTrue(lost.getOrDefault(ReactorContent.CASING.asItem(), 0) > 20 && lost.getOrDefault(Items.DIRT, 0) > 50, "hardly anything was broken: " + lost);
            for (Item item : lost.keySet()) helper.assertTrue(lying(helper, middle, 40, item) <= lost.get(item), "more " + item + " than there was");
            // All fuel comes back as spent aetherium, wherever the controller ended up.
            int inside = level.getBlockEntity(reactor.getBlockPos()) instanceof ReactorBlockEntity r ? spentIn(r) : 0;
            helper.assertValueEqual(inside + lying(helper, middle, 40, spentIngot()), 18, "spent ingots");
            helper.assertValueEqual(lying(helper, middle, 40, PartItems.FUEL_CELL.get()), 0, "fuel cells");
            int crystals = lying(helper, middle, 40, MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL));
            helper.assertTrue(level.getBlockState(center).isAir() && crystals >= Meltdowns.MIN_CRYSTALS && crystals <= Meltdowns.MAX_CRYSTALS, crystals + " crystals");
            helper.assertTrue(lying(helper, middle, 40, Items.DIAMOND) == 17 && thingsLeft(helper, middle) == 2, "things on the ground were lost");
        });
        clear(helper, middle, 26);
        helper.succeed();
    }

    /** Whoever takes the ruined core out during the blasts has the core, and no crystals as well. */
    @GameTest(template = "arena_large", batch = "reactor_mined")
    public static void minedCoresLeaveNoCrystals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH);
        for (boolean blocks : new boolean[]{false, true}) {
            ReactorBlockEntity reactor = build(helper, middle, Direction.NORTH);
            melting(helper, middle, true, blocks, () -> {
                fuel(reactor, 3);
                melt(helper, reactor);
                level.destroyBlock(helper.absolutePos(middle), true);
                Meltdowns meltdowns = Meltdowns.of(level);
                for (int i = 0; i < 500 && !meltdowns.isEmpty(); i++) meltdowns.tick(level);
                helper.assertTrue(meltdowns.isEmpty() && lying(helper, middle, 40, ReactorContent.RUINED_CORE.asItem()) == 1, "the mined core is lost");
                helper.assertValueEqual(lying(helper, middle, 40, MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL)), 0, "crystals");
            });
            clear(helper, middle, 5);
        }
        helper.succeed();
    }

    /** Far away from everyone, a meltdown waits. It loads nothing, and others in the level wait their turn. */
    @GameTest(template = "arena", batch = "reactor_waiting")
    public static void meltdownsWaitForTheirLand(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos far = helper.absolutePos(BlockPos.ZERO).offset(40_000, 80, 40_000);
        ListTag list = new ListTag();
        for (int i = 0; i < 2; i++) {
            CompoundTag one = new CompoundTag();
            one.put("Core", NbtUtils.writeBlockPos(far.offset(i * 100, 0, 0)));
            one.putInt("Countdown", i * 50);
            one.putInt("Next", 3);
            list.add(one);
        }
        CompoundTag tag = new CompoundTag();
        tag.put("Meltdowns", list);
        Meltdowns meltdowns = Meltdowns.load(tag, level.registryAccess());
        int chunks = level.getChunkSource().getLoadedChunksCount();
        for (int i = 0; i < 2000; i++) meltdowns.tick(level);
        helper.assertTrue(meltdowns.blasts() == 3 && level.getChunkSource().getLoadedChunksCount() == chunks && level.getChunkSource().getChunkNow(far.getX() >> 4, far.getZ() >> 4) == null, "it went on without its land");
        helper.assertValueEqual(meltdowns.save(new CompoundTag(), level.registryAccess()).getList("Meltdowns", 10).getCompound(1).getInt("Countdown"), 50, "the countdown in unloaded land");
        helper.assertTrue(Meltdowns.load(new CompoundTag(), level.registryAccess()).isEmpty(), "something out of nothing");
        helper.succeed();
    }

    private static CompoundTag meltdown(BlockPos core, int next, int cells) {
        CompoundTag tag = new CompoundTag();
        tag.put("Core", NbtUtils.writeBlockPos(core));
        tag.putInt("Next", next);
        tag.putInt("Cells", cells);
        return tag;
    }

    private static CompoundTag meltdowns(CompoundTag... entries) {
        ListTag list = new ListTag();
        list.addAll(List.of(entries));
        CompoundTag tag = new CompoundTag();
        tag.put("Meltdowns", list);
        return tag;
    }

    /** One that waits for its land holds up nobody else. Those that wait for another one still go off one by one, each after a warning. */
    @GameTest(template = "arena_large", batch = "reactor_queue")
    public static void waitingMeltdownsHoldUpNobody(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH), center = helper.absolutePos(middle), far = center.offset(40_000, 0, 40_000);
        ReactorBlockEntity reactor = build(helper, middle, Direction.NORTH);
        melting(helper, middle, true, false, () -> {
            // The one far away came first. Then one nearby that has a single blast left, and then the reactor.
            Meltdowns meltdowns = Meltdowns.load(meltdowns(meltdown(far, 3, 0), meltdown(center.above(8), Meltdowns.BLASTS - 1, 0)), level.registryAccess());
            level.getDataStorage().set("aetherworks_meltdowns", meltdowns);
            helper.assertTrue(Meltdowns.of(level) == meltdowns, "not the meltdowns of this level");
            fuel(reactor, 1);
            melt(helper, reactor);
            List<Integer> blasts = new ArrayList<>();
            int[] tick = {0};
            listening(e -> blasts.add(tick[0]), () -> {
                for (; tick[0] < 500; tick[0]++) meltdowns.tick(level);
            });
            helper.assertValueEqual(blasts.size(), 1 + Meltdowns.BLASTS, "blasts");
            helper.assertTrue(blasts.get(0) >= 99 && blasts.get(1) - blasts.get(0) >= 99, "no time to run: " + blasts);
            ListTag left = meltdowns.save(new CompoundTag(), level.registryAccess()).getList("Meltdowns", 10);
            helper.assertTrue(left.size() == 1 && left.getCompound(0).getInt("Next") == 3, "left over: " + left);
        });
        clear(helper, middle, 8);
        helper.succeed();
    }

    /** Whoever switches meltdowns off after a restart is spared the rest of the blasts, and keeps a core that was mended meanwhile. */
    @GameTest(template = "arena_large", batch = "reactor_switched_off")
    public static void switchedOffMeltdownsEnd(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH);
        helper.setBlock(middle, ReactorContent.CORE.get());
        melting(helper, middle, false, true, () -> {
            Meltdowns meltdowns = Meltdowns.load(meltdowns(meltdown(helper.absolutePos(middle), 2, 4), meltdown(helper.absolutePos(middle), 0, 0)), level.registryAccess());
            listening(e -> helper.fail("a blast"), () -> {
                for (int i = 0; i < 300; i++) meltdowns.tick(level);
            });
            helper.assertTrue(meltdowns.isEmpty(), "it still waits");
            helper.assertBlockPresent(ReactorContent.CORE.get(), middle);
            helper.assertValueEqual(lying(helper, middle, 10, spentIngot()), 4 * SPENT_PER_CELL, "spent ingots");
            helper.assertValueEqual(lying(helper, middle, 10, MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL)), 0, "crystals");
        });
        clear(helper, middle, 3);
        helper.succeed();
    }

    /** In real time, with players around: who sees the countdown, who is hurt, and who gets which advancement. */
    @GameTest(template = "arena_large", batch = "reactor_players", timeoutTicks = 400)
    public static void playersAreWarnedInTime(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos middle = MIDDLE.above(HIGH);
        ReactorBlockEntity reactor = build(helper, middle, Direction.NORTH);
        BlockPos pos = reactor.getBlockPos();
        helper.setBlock(middle.offset(0, -5, -6), Blocks.OBSIDIAN);
        ServerPlayer near = WellmawTests.player(helper, level, Vec3.atBottomCenterOf(helper.absolutePos(middle.offset(0, -4, -6))));
        fuel(reactor, CELLS);
        coolant(reactor);
        reactor.model.setSetting(100);
        run(reactor, 700);
        helper.assertTrue(has(near, ReactorContent.CONTROLLED_BURN) && !has(near, ReactorContent.CLOSE_CALL), "Controlled Burn");
        for (var tank : List.of(reactor.water, reactor.winterbreath)) tank.setFluid(FluidStack.EMPTY);
        heat(helper, reactor, ReactorModel.MAX_HEAT);
        run(reactor, 2);
        float[] health = {0};
        helper.startSequence().thenExecuteAfter(12, () -> {
            helper.assertTrue(ReactorAlarm.watchers(level, pos).contains(near), "no countdown to be seen");
            helper.assertTrue(helper.getBlockState(controller(middle, Direction.NORTH)).getValue(ReactorBlock.ALERT) == 3, "no red lamps");
            reactor.model.setSetting(0);
            health[0] = near.getHealth();
        }).thenExecuteAfter(25, () -> {
            helper.assertTrue(near.getHealth() < health[0], "steam does not hurt");
            // Held back, it does not go on, even without coolant.
            int left = reactor.model.countdown();
            run(reactor, 60);
            int held = reactor.model.countdown();
            run(reactor, 200);
            helper.assertTrue(left > 0 && held > 0 && reactor.model.countdown() == held, "the countdown is not held: " + left + ", " + held + ", " + reactor.model.countdown());
            coolant(reactor);
            run(reactor, 300);
            helper.assertTrue(reactor.model.countdown() == 0 && has(near, ReactorContent.CLOSE_CALL) && !has(near, ReactorContent.LOAD_BEARING), "Close Call");
        }).thenExecuteAfter(12, () -> {
            helper.assertTrue(ReactorAlarm.watchers(level, pos).isEmpty(), "the countdown is still shown");
            for (var tank : List.of(reactor.water, reactor.winterbreath)) tank.setFluid(FluidStack.EMPTY);
            near.setHealth(1000);
            melting(helper, middle, true, false, () -> {
                melt(helper, reactor);
                helper.assertTrue(has(near, ReactorContent.LOAD_BEARING), "That Was Load-Bearing");
                near.setHealth(1000);
                near.invulnerableTime = 0;
                Meltdowns meltdowns = Meltdowns.of(level);
                for (int i = 0; i < 500 && !meltdowns.isEmpty(); i++) meltdowns.tick(level);
                float hurt = 1000 - near.getHealth();
                // About seven blocks from the core, in the open.
                helper.assertTrue(hurt > 30 && hurt <= Meltdowns.DAMAGE, "hurt by " + hurt);
            });
            clear(helper, middle, 8);
            WellmawTests.leave(near);
        }).thenSucceed();
    }

    private static boolean has(ServerPlayer player, String name) {
        return player.getAdvancements().getOrStartProgress(player.server.getAdvancements().get(Aetherworks.id("progress/" + name))).isDone();
    }

    private ReactorTests() {}
}
