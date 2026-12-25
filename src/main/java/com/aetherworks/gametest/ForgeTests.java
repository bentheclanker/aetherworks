package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.multiblock.ForgePartBlock;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeTests {
    private static final String BATCH = "aether_forge";
    /** Middle of the bottom layer. */
    private static final BlockPos BASE = new BlockPos(4, 2, 4);
    private static final BlockPos CORE = BASE.above();
    private static final BlockPos VENT = BASE.above(3);
    /** Middle of the west wall, one layer above the controller. Never where a controller goes. */
    private static final BlockPos PORT = BASE.offset(-1, 2, 0);

    /** Written out separately from ForgePattern, so a mistake there cannot hide itself. */
    private static BlockPos build(GameTestHelper helper, Direction facing) {
        BlockPos controller = CORE.relative(facing);
        for (int y = 0; y < 4; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++) {
                    BlockPos at = BASE.offset(x, y, z);
                    boolean core = x == 0 && z == 0 && (y == 1 || y == 2);
                    if (!at.equals(controller)) helper.setBlock(at, core ? Blocks.AIR : ForgeContent.CASING.get());
                }
        helper.setBlock(VENT, ForgeContent.VENT.get());
        placeController(helper, facing);
        return controller;
    }

    private static void placeController(GameTestHelper helper, Direction facing) {
        helper.setBlock(CORE.relative(facing), ModBlocks.MACHINES.get(MachineType.AETHER_FORGE).get().defaultBlockState().setValue(MachineBlock.FACING, facing));
    }

    private static boolean matches(GameTestHelper helper, BlockPos controller, Direction facing) {
        return ForgePattern.matches(helper.getLevel(), helper.absolutePos(controller), facing);
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void forgeFormsInAllFacings(GameTestHelper helper) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos controller = build(helper, facing);
            helper.assertTrue(matches(helper, controller, facing), "forge facing " + facing + " does not form");
            helper.assertFalse(matches(helper, controller, facing.getOpposite()), "forge forms while its controller faces inward");
        }
        helper.succeed();
    }

    @GameTest(template = "arena", batch = BATCH)
    public static void forgeReportsEveryMistake(GameTestHelper helper) {
        Direction facing = Direction.NORTH;
        placeController(helper, facing);
        BlockPos controller = helper.absolutePos(CORE.relative(facing));
        var missing = ForgePattern.mismatches(helper.getLevel(), controller, facing);
        helper.assertValueEqual(missing.values().stream().filter(s -> s.is(ForgeContent.CASING.get())).count(), 32L, "missing casings");
        helper.assertTrue(missing.size() == 33 && missing.get(helper.absolutePos(VENT)).is(ForgeContent.VENT.get()), "the vent is not listed in its place");

        build(helper, facing);
        helper.setBlock(CORE, Blocks.STONE);
        missing = ForgePattern.mismatches(helper.getLevel(), controller, facing);
        helper.assertTrue(missing.size() == 1 && missing.get(helper.absolutePos(CORE)).isAir(), "a blocked core is not reported");
        helper.setBlock(CORE, Blocks.AIR);

        BlockPos[] corners = {BASE.offset(-1, 0, -1), BASE.offset(1, 0, -1), BASE.offset(-1, 0, 1), BASE.offset(1, 0, 1)};
        for (BlockPos corner : corners) helper.setBlock(corner, ForgeContent.PORT.get());
        helper.assertTrue(ForgePattern.matches(helper.getLevel(), controller, facing), "four ports should be allowed");
        helper.setBlock(PORT, ForgeContent.PORT.get());
        helper.assertFalse(ForgePattern.matches(helper.getLevel(), controller, facing), "a fifth port should not be allowed");
        helper.succeed();
    }

    @GameTest(template = "arena", batch = BATCH, timeoutTicks = 120)
    public static void forgeBreaksWhenCasingIsRemoved(GameTestHelper helper) {
        BlockPos controller = build(helper, Direction.EAST);
        MachineBlockEntity machine = helper.getBlockEntity(controller);
        helper.startSequence()
                .thenExecuteAfter(25, () -> helper.assertTrue(machine.isFormed(), "a complete forge did not form"))
                .thenExecute(() -> helper.setBlock(BASE.offset(1, 0, 1), Blocks.AIR))
                .thenExecuteAfter(25, () -> helper.assertFalse(machine.isFormed(), "the forge still counts as formed without a casing"))
                .thenExecute(() -> helper.setBlock(BASE.offset(1, 0, 1), ForgeContent.CASING.get()))
                .thenExecuteAfter(25, () -> helper.assertTrue(machine.isFormed(), "the repaired forge did not form again"))
                .thenSucceed();
    }

    @GameTest(template = "arena", batch = BATCH, timeoutTicks = 120)
    public static void portsWorkOnlyWhileFormed(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos port = helper.absolutePos(PORT), corner = BASE.offset(1, 0, 1);
        // What a pipe from another mod would hold on to.
        var cache = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level, port, Direction.WEST);
        build(helper, Direction.NORTH);
        helper.setBlock(PORT, ForgeContent.PORT.get());
        helper.setBlock(corner, Blocks.AIR);
        helper.startSequence()
                .thenExecuteAfter(15, () -> {
                    helper.assertTrue(cache.getCapability() == null, "the port works before the forge is complete");
                    helper.assertBlockProperty(PORT, ForgePartBlock.LIT, false);
                    helper.setBlock(corner, ForgeContent.CASING.get());
                })
                .thenExecuteAfter(2, () -> {
                    helper.assertTrue(cache.getCapability() != null, "the port did not tell its neighbours that it works now");
                    helper.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, port, Direction.WEST) != null, "no fluid access");
                    helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, port, Direction.WEST) != null, "no energy access");
                    helper.assertBlockProperty(PORT, ForgePartBlock.LIT, true);
                    helper.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(VENT), Direction.UP) == null, "the vent acts as a port");
                    helper.setBlock(corner, Blocks.AIR);
                    helper.assertTrue(cache.getCapability() == null, "the port still works after the forge broke");
                    helper.assertTrue(level.getCapability(Capabilities.EnergyStorage.BLOCK, port, Direction.WEST) == null, "energy access survived the break");
                    helper.setBlock(corner, ForgeContent.CASING.get());
                    helper.setBlock(CORE, Blocks.STONE);
                })
                // Nothing reports a block placed in the core, so the regular check has to notice it.
                .thenExecuteAfter(15, () -> helper.assertTrue(cache.getCapability() == null, "the port works with a blocked core"))
                .thenSucceed();
    }

    @GameTest(template = "arena", batch = BATCH, timeoutTicks = 6000)
    public static void steelIsMadeThroughPorts(GameTestHelper helper) {
        var level = helper.getLevel();
        Item steel = MaterialItems.item(AetherMaterial.STEEL, Form.INGOT);
        MachineRecipe recipe = level.getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get()).stream().map(RecipeHolder::value)
                .filter(r -> r.machine().equals(MachineType.AETHER_FORGE.id) && r.outputs().stream().anyMatch(s -> s.is(steel))).findFirst().orElse(null);
        helper.assertTrue(recipe != null, "there is no steel recipe for the forge");
        build(helper, Direction.SOUTH);
        helper.setBlock(PORT, ForgeContent.PORT.get());
        BlockPos port = helper.absolutePos(PORT);
        boolean[] glowed = new boolean[1];
        helper.runAfterDelay(25, () -> {
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, port, Direction.WEST);
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, port, Direction.WEST);
            helper.assertTrue(items != null && fluids != null, "the port is not connected");
            for (var input : recipe.inputs())
                helper.assertTrue(ItemHandlerHelper.insertItem(items, input.getItems()[0].copyWithCount(input.count()), false).isEmpty(), "the port refused an ingredient");
            for (var input : recipe.fluidInputs())
                helper.assertValueEqual(fluids.fill(input.getFluids()[0].copyWithAmount(input.amount()), IFluidHandler.FluidAction.EXECUTE), input.amount(), "fluid accepted");
        });
        // Registered here and not in the delayed task, because the test runner is walking its task list at that point.
        helper.onEachTick(() -> {
            IEnergyStorage energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, port, Direction.WEST);
            if (energy != null) energy.receiveEnergy(Integer.MAX_VALUE, false);
            glowed[0] |= helper.getBlockState(VENT).getValue(ForgePartBlock.LIT);
        });
        helper.succeedWhen(() -> {
            IItemHandler out = level.getCapability(Capabilities.ItemHandler.BLOCK, port, Direction.WEST);
            helper.assertTrue(out != null && offers(out, steel), "no steel yet");
            helper.assertTrue(glowed[0], "the vent never lit up");
        });
    }

    private static boolean offers(IItemHandler handler, Item wanted) {
        for (int i = 0; i < handler.getSlots(); i++) if (handler.extractItem(i, 64, true).is(wanted)) return true;
        return false;
    }

    private ForgeTests() {}
}
