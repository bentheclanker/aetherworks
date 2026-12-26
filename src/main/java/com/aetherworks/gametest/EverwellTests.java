package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Preset;
import com.aetherworks.everwell.EverwellBlockEntity;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.everwell.EverwellMenu;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeKind;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.research.Facts;
import com.aetherworks.research.Journal;
import com.aetherworks.research.PlayerBook;
import com.aetherworks.research.Research;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Tests of the Everwell. Those that need a reactor or change the settings have a batch of their own. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class EverwellTests {
    private static final BlockPos ALTAR = new BlockPos(4, 2, 4), WELL = new BlockPos(4, 4, 4);
    private static final int[][] RING = {{-2, -2}, {0, -2}, {2, -2}, {2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}};

    private static EverwellBlockEntity well(GameTestHelper helper) {
        helper.setBlock(WELL, EverwellContent.EVERWELL.get());
        return helper.getBlockEntity(WELL);
    }

    private static ItemStack jar(NodeType type, int capacity) {
        return NodeJarItem.filled(new NodeContents(type, Collections.nCopies(6, 20), capacity, 0, false));
    }

    // ---- The ritual ----

    private static RitualRecipe recipe(GameTestHelper helper) {
        return (RitualRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id(EverwellContent.RITUAL)).orElseThrow(() -> new IllegalStateException("no ritual for the Everwell")).value();
    }

    /** An altar with everything on it and enough aether near it. Returns the altar. */
    private static AltarBlockEntity scene(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        clearNodes(helper);
        helper.setBlock(ALTAR, RitualContent.ALTAR.get());
        AltarBlockEntity altar = helper.getBlockEntity(ALTAR);
        RitualRecipe recipe = recipe(helper);
        altar.setItem(recipe.center().getItems()[0].copy());
        for (int i = 0; i < recipe.pedestals().size(); i++) {
            helper.setBlock(pedestal(i), RitualContent.PEDESTAL.get());
            ((PedestalBlockEntity) helper.getBlockEntity(pedestal(i))).setItem(recipe.pedestals().get(i).getItems()[0].copy());
        }
        helper.setBlock(ALTAR.above(3), NodeFeatureContent.NODE.get());
        ((NodeBlockEntity) helper.getBlockEntity(ALTAR.above(3))).setContents(new NodeContents(NodeType.STABLE, Collections.nCopies(6, 20), 1600, 1600, false));
        helper.assertTrue(ReactorAccess.runningNear(level, helper.absolutePos(ALTAR), EverwellContent.REACTOR_RANGE) == null, "another test left a reactor behind");
        return altar;
    }

    private static BlockPos pedestal(int i) {
        return ALTAR.offset(RING[i][0], 0, RING[i][1]);
    }

    private static void clearNodes(GameTestHelper helper) {
        for (NodeBlockEntity node : NodeIndex.within(helper.getLevel(), helper.absolutePos(ALTAR), 48)) helper.getLevel().setBlockAndUpdate(node.getBlockPos(), Blocks.AIR.defaultBlockState());
    }

    private static List<ItemStack> offerings(GameTestHelper helper) {
        List<ItemStack> found = new ArrayList<>();
        for (int i = 0; i < RING.length; i++) {
            ItemStack stack = ((PedestalBlockEntity) helper.getBlockEntity(pedestal(i))).item();
            if (!stack.isEmpty()) found.add(stack);
        }
        return found;
    }

    @GameTest(template = "arena", batch = "everwell_reactor")
    public static void ritualNeedsARunningReactor(GameTestHelper helper) {
        AltarBlockEntity altar = scene(helper);
        helper.runAfterDelay(5, () -> {
            assertRefused(helper, altar, "without a reactor");
            try (FakeReactor reactor = new FakeReactor(helper, ALTAR.east(EverwellContent.REACTOR_RANGE - 1), 0)) {
                reactor.steady = ReactorAccess.STEADY_TICKS - 1;
                assertRefused(helper, altar, "with a reactor that has only just started");
            }
            try (FakeReactor reactor = new FakeReactor(helper, ALTAR.east(EverwellContent.REACTOR_RANGE + 1), 0)) {
                assertRefused(helper, altar, "with a reactor too far away");
            }
            clearNodes(helper);
            helper.succeed();
        });
    }

    private static void assertRefused(GameTestHelper helper, AltarBlockEntity altar, String when) {
        String answer = altar.start().toString();
        helper.assertTrue(!altar.isActive() && answer.contains("everwell_needs_reactor"), "the altar said " + answer + " " + when);
        helper.assertTrue(offerings(helper).size() == 8 && !altar.item().isEmpty(), "something was used up " + when);
    }

    /** The reactor may stop once the ritual has begun. One Everwell comes out, and two empty buckets stay. */
    @GameTest(template = "arena", batch = "everwell_ritual", timeoutTicks = 200)
    public static void ritualMakesOneEverwell(GameTestHelper helper) {
        AltarBlockEntity altar = scene(helper);
        helper.startSequence().thenExecuteAfter(5, () -> {
            try (FakeReactor reactor = new FakeReactor(helper, ALTAR.east(EverwellContent.REACTOR_RANGE - 1), 5)) {
                String answer = altar.start().getString();
                helper.assertTrue(altar.isActive(), "the ritual did not start: " + answer);
                helper.assertValueEqual(reactor.energy, 5, "aether left in the reactor");
            }
        }).thenExecuteAfter(AltarBlockEntity.DURATION + 10, () -> {
            helper.assertFalse(altar.isActive(), "the ritual is still running");
            helper.assertTrue(ItemStack.matches(altar.item(), new ItemStack(EverwellContent.EVERWELL)), "the altar holds " + altar.item());
            List<ItemStack> left = offerings(helper);
            helper.assertTrue(left.size() == 2 && left.stream().allMatch(s -> s.is(Items.BUCKET)), "on the pedestals: " + left);
            clearNodes(helper);
        }).thenSucceed();
    }

    /** The ritual uses up the great node, so whoever saw the ritual or holds the Everwell need not study one of their own. */
    @GameTest(template = "arena", batch = "everwell_witness", timeoutTicks = 100)
    public static void aWitnessNeedsNoGreatNodeOfTheirOwn(GameTestHelper helper) {
        AltarBlockEntity altar = scene(helper);
        ServerPlayer host = ResearchTests.join(helper), guest = ResearchTests.join(helper);
        String jar = Facts.item(NodeFeatureContent.JAR.getId().toString());
        Research.grant(host.server, host.getUUID(), "great_node");
        for (String entry : List.of("safe_hands", "axiomite", "ascendant_core")) Research.grant(guest.server, guest.getUUID(), entry);
        Research.note(guest, List.of(jar));
        helper.assertFalse(Research.book(guest).done().contains("great_node"), "finished before the ritual");
        helper.runAfterDelay(5, () -> {
            try (FakeReactor reactor = new FakeReactor(helper, ALTAR.east(EverwellContent.REACTOR_RANGE - 1), 5)) {
                String answer = altar.start(host).getString();
                helper.assertTrue(altar.isActive() && reactor.energy == 5, "the ritual did not start: " + answer);
            }
            helper.assertFalse(Research.book(guest).facts().contains(Facts.GREAT_NODE), "the guest has studied the node");
            for (String entry : List.of("great_node", "everwell_offerings")) helper.assertTrue(Research.book(guest).done().contains(entry), entry + " is not finished for a witness");

            PlayerBook owner = new PlayerBook(UUID.randomUUID());
            owner.done.addAll(Journal.withParents("safe_hands"));
            owner.done.addAll(Journal.withParents("axiomite"));
            owner.facts.add(jar);
            owner.complete();
            helper.assertFalse(owner.done.contains("great_node"), "finished with an empty jar");
            owner.facts.add(Facts.item(EverwellContent.ITEM.getId().toString()));
            owner.complete();
            helper.assertTrue(owner.done.contains("great_node"), "the Everwell itself is not enough");

            helper.setBlock(ALTAR, Blocks.AIR);
            clearNodes(helper);
            ResearchTests.leave(host, guest);
            helper.succeed();
        });
    }

    /** The nodes give out when everything is used up, after a restart. All of it comes back, but no bucket for one that was taken meanwhile. */
    @GameTest(template = "arena", batch = "everwell_runs_dry", timeoutTicks = 200)
    public static void ritualThatRunsDryGivesEverythingBack(GameTestHelper helper) {
        AltarBlockEntity altar = scene(helper);
        List<ItemStack> before = offerings(helper);
        helper.startSequence().thenExecuteAfter(5, () -> {
            try (FakeReactor reactor = new FakeReactor(helper, ALTAR.east(EverwellContent.REACTOR_RANGE - 1), 5)) {
                String answer = altar.start().getString();
                helper.assertTrue(altar.isActive() && reactor.energy == 5, "the ritual did not start: " + answer);
            }
        }).thenExecuteAfter(93, () -> {
            List<ItemStack> left = offerings(helper);
            helper.assertTrue(altar.isActive() && left.size() == 2 && left.stream().allMatch(s -> s.is(Items.BUCKET)), "on the pedestals: " + left);
            var registries = helper.getLevel().registryAccess();
            altar.loadWithComponents(altar.saveWithFullMetadata(registries), registries);
            ((PedestalBlockEntity) helper.getBlockEntity(pedestal(2))).setItem(ItemStack.EMPTY);
            clearNodes(helper);
        }).thenExecuteAfter(3, () -> {
            helper.assertFalse(altar.isActive(), "the ritual goes on without aether");
            helper.assertTrue(altar.item().is(recipe(helper).center().getItems()[0].getItem()), "the altar holds " + altar.item());
            List<ItemStack> left = offerings(helper), back = new ArrayList<>();
            helper.assertTrue(left.size() == 1 && ItemStack.matches(left.getFirst(), before.get(6)), "on the pedestals: " + left);
            for (ItemEntity item : helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(ALTAR)).inflate(3))) back.add(item.getItem());
            for (int i = 0; i < before.size(); i++) {
                ItemStack wanted = before.get(i);
                if (i == 2 || i == 6) helper.assertTrue(back.stream().noneMatch(s -> ItemStack.isSameItemSameComponents(s, wanted)), "a second bucket: " + back);
                else helper.assertTrue(back.stream().anyMatch(s -> ItemStack.isSameItemSameComponents(s, wanted)), wanted + " is lost: " + back);
            }
            helper.assertValueEqual(back.stream().mapToInt(ItemStack::getCount).sum(), 6, "offerings given back");
        }).thenSucceed();
    }

    @GameTest(template = "arena")
    public static void ritualWantsALargeBrightNode(GameTestHelper helper) {
        RitualRecipe recipe = recipe(helper);
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        RitualRecipe.STREAM_CODEC.encode(buffer, recipe);
        // What clients are sent must ask for the same.
        for (RitualRecipe each : List.of(recipe, RitualRecipe.STREAM_CODEC.decode(buffer))) {
            var wanted = each.pedestals().stream().filter(i -> i.getItems()[0].is(NodeFeatureContent.JAR.get())).findFirst().orElseThrow();
            helper.assertTrue(wanted.test(jar(NodeType.BRIGHT, EverwellContent.NODE_CAPACITY)) && wanted.test(jar(NodeType.BRIGHT, NodeContents.ABSOLUTE_MAX)), "a large bright node is refused");
            helper.assertFalse(wanted.test(jar(NodeType.BRIGHT, EverwellContent.NODE_CAPACITY - 1)), "a node that is too small is accepted");
            helper.assertFalse(wanted.test(jar(NodeType.STABLE, NodeContents.ABSOLUTE_MAX)), "a stable node is accepted");
            helper.assertFalse(wanted.test(new ItemStack(NodeFeatureContent.JAR.get())) || wanted.test(ItemStack.EMPTY), "an empty jar is accepted");
            helper.assertTrue(wanted.test(wanted.getItems()[0]) && !wanted.isSimple(), "what JEI shows does not fit");
            helper.assertTrue(each.effect() == RitualRecipe.Effect.EVERWELL && each.pedestals().size() == 8 && each.result().is(EverwellContent.ITEM.get()), "not the ritual of the Everwell");
        }
        helper.succeed();
    }

    // ---- Aether ----

    private static IEnergyStorage side(GameTestHelper helper, @Nullable Direction side) {
        return helper.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, helper.absolutePos(WELL), side);
    }

    @GameTest(template = "arena")
    public static void eachSideHasItsOwnAllowance(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        int rate = well.rate();
        helper.assertValueEqual(rate, EverwellBlockEntity.POWER, "aether per tick on Challenging");
        takeAll(helper, rate);
        // Nobody can put any in, not even another well.
        for (Direction side : Direction.values()) helper.assertTrue(!side(helper, side).canReceive() && side(helper, side).receiveEnergy(1000, false) == 0, "the well took aether");
        // The next tick brings as much again.
        helper.runAfterDelay(1, () -> {
            takeAll(helper, rate);
            well.setOutput(50);
            helper.assertValueEqual(side(helper, Direction.UP).extractEnergy(1000, false), 0, "aether after the slider was moved down in the same tick");
        });
        helper.runAfterDelay(2, () -> takeAll(helper, rate / 2));
        helper.runAfterDelay(3, () -> {
            well.setOutput(0);
            for (Direction side : Direction.values()) helper.assertValueEqual(side(helper, side).extractEnergy(1000, false), 0, "aether with the slider at 0");
            helper.succeed();
        });
    }

    private static void takeAll(GameTestHelper helper, int rate) {
        for (Direction side : Direction.values()) {
            IEnergyStorage view = side(helper, side);
            helper.assertValueEqual(view.extractEnergy(Integer.MAX_VALUE, true), rate, "aether promised on side " + side);
            helper.assertValueEqual(view.extractEnergy(1000, false), 1000, "aether taken first on side " + side);
            // Asking again through a new view must not start a new allowance.
            helper.assertValueEqual(side(helper, side).extractEnergy(Integer.MAX_VALUE, false), rate - 1000, "aether taken next on side " + side);
            helper.assertValueEqual(view.extractEnergy(Integer.MAX_VALUE, false) + view.extractEnergy(-5, false), 0, "aether beyond the allowance on side " + side);
        }
        helper.assertValueEqual(side(helper, null).extractEnergy(1000, false), 0, "aether without a side, after the lower side was used up");
    }

    @GameTest(template = "arena", batch = "everwell_settings")
    public static void settingsNeverGoBeyondAConduit(GameTestHelper helper) {
        Preset before = AetherConfig.PRESET.get();
        try {
            AetherConfig.PRESET.set(Preset.RELAXED);
            helper.assertValueEqual(EverwellBlockEntity.fullRate(), 125_000, "aether on Relaxed");
            AetherConfig.PRESET.set(Preset.HARDCORE);
            helper.assertValueEqual(EverwellBlockEntity.fullRate(), 50_000, "aether on Hardcore");
        } finally {
            AetherConfig.PRESET.set(before);
        }
        helper.assertValueEqual(EverwellBlockEntity.MAX_POWER, 128_000, "aether through an advanced conduit");
        helper.succeed();
    }

    /** Counts how often it is asked. */
    private static final class CountingBattery extends MachineBlockEntity {
        int asked;

        CountingBattery(BlockPos pos, BlockState state) {
            super(pos, state);
        }

        @Override
        public IEnergyStorage energyView(@Nullable Direction side) {
            IEnergyStorage view = super.energyView(side);
            return view == null ? null : new IEnergyStorage() {
                @Override
                public int receiveEnergy(int max, boolean simulate) {
                    asked++;
                    return view.receiveEnergy(max, simulate);
                }

                @Override public int extractEnergy(int max, boolean simulate) { return view.extractEnergy(max, simulate); }
                @Override public int getEnergyStored() { return view.getEnergyStored(); }
                @Override public int getMaxEnergyStored() { return view.getMaxEnergyStored(); }
                @Override public boolean canExtract() { return view.canExtract(); }
                @Override public boolean canReceive() { return view.canReceive(); }
            };
        }
    }

    private static CountingBattery battery(GameTestHelper helper, BlockPos pos, Direction front) {
        BlockState state = ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, front);
        helper.setBlock(pos, state);
        CountingBattery battery = new CountingBattery(helper.absolutePos(pos), state);
        helper.getLevel().setBlockEntity(battery);
        return battery;
    }

    /** Fills what stands beside it, asks seldom once that is full, and notices soon when there is room again. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fullNeighboursAreAskedSeldom(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        CountingBattery battery = battery(helper, WELL.east(), Direction.EAST);
        int[] asked = new int[1];
        helper.startSequence().thenExecuteAfter(20, () -> {
            helper.assertValueEqual(battery.energy.stored(), battery.energy.capacity, "aether in the battery");
            asked[0] = battery.asked;
        }).thenExecuteAfter(100, () -> {
            helper.assertTrue(battery.asked - asked[0] <= 21, "a full battery was asked " + (battery.asked - asked[0]) + " times in 100 ticks");
            battery.energy.set(battery.energy.capacity - 5000);
        }).thenExecuteAfter(6, () -> {
            helper.assertValueEqual(battery.energy.stored(), battery.energy.capacity, "aether after some was used");
            well.setOutput(0);
            battery.energy.set(0);
        }).thenExecuteAfter(12, () -> helper.assertValueEqual(battery.energy.stored(), 0, "aether from a well that is switched off")).thenSucceed();
    }

    /**
     * Six fast conduits on one network, two of which also pull, and many machines. The network carries what it can and no more,
     * and what arrives is exactly what the well says it gave.
     */
    @GameTest(template = "arena_large", batch = "everwell_network", timeoutTicks = 200)
    public static void oneNetworkOnAllSidesGetsOnlyWhatItCanCarry(GameTestHelper helper) {
        BlockPos centre = new BlockPos(8, 5, 8);
        Block conduit = ModBlocks.conduit(PipeKind.POWER, ConduitTier.ADVANCED);
        // A shell of conduits around the well, and batteries on top.
        for (BlockPos at : BlockPos.betweenClosed(centre.offset(-1, -1, -1), centre.offset(1, 1, 1))) if (!at.equals(centre)) helper.setBlock(at, conduit);
        List<MachineBlockEntity> batteries = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) batteries.add(battery(helper, centre.offset(x, 2, z), Direction.NORTH));
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH))
            ((com.aetherworks.network.PipeBlockEntity) helper.getBlockEntity(centre.relative(side))).conduit(PipeKind.POWER).setMode(side.getOpposite(), com.aetherworks.network.SideSettings.Mode.EXTRACT);
        helper.setBlock(centre, EverwellContent.EVERWELL.get());
        helper.runAfterDelay(5, () -> {
            long first = batteries.stream().mapToLong(b -> b.energy.stored()).sum();
            helper.runAfterDelay(20, () -> {
                long gained = batteries.stream().mapToLong(b -> b.energy.stored()).sum() - first;
                helper.assertValueEqual(gained, 20L * EverwellBlockEntity.MAX_POWER, "aether that arrived in 20 ticks");
                helper.succeed();
            });
        });
    }

    // ---- Liquid Aether ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void makesABucketEachSecond(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        well.setOutput(0);
        IFluidHandler tank = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(WELL), Direction.NORTH);
        helper.assertValueEqual(tank.fill(ModFluids.LIQUID_AETHER.stack(1000), FluidAction.EXECUTE), 0, "Liquid Aether put in");
        int[] before = new int[1];
        helper.startSequence().thenExecuteAfter(5, () -> before[0] = well.fluidAmount()).thenExecuteAfter(40, () -> {
            helper.assertValueEqual(well.fluidAmount() - before[0], 2 * EverwellBlockEntity.FLUID_PER_SECOND, "mB made in two seconds");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            int held = well.fluidAmount();
            helper.useBlock(WELL, player);
            helper.assertTrue(player.getMainHandItem().is(ModFluids.LIQUID_AETHER.bucket().get()), "the bucket is " + player.getMainHandItem());
            helper.assertValueEqual(well.fluidAmount(), held - 1000, "mB after filling a bucket");
            helper.useBlock(WELL, player);
            helper.assertTrue(player.getMainHandItem().is(ModFluids.LIQUID_AETHER.bucket().get()) && well.fluidAmount() == held - 1000, "the bucket was emptied into the well");

            CompoundTag tag = well.saveWithFullMetadata(helper.getLevel().registryAccess());
            tag.putInt("LiquidAether", EverwellBlockEntity.FLUID_CAPACITY - 100);
            well.loadWithComponents(tag, helper.getLevel().registryAccess());
        }).thenExecuteAfter(20, () -> helper.assertValueEqual(well.fluidAmount(), EverwellBlockEntity.FLUID_CAPACITY, "mB in a full tank")).thenSucceed();
    }

    // ---- Keeping it ----

    @GameTest(template = "arena")
    public static void sliderAndTankAreSaved(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        EverwellMenu menu = new EverwellMenu(1, well);
        helper.assertTrue(menu.clickMenuButton(player, 37), "the slider does nothing");
        helper.assertFalse(menu.clickMenuButton(player, -1) || menu.clickMenuButton(player, 101), "the slider goes beyond its ends");
        helper.assertTrue(menu.output() == 37 && menu.full() == EverwellBlockEntity.fullRate(), "the screen shows " + menu.output() + "% of " + menu.full());
        helper.assertValueEqual(well.rate(), EverwellBlockEntity.fullRate() * 37 / 100, "aether at 37%");
        helper.runAfterDelay(15, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos at = helper.absolutePos(WELL);
            BlockEntity loaded = BlockEntity.loadStatic(at, level.getBlockState(at), well.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            helper.assertTrue(well.fluidAmount() > 0 && loaded instanceof EverwellBlockEntity again && again.output() == 37 && again.fluidAmount() == well.fluidAmount(), "slider or tank not saved");
            helper.succeed();
        });
    }

    /** By wrench, by hand and by an explosion: always one, with its setting and what it holds. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void isNeverLost(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        well.setOutput(20);
        helper.runAfterDelay(15, () -> {
            int fluid = well.fluidAmount();
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
            player.setShiftKeyDown(true);
            helper.useBlock(WELL, player);
            helper.assertBlockPresent(Blocks.AIR, WELL);
            helper.assertValueEqual(player.getInventory().countItem(EverwellContent.ITEM.get()), 1, "wells picked up");
            ItemStack item = player.getInventory().items.stream().filter(s -> s.is(EverwellContent.ITEM.get())).findFirst().orElseThrow();
            assertKept(helper, item, fluid);

            // Put down again, then dug up without a tool.
            helper.setBlock(WELL, EverwellContent.EVERWELL.get());
            EverwellBlockEntity again = helper.getBlockEntity(WELL);
            again.applyComponentsFromItemStack(item);
            helper.assertTrue(again.output() == 20 && again.fluidAmount() == fluid, "the well was put down with " + again.output() + "% and " + again.fluidAmount() + " mB");
            List<ItemStack> drops = Block.getDrops(helper.getBlockState(WELL), helper.getLevel(), helper.absolutePos(WELL), again, player, ItemStack.EMPTY);
            helper.assertValueEqual(drops.size(), 1, "drops");
            assertKept(helper, drops.getFirst(), fluid);
            helper.assertFalse(helper.getBlockState(WELL).requiresCorrectToolForDrops(), "digging it up by hand loses it");

            helper.getLevel().explode(null, helper.absolutePos(WELL).getX() + 1.5, helper.absolutePos(WELL).getY() + 0.5, helper.absolutePos(WELL).getZ() + 0.5, 3, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
            helper.assertBlockPresent(EverwellContent.EVERWELL.get(), WELL);

            ItemEntity lying = new ItemEntity(helper.getLevel(), 0, 0, 0, item.copy());
            var damage = helper.getLevel().damageSources();
            helper.assertTrue(!lying.hurt(damage.lava(), 100) && !lying.hurt(damage.explosion(null, null), 100) && lying.isAlive(), "the item can be destroyed");
            helper.assertTrue(lying.lifespan == Integer.MAX_VALUE, "the item disappears after " + lying.lifespan + " ticks");
            helper.succeed();
        });
    }

    private static void assertKept(GameTestHelper helper, ItemStack item, int fluid) {
        helper.assertTrue(fluid > 0 && item.getCount() == 1 && item.getOrDefault(EverwellContent.OUTPUT.get(), 100) == 20 && item.has(ModContent.FLUID.get()) && item.get(ModContent.FLUID.get()).getAmount() == fluid,
                "kept: " + item.getComponentsPatch() + " instead of 20% and " + fluid + " mB");
    }

    /** One with nothing special about it is like a new one, so that recipes and filters see no difference. */
    @GameTest(template = "arena")
    public static void aNewOneIsPlain(GameTestHelper helper) {
        EverwellBlockEntity well = well(helper);
        ItemStack item = new ItemStack(EverwellContent.EVERWELL);
        item.applyComponents(well.collectComponents());
        helper.assertTrue(ItemStack.matches(item, new ItemStack(EverwellContent.EVERWELL)), "a new well has " + item.getComponentsPatch());
        helper.assertTrue(helper.getLevel().getServer().getAdvancements().get(Aetherworks.id("progress/" + EverwellContent.ADVANCEMENT)) != null, "no advancement for the well");
        helper.succeed();
    }

    private EverwellTests() {}
}
