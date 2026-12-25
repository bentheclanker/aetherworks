package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.machine.EngineFuel;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/** The Fuel Engine. Assumes the Challenging preset. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class EngineTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4);
    /** Aether for a bucket, from the table of the design. */
    private static final Map<ModFluids.Entry, Integer> PER_BUCKET = Map.of(OilFluids.PETROLEUM_GAS, 60_000, OilFluids.BLIGHT_OIL, 80_000, OilFluids.NAPHTHA, 120_000,
            OilFluids.DIESEL, 240_000, ModFluids.of(AetherMaterial.PHLOGISTON), 150_000);

    private static MachineBlockEntity engine(GameTestHelper helper) {
        helper.setBlock(POS, ModBlocks.MACHINES.get(MachineType.FUEL_ENGINE).get());
        return helper.getBlockEntity(POS);
    }

    /** Runs the engine for some ticks at once, taking the aether out as it goes. Returns how much that was. */
    private static int run(GameTestHelper helper, MachineBlockEntity engine, int ticks) {
        int made = 0;
        for (int i = 0; i < ticks; i++) {
            MachineBlockEntity.serverTick(helper.getLevel(), engine.getBlockPos(), engine.getBlockState(), engine);
            made += engine.energy.take(Integer.MAX_VALUE, false);
        }
        return made;
    }

    @GameTest(template = "arena")
    public static void fuelsGiveWhatTheTableSays(GameTestHelper helper) {
        PER_BUCKET.forEach((fluid, perBucket) -> {
            EngineFuel fuel = EngineFuel.of(fluid.stack(1));
            helper.assertTrue(fuel != null, fluid.stack(1).getHoverName().getString() + " is not a fuel");
            helper.assertValueEqual(fuel.unitEnergy() * 1000 / EngineFuel.UNIT, perBucket, "aether for a bucket");
            MachineBlockEntity engine = engine(helper);
            // Little enough to release no corruption into a chunk that other tests share. The last 9 mB are less than a unit.
            helper.assertValueEqual(engine.fluidView(null).fill(fluid.stack(59), FluidAction.EXECUTE), 59, "fuel accepted");
            helper.assertValueEqual(run(helper, engine, 5 * fuel.ticks()), perBucket / 20, "aether from 50 mB");
            helper.assertValueEqual(run(helper, engine, 50), 0, "aether from less than a unit");
            helper.assertValueEqual(engine.tanks[0].getFluidAmount(), 9, "fuel left");
            helper.setBlock(POS, net.minecraft.world.level.block.Blocks.AIR);
        });
        for (var fluid : new ModFluids.Entry[]{ModFluids.of(AetherMaterial.HYDROGEN), ModFluids.of(AetherMaterial.OXYGEN), ModFluids.LIQUID_AETHER, OilFluids.CRUDE_OIL})
            helper.assertValueEqual(engine(helper).fluidView(null).fill(fluid.stack(100), FluidAction.EXECUTE), 0, fluid.stack(1).getHoverName().getString() + " accepted");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void aUnitInProgressSurvivesSaving(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        MachineBlockEntity engine = engine(helper);
        engine.fluidView(null).fill(OilFluids.DIESEL.stack(20), FluidAction.EXECUTE);
        int made = run(helper, engine, 13);
        CompoundTag saved = engine.saveWithFullMetadata(registries);
        // Another fuel in the tank must not change what the unit that is burning gives.
        engine.tanks[0].setFluid(OilFluids.NAPHTHA.stack(10));
        helper.assertValueEqual(run(helper, engine, 100), 4800 - made + 1200, "aether after the fuel was changed");
        MachineBlockEntity loaded = (MachineBlockEntity) BlockEntity.loadStatic(engine.getBlockPos(), engine.getBlockState(), saved, registries);
        loaded.setLevel(helper.getLevel());
        helper.assertValueEqual(made + run(helper, loaded, 100), 4800, "aether from 20 mB of diesel with a reload in between");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void aFullEngineWaits(GameTestHelper helper) {
        MachineBlockEntity engine = engine(helper);
        engine.fluidView(null).fill(OilFluids.DIESEL.stack(20), FluidAction.EXECUTE);
        engine.energy.set(engine.energy.capacity - 500);
        for (int i = 0; i < 50; i++) MachineBlockEntity.serverTick(helper.getLevel(), engine.getBlockPos(), engine.getBlockState(), engine);
        helper.assertValueEqual(engine.energy.stored(), engine.energy.capacity - 20, "aether while full");
        helper.assertValueEqual(engine.tanks[0].getFluidAmount(), 10, "fuel left");
        engine.energy.set(0);
        helper.assertValueEqual(run(helper, engine, 100), 4800 - 480, "the rest of the aether");
        helper.succeed();
    }

    /** Petroleum gas burns for 5 ticks, so half as much again only comes out right over two units. */
    @GameTest(template = "arena")
    public static void emberMakesFuelLastLonger(GameTestHelper helper) {
        MachineBlockEntity engine = engine(helper);
        engine.items.setStackInSlot(engine.type.essenceSlot(), new ItemStack(ModItems.essenceShard(Essence.EMBER)));
        engine.fluidView(null).fill(OilFluids.PETROLEUM_GAS.stack(100), FluidAction.EXECUTE);
        helper.assertValueEqual(run(helper, engine, 200), 9000, "aether from 100 mB of gas");
        helper.assertValueEqual(engine.essenceUses(), 90, "uses left");
        helper.succeed();
    }

    private EngineTests() {}
}
