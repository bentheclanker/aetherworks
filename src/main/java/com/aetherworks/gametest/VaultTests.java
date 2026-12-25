package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.network.Conduit;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.structure.PortBlock;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.structure.StructureHelp;
import com.aetherworks.vault.BatteryVaultBlockEntity;
import com.aetherworks.vault.TankVaultBlockEntity;
import com.aetherworks.vault.VaultBlockEntity;
import com.aetherworks.vault.VaultBlockEntity.Status;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultControllerBlock;
import com.aetherworks.vault.VaultMenu;
import com.aetherworks.vault.VaultPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Giant tanks and batteries. Most look at their blocks themselves with check(), because the index only looks at a few
 * structures in each tick and many tests run at once.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class VaultTests {
    private static final BlockPos LOW = new BlockPos(4, 2, 4);

    // ---- Building ----

    /** An empty box of casing with its lowest corner at from. */
    private static void box(GameTestHelper helper, BlockPos from, int x, int y, int z) {
        BlockPos to = from.offset(x - 1, y - 1, z - 1);
        for (BlockPos at : BlockPos.betweenClosed(from, to)) {
            boolean wall = at.getX() == from.getX() || at.getX() == to.getX() || at.getY() == from.getY() || at.getY() == to.getY() || at.getZ() == from.getZ() || at.getZ() == to.getZ();
            helper.setBlock(at.immutable(), wall ? VaultContent.VAULT_CASING.get() : Blocks.AIR);
        }
    }

    private static void clear(GameTestHelper helper) {
        for (BlockPos at : BlockPos.betweenClosed(new BlockPos(0, 2, 0), new BlockPos(16, 11, 16))) helper.setBlock(at.immutable(), Blocks.AIR);
    }

    private static <T extends VaultBlockEntity> T controller(GameTestHelper helper, Block block, BlockPos pos, Direction facing) {
        helper.setBlock(pos, block.defaultBlockState().setValue(VaultControllerBlock.FACING, facing));
        T vault = helper.getBlockEntity(pos);
        vault.check();
        return vault;
    }

    /** A tank whose controller looks north, one block in from the lowest corner. */
    private static TankVaultBlockEntity tank(GameTestHelper helper, BlockPos from, int x, int y, int z) {
        box(helper, from, x, y, z);
        return controller(helper, VaultContent.TANK_CONTROLLER.get(), from.offset(1, 1, 0), Direction.NORTH);
    }

    /** The same with cells in the lowest places inside. */
    private static BatteryVaultBlockEntity battery(GameTestHelper helper, BlockPos from, int x, int y, int z, Block... cells) {
        box(helper, from, x, y, z);
        int n = 0;
        for (BlockPos at : BlockPos.betweenClosed(from.offset(1, 1, 1), from.offset(x - 2, y - 2, z - 2))) if (n < cells.length) helper.setBlock(at.immutable(), cells[n++]);
        return controller(helper, VaultContent.BATTERY_CONTROLLER.get(), from.offset(1, 1, 0), Direction.NORTH);
    }

    private static VaultPortBlockEntity port(GameTestHelper helper, Block block, BlockPos pos, PortMode mode) {
        helper.setBlock(pos, block);
        VaultPortBlockEntity port = helper.getBlockEntity(pos);
        port.setMode(mode);
        return port;
    }

    private static int fill(TankVaultBlockEntity tank, Fluid fluid, int amount) {
        return tank.fluids(PortMode.ALL, null).fill(new FluidStack(fluid, amount), FluidAction.EXECUTE);
    }

    private static int drain(TankVaultBlockEntity tank, int amount) {
        return tank.fluids(PortMode.ALL, null).drain(amount, FluidAction.EXECUTE).getAmount();
    }

    /** Charges it with more than a single call could. */
    private static void charge(BatteryVaultBlockEntity battery, long amount) {
        while (amount > 0) {
            int moved = battery.energy(PortMode.ALL, null).receiveEnergy((int) Math.min(amount, Integer.MAX_VALUE), false);
            if (moved == 0) throw new IllegalStateException("no room for another " + amount);
            amount -= moved;
        }
    }

    private static int comparator(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos));
    }

    /** Breaks a block as something without hands would, and picks up the only item it left. */
    private static ItemStack broken(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().destroyBlock(helper.absolutePos(pos), true);
        return pickUp(helper, pos);
    }

    private static ItemStack pickUp(GameTestHelper helper, BlockPos pos) {
        var items = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(3), e -> e.getItem().getItem() instanceof BlockItem b && b.getBlock() instanceof VaultControllerBlock);
        helper.assertValueEqual(items.size(), 1, "controllers dropped");
        ItemStack stack = items.getFirst().getItem().copy();
        items.getFirst().discard();
        return stack;
    }

    /** Puts a controller down as a player would, looking against its front. */
    private static <T extends VaultBlockEntity> T place(GameTestHelper helper, ItemStack stack, BlockPos pos, Direction facing) {
        helper.setBlock(pos, Blocks.AIR);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYHeadRot(facing.getAxis().isVertical() ? 0 : facing.getOpposite().toYRot());
        player.setXRot(facing == Direction.UP ? 90 : facing == Direction.DOWN ? -90 : 0);
        BlockPos at = helper.absolutePos(pos);
        var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(at.getCenter(), facing, at, false));
        helper.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "cannot be placed");
        helper.assertTrue(stack.isEmpty(), "the item is still there");
        T vault = helper.getBlockEntity(pos);
        helper.assertValueEqual(vault.getBlockState().getValue(VaultControllerBlock.FACING), facing, "facing");
        vault.check();
        return vault;
    }

    private static int inside(int x, int y, int z) {
        return TankVaultBlockEntity.PER_BLOCK * (x - 2) * (y - 2) * (z - 2);
    }

    // ---- Shape ----

    @GameTest(template = "arena_large")
    public static void vaultsFormInAllSizesAndDirections(GameTestHelper helper) {
        for (int[] size : new int[][]{{3, 3, 3}, {5, 4, 7}, {3, 9, 4}, {15, 10, 13}}) for (Direction facing : Direction.values()) {
            BlockPos from = new BlockPos(1, 2, 1);
            box(helper, from, size[0], size[1], size[2]);
            // One block in from the corner that the wall shares with the lowest or the highest one.
            BlockPos high = from.offset(size[0] - 1, size[1] - 1, size[2] - 1);
            BlockPos at = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? high.offset(-1, -1, -1).relative(facing) : from.offset(1, 1, 1).relative(facing);
            TankVaultBlockEntity tank = controller(helper, VaultContent.TANK_CONTROLLER.get(), at, facing);
            String what = size[0] + " x " + size[1] + " x " + size[2] + " facing " + facing;
            helper.assertTrue(tank.formed() && tank.status() == Status.WORKING, what + " does not form: " + tank.missing());
            helper.assertValueEqual(tank.capacity(), (long) inside(size[0], size[1], size[2]), "room of " + what);
            helper.assertTrue(tank.missing().isEmpty() && tank.problem() == null, "a whole box misses something");
            helper.setBlock(at, tank.getBlockState().setValue(VaultControllerBlock.FACING, facing.getOpposite()));
            helper.assertFalse(tank.formed(), what + " is still whole after its controller was turned");
            tank.check();
            helper.assertFalse(tank.formed(), what + " forms with its controller inward");
            clear(helper);
        }
        long side = AetherConfig.VAULT_LIMIT - 2;
        helper.assertTrue(side * side * side * TankVaultBlockEntity.PER_BLOCK <= Integer.MAX_VALUE, "the largest tank holds more than an int can say");
        helper.succeed();
    }

    @GameTest(template = "arena_large")
    public static void vaultsNeedEveryWall(GameTestHelper helper) {
        BlockPos hole = LOW.offset(4, 2, 2), edge = LOW.offset(0, 2, 0), core = LOW.offset(2, 2, 2);
        TankVaultBlockEntity tank = tank(helper, LOW, 5, 5, 5);
        for (var wrong : Map.of(hole, Blocks.AIR, edge, StructureContent.AETHERGLASS.get(), core, Blocks.STONE, LOW.offset(0, 2, 2), VaultContent.BATTERY_TERMINAL.get(),
                LOW.offset(2, 2, 0), StructureContent.PLANT_PORT.get(), LOW.offset(2, 4, 2), VaultContent.CHARGE_CELL.get()).entrySet()) {
            helper.assertTrue(tank.formed(), "did not form before " + wrong);
            helper.setBlock(wrong.getKey(), wrong.getValue());
            tank.check();
            helper.assertTrue(!tank.formed() && tank.status() == Status.SEALED && tank.box() == null, "whole with " + wrong);
            Block expected = wrong.getKey().equals(core) ? Blocks.AIR : VaultContent.VAULT_CASING.get();
            helper.assertTrue(tank.missing().size() == 1 && tank.missing().get(helper.absolutePos(wrong.getKey())).is(expected), "with " + wrong + " it misses " + tank.missing());
            helper.assertTrue(StructureHelp.describe(tank, tank.missing()) != null, "no help");
            helper.setBlock(wrong.getKey(), expected);
            tank.check();
        }
        // Glass and valves may be in any wall.
        for (BlockPos at : List.of(LOW.offset(2, 0, 2), LOW.offset(2, 4, 2), LOW.offset(4, 1, 1))) helper.setBlock(at, StructureContent.AETHERGLASS.get());
        helper.setBlock(LOW.offset(0, 1, 1), VaultContent.VAULT_VALVE.get());
        tank.check();
        int windows = 1 << Direction.DOWN.ordinal() | 1 << Direction.UP.ordinal() | 1 << Direction.EAST.ordinal();
        helper.assertTrue(tank.formed() && tank.ports() == 1 && tank.windows() == windows && tank.highestWindow() == helper.absolutePos(LOW).getY() + 4, "parts counted wrongly");

        // All in one tick, so that no other test sees the setting.
        int max = AetherConfig.MAX_VAULT_SIZE.get();
        AetherConfig.MAX_VAULT_SIZE.set(5);
        try {
            tank.check();
            helper.assertTrue(tank.formed(), "5 is not allowed");
            clear(helper);
            TankVaultBlockEntity large = tank(helper, LOW, 6, 5, 5);
            helper.assertTrue(!large.formed() && large.problem() != null, "6 is allowed");
        } finally {
            AetherConfig.MAX_VAULT_SIZE.set(max);
        }
        clear(helper);
        TankVaultBlockEntity alone = controller(helper, VaultContent.TANK_CONTROLLER.get(), LOW, Direction.UP);
        helper.assertTrue(!alone.formed() && alone.missing().isEmpty() && StructureHelp.describe(alone, alone.missing()) != null, "no help for a lone controller");
        helper.succeed();
    }

    // ---- Breaking ----

    /** The wall breaks while pipes fill and empty the tank. Nothing may appear or vanish at any moment. */
    @GameTest(template = "arena_large", timeoutTicks = 300)
    public static void brokenWallsSealTheContents(GameTestHelper helper) {
        TankVaultBlockEntity tank = tank(helper, LOW, 5, 5, 5);
        BlockPos valve = LOW.offset(4, 1, 2), wall = LOW.offset(2, 4, 2);
        port(helper, VaultContent.VAULT_VALVE.get(), valve, PortMode.ALL);
        tank.check();
        fill(tank, Fluids.WATER, 40_000);
        helper.setBlock(valve.east(), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(valve.east(2), ModBlocks.TANK.get());
        helper.<PipeBlockEntity>getBlockEntity(valve.east()).first().setMode(Direction.WEST, Mode.EXTRACT);
        TankBlockEntity small = helper.getBlockEntity(valve.east(2));
        long[] left = new long[1];
        helper.onEachTick(() -> helper.assertValueEqual(tank.stored() + small.tank.getFluidAmount(), 40_000L, "water in all"));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    helper.assertTrue(small.tank.getFluidAmount() > 500, "nothing comes out");
                    helper.assertBlockProperty(valve, PortBlock.LIT, true);
                    helper.assertBlockProperty(LOW.offset(1, 1, 0), VaultControllerBlock.LIT, true);
                })
                .thenExecute(() -> {
                    var held = helper.<VaultPortBlockEntity>getBlockEntity(valve).fluids(null);
                    helper.setBlock(wall, Blocks.AIR);
                    tank.check();
                    left[0] = tank.stored();
                    helper.assertTrue(left[0] > 0 && tank.status() == Status.SEALED && tank.capacity() == 0 && tank.signal() == 0, "not sealed");
                    helper.assertTrue(held.drain(1000, FluidAction.EXECUTE).isEmpty() && held.fill(new FluidStack(Fluids.WATER, 5), FluidAction.EXECUTE) == 0, "an old handler still works");
                })
                .thenExecuteAfter(30, () -> {
                    helper.assertValueEqual(tank.stored(), left[0], "water while sealed");
                    helper.assertBlockProperty(valve, PortBlock.LIT, false);
                    helper.setBlock(wall, VaultContent.VAULT_CASING.get());
                    tank.check();
                    helper.assertTrue(tank.formed() && tank.stored() == left[0], "not mended");
                })
                .thenWaitUntil(() -> helper.assertTrue(tank.stored() < left[0], "the pipe did not go on"))
                .thenSucceed();
    }

    /** Broken by any tool, the item keeps everything. In a smaller box it only gives until it fits. */
    @GameTest(template = "arena_large")
    public static void controllersTakeTheirContentsAlong(GameTestHelper helper) {
        BlockPos at = LOW.offset(1, 1, 0);
        TankVaultBlockEntity tank = tank(helper, LOW, 5, 5, 5);
        helper.assertFalse(tank.getBlockState().requiresCorrectToolForDrops(), "the wrong tool destroys the contents");
        int full = inside(5, 5, 5), small = inside(3, 3, 3);
        helper.assertTrue(fill(tank, OilFluids.DIESEL.source().get(), Integer.MAX_VALUE) == full && fill(tank, OilFluids.DIESEL.source().get(), 1) == 0, "wrong room");
        ItemStack stack = broken(helper, at);
        FluidStack kept = stack.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy();
        helper.assertTrue(kept.is(OilFluids.DIESEL.source().get()) && kept.getAmount() == full && stack.getMaxStackSize() == 1, "the item holds " + kept);
        helper.assertTrue(stack.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.ITEM) == null, "the item works as a tank");
        // Also written down and read again, as in a chest.
        var registries = helper.getLevel().registryAccess();
        stack = ItemStack.parse(registries, stack.save(registries)).orElseThrow();

        clear(helper);
        box(helper, LOW, 3, 3, 3);
        TankVaultBlockEntity less = place(helper, stack, at, Direction.NORTH);
        helper.assertTrue(less.formed() && less.status() == Status.OVERFULL && less.stored() == full && less.signal() == 15, "placed: " + less.status() + " with " + less.stored());
        helper.assertValueEqual(fill(less, OilFluids.DIESEL.source().get(), 100), 0, "taken while too full");
        helper.assertValueEqual(drain(less, full - small + 10), full - small + 10, "given");
        helper.assertTrue(less.status() == Status.WORKING && fill(less, OilFluids.DIESEL.source().get(), 100) == 10 && less.stored() == small, "does not work normally again");

        // An empty one is a plain item.
        drain(less, Integer.MAX_VALUE);
        helper.assertTrue(broken(helper, at).getComponentsPatch().isEmpty(), "an empty controller is not plain");

        clear(helper);
        BatteryVaultBlockEntity battery = battery(helper, LOW, 3, 3, 3, VaultContent.CHARGE_CELL.get());
        charge(battery, 1_234_567);
        BatteryVaultBlockEntity again = null;
        for (GameType mode : List.of(GameType.SURVIVAL, GameType.CREATIVE)) {
            var player = helper.makeMockPlayer(mode);
            BlockPos pos = helper.absolutePos(at);
            var state = helper.getBlockState(at);
            var be = helper.getLevel().getBlockEntity(pos);
            // As ServerPlayerGameMode does it.
            state.getBlock().playerWillDestroy(helper.getLevel(), pos, state, player);
            helper.getLevel().removeBlock(pos, false);
            if (mode == GameType.SURVIVAL) state.getBlock().playerDestroy(helper.getLevel(), player, pos, state, be, ItemStack.EMPTY);
            ItemStack item = pickUp(helper, at);
            helper.assertValueEqual(item.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L), 1_234_567L, "aether in the item, " + mode);
            again = place(helper, item, at, Direction.NORTH);
            helper.assertTrue(again.formed() && again.stored() == 1_234_567, "aether after placing");
        }
        // Fewer cells than before.
        charge(again, again.capacity() - again.stored());
        helper.setBlock(LOW.offset(1, 1, 1), Blocks.AIR);
        again.check();
        helper.assertTrue(again.status() == Status.NO_CELLS && again.stored() == 2_500_000, "without cells: " + again.status());
        helper.succeed();
    }

    @GameTest(template = "arena_large")
    public static void explosionsLoseNothing(GameTestHelper helper) {
        // In the middle, so that it does not reach the tests next to this one.
        BlockPos from = new BlockPos(6, 3, 8), at = from.offset(1, 1, 0);
        TankVaultBlockEntity tank = tank(helper, from, 5, 5, 5);
        fill(tank, Fluids.LAVA, 777_777);
        Vec3 beside = helper.absolutePos(at).getCenter().add(0, 0, -1);
        helper.getLevel().explode(null, beside.x, beside.y, beside.z, 5, Level.ExplosionInteraction.TNT);
        helper.assertTrue(helper.getBlockState(at).is(VaultContent.TANK_CONTROLLER) && tank.stored() == 777_777, "blown up, or empty");
        tank.check();
        helper.assertFalse(tank.formed(), "the walls withstood the explosion, so this proves nothing");
        // What would lie there after one that is strong enough.
        var drops = Block.getDrops(tank.getBlockState(), helper.getLevel(), tank.getBlockPos(), tank);
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).getAmount() == 777_777, "drops " + drops);
        helper.killAllEntities();
        helper.succeed();
    }

    // ---- Several controllers ----

    /** Throwing one of two fluids away is enough. Nobody has to break a block or wait for the slow regular look. */
    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void tanksRecoverOnceOneFluidIsGone(GameTestHelper helper) {
        TankVaultBlockEntity water = tank(helper, LOW, 5, 5, 5);
        fill(water, Fluids.WATER, 300_000);
        ItemStack more = new ItemStack(VaultContent.TANK_CONTROLLER.get());
        more.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.LAVA, 7000)));
        TankVaultBlockEntity lava = place(helper, more, LOW.offset(3, 3, 4), Direction.SOUTH);
        helper.assertTrue(!water.formed() && water.status() == Status.TWO_FLUIDS, "water and lava: " + water.status());
        helper.assertTrue(new VaultMenu(0, lava).clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), 0), "cannot be emptied");
        helper.succeedWhen(() -> helper.assertTrue(water.leader().formed() && water.leader() == lava.leader() && water.leader().stored() == 300_000, "still closed: " + water.status()));
    }

    @GameTest(template = "arena_large")
    public static void controllersInOneBoxJoin(GameTestHelper helper) {
        BlockPos other = LOW.offset(3, 3, 4), third = LOW.offset(2, 4, 2);
        TankVaultBlockEntity a = tank(helper, LOW, 5, 5, 5);
        fill(a, Fluids.WATER, 300_000);
        ItemStack more = new ItemStack(VaultContent.TANK_CONTROLLER.get());
        more.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 200_000)));
        TankVaultBlockEntity b = place(helper, more, other, Direction.SOUTH);
        TankVaultBlockEntity leader = (TankVaultBlockEntity) a.leader(), follower = leader == a ? b : a;
        boolean lowest = leader.getBlockPos().asLong() < follower.getBlockPos().asLong();
        helper.assertTrue(lowest && b.leader() == leader && leader.formed() && !follower.formed(), "nobody leads, or the wrong one");
        helper.assertTrue(leader.stored() == 500_000 && follower.stored() == 0 && leader.fluid().is(Fluids.WATER), "joined " + leader.stored() + " and " + follower.stored());
        helper.assertTrue(follower.missing().isEmpty() && follower.problem() == null, "the follower complains");
        // Asking either again changes nothing.
        follower.check();
        leader.check();
        helper.assertTrue(leader.formed() && leader.stored() == 500_000 && follower.leader() == leader, "changed by looking again");
        helper.assertValueEqual(comparator(helper, LOW.offset(1, 1, 0)), comparator(helper, other), "comparators of both");
        helper.assertValueEqual(new VaultMenu(0, follower).stored(), 500_000L, "stored on the screen of the follower");

        // Saved and loaded, each is as it was.
        var registries = helper.getLevel().registryAccess();
        for (TankVaultBlockEntity vault : List.of(a, b)) {
            var loaded = (TankVaultBlockEntity) BlockEntity.loadStatic(vault.getBlockPos(), vault.getBlockState(), vault.saveWithFullMetadata(registries), registries);
            helper.assertTrue(loaded.formed() == vault.formed() && loaded.stored() == vault.stored() && loaded.capacity() == vault.capacity()
                    && vault.box().equals(loaded.box()) && loaded.ports() == vault.ports(), "loaded differently");
        }

        // Another fluid does not mix, and all stay as they are.
        more = new ItemStack(VaultContent.TANK_CONTROLLER.get());
        more.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.LAVA, 7000)));
        TankVaultBlockEntity c = place(helper, more, third, Direction.UP);
        for (TankVaultBlockEntity vault : List.of(a, b, c)) helper.assertTrue(!vault.formed() && vault.leader() == vault && vault.status() == Status.TWO_FLUIDS
                && StructureHelp.describe(vault, vault.missing()) != null, "water and lava: " + vault.status());
        helper.assertTrue(leader.stored() == 500_000 && follower.stored() == 0 && c.stored() == 7000, "mixed");
        // Thrown away from its own screen, the rest works again.
        helper.assertTrue(new VaultMenu(0, c).clickMenuButton(helper.makeMockPlayer(GameType.SURVIVAL), 0) && c.stored() == 0, "cannot be emptied");
        c.check();
        helper.assertTrue(a.leader().formed() && a.leader() == b.leader() && b.leader() == c.leader() && a.leader().stored() == 500_000, "does not work after the lava is gone");

        // Breaking the leader takes everything along and leaves the others empty.
        leader = (TankVaultBlockEntity) a.leader();
        BlockPos at = leader.getBlockPos().subtract(helper.absolutePos(BlockPos.ZERO));
        ItemStack all = broken(helper, at);
        helper.assertValueEqual(all.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).getAmount(), 500_000, "in the item of the leader");
        TankVaultBlockEntity rest = leader == c ? a : c;
        helper.setBlock(at, VaultContent.VAULT_CASING.get());
        rest.check();
        helper.assertTrue(rest.leader().formed() && rest.leader().stored() == 0, "the others hold " + rest.leader().stored());
        helper.succeed();
    }

    /** Together more than an int: nothing moves. */
    @GameTest(template = "arena_large")
    public static void tooMuchToJoinStaysApart(GameTestHelper helper) {
        box(helper, LOW, 4, 4, 4);
        TankVaultBlockEntity[] vaults = new TankVaultBlockEntity[2];
        for (int i = 0; i < 2; i++) {
            ItemStack stack = new ItemStack(VaultContent.TANK_CONTROLLER.get());
            stack.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 1_500_000_000)));
            vaults[i] = place(helper, stack, LOW.offset(1 + i, 1, 0), Direction.NORTH);
        }
        for (TankVaultBlockEntity vault : vaults) helper.assertTrue(!vault.formed() && vault.status() == Status.TOO_MUCH && vault.stored() == 1_500_000_000, vault.status() + " with " + vault.stored());
        // Batteries count further.
        clear(helper);
        BatteryVaultBlockEntity battery = battery(helper, LOW, 4, 4, 4, VaultContent.CHARGE_CELL.get());
        ItemStack stack = new ItemStack(VaultContent.BATTERY_CONTROLLER.get());
        stack.set(VaultContent.STORED_ENERGY.get(), 5_000_000_000L);
        charge(battery, 1000);
        BatteryVaultBlockEntity other = place(helper, stack, LOW.offset(2, 1, 0), Direction.NORTH);
        helper.assertTrue(battery.leader() == other.leader() && battery.leader().stored() == 5_000_001_000L && battery.stored() + other.stored() == 5_000_001_000L, "joined wrongly");
        helper.succeed();
    }

    /** A leader may fall out of the box while it is only half taken apart. */
    @GameTest(template = "arena_large")
    public static void splittingABoxDoublesNothing(GameTestHelper helper) {
        TankVaultBlockEntity a = tank(helper, LOW, 7, 5, 5);
        fill(a, Fluids.WATER, 900_000);
        TankVaultBlockEntity b = controller(helper, VaultContent.TANK_CONTROLLER.get(), LOW.offset(5, 1, 0), Direction.NORTH);
        helper.assertValueEqual(a.stored() + b.stored(), 900_000L, "water with two controllers");
        for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) helper.setBlock(LOW.offset(3, y, z), VaultContent.VAULT_CASING.get());
        b.check();
        a.check();
        helper.assertTrue(a.formed() && b.formed() && a.capacity() == inside(4, 5, 5) && b.capacity() == a.capacity(), "two boxes that share a wall do not work");
        helper.assertTrue(a.stored() + b.stored() == 900_000 && (a.stored() == 0 || b.stored() == 0), "water in both: " + a.stored() + " and " + b.stored());
        helper.succeed();
    }

    // ---- Ports ----

    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void valvesKeepToTheirMode(GameTestHelper helper) {
        TankVaultBlockEntity tank = tank(helper, LOW, 5, 5, 5);
        BlockPos first = LOW.offset(4, 1, 1), second = LOW.offset(4, 1, 2);
        VaultPortBlockEntity out = port(helper, VaultContent.VAULT_VALVE.get(), first, VaultBlockEntity.OUT), in = port(helper, VaultContent.VAULT_VALVE.get(), second, VaultBlockEntity.IN);
        tank.check();
        fill(tank, Fluids.WATER, 64_000);
        helper.startSequence().thenExecuteAfter(2, () -> {
            FluidStack water = new FluidStack(Fluids.WATER, 100);
            helper.assertTrue(out.mode() == VaultBlockEntity.OUT && in.mode() == VaultBlockEntity.IN && out.energy(null) == null && out.items(null) == null, "modes " + out.mode() + ", " + in.mode());
            helper.assertTrue(out.fluids(null).fill(water, FluidAction.EXECUTE) == 0 && in.fluids(null).drain(100, FluidAction.EXECUTE).isEmpty() && in.fluids(null).drain(water, FluidAction.EXECUTE).isEmpty(), "goes the wrong way");
            helper.assertTrue(in.fluids(null).fill(water, FluidAction.SIMULATE) == 100 && out.fluids(null).drain(100, FluidAction.SIMULATE).getAmount() == 100 && tank.stored() == 64_000, "a trial moved something");
            helper.assertTrue(in.fluids(null).fill(new FluidStack(Fluids.LAVA, 100), FluidAction.EXECUTE) == 0, "takes lava on top of water");
            helper.assertTrue(helper.absolutePos(LOW.offset(1, 1, 0)).equals(in.owner()), "owner " + in.owner());
            // A pipe from one to the other has nowhere to go.
            helper.setBlock(first.east(), ModBlocks.FLUID_PIPE.get());
            helper.setBlock(second.east(), ModBlocks.FLUID_PIPE.get());
            Conduit pipe = helper.<PipeBlockEntity>getBlockEntity(first.east()).first();
            pipe.setMode(Direction.WEST, Mode.EXTRACT);
        })
                .thenExecuteAfter(61, () -> {
                    helper.assertTrue(tank.stored() == 64_000 && tank.lastIn() == 0 && tank.lastOut() == 0, "water goes round in a circle: " + tank.lastIn());
                    // With a bucket, by hand.
                    var player = helper.makeMockPlayer(GameType.SURVIVAL);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
                    BlockPos at = helper.absolutePos(LOW.offset(1, 1, 0));
                    helper.getBlockState(LOW.offset(1, 1, 0)).useItemOn(player.getMainHandItem(), helper.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(at.getCenter(), Direction.NORTH, at, false));
                    helper.assertTrue(tank.stored() == 65_000 && player.getMainHandItem().is(Items.BUCKET), "a bucket was not emptied into it");
                })
                .thenSucceed();
    }

    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void batteriesCountBeyondAnInt(GameTestHelper helper) {
        Block dense = VaultContent.DENSE_CHARGE_CELL.get();
        Block[] cells = new Block[7 * 7 * 8];
        java.util.Arrays.fill(cells, dense);
        cells[0] = VaultContent.CHARGE_CELL.get();
        BatteryVaultBlockEntity battery = battery(helper, new BlockPos(3, 2, 3), 9, 10, 9, cells);
        long room = 391L * 10_000_000 + 2_500_000;
        helper.assertTrue(battery.formed() && battery.capacity() == room, "room for " + battery.capacity());
        BlockPos at = new BlockPos(3, 2, 3).offset(8, 1, 1);
        VaultPortBlockEntity terminal = port(helper, VaultContent.BATTERY_TERMINAL.get(), at, PortMode.ALL);
        battery.check();
        helper.startSequence().thenExecuteAfter(2, () -> {
            int limit = VaultPortBlockEntity.TERMINAL_LIMIT;
            var energy = terminal.energy(null);
            helper.assertTrue(energy.receiveEnergy(1_000_000, true) == limit && energy.receiveEnergy(limit - 1, false) == limit - 1 && energy.receiveEnergy(100, false) == 1
                    && terminal.energy(Direction.EAST).receiveEnergy(100, false) == 0, "the limit of a terminal does not hold");
            helper.assertTrue(energy.extractEnergy(100, false) == 100 && battery.stored() == limit - 100, "cannot give in the same tick");
            charge(battery, 3_000_000_000L - battery.stored());
            helper.assertTrue(battery.stored() == 3_000_000_000L && energy.getEnergyStored() < energy.getMaxEnergyStored() && battery.signal() == 1 + (int) (14 * 3_000_000_000L / room), "shown wrongly");
            VaultMenu menu = new VaultMenu(0, battery);
            helper.assertTrue(menu.stored() == 3_000_000_000L && menu.capacity() == room && menu.battery && menu.fluid().isEmpty() && menu.width() == 9 && menu.height() == 10 && menu.ports() == 1, "the screen shows " + menu.stored());
            charge(battery, room - battery.stored());
            helper.assertTrue(energy.getEnergyStored() == energy.getMaxEnergyStored() && battery.energy(PortMode.ALL, null).receiveEnergy(1, false) == 0 && battery.signal() == 15, "not full");
            var registries = helper.getLevel().registryAccess();
            var loaded = (BatteryVaultBlockEntity) BlockEntity.loadStatic(battery.getBlockPos(), battery.getBlockState(), battery.saveWithFullMetadata(registries), registries);
            helper.assertTrue(loaded.stored() == room && loaded.capacity() == room && loaded.formed(), "loaded with " + loaded.stored());

            // What others see never goes down while it fills, and leaves as much room as there is, up to half an int.
            int before = -1, half = Integer.MAX_VALUE / 2;
            for (long n = 0; n <= room; n += room / 1000) {
                int shown = BatteryVaultBlockEntity.shown(n, room);
                helper.assertTrue(shown >= before && Integer.MAX_VALUE - (long) shown >= Math.min(half, room - n) && shown <= n && shown >= Math.min(half, n), "shows " + shown + " for " + n);
                before = shown;
            }
        }).thenSucceed();
    }

    /** Set to Out, a terminal feeds what is in front of it, and nothing comes back into its own battery. */
    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void terminalsPushAether(GameTestHelper helper) {
        BatteryVaultBlockEntity battery = battery(helper, LOW, 5, 5, 5, VaultContent.CHARGE_CELL.get());
        charge(battery, 2_000_000);
        BlockPos direct = LOW.offset(4, 1, 1), wired = LOW.offset(4, 3, 1), back = LOW.offset(4, 3, 3);
        port(helper, VaultContent.BATTERY_TERMINAL.get(), direct, VaultBlockEntity.OUT);
        port(helper, VaultContent.BATTERY_TERMINAL.get(), wired, VaultBlockEntity.OUT);
        port(helper, VaultContent.BATTERY_TERMINAL.get(), back, VaultBlockEntity.IN);
        // Front away from the terminal, because the front of a battery only gives.
        for (BlockPos at : List.of(direct.east(), wired.offset(2, 0, 1)))
            helper.setBlock(at, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        for (int z = 0; z <= 2; z++) helper.setBlock(wired.offset(1, 0, z), ModBlocks.CONDUIT.get());
        battery.check();
        MachineBlockEntity near = helper.getBlockEntity(direct.east()), far = helper.getBlockEntity(wired.offset(2, 0, 1));
        helper.onEachTick(() -> helper.assertValueEqual(battery.stored() + near.energy.stored() + far.energy.stored(), 2_000_000L, "aether in all"));
        helper.startSequence()
                .thenExecuteAfter(40, () -> {
                    helper.assertTrue(near.energy.stored() == near.energy.capacity, "pushed " + near.energy.stored());
                    helper.assertTrue(far.energy.stored() > 0 && battery.lastOut() > 0 && battery.lastIn() == 0, "through a conduit: " + far.energy.stored() + ", back " + battery.lastIn());
                })
                .thenSucceed();
    }

    @GameTest(template = "arena_large", timeoutTicks = 100)
    public static void comparatorsShowHowFullAVaultIs(GameTestHelper helper) {
        TankVaultBlockEntity tank = tank(helper, LOW, 3, 3, 3);
        BlockPos control = LOW.offset(1, 1, 0), valve = LOW.offset(1, 1, 2), reader = LOW.offset(1, 1, 3);
        port(helper, VaultContent.VAULT_VALVE.get(), valve, PortMode.ALL);
        helper.setBlock(reader.below(), Blocks.STONE);
        helper.setBlock(reader, Blocks.COMPARATOR.defaultBlockState().setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, Direction.NORTH));
        tank.check();
        helper.startSequence().thenExecuteAfter(2, () -> {
            helper.assertTrue(comparator(helper, control) == 0 && comparator(helper, valve) == 0, "a signal from an empty tank");
            fill(tank, Fluids.WATER, 1);
            helper.assertTrue(comparator(helper, control) == 1 && comparator(helper, valve) == 1, "no signal from a drop");
            fill(tank, Fluids.WATER, 63_998);
            helper.assertValueEqual(comparator(helper, valve), 14, "one short of full");
            fill(tank, Fluids.WATER, 1);
            helper.assertValueEqual(comparator(helper, valve), 15, "full");
        })
                .thenWaitUntil(() -> helper.assertBlockProperty(reader, net.minecraft.world.level.block.ComparatorBlock.POWERED, true))
                .thenExecute(() -> drain(tank, 64_000))
                .thenWaitUntil(() -> helper.assertBlockProperty(reader, net.minecraft.world.level.block.ComparatorBlock.POWERED, false))
                .thenSucceed();
    }

    // ---- Chunks ----

    @GameTest(template = "arena_large")
    public static void vaultsWorkAcrossAChunkBorder(GameTestHelper helper) {
        // An arena is 17 wide, so there is one at 1 to 16.
        int border = 1;
        while ((helper.absolutePos(new BlockPos(border, 2, 4)).getX() & 15) != 0) border++;
        BlockPos from = new BlockPos(Math.clamp(border - 3, 0, 11), 2, 4);
        box(helper, from, 6, 5, 5);
        TankVaultBlockEntity tank = controller(helper, VaultContent.TANK_CONTROLLER.get(), from.offset(0, 1, 1), Direction.WEST);
        BlockPos at = from.offset(5, 2, 2);
        VaultPortBlockEntity valve = port(helper, VaultContent.VAULT_VALVE.get(), at, PortMode.ALL);
        tank.check();
        helper.assertTrue(tank.getBlockPos().getX() >> 4 != valve.getBlockPos().getX() >> 4, "the tank is in one chunk");
        helper.startSequence().thenExecuteAfter(2, () -> helper.assertTrue(tank.formed() && tank.getBlockPos().equals(valve.owner()) && valve.fluids(null).fill(new FluidStack(Fluids.WATER, 500), FluidAction.EXECUTE) == 500 && tank.stored() == 500, "the valve does not reach the tank")).thenSucceed();
    }

    /** At the edge of the loaded world: a box that goes on beyond it, and a terminal that looks out over it. */
    @GameTest(template = "arena", timeoutTicks = 40_000)
    public static void vaultsLoadNoChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Far from every arena. Two chunks beyond a forced one is the last that is loaded.
        ChunkPos forced = new ChunkPos(helper.absolutePos(BlockPos.ZERO).offset(-4096, 0, -20_000)), last = new ChunkPos(forced.x + 2, forced.z);
        BlockPos corner = new BlockPos(last.getMaxBlockX() - 2, 200, last.getMinBlockZ() + 6), beyond = corner.east(3), open = corner.offset(0, 6, 1);
        boolean[] placed = new boolean[1];
        level.setChunkForced(forced.x, forced.z, true);
        helper.onEachTick(() -> helper.assertFalse(placed[0] && PipeNetworks.isReady(level, beyond), "the next chunk was loaded"));
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(PipeNetworks.isReady(level, corner), "the last chunk is not loaded yet"))
                .thenExecute(() -> {
                    helper.assertFalse(PipeNetworks.isReady(level, beyond), "the chunk beyond is loaded anyway");
                    placed[0] = true;
                    for (BlockPos at : BlockPos.betweenClosed(corner, corner.offset(2, 2, 2))) level.setBlock(at.immutable(), VaultContent.VAULT_CASING.get().defaultBlockState(), flags);
                    level.setBlock(corner.offset(1, 1, 1), VaultContent.CHARGE_CELL.get().defaultBlockState(), flags);
                    level.setBlock(corner.offset(2, 1, 1), VaultContent.BATTERY_TERMINAL.get().defaultBlockState(), flags);
                    level.setBlock(corner.offset(0, 1, 1), VaultContent.BATTERY_CONTROLLER.get().defaultBlockState().setValue(VaultControllerBlock.FACING, Direction.WEST), flags);
                    var battery = (BatteryVaultBlockEntity) level.getBlockEntity(corner.offset(0, 1, 1));
                    battery.check();
                    charge(battery, 1000);
                    ((VaultPortBlockEntity) level.getBlockEntity(corner.offset(2, 1, 1))).setMode(VaultBlockEntity.OUT);
                    helper.assertTrue(battery.formed(), "did not form");
                    level.setBlock(open, VaultContent.TANK_CONTROLLER.get().defaultBlockState().setValue(VaultControllerBlock.FACING, Direction.WEST), flags);
                    var tank = (TankVaultBlockEntity) level.getBlockEntity(open);
                    tank.check();
                    helper.assertFalse(tank.formed(), "formed without walls");
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertValueEqual(((BatteryVaultBlockEntity) level.getBlockEntity(corner.offset(0, 1, 1))).stored(), 1000L, "aether sent out of the world");
                    placed[0] = false;
                    for (BlockPos at : BlockPos.betweenClosed(corner, corner.offset(2, 2, 2))) level.setBlock(at.immutable(), Blocks.AIR.defaultBlockState(), flags);
                    level.setBlock(open, Blocks.AIR.defaultBlockState(), flags);
                    level.setChunkForced(forced.x, forced.z, false);
                })
                .thenSucceed();
    }

    // ---- Items ----

    /** Crafting must not swallow what a tank or battery holds. */
    @GameTest(template = "arena")
    public static void fullTanksAreNotUsedUp(GameTestHelper helper) {
        ItemLike casing = VaultContent.VAULT_CASING, glass = MaterialItems.item(AetherMaterial.TIDEGLASS, Form.CRYSTAL), plate = MaterialItems.item(AetherMaterial.HUSHSTEEL, Form.PLATE);
        ItemStack tank = new ItemStack(ModBlocks.TANK), battery = new ItemStack(ModBlocks.MACHINES.get(MachineType.BATTERY));
        for (boolean full : new boolean[]{false, true}) {
            if (full) {
                tank.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(new FluidStack(Fluids.WATER, 1)));
                battery.set(EquipmentContent.STORED_AETHER.get(), 1);
            }
            helper.assertValueEqual(crafts(helper, VaultContent.TANK_CONTROLLER, casing, PartItems.ETCHED_CIRCUIT, casing, glass, tank, glass, casing, null, casing), !full, "tank controller from a tank, full: " + full);
            helper.assertValueEqual(crafts(helper, VaultContent.BATTERY_CONTROLLER, casing, PartItems.RESONANT_CIRCUIT, casing, plate, battery, plate, casing, MaterialItems.item(AetherMaterial.DAWNGLASS, Form.CRYSTAL), casing),
                    !full, "battery controller from a battery, full: " + full);
        }
        helper.succeed();
    }

    private static boolean crafts(GameTestHelper helper, ItemLike result, Object... grid) {
        List<ItemStack> items = java.util.stream.Stream.of(grid).map(o -> o == null ? ItemStack.EMPTY : o instanceof ItemStack s ? s : new ItemStack((ItemLike) o)).toList();
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(3, 3, items), helper.getLevel())
                .filter(r -> r.value().getResultItem(helper.getLevel().registryAccess()).is(result.asItem())).isPresent();
    }

    private VaultTests() {}
}
