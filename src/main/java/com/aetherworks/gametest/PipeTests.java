package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.SideMode;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class PipeTests {
    // Most tests use a line along x at z = 4: something at 1, pipes at 2 to 4, something at 5.
    private static final BlockPos START = at(1), END = at(5);

    private static BlockPos at(int x) {
        return new BlockPos(x, 2, 4);
    }

    private static void line(GameTestHelper helper, Block pipe) {
        for (int x = 2; x <= 4; x++) helper.setBlock(at(x), pipe);
    }

    private static Conduit pipe(GameTestHelper helper, int x) {
        return helper.<PipeBlockEntity>getBlockEntity(at(x)).first();
    }

    private static TankBlockEntity tank(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.TANK.get());
        return helper.getBlockEntity(pos);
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

    /** Offers fluid to a pipe, as a machine next to it would. */
    private static int fill(Conduit pipe, Fluid fluid, int amount) {
        return pipe.fluidView(null).fill(new FluidStack(fluid, amount), FluidAction.EXECUTE);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fluidPipeMovesEverythingAndNoMore(GameTestHelper helper) {
        TankBlockEntity from = tank(helper, START), to = tank(helper, END);
        line(helper, ModBlocks.FLUID_PIPE.get());
        from.tank.fill(new FluidStack(Fluids.WATER, 3300), FluidAction.EXECUTE);
        pipe(helper, 2).setMode(Direction.WEST, Mode.EXTRACT);
        helper.onEachTick(() -> helper.assertValueEqual(from.tank.getFluidAmount() + to.tank.getFluidAmount(), 3300, "total fluid"));
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(to.tank.getFluidAmount(), 3300, "fluid delivered");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 250)
    public static void itemPipeMovesEverythingAndNoMore(GameTestHelper helper) {
        Container from = chest(helper, START), to = chest(helper, END);
        line(helper, ModBlocks.ITEM_PIPE.get());
        from.setItem(0, new ItemStack(Items.COBBLESTONE, 20));
        from.setItem(5, new ItemStack(Items.IRON_SWORD));
        from.setItem(9, new ItemStack(Items.DIRT, 64));
        pipe(helper, 2).setMode(Direction.WEST, Mode.EXTRACT);
        helper.onEachTick(() -> helper.assertValueEqual(count(from) + count(to), 85, "total items"));
        helper.runAfterDelay(180, () -> {
            helper.assertValueEqual(to.countItem(Items.COBBLESTONE), 20, "cobblestone delivered");
            helper.assertValueEqual(to.countItem(Items.IRON_SWORD), 1, "swords delivered");
            helper.assertValueEqual(to.countItem(Items.DIRT), 64, "dirt delivered");
            helper.succeed();
        });
    }

    /** Without an extract side, pipes only pass on what is pushed into them. */
    @GameTest(template = "arena")
    public static void pipesDoNotTakeUnlessSetToExtract(GameTestHelper helper) {
        TankBlockEntity from = tank(helper, START), to = tank(helper, END);
        line(helper, ModBlocks.FLUID_PIPE.get());
        from.tank.fill(new FluidStack(Fluids.WATER, 5000), FluidAction.EXECUTE);
        helper.runAfterDelay(40, () -> {
            helper.assertValueEqual(from.tank.getFluidAmount(), 5000, "fluid left in the source");
            helper.assertTrue(to.tank.isEmpty(), "fluid moved without an extract side");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void itemFilterSortsItems(GameTestHelper helper) {
        BlockPos side = new BlockPos(3, 2, 5);
        Container from = chest(helper, START), diamonds = chest(helper, END), rest = chest(helper, side);
        line(helper, ModBlocks.ITEM_PIPE.get());
        from.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
        from.setItem(1, new ItemStack(Items.DIAMOND, 16));
        pipe(helper, 2).setMode(Direction.WEST, Mode.EXTRACT);
        pipe(helper, 4).setFilter(Direction.EAST, new ItemStack(Items.DIAMOND));
        pipe(helper, 4).cyclePriority(Direction.EAST);
        helper.runAfterDelay(100, () -> {
            helper.assertValueEqual(diamonds.countItem(Items.DIAMOND), 16, "diamonds in the filtered chest");
            helper.assertValueEqual(count(diamonds), 16, "items in the filtered chest");
            helper.assertValueEqual(rest.countItem(Items.IRON_INGOT), 16, "iron in the other chest");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void fluidFilterRefusesOtherFluids(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, END);
        line(helper, ModBlocks.FLUID_PIPE.get());
        pipe(helper, 4).setFilter(Direction.EAST, new ItemStack(Items.LAVA_BUCKET));
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.WATER, 1000), 0, "water accepted past a lava filter");
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.LAVA, 1000), 1000, "lava accepted");
        helper.assertValueEqual(to.tank.getFluidAmount(), 1000, "lava delivered");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void higherPriorityFillsFirst(GameTestHelper helper) {
        TankBlockEntity first = tank(helper, END), second = tank(helper, START);
        line(helper, ModBlocks.FLUID_PIPE.get());
        pipe(helper, 4).cyclePriority(Direction.EAST);
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.WATER, 40_000), 40_000, "fluid accepted");
        helper.assertValueEqual(first.tank.getFluidAmount(), TankBlockEntity.CAPACITY, "fluid in the priority tank");
        helper.assertValueEqual(second.tank.getFluidAmount(), 8000, "fluid in the other tank");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void offSidesAreClosed(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, END);
        line(helper, ModBlocks.FLUID_PIPE.get());
        pipe(helper, 4).setMode(Direction.EAST, Mode.OFF);
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.WATER, 1000), 0, "fluid sent through a closed end");
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(at(4)), Direction.EAST) == null,
                "a closed side still offers a fluid handler");
        pipe(helper, 4).setMode(Direction.EAST, Mode.INSERT);
        pipe(helper, 3).setMode(Direction.EAST, Mode.OFF);
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.WATER, 1000), 0, "fluid sent between two closed pipes");
        pipe(helper, 3).setMode(Direction.EAST, Mode.INSERT);
        helper.assertValueEqual(fill(pipe(helper, 2), Fluids.WATER, 1000), 1000, "fluid sent after reopening");
        helper.assertValueEqual(to.tank.getFluidAmount(), 1000, "fluid delivered");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void breakingAPipeSplitsTheNetwork(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, END);
        line(helper, ModBlocks.FLUID_PIPE.get());
        Conduit start = pipe(helper, 2);
        helper.assertValueEqual(fill(start, Fluids.WATER, 100), 100, "fluid sent through the whole line");
        Conduit removed = pipe(helper, 3);
        helper.setBlock(at(3), Blocks.AIR);
        helper.assertValueEqual(fill(start, Fluids.WATER, 100), 0, "fluid sent across the gap");
        helper.assertValueEqual(fill(removed, Fluids.WATER, 100), 0, "fluid sent through a removed pipe");
        helper.assertFalse(pipe(helper, 2).connected(Direction.EAST), "an arm still points into the gap");
        helper.setBlock(at(3), ModBlocks.FLUID_PIPE.get());
        helper.assertValueEqual(fill(start, Fluids.WATER, 100), 100, "fluid sent after the repair");
        helper.assertValueEqual(to.tank.getFluidAmount(), 200, "fluid delivered");
        helper.succeed();
    }

    /** Two pipes of one network touch the same tank, whose space must only be promised once. */
    @GameTest(template = "arena")
    public static void simulationPromisesOnlyRealSpace(GameTestHelper helper) {
        BlockPos shared = new BlockPos(3, 2, 5);
        TankBlockEntity tank = tank(helper, shared);
        helper.setBlock(at(3), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(at(4), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(new BlockPos(4, 2, 5), ModBlocks.FLUID_PIPE.get());
        FluidStack offer = new FluidStack(Fluids.WATER, 40_000);
        int promised = pipe(helper, 4).fluidView(null).fill(offer, FluidAction.SIMULATE);
        helper.assertTrue(tank.tank.isEmpty(), "simulating moved fluid");
        helper.assertValueEqual(promised, TankBlockEntity.CAPACITY, "space promised");
        helper.assertValueEqual(pipe(helper, 4).fluidView(null).fill(offer, FluidAction.EXECUTE), promised, "fluid accepted");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void conduitSharesAetherEvenly(GameTestHelper helper) {
        var battery = ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState();
        // The front of a battery is its output, so point both away from the conduit.
        helper.setBlock(at(2), battery.setValue(MachineBlock.FACING, Direction.WEST));
        helper.setBlock(END, battery.setValue(MachineBlock.FACING, Direction.EAST));
        helper.setBlock(at(3), ModBlocks.CONDUIT.get());
        helper.setBlock(at(4), ModBlocks.CONDUIT.get());
        MachineBlockEntity a = helper.getBlockEntity(at(2)), b = helper.getBlockEntity(END);
        var conduit = pipe(helper, 3).energyView(null);
        helper.assertValueEqual(conduit.receiveEnergy(1000, true), 1000, "aether promised");
        helper.assertValueEqual(a.energy.stored() + b.energy.stored(), 0, "aether moved while simulating");
        helper.assertValueEqual(conduit.receiveEnergy(1000, false), 1000, "aether accepted");
        helper.assertValueEqual(a.energy.stored(), 500, "aether in the first battery");
        helper.assertValueEqual(b.energy.stored(), 500, "aether in the second battery");
        helper.succeed();
    }

    /** Closing a machine's side does not change its block, so the conduit has to be told. */
    @GameTest(template = "arena")
    public static void armsFollowMachineSides(GameTestHelper helper) {
        helper.setBlock(at(4), ModBlocks.CONDUIT.get());
        helper.setBlock(END, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(pipe(helper, 4).connected(Direction.EAST), "no arm towards the machine");
            MachineBlockEntity machine = helper.getBlockEntity(END);
            while (machine.side(Direction.WEST) != SideMode.OFF) machine.cycleSide(Direction.WEST);
        });
        helper.runAfterDelay(10, () -> {
            helper.assertFalse(pipe(helper, 4).connected(Direction.EAST), "an arm towards a closed side");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void pipeSettingsSurviveSaving(GameTestHelper helper) {
        TankBlockEntity to = tank(helper, END);
        helper.setBlock(at(4), ModBlocks.FLUID_PIPE.get());
        Conduit before = pipe(helper, 4);
        before.setMode(Direction.UP, Mode.OFF);
        before.setMode(Direction.NORTH, Mode.EXTRACT);
        before.cyclePriority(Direction.EAST);
        before.cyclePriority(Direction.EAST);
        before.setFilter(Direction.EAST, new ItemStack(Items.LAVA_BUCKET));
        CompoundTag saved = before.bundle.saveWithoutMetadata(helper.getLevel().registryAccess());
        helper.setBlock(at(4), Blocks.AIR);
        helper.setBlock(at(4), ModBlocks.FLUID_PIPE.get());
        pipe(helper, 4).bundle.loadWithComponents(saved, helper.getLevel().registryAccess());
        Conduit after = pipe(helper, 4);
        helper.assertValueEqual(after.mode(Direction.UP), Mode.OFF, "top side");
        helper.assertValueEqual(after.mode(Direction.NORTH), Mode.EXTRACT, "north side");
        helper.assertValueEqual(after.mode(Direction.EAST), Mode.INSERT, "east side");
        helper.assertValueEqual(after.priority(Direction.EAST), 2, "east priority");
        helper.assertValueEqual(fill(after, Fluids.WATER, 100), 0, "water accepted past a lava filter");
        helper.assertValueEqual(fill(after, Fluids.LAVA, 100), 100, "lava accepted");
        helper.assertValueEqual(to.tank.getFluidAmount(), 100, "lava delivered");
        helper.succeed();
    }

    private PipeTests() {}
}
