package com.aetherworks.gametest;

import net.minecraft.world.effect.MobEffects;
import java.util.HashMap;
import java.util.Map;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.fluid.Hazards;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.PumpBlockEntity;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class FluidTests {
    private static final BlockPos TANK = new BlockPos(4, 2, 4);

    private static TankBlockEntity tank(GameTestHelper helper, FluidStack contents) {
        helper.setBlock(TANK, ModBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(TANK);
        tank.tank.fill(contents, FluidAction.EXECUTE);
        return tank;
    }

    private static void assertHolds(GameTestHelper helper, FluidStack actual, FluidStack expected, String where) {
        helper.assertTrue(FluidStack.matches(actual, expected), where + " holds " + actual + " instead of " + expected);
    }

    // ---- Tanks ----

    @GameTest(template = "arena", setupTicks = 20)
    public static void tankKeepsContentsWhenBrokenAndPlaced(GameTestHelper helper) {
        FluidStack slurry = ModFluids.DIRTY.get(AetherMaterial.TIN).stack(12_345);
        TankBlockEntity tank = tank(helper, slurry);
        List<ItemStack> drops = Block.getDrops(tank.getBlockState(), helper.getLevel(), helper.absolutePos(TANK), tank);
        helper.assertValueEqual(drops.size(), 1, "stacks dropped");
        helper.setBlock(TANK, Blocks.AIR);
        // The block reads its stored fluid from the item in the player's hand.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, drops.getFirst());
        helper.placeAt(player, player.getMainHandItem(), TANK.below(), Direction.UP);
        TankBlockEntity placed = helper.getBlockEntity(TANK);
        assertHolds(helper, placed.tank.getFluid(), slurry, "the placed tank");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void creativePlayersGetFilledTanksBack(GameTestHelper helper) {
        FluidStack lava = new FluidStack(Fluids.LAVA, 7000);
        TankBlockEntity tank = tank(helper, lava);
        BlockPos pos = helper.absolutePos(TANK);
        tank.getBlockState().getBlock().playerWillDestroy(helper.getLevel(), pos, tank.getBlockState(), helper.makeMockPlayer(GameType.CREATIVE));
        List<ItemEntity> dropped = helper.getEntities(EntityType.ITEM, TANK, 2);
        helper.assertValueEqual(dropped.size(), 1, "items dropped");
        assertHolds(helper, FluidUtil.getFluidContained(dropped.getFirst().getItem()).orElse(FluidStack.EMPTY), lava, "the dropped tank");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void tankSurvivesSaving(GameTestHelper helper) {
        FluidStack aether = ModFluids.LIQUID_AETHER.stack(4321);
        TankBlockEntity tank = tank(helper, aether);
        var registries = helper.getLevel().registryAccess();
        var loaded = new TankBlockEntity(tank.getBlockPos(), tank.getBlockState());
        loaded.loadWithComponents(tank.saveWithoutMetadata(registries), registries);
        assertHolds(helper, loaded.tank.getFluid(), aether, "the loaded tank");
        // An empty update would be ignored by clients, which would go on showing the old fluid.
        tank.tank.drain(4321, FluidAction.EXECUTE);
        helper.assertFalse(tank.getUpdateTag(registries).isEmpty(), "a drained tank sends an empty update");
        loaded.loadWithComponents(tank.getUpdateTag(registries), registries);
        helper.assertTrue(loaded.tank.isEmpty(), "the update did not empty the tank");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void tankItemHoldsFluid(GameTestHelper helper) {
        ItemStack stack = new ItemStack(ModBlocks.TANK);
        var handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(handler != null, "a tank item has no fluid handler");
        helper.assertValueEqual(handler.fill(new FluidStack(Fluids.WATER, 50_000), FluidAction.EXECUTE), TankBlockEntity.CAPACITY, "water accepted");
        helper.assertFalse(ItemStack.isSameItemSameComponents(handler.getContainer(), new ItemStack(ModBlocks.TANK)), "a full tank stacks with an empty one");
        helper.assertValueEqual(handler.drain(50_000, FluidAction.EXECUTE).getAmount(), TankBlockEntity.CAPACITY, "water returned");
        helper.assertTrue(ItemStack.isSameItemSameComponents(handler.getContainer(), new ItemStack(ModBlocks.TANK)), "a drained tank does not stack with a new one");
        // Filling a stack would multiply the fluid.
        var several = new ItemStack(ModBlocks.TANK, 2).getCapability(Capabilities.FluidHandler.ITEM);
        helper.assertTrue(several == null || several.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 0, "a stack of tanks accepted fluid");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void tankSignalShowsLevel(GameTestHelper helper) {
        TankBlockEntity tank = tank(helper, FluidStack.EMPTY);
        helper.assertValueEqual(tank.signal(), 0, "signal of an empty tank");
        tank.tank.fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.signal(), 1, "signal of a nearly empty tank");
        tank.tank.fill(new FluidStack(Fluids.WATER, TankBlockEntity.CAPACITY - 2), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.signal(), 14, "signal of a nearly full tank");
        tank.tank.fill(new FluidStack(Fluids.WATER, 1), FluidAction.EXECUTE);
        helper.assertValueEqual(tank.signal(), 15, "signal of a full tank");
        helper.succeed();
    }

    /** Our fluids have no block form, so using their buckets must not destroy the fluid. */
    @GameTest(template = "arena")
    public static void slurryCannotBePoured(GameTestHelper helper) {
        BucketItem bucket = (BucketItem) ModFluids.CLEAN.get(AetherMaterial.IRON).bucket().get();
        helper.assertFalse(bucket.emptyContents(null, helper.getLevel(), helper.absolutePos(TANK), null, new ItemStack(bucket)), "slurry was poured out");
        helper.succeed();
    }

    /** A canister of gas does nothing in the world and stays full. */
    @GameTest(template = "arena")
    public static void gasesCannotBePoured(GameTestHelper helper) {
        ItemStack canister = new ItemStack(ModFluids.of(AetherMaterial.CHLORINE).bucket().get());
        helper.assertFalse(((BucketItem) canister.getItem()).emptyContents(null, helper.getLevel(), helper.absolutePos(TANK), null, canister), "chlorine was poured out");
        helper.assertTrue(helper.getBlockState(TANK).isAir(), "chlorine left a block");
        FluidStack held = canister.getCapability(Capabilities.FluidHandler.ITEM).getFluidInTank(0);
        helper.assertTrue(FluidStack.matches(held, ModFluids.of(AetherMaterial.CHLORINE).stack(1000)), "the canister holds " + held);
        helper.succeed();
    }

    // ---- Pump ----

    private static final BlockPos PUMP = new BlockPos(3, 3, 3);

    /** A walled pool of the given size in the layer under the pump, with its first block directly below. */
    private static PumpBlockEntity pumpOver(GameTestHelper helper, Block fluid, int width, int depth) {
        BlockPos corner = PUMP.below();
        for (int x = -1; x <= width; x++)
            for (int z = -1; z <= depth; z++)
                if (x < 0 || z < 0 || x == width || z == depth) helper.setBlock(corner.offset(x, 0, z), Blocks.STONE);
        helper.setBlock(PUMP, ModBlocks.PUMP.get());
        for (int x = 0; x < width; x++) for (int z = 0; z < depth; z++) helper.setBlock(corner.offset(x, 0, z), fluid);
        PumpBlockEntity pump = helper.getBlockEntity(PUMP);
        pump.energy.set(pump.energy.capacity);
        return pump;
    }

    private static int sources(GameTestHelper helper, int width, int depth) {
        int count = 0;
        for (int x = 0; x < width; x++)
            for (int z = 0; z < depth; z++)
                if (helper.getBlockState(PUMP.below().offset(x, 0, z)).getFluidState().isSource()) count++;
        return count;
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pumpTakesLavaSources(GameTestHelper helper) {
        PumpBlockEntity pump = pumpOver(helper, Blocks.LAVA, 2, 1);
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(sources(helper, 2, 1), 0, "lava sources left");
            assertHolds(helper, pump.tank.getFluid(), new FluidStack(Fluids.LAVA, 2000), "the pump");
            helper.assertValueEqual(pump.energy.capacity - pump.energy.stored(), 2 * Knob.ENERGY_USE.scale(PumpBlockEntity.ENERGY_PER_BUCKET), "aether used");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200, setupTicks = 20)
    public static void pumpLeavesEndlessWater(GameTestHelper helper) {
        PumpBlockEntity pump = pumpOver(helper, Blocks.WATER, 2, 2);
        helper.runAfterDelay(120, () -> {
            helper.assertValueEqual(sources(helper, 2, 2), 4, "water sources left");
            assertHolds(helper, pump.tank.getFluid(), new FluidStack(Fluids.WATER, 4000), "the pump");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pumpTakesSingleWaterSource(GameTestHelper helper) {
        PumpBlockEntity pump = pumpOver(helper, Blocks.WATER, 1, 1);
        helper.runAfterDelay(80, () -> {
            helper.assertValueEqual(sources(helper, 1, 1), 0, "water sources left");
            assertHolds(helper, pump.tank.getFluid(), new FluidStack(Fluids.WATER, 1000), "the pump");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pumpNeedsAetherAndOnlyGivesFluid(GameTestHelper helper) {
        PumpBlockEntity pump = pumpOver(helper, Blocks.LAVA, 1, 1);
        pump.energy.set(0);
        IFluidHandler outside = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(PUMP), Direction.UP);
        helper.assertTrue(outside != null, "the pump has no fluid handler");
        helper.assertValueEqual(outside.fill(new FluidStack(Fluids.LAVA, 1000), FluidAction.EXECUTE), 0, "fluid pushed into a pump");
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(pump.tank.isEmpty(), "the pump worked without aether");
            helper.assertValueEqual(sources(helper, 1, 1), 1, "lava sources left");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void pumpFillsTankBesideIt(GameTestHelper helper) {
        BlockPos beside = PUMP.above();
        helper.setBlock(beside, ModBlocks.TANK.get());
        TankBlockEntity tank = helper.getBlockEntity(beside);
        PumpBlockEntity pump = pumpOver(helper, Blocks.LAVA, 1, 1);
        helper.runAfterDelay(80, () -> {
            helper.assertTrue(pump.tank.isEmpty(), "fluid was left in the pump");
            assertHolds(helper, tank.tank.getFluid(), new FluidStack(Fluids.LAVA, 1000), "the tank");
            helper.succeed();
        });
    }

    // ---- Drain ----

    @GameTest(template = "arena")
    public static void drainRefusesSludgeWithoutRedstone(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, ModBlocks.DRAIN.get());
        IFluidHandler drain = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(drain != null, "the drain has no fluid handler");
        helper.assertValueEqual(drain.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE), 1000, "water accepted");
        helper.assertValueEqual(drain.fill(ModFluids.SLUDGE.stack(1000), FluidAction.EXECUTE), 0, "sludge accepted without a signal");
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        // Only simulated, because venting it for real would corrupt the chunk other tests share.
        helper.assertValueEqual(drain.fill(ModFluids.SLUDGE.stack(1000), FluidAction.SIMULATE), 1000, "sludge accepted with a signal");
        helper.succeed();
    }

    /** Every fluid that harms the land, with its corruption for a bucket. Whatever is not here is harmless and drains freely. */
    @GameTest(template = "arena")
    public static void hazardsMatchTheirTable(GameTestHelper helper) {
        Map<ModFluids.Entry, Float> table = new HashMap<>(Map.of(ModFluids.SLUDGE, 40f, OilFluids.BLIGHT_OIL, 40f, ModFluids.of(AetherMaterial.SULFURIC_ACID), 10f,
                ModFluids.of(AetherMaterial.AQUA_AETHERIS), 10f, OilFluids.RESIDUE, 10f, OilFluids.CRUDE_OIL, 5f,
                ModFluids.of(AetherMaterial.ICHOR), 40f, ModFluids.of(AetherMaterial.MIASMA), 20f, ModFluids.of(AetherMaterial.HYDROCHLORIC_ACID), 10f));
        table.putAll(Map.of(ModFluids.of(AetherMaterial.NITRIC_ACID), 10f, ModFluids.of(AetherMaterial.ALKAHEST), 20f, ModFluids.of(AetherMaterial.BLACKFIRE), 60f));
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, ModBlocks.DRAIN.get());
        IFluidHandler drain = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        for (var fluid : ModFluids.all()) {
            String name = fluid.stack(1).getHoverName().getString();
            float harm = table.getOrDefault(fluid, 0f);
            helper.assertValueEqual(Hazards.corruptionPerBucket(fluid.source().get()), harm, "corruption from " + name);
            helper.assertValueEqual(drain.fill(fluid.stack(1000), FluidAction.SIMULATE), harm > 0 ? 0 : 1000, name + " accepted without a signal");
        }
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        for (var fluid : table.keySet()) helper.assertValueEqual(drain.fill(fluid.stack(1000), FluidAction.SIMULATE), 1000, "accepted with a signal");
        helper.succeed();
    }

    /** A bucket of crude and the same amount in small sips do the same harm. All in one tick and cleaned up, because other tests share the chunk. */
    @GameTest(template = "arena")
    public static void spilledOilCorruptsTheLand(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos pos = new BlockPos(4, 2, 4), at = helper.absolutePos(pos);
        float before = Corruption.get(level, at);
        Corruption.set(level, at, 100);
        BucketItem bucket = (BucketItem) OilFluids.CRUDE_OIL.bucket().get();
        helper.assertTrue(bucket.emptyContents(null, level, at, null, new ItemStack(bucket)), "crude oil cannot be poured out");
        float poured = Corruption.get(level, at) - 100;
        helper.assertTrue(helper.getBlockState(pos).isAir(), "it left a block");
        helper.setBlock(pos, ModBlocks.DRAIN.get());
        helper.setBlock(pos.east(), Blocks.REDSTONE_BLOCK);
        IFluidHandler drain = level.getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
        Corruption.set(level, at, 100);
        for (int i = 0; i < 100; i++) drain.fill(OilFluids.CRUDE_OIL.stack(10), FluidAction.EXECUTE);
        float drained = Corruption.get(level, at) - 100;
        Corruption.set(level, at, before);
        helper.assertTrue(Math.abs(poured - 5) < 0.01f && Math.abs(drained - 5) < 0.01f, "corruption from a bucket " + poured + ", from a drain " + drained);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void spilledChlorinePoisons(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        var pig = helper.spawnWithNoFreeWill(EntityType.PIG, pos.east(2));
        Hazards.spill(helper.getLevel(), helper.absolutePos(pos), ModFluids.of(AetherMaterial.HYDROGEN).stack(1000));
        helper.assertFalse(pig.hasEffect(MobEffects.POISON), "hydrogen is poisonous");
        Hazards.spill(helper.getLevel(), helper.absolutePos(pos), ModFluids.of(AetherMaterial.CHLORINE).stack(1000));
        helper.assertTrue(pig.hasEffect(MobEffects.POISON), "chlorine is harmless");
        helper.killAllEntities();
        helper.succeed();
    }

    private FluidTests() {}
}
