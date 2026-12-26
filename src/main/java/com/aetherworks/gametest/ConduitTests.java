package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.ConduitMenu;
import com.aetherworks.network.ConduitShape;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** Conduits that share blocks, and their colours, tiers, redstone and facades. Plain pipes are in {@link PipeTests}. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ConduitTests {
    private static BlockPos at(int x) {
        return new BlockPos(x, 2, 4);
    }

    private static PipeBlockEntity bundle(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos);
    }

    /** Conduits of all these kinds in one block. */
    private static PipeBlockEntity place(GameTestHelper helper, BlockPos pos, ConduitTier tier, PipeKind... kinds) {
        helper.setBlock(pos, ModBlocks.conduit(kinds[0], tier));
        PipeBlockEntity bundle = bundle(helper, pos);
        for (int i = 1; i < kinds.length; i++) bundle.add(kinds[i], kinds[i].hasTiers() ? tier : ConduitTier.BASIC);
        return bundle;
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.CHEST);
        return helper.getBlockEntity(pos);
    }

    private static TankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.TANK.get());
        return helper.getBlockEntity(pos);
    }

    private static MachineBlockEntity battery(GameTestHelper helper, BlockPos pos, Direction front) {
        helper.setBlock(pos, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, front));
        return helper.getBlockEntity(pos);
    }

    private static void use(GameTestHelper helper, Player player, ItemStack stack, BlockPos pos, Direction face) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos real = helper.absolutePos(pos);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(real), face, real, false)));
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void allKindsWorkInOneBlock(GameTestHelper helper) {
        PipeKind[] kinds = PipeKind.values();
        for (int x = 2; x <= 4; x++) place(helper, at(x), ConduitTier.BASIC, kinds);
        ChestBlockEntity from = chest(helper, at(1)), to = chest(helper, at(5));
        TankBlockEntity water = tank(helper, at(2).above()), aether = tank(helper, at(2).north());
        TankBlockEntity waterTo = tank(helper, at(4).above()), aetherTo = tank(helper, at(4).north());
        from.setItem(0, new ItemStack(Items.DIAMOND, 16));
        water.tank.fill(new FluidStack(Fluids.WATER, 2000), FluidAction.EXECUTE);
        aether.tank.fill(ModFluids.LIQUID_AETHER.stack(2000), FluidAction.EXECUTE);
        PipeBlockEntity start = bundle(helper, at(2)), end = bundle(helper, at(4));
        start.conduit(PipeKind.ITEM).setMode(Direction.WEST, Mode.EXTRACT);
        start.conduit(PipeKind.FLUID).setMode(Direction.UP, Mode.EXTRACT);
        start.conduit(PipeKind.FLUID).setMode(Direction.NORTH, Mode.OFF);
        start.conduit(PipeKind.AETHER).setMode(Direction.NORTH, Mode.EXTRACT);
        end.conduit(PipeKind.FLUID).setMode(Direction.NORTH, Mode.OFF);
        // An empty tank takes any fluid, so keep the aether away from the ones for water.
        start.conduit(PipeKind.AETHER).setMode(Direction.UP, Mode.OFF);
        end.conduit(PipeKind.AETHER).setMode(Direction.UP, Mode.OFF);
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(to.countItem(Items.DIAMOND), 16, "diamonds delivered");
            helper.assertValueEqual(waterTo.tank.getFluidAmount(), 2000, "water delivered");
            helper.assertTrue(aetherTo.tank.getFluid().is(ModFluids.LIQUID_AETHER.source().get()), "the wrong fluid in the aether tank");
            helper.assertValueEqual(aetherTo.tank.getFluidAmount(), 2000, "Liquid Aether delivered");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void aetherConduitRefusesOtherFluids(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, at(4));
        var view = place(helper, at(3), ConduitTier.BASIC, PipeKind.AETHER).fluidView(null);
        helper.assertValueEqual(view.fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE), 0, "water accepted");
        helper.assertValueEqual(view.fill(ModFluids.LIQUID_AETHER.stack(500), FluidAction.EXECUTE), 500, "Liquid Aether accepted");
        helper.assertValueEqual(to.tank.getFluidAmount(), 500, "Liquid Aether delivered");
        helper.succeed();
    }

    /** Both fluid conduits of a block lead to one tank, whose space must only be promised once. */
    @GameTest(template = "arena")
    public static void sharedBlockPromisesOnlyRealSpace(GameTestHelper helper) {
        tank(helper, at(4));
        var view = place(helper, at(3), ConduitTier.BASIC, PipeKind.FLUID, PipeKind.AETHER).fluidView(null);
        FluidStack offer = ModFluids.LIQUID_AETHER.stack(TankBlockEntity.CAPACITY * 2);
        int promised = view.fill(offer, FluidAction.SIMULATE);
        helper.assertValueEqual(promised, TankBlockEntity.CAPACITY, "space promised");
        helper.assertValueEqual(view.fill(offer, FluidAction.EXECUTE), promised, "fluid accepted");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void coloursKeepRoutesApart(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) place(helper, at(x), ConduitTier.BASIC, PipeKind.ITEM);
        ChestBlockEntity redFrom = chest(helper, at(2).above()), blueFrom = chest(helper, at(1));
        ChestBlockEntity redTo = chest(helper, at(4).above()), blueTo = chest(helper, at(5));
        redFrom.setItem(0, new ItemStack(Items.APPLE, 16));
        blueFrom.setItem(0, new ItemStack(Items.LAPIS_LAZULI, 16));
        Conduit start = bundle(helper, at(2)).first(), end = bundle(helper, at(4)).first();
        start.change(Direction.UP, s -> { s.mode = Mode.EXTRACT; s.channel = 14; });
        start.change(Direction.WEST, s -> { s.mode = Mode.EXTRACT; s.channel = 11; });
        end.change(Direction.UP, s -> s.channel = 14);
        end.change(Direction.EAST, s -> s.channel = 11);
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(redTo.countItem(Items.APPLE), 16, "apples on the red route");
            helper.assertValueEqual(blueTo.countItem(Items.LAPIS_LAZULI), 16, "lapis on the blue route");
            helper.succeed();
        });
    }

    /** A network moves as much as its slowest conduit allows, however many times it is used in one tick. */
    @GameTest(template = "arena")
    public static void tiersLimitPower(GameTestHelper helper) {
        battery(helper, at(5), Direction.EAST);
        for (int x = 2; x <= 4; x++) place(helper, at(x), ConduitTier.IMPROVED, PipeKind.POWER);
        var view = bundle(helper, at(2)).energyView(null);
        long limit = PipeNetworks.CONDUIT_LIMIT * ConduitTier.IMPROVED.speed;
        helper.assertValueEqual(view.insert(200_000, false), limit, "moved by improved conduits");
        helper.assertValueEqual(view.insert(200_000, false), 0L, "moved again in the same tick");
        helper.runAfterDelay(1, () -> {
            bundle(helper, at(3)).add(PipeKind.POWER, ConduitTier.BASIC);
            helper.assertValueEqual(view.insert(200_000, false), (long) PipeNetworks.CONDUIT_LIMIT, "moved past a basic conduit");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void fasterPipesMoveMore(GameTestHelper helper) {
        ChestBlockEntity from = chest(helper, at(1)), to = chest(helper, at(3));
        for (int i = 0; i < 27; i++) from.setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        place(helper, at(2), ConduitTier.ADVANCED, PipeKind.ITEM).first().setMode(Direction.WEST, Mode.EXTRACT);
        helper.onEachTick(() -> helper.assertValueEqual(from.countItem(Items.COBBLESTONE) + to.countItem(Items.COBBLESTONE), 27 * 64, "total items"));
        helper.runAfterDelay(45, () -> {
            int moved = to.countItem(Items.COBBLESTONE), once = Conduit.ITEMS_PER_MOVE * ConduitTier.ADVANCED.speed;
            helper.assertTrue(moved >= 4 * once && moved <= 5 * once, "moved " + moved + " items");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void powerCanBeExtracted(GameTestHelper helper) {
        MachineBlockEntity from = battery(helper, at(1), Direction.EAST), to = battery(helper, at(4), Direction.EAST);
        from.energy.add(5000, false);
        for (int x = 2; x <= 3; x++) place(helper, at(x), ConduitTier.BASIC, PipeKind.POWER);
        int total = 5000;
        bundle(helper, at(2)).first().setMode(Direction.WEST, Mode.EXTRACT);
        helper.runAfterDelay(20, () -> {
            helper.assertValueEqual(from.energy.stored() + to.energy.stored(), total, "total aether");
            helper.assertValueEqual(to.energy.stored(), total, "aether delivered");
            helper.succeed();
        });
    }

    // ---- Redstone ----

    private static void lever(GameTestHelper helper, BlockPos pos, boolean on) {
        helper.setBlock(pos, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR).setValue(LeverBlock.POWERED, on));
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void redstoneTravelsInItsColour(GameTestHelper helper) {
        for (int x = 2; x <= 5; x++) place(helper, at(x), ConduitTier.BASIC, PipeKind.REDSTONE);
        BlockPos same = at(6), other = at(5).north();
        helper.setBlock(same, Blocks.REDSTONE_LAMP);
        helper.setBlock(other, Blocks.REDSTONE_LAMP);
        bundle(helper, at(2)).first().change(Direction.WEST, s -> { s.mode = Mode.EXTRACT; s.channel = 5; });
        bundle(helper, at(5)).first().change(Direction.EAST, s -> s.channel = 5);
        lever(helper, at(1), true);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockProperty(same, RedstoneLampBlock.LIT, true);
            helper.assertBlockProperty(other, RedstoneLampBlock.LIT, false);
            lever(helper, at(1), false);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertBlockProperty(same, RedstoneLampBlock.LIT, false);
            lever(helper, at(1), true);
        });
        // Cutting the line ends the signal behind the cut.
        helper.runAfterDelay(40, () -> {
            helper.assertBlockProperty(same, RedstoneLampBlock.LIT, true);
            helper.setBlock(at(4), Blocks.AIR);
        });
        helper.runAfterDelay(55, () -> {
            helper.assertBlockProperty(same, RedstoneLampBlock.LIT, false);
            helper.succeed();
        });
    }

    /** A network that reads the block it lights must not keep itself on. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void redstoneDoesNotFeedItself(GameTestHelper helper) {
        PipeBlockEntity pipe = place(helper, at(3), ConduitTier.BASIC, PipeKind.REDSTONE);
        helper.setBlock(at(4), Blocks.STONE);
        place(helper, at(4).above(), ConduitTier.BASIC, PipeKind.REDSTONE).first().setMode(Direction.DOWN, Mode.EXTRACT);
        place(helper, at(3).above(), ConduitTier.BASIC, PipeKind.REDSTONE);
        pipe.first().setMode(Direction.WEST, Mode.EXTRACT);
        lever(helper, at(2), true);
        BlockPos lamp = at(3).north();
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
            lever(helper, at(2), false);
        });
        helper.runAfterDelay(25, () -> {
            helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void removingARedstoneConduitEndsItsSignal(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.REDSTONE, PipeKind.ITEM);
        bundle.conduit(PipeKind.REDSTONE).setMode(Direction.WEST, Mode.EXTRACT);
        helper.setBlock(at(4), Blocks.REDSTONE_LAMP);
        lever(helper, at(2), true);
        helper.runAfterDelay(10, () -> {
            helper.assertBlockProperty(at(4), RedstoneLampBlock.LIT, true);
            bundle.remove(PipeKind.REDSTONE);
            helper.assertBlockPresent(ModBlocks.ITEM_PIPE.get(), at(3));
        });
        helper.runAfterDelay(20, () -> {
            helper.assertBlockProperty(at(4), RedstoneLampBlock.LIT, false);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void redstoneSwitchesSides(GameTestHelper helper) {
        ChestBlockEntity from = chest(helper, at(1)), to = chest(helper, at(3));
        from.setItem(0, new ItemStack(Items.DIRT, 64));
        Conduit pipe = place(helper, at(2), ConduitTier.BASIC, PipeKind.ITEM).first();
        pipe.change(Direction.WEST, s -> { s.mode = Mode.EXTRACT; s.control = Control.WITH_SIGNAL; });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(to.isEmpty(), "items moved without a signal");
            helper.setBlock(at(2).above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAfterDelay(60, () -> {
            helper.assertFalse(to.isEmpty(), "no items moved with a signal");
            pipe.change(Direction.WEST, s -> s.control = Control.WITHOUT_SIGNAL);
            int moved = to.countItem(Items.DIRT);
            helper.runAfterDelay(25, () -> {
                helper.assertValueEqual(to.countItem(Items.DIRT), moved, "items moved although a signal forbids it");
                helper.succeed();
            });
        });
    }

    /** With a redstone conduit in the block, only the chosen colour counts. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void sidesObeyTheChosenColour(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, at(4));
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.FLUID, PipeKind.REDSTONE);
        bundle.conduit(PipeKind.REDSTONE).change(Direction.WEST, s -> { s.mode = Mode.EXTRACT; s.channel = 3; });
        bundle.conduit(PipeKind.FLUID).change(Direction.EAST, s -> { s.control = Control.WITH_SIGNAL; s.signal = 4; });
        lever(helper, at(2), true);
        helper.runAfterDelay(10, () -> {
            FluidStack water = new FluidStack(Fluids.WATER, 100);
            helper.assertValueEqual(bundle.fluidView(null).fill(water, FluidAction.EXECUTE), 0, "water moved by the wrong colour");
            bundle.conduit(PipeKind.FLUID).change(Direction.EAST, s -> s.signal = 3);
            helper.assertValueEqual(bundle.fluidView(null).fill(water, FluidAction.EXECUTE), 100, "water moved by the right colour");
            helper.assertValueEqual(to.tank.getFluidAmount(), 100, "water delivered");
            helper.succeed();
        });
    }

    // ---- Building ----

    @GameTest(template = "arena")
    public static void itemsAddToABlockAndSwapTiers(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(at(3), ModBlocks.ITEM_PIPE.get());
        ItemStack fluid = new ItemStack(ModBlocks.FLUID_PIPE, 2);
        use(helper, player, fluid, at(3), Direction.EAST);
        PipeBlockEntity bundle = bundle(helper, at(3));
        helper.assertTrue(bundle.conduit(PipeKind.FLUID) != null, "the fluid pipe did not join");
        helper.assertValueEqual(fluid.getCount(), 1, "fluid pipes left");
        use(helper, player, fluid, at(3), Direction.EAST);
        helper.assertBlockPresent(ModBlocks.FLUID_PIPE.get(), at(4));
        helper.assertTrue(fluid.isEmpty(), "the second pipe was not used up");

        bundle.conduit(PipeKind.ITEM).cyclePriority(Direction.UP);
        player.setShiftKeyDown(true);
        use(helper, player, new ItemStack(ModBlocks.conduit(PipeKind.ITEM, ConduitTier.ADVANCED)), at(3), Direction.EAST);
        Conduit swapped = bundle(helper, at(3)).conduit(PipeKind.ITEM);
        helper.assertValueEqual(swapped.tier, ConduitTier.ADVANCED, "tier");
        helper.assertValueEqual(swapped.priority(Direction.UP), 1, "priority kept");
        helper.assertTrue(bundle(helper, at(3)).conduit(PipeKind.FLUID) != null, "the fluid pipe was lost");
        helper.assertTrue(player.getInventory().contains(new ItemStack(ModBlocks.ITEM_PIPE)), "the old pipe was not returned");
        helper.succeed();
    }

    /** The facade comes off first, then single conduits, and nothing is lost on the way. */
    @GameTest(template = "arena")
    public static void breakingTakesOnePartAtATime(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM, PipeKind.FLUID);
        bundle.setFacade(Blocks.STONE.defaultBlockState());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(at(3));
        for (int parts = 2; parts > 0; parts--) {
            var state = helper.getLevel().getBlockState(pos);
            helper.assertFalse(state.onDestroyedByPlayer(helper.getLevel(), pos, player, true, Fluids.EMPTY.defaultFluidState()), "the whole block went");
            helper.assertTrue(bundle.facade() == null, "the facade is still there");
        }
        helper.assertValueEqual(bundle.conduits().size(), 1, "conduits left");
        helper.assertItemEntityCountIs(ModItems.FACADE.get(), at(3), 2, 1);
        helper.assertItemEntityPresent(bundle.conduit(PipeKind.ITEM) == null ? ModBlocks.ITEM_PIPE.asItem() : ModBlocks.FLUID_PIPE.asItem(), at(3), 2);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void destroyedBlocksDropEverything(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.IMPROVED, PipeKind.values());
        bundle.setFacade(Blocks.STONE.defaultBlockState());
        helper.getLevel().destroyBlock(helper.absolutePos(at(3)), true);
        for (PipeKind kind : PipeKind.values())
            helper.assertItemEntityCountIs(ModBlocks.conduit(kind, kind.hasTiers() ? ConduitTier.IMPROVED : ConduitTier.BASIC).asItem(), at(3), 2, 1);
        helper.assertItemEntityCountIs(ModItems.FACADE.get(), at(3), 2, 1);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void facadeNeedsAFullBlock(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack facades = new ItemStack(ModItems.FACADE.get(), 3);
        BlockPos pos = helper.absolutePos(at(3));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, facades);
        for (var sample : List.of(Items.AIR, Items.OAK_FENCE, Items.CHEST, Items.STICK)) {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(sample));
            helper.getLevel().getBlockState(pos).useItemOn(facades, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(bundle.facade() == null, "a facade copied " + sample);
        }
        for (Block look : List.of(Blocks.OAK_PLANKS, Blocks.GLASS)) {
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(look));
            helper.getLevel().getBlockState(pos).useItemOn(facades, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(bundle.facade() != null && bundle.facade().is(look), "the facade does not look like " + look);
        }
        helper.assertValueEqual(facades.getCount(), 2, "facades left");
        helper.succeed();
    }

    /** No kind cuts through another, whichever way they go. */
    @GameTest(template = "arena")
    public static void conduitsNeverOverlap(GameTestHelper helper) {
        for (PipeKind a : PipeKind.values())
            for (PipeKind b : PipeKind.values())
                if (a != b) for (AABB first : boxes(a)) for (AABB second : boxes(b))
                    helper.assertFalse(first.deflate(1e-6).intersects(second), a + " cuts through " + b);
        for (PipeKind kind : PipeKind.values())
            for (AABB box : boxes(kind)) helper.assertTrue(new AABB(0, 0, 0, 16, 16, 16).inflate(1e-6).contains(box.getMinPosition()) && new AABB(0, 0, 0, 16, 16, 16).inflate(1e-6).contains(box.getMaxPosition()), kind + " leaves its block");
        helper.succeed();
    }

    private static List<AABB> boxes(PipeKind kind) {
        List<AABB> boxes = new java.util.ArrayList<>(List.of(ConduitShape.core(kind, false)));
        for (Direction side : Direction.values()) boxes.add(ConduitShape.arm(kind, false, side));
        return boxes;
    }

    // ---- Settings and saving ----

    @GameTest(template = "arena")
    public static void everythingSurvivesSaving(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.ADVANCED, PipeKind.values());
        bundle.conduit(PipeKind.ITEM).change(Direction.UP, s -> {
            s.mode = Mode.BOTH; s.priority = 7; s.channel = 15; s.control = Control.WITHOUT_SIGNAL; s.signal = 12; s.deny = true; s.exact = true;
            s.filter[8] = new ItemStack(Items.DIAMOND);
        });
        bundle.setFacade(Blocks.OAK_LOG.defaultBlockState());
        CompoundTag saved = bundle.saveWithoutMetadata(registries);
        helper.setBlock(at(3), Blocks.AIR);
        helper.setBlock(at(3), ModBlocks.ITEM_PIPE.get());
        PipeBlockEntity after = bundle(helper, at(3));
        after.loadWithComponents(saved, registries);
        helper.assertValueEqual(after.conduits().size(), PipeKind.values().length, "conduits");
        helper.assertValueEqual(after.conduit(PipeKind.POWER).tier, ConduitTier.ADVANCED, "tier");
        helper.assertTrue(after.facade() != null && after.facade().is(Blocks.OAK_LOG), "the facade was forgotten");
        helper.assertValueEqual(after.saveWithoutMetadata(registries), saved, "saved again");
        helper.succeed();
    }

    /** Pipes placed with the first version of the mod keep their settings. */
    @GameTest(template = "arena")
    public static void oldPipesKeepTheirSettings(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag old = new CompoundTag();
        old.putIntArray("Modes", new int[]{0, 1, 2, 0, 0, 0});
        old.putIntArray("Priorities", new int[]{0, 0, 0, 4, 0, 0});
        ListTag filters = new ListTag();
        for (int i = 0; i < 6; i++) filters.add((i == 3 ? new ItemStack(Items.LAVA_BUCKET) : ItemStack.EMPTY).saveOptional(registries));
        old.put("Filters", filters);
        helper.setBlock(at(3), ModBlocks.FLUID_PIPE.get());
        bundle(helper, at(3)).loadWithComponents(old, registries);
        Conduit pipe = bundle(helper, at(3)).first();
        helper.assertValueEqual(pipe.kind, PipeKind.FLUID, "kind");
        helper.assertValueEqual(pipe.mode(Direction.UP), Mode.EXTRACT, "top side");
        helper.assertValueEqual(pipe.mode(Direction.NORTH), Mode.OFF, "north side");
        helper.assertValueEqual(pipe.priority(Direction.SOUTH), 4, "south priority");
        helper.assertTrue(pipe.side(Direction.SOUTH).allows(new FluidStack(Fluids.LAVA, 1)), "lava refused");
        helper.assertFalse(pipe.side(Direction.SOUTH).allows(new FluidStack(Fluids.WATER, 1)), "water accepted past a lava filter");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void screenChangesSettingsWithoutUsingItems(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM, PipeKind.FLUID);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(9, new ItemStack(Items.DIAMOND, 5));
        ConduitMenu menu = new ConduitMenu(1, player.getInventory(), bundle, PipeKind.ITEM, Direction.UP);
        menu.clickMenuButton(player, ConduitMenu.SIDE + Direction.EAST.ordinal());
        menu.clickMenuButton(player, ConduitMenu.MODE);
        menu.clickMenuButton(player, ConduitMenu.CHANNEL_DOWN);
        Conduit items = bundle.conduit(PipeKind.ITEM);
        helper.assertValueEqual(items.mode(Direction.EAST), Mode.EXTRACT, "mode");
        helper.assertValueEqual(items.channel(Direction.EAST), 15, "colour");
        helper.assertValueEqual(items.mode(Direction.UP), Mode.INSERT, "mode of the other side");

        menu.quickMoveStack(player, 9);
        helper.assertTrue(items.side(Direction.EAST).filter[0].is(Items.DIAMOND), "shift-click added no sample");
        for (ClickType type : ClickType.values()) for (int button = 0; button < 2; button++) if (type != ClickType.PICKUP) menu.clicked(0, button, type, player);
        helper.assertTrue(menu.getCarried().isEmpty(), "a sample was taken out of the filter");
        menu.setCarried(new ItemStack(Items.APPLE, 3));
        menu.clicked(1, 0, ClickType.PICKUP, player);
        helper.assertValueEqual(menu.getCarried().getCount(), 3, "held items");
        helper.assertValueEqual(items.side(Direction.EAST).filter[1].getCount(), 1, "sample");
        helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "diamonds in the inventory");

        helper.assertFalse(menu.clickMenuButton(player, ConduitMenu.KIND + PipeKind.POWER.ordinal()), "a conduit that is not there was chosen");
        menu.clickMenuButton(player, ConduitMenu.KIND + PipeKind.FLUID.ordinal());
        menu.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertFalse(bundle.conduit(PipeKind.FLUID).side(Direction.EAST).hasFilter(), "an apple was accepted as a fluid");
        helper.succeed();
    }

    // ---- Found in review ----

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void waterDoesNotWashConduitsAway(GameTestHelper helper) {
        place(helper, at(3), ConduitTier.BASIC, PipeKind.values());
        place(helper, at(3).north(), ConduitTier.BASIC, PipeKind.ITEM);
        helper.setBlock(at(4), Blocks.WATER);
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(bundle(helper, at(3)).conduits().size(), PipeKind.values().length, "conduits left");
            helper.assertBlockPresent(ModBlocks.ITEM_PIPE.get(), at(3).north());
            helper.setBlock(at(4), Blocks.AIR);
            helper.succeed();
        });
    }

    /** One conduit reads the dust and another of the same network lights it. */
    @GameTest(template = "arena", timeoutTicks = 150)
    public static void networksLetGoOfDust(GameTestHelper helper) {
        BlockPos dust = at(3), lamp = at(5);
        lever(helper, at(1), false);
        for (int x = 2; x <= 3; x++) helper.setBlock(at(x), Blocks.REDSTONE_WIRE);
        place(helper, at(4), ConduitTier.BASIC, PipeKind.REDSTONE).first().setMode(Direction.WEST, Mode.EXTRACT);
        place(helper, at(4).north(), ConduitTier.BASIC, PipeKind.REDSTONE);
        place(helper, dust.north(), ConduitTier.BASIC, PipeKind.REDSTONE);
        helper.setBlock(lamp, Blocks.REDSTONE_LAMP);
        BlockPos below = helper.absolutePos(at(1));
        helper.runAfterDelay(5, () -> {
            lever(helper, at(1), true);
            helper.getLevel().updateNeighborsAt(below, Blocks.LEVER);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, true);
            lever(helper, at(1), false);
        });
        helper.runAfterDelay(80, () -> {
            helper.assertBlockProperty(lamp, RedstoneLampBlock.LIT, false);
            helper.assertBlockProperty(dust, net.minecraft.world.level.block.RedStoneWireBlock.POWER, 0);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 60)
    public static void takingOffAFacadeDropsWhatStoodOnIt(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM);
        bundle.setFacade(Blocks.STONE.defaultBlockState());
        helper.setBlock(at(3).above(), Blocks.TORCH);
        helper.assertBlockPresent(Blocks.TORCH, at(3).above());
        bundle.setFacade(null);
        helper.runAfterDelay(3, () -> {
            helper.assertBlockPresent(Blocks.AIR, at(3).above());
            helper.killAllEntities();
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void adventurersCannotAddFacades(GameTestHelper helper) {
        PipeBlockEntity bundle = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(at(3));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE));
        ItemStack facade = new ItemStack(ModItems.FACADE.get());
        player.getAbilities().mayBuild = false;
        helper.getBlockState(at(3)).useItemOn(facade, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(bundle.facade() == null, "an adventurer built a facade");
        player.getAbilities().mayBuild = true;
        helper.getBlockState(at(3)).useItemOn(facade, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        helper.assertTrue(bundle.facade() != null, "the facade did not work at all");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void powerFollowsPriority(GameTestHelper helper) {
        MachineBlockEntity plain = battery(helper, at(3).north(), Direction.NORTH), important = battery(helper, at(3).south(), Direction.SOUTH);
        Conduit conduit = place(helper, at(3), ConduitTier.BASIC, PipeKind.POWER).first();
        conduit.change(Direction.SOUTH, s -> s.priority = 5);
        important.energy.set(important.energy.capacity - 600);
        for (int i = 0; i < 2; i++) helper.assertValueEqual(conduit.energyView(null).insert(500, false), 500L, "moved");
        helper.assertValueEqual(important.energy.stored(), important.energy.capacity, "aether in the battery with priority");
        helper.assertValueEqual(plain.energy.stored(), 400, "aether in the other battery");
        helper.succeed();
    }

    /** An offer far above the limit is cut before it is shared, or the first battery would get everything. */
    @GameTest(template = "arena")
    public static void hugeOffersAreSharedEvenly(GameTestHelper helper) {
        List<MachineBlockEntity> batteries = new ArrayList<>();
        for (Direction side : Direction.Plane.HORIZONTAL) batteries.add(battery(helper, at(3).relative(side), side));
        var view = place(helper, at(3), ConduitTier.BASIC, PipeKind.POWER).energyView(null);
        helper.assertValueEqual(view.insert(200_000, true), (long) PipeNetworks.CONDUIT_LIMIT, "promised");
        helper.assertValueEqual(view.insert(200_000, false), (long) PipeNetworks.CONDUIT_LIMIT, "moved");
        for (MachineBlockEntity battery : batteries) helper.assertValueEqual(battery.energy.stored(), 2000, "aether in each battery");
        helper.succeed();
    }

    /** A tap with a one-way side splits the line in two, and the slow half still slows it down. */
    @GameTest(template = "arena")
    public static void everyNetworkOnTheWayLimitsPower(GameTestHelper helper) {
        place(helper, at(2), ConduitTier.ADVANCED, PipeKind.POWER);
        helper.setBlock(at(3), ModBlocks.MACHINES.get(MachineType.NODE_TAP).get());
        MachineBlockEntity tap = helper.getBlockEntity(at(3));
        tap.items.setStackInSlot(tap.type.firstUpgrade(), new ItemStack(ModItems.CONDUIT_UPGRADE.get()));
        while (tap.side(Direction.WEST) != com.aetherworks.machine.SideMode.INPUT) tap.cycleSide(Direction.WEST);
        place(helper, at(4), ConduitTier.BASIC, PipeKind.POWER);
        battery(helper, at(5), Direction.EAST);
        var fast = bundle(helper, at(2)).energyView(null);
        helper.assertValueEqual(fast.insert(100_000, true), (long) PipeNetworks.CONDUIT_LIMIT, "promised");
        helper.assertValueEqual(fast.insert(100_000, false), (long) PipeNetworks.CONDUIT_LIMIT, "moved");
        helper.assertValueEqual(bundle(helper, at(4)).energyView(null).insert(1000, false), 0L, "moved by the slow half after that");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void samplesStaySmall(GameTestHelper helper) {
        Conduit pipe = place(helper, at(3), ConduitTier.BASIC, PipeKind.ITEM).first();
        ItemStack book = new ItemStack(Items.WRITABLE_BOOK), sword = new ItemStack(Items.DIAMOND_SWORD);
        var pages = java.util.stream.IntStream.range(0, 50).mapToObj(i -> net.minecraft.server.network.Filterable.passThrough("x".repeat(1000))).toList();
        book.set(net.minecraft.core.component.DataComponents.WRITABLE_BOOK_CONTENT, new net.minecraft.world.item.component.WritableBookContent(pages));
        sword.setDamageValue(7);
        pipe.setFilter(Direction.UP, book);
        pipe.setFilter(Direction.DOWN, sword);
        helper.assertTrue(ItemStack.matches(pipe.side(Direction.UP).filter[0], new ItemStack(Items.WRITABLE_BOOK)), "a sample kept 50 pages");
        helper.assertTrue(ItemStack.matches(pipe.side(Direction.DOWN).filter[0], sword), "a sample lost its damage");
        helper.succeed();
    }

    /** Loading a long redstone line must not take longer for each conduit the longer the line is. */
    @GameTest(template = "arena")
    public static void redstoneUpdatesOncePerTick(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) place(helper, new BlockPos(x, 2, z), ConduitTier.BASIC, PipeKind.REDSTONE);
        helper.runAfterDelay(3, () -> {
            var network = PipeNetworks.get(bundle(helper, at(3)).first());
            for (int x = 0; x < 8; x++) for (int z = 0; z < 8; z++) helper.getBlockState(new BlockPos(x, 2, z)).tick(helper.getLevel(), helper.absolutePos(new BlockPos(x, 2, z)), helper.getLevel().random);
            helper.assertTrue(PipeNetworks.get(bundle(helper, at(3)).first()) == network, "the network was built again");
            helper.succeed();
        });
    }

    private ConduitTests() {}

    /** The other half of the chest is in a chunk that is not loaded. A look at it loads nothing, and the arm appears when that chunk is there. */
    @GameTest(template = "arena", timeoutTicks = 60_000)
    public static void halfLoadedChestsWaitForTheirOtherHalf(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ChunkPos forced = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(0, 0, 512 * 19));
        // Around a forced chunk two more are loaded.
        BlockPos chest = new ChunkPos(forced.x + 2, forced.z).getBlockAt(15, 200, 8), half = chest.east(), at = chest.west();
        int quiet = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        nether.setChunkForced(forced.x, forced.z, true);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(nether, chest), "not loaded yet")).thenExecute(() -> {
            helper.assertFalse(PipeNetworks.isReady(nether, half), "the other chunk is loaded, so this proves nothing");
            nether.setBlock(chest, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT), quiet);
            nether.setBlock(at, ModBlocks.conduit(PipeKind.FLUID, ConduitTier.BASIC).defaultBlockState(), quiet);
            PipeBlockEntity bundle = (PipeBlockEntity) nether.getBlockEntity(at);
            bundle.add(PipeKind.ITEM, ConduitTier.BASIC);
            helper.assertFalse(PipeNetworks.isReady(nether, half), "it loaded the other half");
            helper.assertFalse(PipeKind.ITEM.canServe(nether, chest, Direction.WEST) || PipeNetworks.isReady(nether, half), "half a chest counts as a whole one");
            helper.assertFalse(bundle.conduit(PipeKind.ITEM).connected(Direction.EAST), "an arm to half a chest");
            nether.setChunkForced(forced.x + 1, forced.z, true);
        }).thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(nether, half), "the other half is not loaded yet")).thenIdle(5).thenExecute(() -> {
            PipeBlockEntity bundle = (PipeBlockEntity) nether.getBlockEntity(at);
            helper.assertTrue(bundle.conduit(PipeKind.ITEM).connected(Direction.EAST) && !bundle.conduit(PipeKind.FLUID).connected(Direction.EAST), "no arm to a whole chest");
            nether.setBlock(at, Blocks.AIR.defaultBlockState(), quiet);
            nether.setBlock(chest, Blocks.AIR.defaultBlockState(), quiet);
            for (int i = 0; i < 2; i++) nether.setChunkForced(forced.x + i, forced.z, false);
        }).thenSucceed();
    }
}
