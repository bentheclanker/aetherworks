package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.material.PartItems;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.structure.StructureHelp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.aetherworks.network.PipeNetworks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

/** What all structures share, with the {@link TestPlant} and with shapes that exist only as maps of blocks. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class StructureTests {
    private static final BlockPos POS = new BlockPos(8, 2, 8);

    // ---- The test plant ----

    /** Builds everything but the controller, then the controller. */
    private static TestPlant build(GameTestHelper helper, BlockPos pos, Direction facing, int repeats) {
        // The patterns only see positions, so relative ones will do.
        for (char letter : new char[]{'C', 'm', 'G'})
            for (BlockPos at : TestPlant.PATTERN.positions(pos, facing, repeats, letter))
                helper.setBlock(at, letter != 'C' ? StructureContent.AETHERGLASS.get() : StructureContent.PLANT_CASING.get());
        return controller(helper, pos, facing);
    }

    private static TestPlant controller(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, TestPlant.block.defaultBlockState().setValue(PlantControllerBlock.FACING, facing));
        TestPlant plant = helper.getBlockEntity(pos);
        // Only a few structures are looked at in each tick, and with many tests at once a new one may have to wait.
        plant.check();
        return plant;
    }

    private static void clear(GameTestHelper helper, BlockPos pos) {
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 7, 3))) helper.setBlock(at.immutable(), Blocks.AIR);
    }

    /** The block across from the controller, in its layer. */
    private static BlockPos back(BlockPos pos, Direction facing) {
        return pos.relative(facing.getOpposite(), 2);
    }

    private static PortBlockEntity port(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, StructureContent.PLANT_PORT.get());
        return helper.getBlockEntity(pos);
    }

    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void structuresFormInAllDirections(GameTestHelper helper) {
        var sequence = helper.startSequence();
        TestPlant[] plant = new TestPlant[1];
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int n : new int[]{1, 4})
            sequence.thenExecute(() -> plant[0] = build(helper, POS, facing, n)).thenExecuteAfter(5, () -> {
                helper.assertTrue(plant[0].formed(), "does not form facing " + facing + " with " + n + " middle layers, missing " + plant[0].missing());
                helper.assertValueEqual(plant[0].repeats(), n, "middle layers");
                helper.assertTrue(plant[0].worked > 0, "a whole structure does not work");
                helper.assertValueEqual(plant[0].area().getYSpan(), n + 2, "height");
                helper.setBlock(POS, plant[0].getBlockState().setValue(PlantControllerBlock.FACING, facing.getOpposite()));
                helper.assertFalse(plant[0].missing().isEmpty(), "forms while its controller faces inward");
                clear(helper, POS);
            });
        sequence.thenSucceed();
    }

    @GameTest(template = "arena_large", timeoutTicks = 400)
    public static void oneWrongBlockBreaksAStructure(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.EAST, 2);
        BlockPos wall = POS.offset(-2, 2, 0), core = POS.offset(-1, 1, 0);
        int[] worked = new int[1];
        helper.startSequence()
                .thenExecuteAfter(5, () -> helper.assertTrue(plant.formed(), "did not form"))
                .thenExecute(() -> {
                    helper.setBlock(wall, Blocks.STONE);
                    plant.check();
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertFalse(plant.formed(), "stone counts as a casing");
                    worked[0] = plant.worked;
                })
                .thenExecuteAfter(5, () -> helper.assertValueEqual(plant.worked, worked[0], "work done while broken"))
                // This time the block has to report itself.
                .thenExecute(() -> helper.setBlock(wall, StructureContent.PLANT_CASING.get()))
                .thenWaitUntil(() -> helper.assertTrue(plant.formed(), "the repaired structure did not form again"))
                // Nothing reports a stone in the core, so the regular check has to notice it.
                .thenExecute(() -> helper.setBlock(core, Blocks.STONE))
                .thenWaitUntil(() -> helper.assertFalse(plant.formed(), "a blocked core went unnoticed"))
                .thenSucceed();
    }

    /** The work of a reactor can end in an explosion. */
    @GameTest(template = "arena_large")
    public static void plantsThatDestroyThemselvesStayGone(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.EAST, 1);
        plant.items.setStackInSlot(0, new ItemStack(Items.DIAMOND));
        plant.job = () -> {
            helper.setBlock(POS, Blocks.AIR);
            return true;
        };
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(plant.isRemoved(), "still there"))
                .thenExecuteAfter(2, () -> {
                    helper.assertBlockPresent(Blocks.AIR, POS);
                    helper.assertItemEntityCountIs(Items.DIAMOND, POS, 3, 1);
                }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void helpListsExactlyWhatIsMissing(GameTestHelper helper) {
        TestPlant plant = controller(helper, POS, Direction.NORTH);
        // Two full layers without the controller, and one middle layer without its core.
        helper.assertValueEqual(plant.missing().size(), 8 + 9 + 8, "blocks missing around a lone controller");
        build(helper, POS, Direction.NORTH, 3);
        TestPlant whole = helper.getBlockEntity(POS);
        helper.assertTrue(whole.missing().isEmpty() && StructureHelp.describe(whole, whole.missing()) == null, "a whole structure misses " + whole.missing());

        BlockPos casing = POS.offset(1, 0, 2), glass = POS.offset(-1, 2, 0), core = POS.offset(0, 1, 1);
        helper.setBlock(casing, Blocks.AIR);
        helper.setBlock(glass, Blocks.STONE);
        helper.setBlock(core, Blocks.STONE);
        Map<BlockPos, Block> expected = Map.of(helper.absolutePos(casing), StructureContent.PLANT_CASING.get(), helper.absolutePos(glass), StructureContent.AETHERGLASS.get(), helper.absolutePos(core), Blocks.AIR);
        Map<BlockPos, Block> found = new HashMap<>();
        whole.missing().forEach((pos, state) -> found.put(pos, state.getBlock()));
        helper.assertValueEqual(found, expected, "what is missing");
        helper.assertTrue(StructureHelp.describe(whole, whole.missing()) != null, "no text");

        // One port too many is asked to be a casing.
        build(helper, POS, Direction.NORTH, 3);
        helper.setBlock(core, Blocks.AIR);
        for (int x = -1; x <= 1; x++) port(helper, POS.offset(x, 0, 2));
        TestPlant ports = helper.getBlockEntity(POS);
        helper.assertTrue(ports.missing().isEmpty(), "three ports should be allowed: " + ports.missing());
        port(helper, POS.offset(1, 0, 1));
        helper.assertValueEqual(ports.missing().size(), 1, "misfits with a port too many");
        helper.succeed();
    }

    /** One pipe on a port of a structure with three fluids brings each to its own tank, also after the structure was broken for a while. */
    @GameTest(template = "arena_large", timeoutTicks = 500)
    public static void portsOpenAndCloseWithPipesAttached(GameTestHelper helper) {
        Direction facing = Direction.WEST;
        TestPlant plant = build(helper, POS, facing, 1);
        plant.fill();
        BlockPos at = back(POS, facing), corner = POS.offset(1, 2, 1);
        port(helper, at);
        for (int x = 1; x <= 4; x++) helper.setBlock(at.offset(x, 0, 0), ModBlocks.FLUID_PIPE.get());
        TankBlockEntity[] tanks = new TankBlockEntity[3];
        for (int i = 0; i < 3; i++) {
            helper.setBlock(at.offset(2 + i, 0, 1), ModBlocks.TANK.get());
            tanks[i] = helper.getBlockEntity(at.offset(2 + i, 0, 1));
        }
        Conduit pipe = helper.<PipeBlockEntity>getBlockEntity(at.east()).first();
        pipe.setMode(Direction.WEST, Mode.EXTRACT);
        // What a pipe from another mod would hold on to.
        var cache = BlockCapabilityCache.create(Capabilities.FluidHandler.BLOCK, helper.getLevel(), helper.absolutePos(at), Direction.EAST);
        int[] left = new int[1];
        helper.onEachTick(() -> {
            int moved = 0;
            for (TankBlockEntity tank : tanks) moved += tank.tank.getFluidAmount();
            helper.assertValueEqual(moved + plant.fluid(), 12_000, "total fluid");
        });
        helper.startSequence()
                .thenExecuteAfter(45, () -> {
                    for (TankBlockEntity tank : tanks) helper.assertFalse(tank.tank.isEmpty(), "one pipe did not move all three fluids: " + plant.fluid() + " left");
                    helper.assertBlockProperty(at, PortBlock.LIT, true);
                    var held = cache.getCapability();
                    helper.assertTrue(held != null, "the port does not work");
                    helper.setBlock(corner, Blocks.AIR);
                    plant.check();
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertFalse(plant.formed(), "did not break");
                    helper.assertBlockProperty(at, PortBlock.LIT, false);
                    helper.assertTrue(cache.getCapability() == null, "the port still works after the structure broke");
                    left[0] = plant.fluid();
                    helper.assertTrue(left[0] > 0, "nothing is left to test with");
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertValueEqual(plant.fluid(), left[0], "fluid left in the broken structure");
                    helper.setBlock(corner, StructureContent.PLANT_CASING.get());
                    plant.check();
                })
                .thenExecuteAfter(3, () -> helper.assertTrue(cache.getCapability() != null, "the port did not tell its neighbours that it works again"))
                .thenExecuteAfter(300, () -> {
                    helper.assertValueEqual(plant.fluid(), 0, "fluid left in the structure");
                    Set<String> fluids = new TreeSet<>();
                    for (TankBlockEntity tank : tanks) fluids.add(tank.tank.getFluid().getHoverName().getString() + " " + tank.tank.getFluidAmount());
                    helper.assertTrue(fluids.size() == 3 && fluids.stream().allMatch(f -> f.endsWith(" 4000")), "delivered " + fluids);
                })
                .thenSucceed();
    }

    /** A handler from before the break must not reach the contents after it. */
    @GameTest(template = "arena_large")
    public static void oldHandlersAreClosed(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.NORTH, 1);
        plant.fill();
        plant.items.setStackInSlot(0, new ItemStack(Items.DIRT, 5));
        PortBlockEntity port = port(helper, back(POS, Direction.NORTH));
        helper.startSequence().thenExecuteAfter(3, () -> {
            var items = port.items(Direction.UP);
            var fluids = port.fluids(Direction.UP);
            var energy = port.energy(Direction.UP);
            helper.assertTrue(items != null && fluids != null && energy != null, "the port gives nothing");
            helper.assertValueEqual(items.extractItem(0, 5, true).getCount(), 5, "items offered");
            helper.assertValueEqual(energy.insert(100, false), 100L, "aether accepted");
            helper.setBlock(POS, Blocks.AIR);
            helper.assertTrue(items.extractItem(0, 5, false).isEmpty() && items.insertItem(0, new ItemStack(Items.DIRT), false).getCount() == 1, "items can still be reached");
            helper.assertTrue(fluids.drain(1000, FluidAction.EXECUTE).isEmpty() && fluids.fill(plant.tanks.get(1).getFluid().copyWithAmount(5), FluidAction.EXECUTE) == 0, "fluids can still be reached");
            helper.assertValueEqual(energy.insert(100, false), 0L, "aether accepted by a structure that is gone");
            helper.assertTrue(port.items(Direction.UP) == null && port.owner() == null, "the port still knows its controller");
            helper.assertItemEntityCountIs(Items.DIRT, POS, 3, 5);
            helper.killAllEntities();
        }).thenSucceed();
    }

    /** A pipe between two ports must not carry a structure's contents round in a circle. */
    @GameTest(template = "arena_large", timeoutTicks = 150)
    public static void portsOfAStructureAreOneOwner(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.NORTH, 1);
        plant.fill();
        BlockPos a = POS.offset(1, 0, 1), b = POS.offset(1, 0, 2);
        PortBlockEntity first = port(helper, a), second = port(helper, b);
        helper.setBlock(a.east(), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(b.east(), ModBlocks.FLUID_PIPE.get());
        Conduit pipe = helper.<PipeBlockEntity>getBlockEntity(a.east()).first();
        pipe.setMode(Direction.WEST, Mode.EXTRACT);
        helper.startSequence()
                .thenExecuteAfter(5, () -> {
                    helper.assertTrue(helper.absolutePos(POS).equals(first.owner()) && first.owner().equals(second.owner()), "owners " + first.owner() + " and " + second.owner());
                    var offered = plant.tanks.getFirst().getFluid().copyWithAmount(1000);
                    // From outside there is one tank to fill, although two pipes lead to it.
                    helper.assertValueEqual(pipe.fluidView(null).fill(offered.copyWithAmount(100_000), FluidAction.SIMULATE) <= 12_000, true, "space counted once");
                })
                .thenExecuteAfter(60, () -> {
                    helper.assertValueEqual(plant.fluid(), 12_000, "fluid in the structure");
                    TankBlockEntity tank;
                    helper.setBlock(b.east(2), ModBlocks.TANK.get());
                    tank = helper.getBlockEntity(b.east(2));
                    helper.assertTrue(tank.tank.isEmpty(), "fluid came from nowhere");
                })
                .thenSucceed();
    }

    /** The structure stands across a chunk border, with the port on the far side. */
    @GameTest(template = "arena_large")
    public static void portsWorkAcrossAChunkBorder(GameTestHelper helper) {
        // An arena is 17 wide, so there is one at 1 to 16.
        int border = 1;
        while ((helper.absolutePos(new BlockPos(border, 2, 8)).getX() & 15) != 0) border++;
        BlockPos pos = new BlockPos(Math.min(border - 1, 14), 2, 8);
        TestPlant plant = build(helper, pos, Direction.WEST, 1);
        BlockPos at = back(pos, Direction.WEST);
        PortBlockEntity port = port(helper, at);
        helper.assertTrue(helper.absolutePos(pos).getX() >> 4 != helper.absolutePos(at).getX() >> 4, "the structure is in one chunk");
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(plant.formed(), "did not form");
            helper.assertTrue(helper.absolutePos(pos).equals(port.owner()), "the port found " + port.owner());
            helper.assertTrue(helper.getLevel().getCapability(CoreEnergy.BLOCK, helper.absolutePos(at), Direction.EAST) != null, "the port gives nothing");
        }).thenSucceed();
    }

    /** The two share a wall, and with it a port. */
    @GameTest(template = "arena_large")
    public static void sharedPortsGoToTheLowestController(GameTestHelper helper) {
        TestPlant one = build(helper, POS, Direction.NORTH, 1), other = build(helper, POS.south(4), Direction.SOUTH, 1);
        PortBlockEntity port = port(helper, POS.south(2));
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(one.formed() && other.formed(), "two structures cannot share a wall");
            BlockPos lowest = one.getBlockPos().asLong() < other.getBlockPos().asLong() ? one.getBlockPos() : other.getBlockPos();
            helper.assertValueEqual(port.owner(), lowest, "owner of the shared port");
            helper.setBlock(lowest.equals(one.getBlockPos()) ? POS : POS.south(4), Blocks.AIR);
            helper.assertValueEqual(port.owner(), lowest.equals(one.getBlockPos()) ? other.getBlockPos() : one.getBlockPos(), "owner after the first is gone");
        }).thenSucceed();
    }

    /** A port in the last loaded chunk, right at its edge. Telling its neighbours of a change must not load the next chunk. */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void portsLoadNoChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from every arena. Two chunks beyond a forced one is the last that is loaded.
        ChunkPos forced = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(4096, 0, 0)), last = new ChunkPos(forced.x + 2, forced.z);
        BlockPos at = new BlockPos(last.getMaxBlockX(), 200, last.getMinBlockZ() + 8), beyond = at.east();
        boolean[] placed = new boolean[1];
        level.setChunkForced(forced.x, forced.z, true);
        helper.onEachTick(() -> helper.assertFalse(placed[0] && PipeNetworks.isReady(level, beyond), "the port loaded the chunk next to it"));
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(level, at), "the last chunk is not loaded yet"))
                .thenExecute(() -> {
                    helper.assertFalse(PipeNetworks.isReady(level, beyond), "the chunk beyond is loaded anyway");
                    // As if its structure had gone while it was not loaded, so that it has to go out.
                    level.setBlock(at, StructureContent.PLANT_PORT.get().defaultBlockState().setValue(PortBlock.LIT, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    placed[0] = true;
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(level.getBlockState(at).getValue(PortBlock.LIT), "the port did not notice that it is alone");
                    placed[0] = false;
                    level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    level.setChunkForced(forced.x, forced.z, false);
                })
                .thenSucceed();
    }

    /** Whatever turns a controller in place leaves the ports of the old shape without a structure at once. */
    @GameTest(template = "arena_large")
    public static void turningAControllerLetsGoOfItsPorts(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.NORTH, 1);
        BlockPos at = back(POS, Direction.NORTH);
        PortBlockEntity port = port(helper, at);
        helper.startSequence()
                .thenExecuteAfter(3, () -> {
                    helper.assertBlockProperty(at, PortBlock.LIT, true);
                    helper.setBlock(POS, plant.getBlockState().setValue(PlantControllerBlock.FACING, Direction.SOUTH));
                    helper.assertTrue(!plant.isRemoved() && !plant.formed() && port.owner() == null, "still whole after it was turned");
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertBlockProperty(at, PortBlock.LIT, false);
                    helper.setBlock(POS, plant.getBlockState().setValue(PlantControllerBlock.FACING, Direction.NORTH));
                    plant.check();
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertTrue(plant.formed(), "did not form when it was turned back");
                    helper.assertBlockProperty(at, PortBlock.LIT, true);
                })
                .thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void plantsTakeTwoUpgradesInASlot(GameTestHelper helper) {
        TestPlant plant = controller(helper, POS, Direction.NORTH);
        ItemStack many = new ItemStack(ModItems.SPEED_UPGRADE.get(), 10);
        helper.assertValueEqual(plant.items.insertItem(plant.firstUpgrade(), many, false).getCount(), 8, "upgrades left over");
        helper.assertValueEqual(plant.items.insertItem(0, many, false).getCount(), 0, "left over from an ordinary slot");
        helper.assertValueEqual(plant.upgrades(ModItems.SPEED_UPGRADE.get()), 2, "upgrades counted");
        helper.succeed();
    }

    @GameTest(template = "arena_large")
    public static void plantsTakeOneChronalUpgrade(GameTestHelper helper) {
        TestPlant plant = controller(helper, POS, Direction.NORTH);
        ItemStack chronal = new ItemStack(PartItems.CHRONAL_UPGRADE.get());
        helper.assertTrue(plant.items.insertItem(plant.firstUpgrade(), chronal, false).isEmpty(), "refused");
        helper.assertFalse(plant.items.insertItem(plant.firstUpgrade() + 1, chronal, false).isEmpty(), "took a second one");
        helper.assertTrue(Math.abs(plant.speedFactor() - 2.5 * Knob.MACHINE_SPEED.get()) < 1e-6 && Math.abs(plant.energyFactor() - 2.5 * Knob.ENERGY_USE.get()) < 1e-6,
                "factors " + plant.speedFactor() + " and " + plant.energyFactor());
        helper.succeed();
    }

    @GameTest(template = "arena_large")
    public static void portModesAreKept(GameTestHelper helper) {
        build(helper, POS, Direction.NORTH, 1);
        BlockPos at = back(POS, Direction.NORTH);
        PortBlockEntity port = port(helper, at);
        helper.assertTrue(port.nextMode() == null, "a port without a structure has modes");
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertValueEqual(port.mode(), PortMode.ALL, "first mode");
            helper.assertValueEqual(port.nextMode(), TestPlant.FLUIDS, "second mode");
            helper.assertTrue(port.items(null) == null && port.energy(null) == null && port.fluids(null) != null, "the mode does not close the other ways");
            var registries = helper.getLevel().registryAccess();
            CompoundTag saved = port.saveWithFullMetadata(registries);
            port.setMode(PortMode.ALL);
            helper.assertTrue(port.items(null) != null, "open again");
            port.loadWithComponents(saved, registries);
            helper.assertValueEqual(port.mode(), TestPlant.FLUIDS, "mode after loading");
            helper.assertValueEqual(port.nextMode(), PortMode.ALL, "mode after the last");
        }).thenSucceed();
    }

    @GameTest(template = "arena_large")
    public static void plantsKeepEverythingWhenSaved(GameTestHelper helper) {
        TestPlant plant = build(helper, POS, Direction.NORTH, 2);
        plant.fill();
        plant.energy.set(4321);
        plant.items.setStackInSlot(0, new ItemStack(Items.DIRT, 5));
        plant.items.setStackInSlot(plant.firstUpgrade(), new ItemStack(ModItems.SPEED_UPGRADE.get(), 2));
        ItemStack ember = new ItemStack(ModItems.essenceShard(Essence.EMBER)), terra = new ItemStack(ModItems.essenceShard(Essence.TERRA));
        helper.assertTrue(plant.items.insertItem(plant.essenceSlot(), terra, false).getCount() == 1, "takes an essence that does nothing for it");
        helper.assertTrue(plant.items.insertItem(plant.essenceSlot(), ember, false).isEmpty(), "refuses its essence");
        helper.startSequence().thenExecuteAfter(3, () -> {
            helper.assertTrue(plant.essence.next() == Effect.FAST && plant.essence.use() && plant.essence.has(Effect.FAST), "the essence does nothing");
            helper.assertTrue(Math.abs(plant.speedFactor() - 3) < 1e-6 && Math.abs(plant.energyFactor() - 2.4) < 1e-6, "factors " + plant.speedFactor() + " and " + plant.energyFactor());
            var registries = helper.getLevel().registryAccess();
            TestPlant loaded = (TestPlant) BlockEntity.loadStatic(plant.getBlockPos(), plant.getBlockState(), plant.saveWithFullMetadata(registries), registries);
            helper.assertTrue(loaded.formed() && loaded.repeats() == 2, "the shape was forgotten");
            helper.assertTrue(loaded.energy.stored() == 4321 && loaded.fluid() == 12_000 && loaded.items.getStackInSlot(0).getCount() == 5, "contents were lost");
            helper.assertTrue(loaded.essence.uses() == plant.essence.uses() && loaded.essence.has(Effect.FAST), "the essence was lost");
        }).thenSucceed();
    }

    // ---- Shapes without a world ----

    private static final Direction[] SIDES = Direction.Plane.HORIZONTAL.stream().toArray(Direction[]::new);

    /** As large as the node chamber and the reactor. Every corner differs, so a turned or mirrored copy cannot pass. */
    @GameTest(template = "arena")
    public static void patternsWorkAtSevenCubed(GameTestHelper helper) {
        var builder = FixedPattern.builder('X').layer("ACCCCCD", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "ECCCCCC");
        for (int y = 1; y < 6; y++) builder.layer("CCCCCCC", "C.....C", "C.....C", "C.. ..C", "C.....C", "C.....C", y == 3 ? "CCCXCCC" : "CCCCCCC");
        FixedPattern pattern = builder.layer("CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC")
                .key('C', () -> Blocks.STONE).key('A', () -> Blocks.DIRT).key('D', () -> Blocks.GLASS).key('E', () -> Blocks.GRAVEL).build();
        BlockPos controller = new BlockPos(-100, 40, 1000);
        for (Direction facing : SIDES) {
            Map<BlockPos, BlockState> world = new HashMap<>();
            Function<BlockPos, BlockState> blocks = pos -> world.getOrDefault(pos, Blocks.AIR.defaultBlockState());
            world.put(controller, Blocks.CHEST.defaultBlockState());
            world.putAll(pattern.missing(blocks, controller, facing));
            helper.assertValueEqual(world.size(), 343 - 125, "blocks of the shell");
            helper.assertTrue(pattern.matches(blocks, controller, facing, 0), "the filled shape does not match, facing " + facing);
            for (Direction other : SIDES) if (other != facing) helper.assertFalse(pattern.matches(blocks, controller, other, 0), "facing " + facing + " also matches " + other);

            BoundingBox area = pattern.area(controller, facing, 0);
            helper.assertTrue(area.getXSpan() == 7 && area.getYSpan() == 7 && area.getZSpan() == 7, "area " + area);
            helper.assertTrue(world.keySet().stream().allMatch(area::isInside), "blocks outside the area");
            // The front left corner, as seen from in front of the controller.
            BlockPos corner = controller.below(3).relative(facing.getClockWise(), 3);
            helper.assertValueEqual(pattern.positions(controller, facing, 0, 'E'), List.of(corner), "front left corner");
            helper.assertValueEqual(pattern.letter(controller, facing, 0, corner), 'E', "letter there");
            helper.assertValueEqual(pattern.letter(controller, facing, 0, controller.relative(facing.getOpposite(), 3)), ' ', "letter in the middle");

            world.put(controller.relative(facing.getOpposite(), 3), Blocks.STONE.defaultBlockState());
            helper.assertTrue(pattern.matches(blocks, controller, facing, 0), "the middle should not matter");
            BlockPos inside = controller.relative(facing.getOpposite(), 2);
            world.put(inside, Blocks.STONE.defaultBlockState());
            world.remove(corner);
            var missing = pattern.missing(blocks, controller, facing);
            helper.assertTrue(missing.size() == 2 && missing.get(inside).isAir() && missing.get(corner).is(Blocks.GRAVEL), "missing " + missing);
            helper.assertFalse(pattern.matches(pos -> null, controller, facing, 0), "matches without a loaded world");
        }
        helper.succeed();
    }

    // ---- Boxes ----

    private static final Cuboid BOX = new Cuboid(s -> s.is(Blocks.STONE), (s, outward) -> s.is(Blocks.STONE) || s.is(Blocks.GLASS)
            || s.is(Blocks.DISPENSER) && s.getValue(net.minecraft.world.level.block.DispenserBlock.FACING) == outward, BlockState::isAir, () -> Blocks.STONE);

    private static Map<BlockPos, BlockState> box(BoundingBox box) {
        Map<BlockPos, BlockState> world = new HashMap<>();
        BlockPos.betweenClosedStream(box).forEach(pos -> {
            if (!box.inflatedBy(-1).isInside(pos)) world.put(pos.immutable(), Blocks.STONE.defaultBlockState());
        });
        return world;
    }

    private static Cuboid.Result find(Map<BlockPos, BlockState> world, BlockPos controller, Direction facing, int max) {
        return BOX.find(pos -> world.getOrDefault(pos, Blocks.AIR.defaultBlockState()), controller, facing, max, (pos, state, outward) -> {});
    }

    private static BlockState facing(Direction facing) {
        return Blocks.DISPENSER.defaultBlockState().setValue(net.minecraft.world.level.block.DispenserBlock.FACING, facing);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void boxesOfAnySizeAreFound(GameTestHelper helper) {
        for (int[] size : new int[][]{{3, 3, 3}, {4, 3, 5}, {7, 7, 7}, {3, 32, 3}, {32, 3, 17}, {32, 32, 32}}) {
            BoundingBox box = new BoundingBox(-7, 10, 20, -7 + size[0] - 1, 10 + size[1] - 1, 20 + size[2] - 1);
            Map<BlockPos, BlockState> world = box(box);
            for (Direction facing : Direction.values()) {
                // Next to a corner of its face, which is the hardest place.
                BlockPos controller = new BlockPos(facing == Direction.WEST ? box.minX() : facing == Direction.EAST ? box.maxX() : box.minX() + 1,
                        facing == Direction.DOWN ? box.minY() : facing == Direction.UP ? box.maxY() : box.maxY() - 1,
                        facing == Direction.NORTH ? box.minZ() : facing == Direction.SOUTH ? box.maxZ() : box.minZ() + 1);
                world.put(controller, facing(facing));
                int[] visited = new int[2];
                var result = BOX.find(pos -> world.getOrDefault(pos, Blocks.AIR.defaultBlockState()), controller, facing, 32, (pos, state, outward) -> {
                    visited[0]++;
                    if (state.is(Blocks.DISPENSER)) visited[1]++;
                });
                helper.assertTrue(result.complete() && result.box().equals(box), size[0] + " x " + size[1] + " x " + size[2] + " facing " + facing + ": " + result);
                helper.assertTrue(visited[0] == size[0] * size[1] * size[2] && visited[1] == 1, "visited " + visited[0] + " blocks, " + visited[1] + " controllers");
                world.put(controller, Blocks.STONE.defaultBlockState());
            }
        }
        BoundingBox big = new BoundingBox(0, 0, 0, 24, 4, 4);
        Map<BlockPos, BlockState> world = box(big);
        BlockPos controller = new BlockPos(12, 2, 0);
        world.put(controller, facing(Direction.NORTH));
        helper.assertTrue(find(world, controller, Direction.NORTH, 25).complete(), "25 long should fit 25");
        var tooBig = find(world, controller, Direction.NORTH, 24);
        helper.assertTrue(!tooBig.complete() && tooBig.wrong() == null && tooBig.open() != null && tooBig.open().getAxis() == Direction.Axis.X, "25 long in 24: " + tooBig);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void boxesReportWhatIsWrong(GameTestHelper helper) {
        BoundingBox box = new BoundingBox(0, 0, 0, 6, 5, 4);
        BlockPos controller = new BlockPos(3, 2, 0);
        BlockState stone = Blocks.STONE.defaultBlockState(), glass = Blocks.GLASS.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        record Case(String name, BlockPos pos, BlockState put, Block expected) {}
        for (Case c : List.of(new Case("glass edge", new BlockPos(0, 3, 0), glass, Blocks.STONE), new Case("missing corner", new BlockPos(6, 5, 4), air, Blocks.STONE),
                new Case("hole off the axes", new BlockPos(1, 1, 4), air, Blocks.STONE), new Case("hole straight behind", new BlockPos(3, 2, 4), air, Blocks.STONE),
                new Case("hole in the roof", new BlockPos(3, 5, 1), air, Blocks.STONE), new Case("dirt inside", new BlockPos(2, 1, 2), Blocks.DIRT.defaultBlockState(), Blocks.AIR),
                new Case("casing behind the controller", new BlockPos(3, 2, 1), stone, Blocks.AIR), new Case("controller facing in", new BlockPos(1, 2, 4), facing(Direction.NORTH), Blocks.STONE))) {
            Map<BlockPos, BlockState> world = box(box);
            world.put(controller, facing(Direction.NORTH));
            world.put(new BlockPos(4, 2, 0), glass);
            helper.assertTrue(find(world, controller, Direction.NORTH, 24).complete(), "the box itself is wrong");
            world.put(c.pos, c.put);
            var result = find(world, controller, Direction.NORTH, 24);
            helper.assertTrue(!result.complete() && c.pos.equals(result.wrong()) && result.expected().is(c.expected), c.name + ": " + result);
        }
        Map<BlockPos, BlockState> small = box(new BoundingBox(0, 0, 0, 2, 2, 2));
        small.put(new BlockPos(1, 1, 0), facing(Direction.NORTH));
        small.remove(new BlockPos(1, 1, 2));
        helper.assertValueEqual(find(small, new BlockPos(1, 1, 0), Direction.NORTH, 24).wrong(), new BlockPos(1, 1, 2), "hole in the smallest box");
        var unloaded = BOX.find(pos -> pos.getX() > 4 ? null : box(box).getOrDefault(pos, air), controller, Direction.NORTH, 24, (p, s, o) -> {});
        helper.assertTrue(!unloaded.complete() && unloaded.wrong() == null && unloaded.open() == null, "half loaded: " + unloaded);
        helper.succeed();
    }

    private StructureTests() {}
}
