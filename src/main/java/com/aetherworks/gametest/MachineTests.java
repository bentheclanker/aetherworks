package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineMenu;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.OutputSlots;
import com.aetherworks.machine.SideMode;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.Leaching;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static com.aetherworks.material.AetherMaterial.*;

/** Timings and amounts assume the default Challenging preset, where every multiplier is 1. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class MachineTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4);

    private static MachineBlockEntity place(GameTestHelper helper, BlockPos pos, MachineType type) {
        helper.setBlock(pos, ModBlocks.MACHINES.get(type).get());
        MachineBlockEntity machine = helper.getBlockEntity(pos);
        machine.energy.set(type.energy);
        return machine;
    }

    private static MachineBlockEntity place(GameTestHelper helper, MachineType type) {
        return place(helper, POS, type);
    }

    private static Item metal(AetherMaterial material, Form form) {
        return MaterialItems.item(material, form);
    }

    private static void put(MachineBlockEntity machine, int slot, ItemLike item, int count) {
        machine.items.setStackInSlot(slot, new ItemStack(item, count));
    }

    private static void expect(GameTestHelper helper, MachineBlockEntity machine, int slot, ItemLike item, int count) {
        ItemStack found = machine.items.getStackInSlot(slot);
        helper.assertTrue(count == 0 ? found.isEmpty() : found.is(item.asItem()) && found.getCount() == count,
                machine.type.id + " slot " + slot + " holds " + found + ", expected " + count + " " + item.asItem());
    }

    // ---- One real recipe per machine ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void crusherDoublesRawOre(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        put(crusher, 0, Items.RAW_IRON, 1);
        helper.runAfterDelay(130, () -> {
            expect(helper, crusher, 0, Items.AIR, 0);
            expect(helper, crusher, 1, metal(IRON, Form.CRUSHED), 2);
            helper.assertTrue(crusher.energy.stored() == MachineType.CRUSHER.energy - 120 * 20, "wrong aether cost: " + crusher.energy.stored());
            helper.succeed();
        });
    }

    /** It runs vanilla's recipes and ours, in half a furnace's time, and refuses what does not smelt. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void aetherFurnaceSmeltsWhatAFurnaceDoes(GameTestHelper helper) {
        MachineBlockEntity food = place(helper, MachineType.AETHER_FURNACE), dust = place(helper, new BlockPos(1, 2, 1), MachineType.AETHER_FURNACE);
        put(food, 0, Items.BEEF, 1);
        put(dust, 0, metal(TIN, Form.DUST), 1);
        int before = food.energy.stored();
        for (var item : List.of(Items.DIAMOND, Items.IRON_INGOT)) helper.assertFalse(food.items.isItemValid(0, new ItemStack(item)), item + " went in");
        int accepted = 0;
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.SMELTING))
            for (ItemStack stack : holder.value().getIngredients().getFirst().getItems()) {
                if (stack.is(Items.BARRIER)) continue;
                helper.assertTrue(food.items.isItemValid(0, stack), "refused " + stack + " of " + holder.id());
                accepted++;
            }
        helper.assertTrue(accepted > 100, "only " + accepted + " things to smelt");
        helper.runAfterDelay(90, () -> expect(helper, food, 1, Items.AIR, 0));
        helper.runAfterDelay(112, () -> {
            expect(helper, food, 0, Items.AIR, 0);
            expect(helper, food, 1, Items.COOKED_BEEF, 1);
            expect(helper, dust, 1, metal(TIN, Form.INGOT), 1);
            helper.assertValueEqual(before - food.energy.stored(), 2000, "aether for one item");
            helper.succeed();
        });
    }

    /** Ingots and dusts may be mixed, and the order of the slots does not matter. */
    @GameTest(template = "arena", timeoutTicks = 250)
    public static void kilnAlloysIngotsAndDusts(GameTestHelper helper) {
        MachineBlockEntity kiln = place(helper, MachineType.ALLOY_KILN);
        put(kiln, 0, metal(TIN, Form.INGOT), 2);
        put(kiln, 2, metal(COPPER, Form.DUST), 3);
        helper.runAfterDelay(170, () -> {
            expect(helper, kiln, 0, metal(TIN, Form.INGOT), 1);
            expect(helper, kiln, 2, Items.AIR, 0);
            expect(helper, kiln, 3, metal(BRONZE, Form.INGOT), 4);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 250)
    public static void pressKeepsItsDie(GameTestHelper helper) {
        MachineBlockEntity press = place(helper, MachineType.PRESS), noDie = place(helper, new BlockPos(1, 2, 1), MachineType.PRESS);
        put(press, 0, Items.IRON_INGOT, 2);
        put(press, 1, ModItems.ROD_DIE, 1);
        put(noDie, 0, Items.IRON_INGOT, 2);
        helper.runAfterDelay(180, () -> {
            expect(helper, press, 0, Items.AIR, 0);
            expect(helper, press, 1, ModItems.ROD_DIE, 1);
            expect(helper, press, 2, metal(IRON, Form.ROD), 4);
            expect(helper, noDie, 0, Items.IRON_INGOT, 2);
            helper.succeed();
        });
    }

    /** Quartz alone makes amethyst, but the recipe that uses more of what is there must win. */
    @GameTest(template = "arena", timeoutTicks = 300)
    public static void infuserPrefersTheBiggerRecipe(GameTestHelper helper) {
        MachineBlockEntity infuser = place(helper, MachineType.INFUSER), simple = place(helper, new BlockPos(1, 2, 1), MachineType.INFUSER);
        for (MachineBlockEntity machine : List.of(infuser, simple)) {
            put(machine, 0, Items.QUARTZ, 2);
            int filled = machine.fluidView(null).fill(ModFluids.LIQUID_AETHER.stack(100), IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(filled == 100, "infuser refused liquid aether");
        }
        put(infuser, 1, ModItems.essenceShard(Essence.TIDE), 1);
        helper.runAfterDelay(210, () -> {
            expect(helper, infuser, 0, Items.AIR, 0);
            expect(helper, infuser, 1, Items.AIR, 0);
            expect(helper, infuser, 3, Items.PRISMARINE_CRYSTALS, 4);
            expect(helper, simple, 0, Items.QUARTZ, 1);
            expect(helper, simple, 3, Items.AMETHYST_SHARD, 1);
            helper.assertTrue(infuser.tanks[0].isEmpty() && simple.tanks[0].isEmpty(), "liquid aether was not used");
            helper.succeed();
        });
    }

    /** Raw ore through crusher, mixer, washer and crystalliser: exactly three dusts, and nothing left over but sludge. */
    @GameTest(template = "arena", timeoutTicks = 1500)
    public static void slurryChainTriplesOre(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, new BlockPos(1, 2, 1), MachineType.CRUSHER);
        MachineBlockEntity mixer = place(helper, new BlockPos(3, 2, 1), MachineType.SLURRY_MIXER);
        MachineBlockEntity washer = place(helper, new BlockPos(5, 2, 1), MachineType.SLURRY_WASHER);
        MachineBlockEntity crystalliser = place(helper, new BlockPos(7, 2, 1), MachineType.CRYSTALLISER);
        put(crusher, 0, Items.RAW_COPPER, 1);
        FluidStack water = new FluidStack(Fluids.WATER, 600);
        helper.assertTrue(mixer.fluidView(null).fill(water, IFluidHandler.FluidAction.EXECUTE) == 600, "mixer refused water");
        helper.assertTrue(washer.fluidView(null).fill(water, IFluidHandler.FluidAction.EXECUTE) == 600, "washer refused water");
        helper.onEachTick(() -> {
            for (MachineBlockEntity machine : List.of(crusher, mixer, washer, crystalliser)) machine.energy.set(machine.type.energy);
            ItemStack crushed = crusher.itemView(null).extractItem(1, 64, false);
            if (!crushed.isEmpty()) helper.assertTrue(mixer.itemView(null).insertItem(0, crushed, false).isEmpty(), "mixer refused crushed ore");
            FluidUtil.tryFluidTransfer(washer.fluidView(null), mixer.fluidView(null), 1000, true);
            FluidUtil.tryFluidTransfer(crystalliser.fluidView(null), washer.fluidView(null), ModFluids.CLEAN.get(COPPER).stack(1000), true);
        });
        helper.succeedWhen(() -> {
            expect(helper, crystalliser, 0, metal(COPPER, Form.DUST), 3);
            for (MachineBlockEntity machine : List.of(mixer, crystalliser))
                for (var tank : machine.tanks) helper.assertTrue(tank.isEmpty(), machine.type.id + " still holds " + tank.getFluidAmount());
            helper.assertTrue(washer.tanks[0].isEmpty() && washer.tanks[1].isEmpty() && washer.tanks[2].isEmpty(), "washer is not empty");
            helper.assertTrue(washer.tanks[3].getFluidAmount() == 150, "sludge: " + washer.tanks[3].getFluidAmount());
        });
    }

    // ---- Pausing ----

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void missingAetherPausesWork(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        crusher.energy.set(200);
        put(crusher, 0, Items.RAW_IRON, 1);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(crusher.progress() == 10 && crusher.energy.stored() == 0, "progress " + crusher.progress() + ", aether " + crusher.energy.stored());
            expect(helper, crusher, 0, Items.RAW_IRON, 1);
            crusher.energy.set(MachineType.CRUSHER.energy);
        });
        // The first 10 ticks of work must still count.
        helper.runAfterDelay(175, () -> {
            expect(helper, crusher, 0, Items.AIR, 0);
            expect(helper, crusher, 1, metal(IRON, Form.CRUSHED), 2);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 400)
    public static void fullOutputPausesWork(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        put(crusher, 0, Items.RAW_IRON, 1);
        put(crusher, 1, metal(IRON, Form.CRUSHED), 63);
        put(crusher, 2, Items.STONE, 64);
        helper.runAfterDelay(140, () -> {
            expect(helper, crusher, 0, Items.RAW_IRON, 1);
            expect(helper, crusher, 1, metal(IRON, Form.CRUSHED), 63);
            helper.assertTrue(crusher.energy.stored() == MachineType.CRUSHER.energy, "aether was used while blocked");
            crusher.itemView(null).extractItem(2, 64, false);
        });
        helper.runAfterDelay(270, () -> {
            expect(helper, crusher, 0, Items.AIR, 0);
            expect(helper, crusher, 1, metal(IRON, Form.CRUSHED), 64);
            expect(helper, crusher, 2, metal(IRON, Form.CRUSHED), 1);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void burnerWastesNothing(GameTestHelper helper) {
        MachineBlockEntity full = place(helper, MachineType.AETHER_BURNER), lava = place(helper, new BlockPos(1, 2, 1), MachineType.AETHER_BURNER);
        put(full, 0, Items.COAL, 1);
        lava.energy.set(0);
        put(lava, 0, Items.LAVA_BUCKET, 1);
        helper.runAfterDelay(50, () -> {
            expect(helper, full, 0, Items.COAL, 1);
            expect(helper, lava, 0, Items.BUCKET, 1);
            helper.assertTrue(lava.energy.stored() > 0, "lava gave no aether");
            helper.assertTrue(lava.itemView(Direction.DOWN).extractItem(0, 1, false).is(Items.BUCKET), "the empty bucket is stuck");
            helper.succeed();
        });
    }

    // ---- Upgrades, sides and saving ----

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void upgradesChangeSpeedAndCost(GameTestHelper helper) {
        MachineBlockEntity fast = place(helper, new BlockPos(1, 2, 1), MachineType.CRUSHER), thrifty = place(helper, MachineType.CRUSHER);
        int slot = MachineType.CRUSHER.firstUpgrade();
        put(fast, slot, ModItems.SPEED_UPGRADE, 2);
        put(thrifty, slot + 1, ModItems.EFFICIENCY_UPGRADE, 2);
        for (MachineBlockEntity machine : List.of(fast, thrifty)) put(machine, 0, Items.RAW_IRON, 1);
        helper.runAfterDelay(70, () -> {
            expect(helper, fast, 1, metal(IRON, Form.CRUSHED), 2);
            helper.assertTrue(fast.energy.stored() == fast.energy.capacity - 60 * 48, "speed cost: " + fast.energy.stored());
            expect(helper, thrifty, 1, Items.AIR, 0);
        });
        helper.runAfterDelay(130, () -> {
            expect(helper, thrifty, 1, metal(IRON, Form.CRUSHED), 2);
            helper.assertTrue(thrifty.energy.stored() == thrifty.energy.capacity - 120 * 13, "efficient cost: " + thrifty.energy.stored());
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void sideModesLimitAutomation(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        crusher.energy.set(0);
        put(crusher, 1, Items.SAND, 1);
        ItemStack ore = new ItemStack(Items.RAW_IRON);
        Direction side = Direction.EAST;
        helper.assertTrue(crusher.side(side) == SideMode.BOTH, "sides should start open");

        helper.assertTrue(crusher.cycleSide(side) == SideMode.INPUT, "expected input");
        helper.assertTrue(crusher.itemView(side).insertItem(0, ore, true).isEmpty(), "input side refused ore");
        helper.assertTrue(crusher.itemView(side).extractItem(1, 1, true).isEmpty(), "input side gave items");
        helper.assertTrue(crusher.energyView(side).insert(10, true) == 10, "input side refused aether");

        helper.assertTrue(crusher.cycleSide(side) == SideMode.OUTPUT, "expected output");
        helper.assertTrue(crusher.itemView(side).insertItem(0, ore, true).getCount() == 1, "output side took ore");
        helper.assertTrue(crusher.itemView(side).extractItem(1, 1, true).is(Items.SAND), "output side kept its product");
        helper.assertTrue(crusher.energyView(side).insert(10, true) == 0, "output side took aether");

        helper.assertTrue(crusher.cycleSide(side) == SideMode.OFF, "expected closed");
        helper.assertTrue(crusher.itemView(side) == null && crusher.energyView(side) == null, "closed side is still open");
        helper.assertTrue(crusher.itemView(Direction.WEST) != null, "the other sides changed too");

        // Automation may never take ingredients back or insert into the output slots.
        put(crusher, 0, Items.RAW_IRON, 1);
        helper.assertTrue(crusher.itemView(null).extractItem(0, 1, true).isEmpty(), "ingredients can be pulled out");
        helper.assertTrue(crusher.itemView(null).insertItem(2, ore, true).getCount() == 1, "output slot took ore");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 300)
    public static void reloadKeepsProgress(GameTestHelper helper) {
        MachineBlockEntity before = place(helper, MachineType.CRUSHER);
        before.cycleSide(Direction.UP);
        put(before, 0, Items.RAW_IRON, 1);
        helper.runAfterDelay(80, () -> {
            var registries = helper.getLevel().registryAccess();
            int progress = before.progress(), energy = before.energy.stored();
            helper.assertTrue(progress > 60, "too little progress: " + progress);
            var tag = before.saveWithFullMetadata(registries);
            helper.setBlock(POS, Blocks.AIR);
            helper.setBlock(POS, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
            MachineBlockEntity after = helper.getBlockEntity(POS);
            after.loadWithComponents(tag, registries);
            helper.assertTrue(after != before && after.progress() == progress && after.energy.stored() == energy, "state was not saved");
            helper.assertTrue(after.side(Direction.UP) == SideMode.INPUT, "side settings were not saved");
        });
        // Starting again from zero at tick 80 would not finish before tick 200.
        helper.runAfterDelay(135, () -> {
            MachineBlockEntity after = helper.getBlockEntity(POS);
            expect(helper, after, 0, Items.AIR, 0);
            expect(helper, after, 1, metal(IRON, Form.CRUSHED), 2);
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void reloadKeepsFluids(GameTestHelper helper) {
        MachineBlockEntity washer = place(helper, MachineType.SLURRY_WASHER), copy = place(helper, new BlockPos(1, 2, 1), MachineType.SLURRY_WASHER);
        washer.energy.set(0);
        washer.fluidView(null).fill(ModFluids.DIRTY.get(TIN).stack(350), IFluidHandler.FluidAction.EXECUTE);
        copy.loadWithComponents(washer.saveWithoutMetadata(helper.getLevel().registryAccess()), helper.getLevel().registryAccess());
        helper.assertTrue(FluidStack.matches(copy.tanks[0].getFluid(), ModFluids.DIRTY.get(TIN).stack(350)), "copy holds " + copy.tanks[0].getFluid());
        helper.succeed();
    }

    // ---- Tanks, comparators and the menu ----

    @GameTest(template = "arena")
    public static void inputTanksNeverShareAFluid(GameTestHelper helper) {
        MachineBlockEntity washer = place(helper, MachineType.SLURRY_WASHER);
        washer.energy.set(0);
        IFluidHandler view = washer.fluidView(Direction.UP);
        FluidStack water = new FluidStack(Fluids.WATER, 5000), dirty = ModFluids.DIRTY.get(IRON).stack(1000);
        helper.assertTrue(view.fill(water, IFluidHandler.FluidAction.EXECUTE) == 5000, "washer refused water");
        helper.assertTrue(view.fill(water, IFluidHandler.FluidAction.EXECUTE) == 3000, "water went somewhere else");
        helper.assertTrue(view.fill(water, IFluidHandler.FluidAction.EXECUTE) == 0, "water overflowed into another tank");
        helper.assertTrue(view.fill(dirty, IFluidHandler.FluidAction.EXECUTE) == 1000, "washer refused slurry");
        helper.assertTrue(view.fill(ModFluids.DIRTY.get(GOLD).stack(100), IFluidHandler.FluidAction.EXECUTE) == 0, "two slurries were mixed");
        helper.assertTrue(view.fill(new FluidStack(Fluids.LAVA, 100), IFluidHandler.FluidAction.EXECUTE) == 0, "washer took lava");
        helper.assertTrue(washer.tanks[0].getFluid().is(dirty.getFluid()) && washer.tanks[1].getFluid().is(Fluids.WATER), "fluids are in the wrong tanks");
        helper.assertTrue(view.drain(1000, IFluidHandler.FluidAction.SIMULATE).isEmpty(), "input tanks can be drained");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void comparatorShowsContents(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER), battery = place(helper, new BlockPos(1, 2, 1), MachineType.BATTERY);
        crusher.energy.set(0);
        put(crusher, crusher.type.firstUpgrade(), ModItems.SPEED_UPGRADE, 2);
        helper.assertTrue(crusher.comparatorLevel() == 0, "upgrades count as contents");
        put(crusher, 0, Items.RAW_IRON, 64);
        helper.assertTrue(crusher.comparatorLevel() == 5, "one of three slots full gives " + crusher.comparatorLevel());
        helper.assertTrue(battery.comparatorLevel() == 15, "full battery gives " + battery.comparatorLevel());
        battery.energy.set(0);
        helper.assertTrue(battery.comparatorLevel() == 0, "empty battery gives " + battery.comparatorLevel());
        helper.succeed();
    }

    /** One Chronal Upgrade makes a job take 1 / 2.5 of its time for 2.5 times the aether in each tick. A second one never fits, by hand or by pipe. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void chronalUpgradeFitsOnce(GameTestHelper helper) {
        ItemStack chronal = new ItemStack(PartItems.CHRONAL_UPGRADE.get());
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        int slot = crusher.type.firstUpgrade();
        helper.assertTrue(crusher.items.insertItem(slot + 1, chronal.copyWithCount(2), false).getCount() == 1, "two went in one slot");
        helper.assertFalse(crusher.items.insertItem(slot, chronal, false).isEmpty(), "a second one went in the other slot");
        helper.assertTrue(crusher.acceptsItem(slot + 1, chronal), "its own slot no longer takes it, so a click could not swap it");
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), crusher);
        int hotbar = menu.slots.size() - 9;
        player.getInventory().setItem(0, chronal.copy());
        menu.quickMoveStack(player, hotbar);
        helper.assertValueEqual(player.getInventory().countItem(PartItems.CHRONAL_UPGRADE.get()), 1, "upgrades left after a shift-click");
        helper.assertTrue(crusher.items.getStackInSlot(slot).isEmpty(), "a shift-click put a second one in");

        put(crusher, 0, Items.RAW_IRON, 1);
        int before = crusher.energy.stored(), ticks = 0;
        var pos = crusher.getBlockPos();
        while (crusher.items.getStackInSlot(1).isEmpty() && ticks++ < 200) MachineBlockEntity.serverTick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), crusher);
        expect(helper, crusher, 1, metal(IRON, Form.CRUSHED), 2);
        helper.assertValueEqual(ticks, 48, "ticks for a job of 120");
        helper.assertValueEqual(before - crusher.energy.stored(), 48 * 50, "aether for a job of 20 each tick");

        // It adds to speed upgrades and is refused where nothing gets faster.
        helper.assertTrue(Math.abs(Upgrades.speedFactor(2, true, false) - 3.5 * Knob.MACHINE_SPEED.get()) < 1e-9, "speed with two speed upgrades");
        helper.assertTrue(Math.abs(Upgrades.energyFactor(2, true, 0, false) - 3.9 * Knob.ENERGY_USE.get()) < 1e-9, "aether with two speed upgrades");
        BlockPos other = new BlockPos(1, 2, 1);
        for (MachineType type : MachineType.values()) {
            MachineBlockEntity machine = place(helper, other, type);
            helper.assertValueEqual(machine.acceptsItem(type.firstUpgrade(), chronal), type.kind == MachineType.Kind.RECIPE, "chronal in " + type.id);
        }
        // With all upgrades the dearest job must still fit the buffer.
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get()))
            for (MachineType type : MachineType.values()) if (type.id.equals(holder.value().machine()))
                helper.assertTrue(holder.value().energy() * 3.9 * Knob.ENERGY_USE.forPreset(Preset.HARDCORE) <= type.energy, holder.id() + " needs more in a tick than " + type.id + " holds");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 250)
    public static void shiftClickMovesItemsBothWays(GameTestHelper helper) {
        MachineBlockEntity press = place(helper, MachineType.PRESS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), press);
        int hotbar = menu.slots.size() - 9;
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        player.getInventory().setItem(1, new ItemStack(ModItems.PLATE_DIE.get()));
        player.getInventory().setItem(2, new ItemStack(ModItems.SPEED_UPGRADE.get(), 5));
        put(press, 0, Items.IRON_INGOT, 1);
        // One call fills one empty slot, so the upgrades need two, as when a player shift-clicks.
        for (int i : new int[]{0, 1, 2, 2}) menu.quickMoveStack(player, hotbar + i);
        expect(helper, press, 0, Items.IRON_INGOT, 6);
        expect(helper, press, 1, ModItems.PLATE_DIE, 1);
        expect(helper, press, 3, ModItems.SPEED_UPGRADE, 2);
        expect(helper, press, 4, ModItems.SPEED_UPGRADE, 2);
        helper.assertTrue(player.getInventory().getItem(2).getCount() == 1, "upgrades were lost or duplicated");
        // Four speed upgrades make each plate take 27 ticks.
        helper.runAfterDelay(200, () -> {
            expect(helper, press, 0, Items.AIR, 0);
            expect(helper, press, 2, metal(IRON, Form.PLATE), 6);
            menu.quickMoveStack(player, 2);
            expect(helper, press, 2, Items.AIR, 0);
            helper.assertTrue(player.getInventory().countItem(metal(IRON, Form.PLATE)) == 6, "plates were lost");
            helper.succeed();
        });
    }

    @GameTest(template = "arena")
    public static void tankButtonEmptiesOneTank(GameTestHelper helper) {
        MachineBlockEntity washer = place(helper, MachineType.SLURRY_WASHER);
        washer.energy.set(0);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        MachineMenu menu = new MachineMenu(1, player.getInventory(), washer);
        washer.fluidView(null).fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE);
        washer.fluidView(null).fill(ModFluids.DIRTY.get(LEAD).stack(70), IFluidHandler.FluidAction.EXECUTE);
        helper.assertTrue(menu.clickMenuButton(player, 0), "button was refused");
        helper.assertTrue(washer.tanks[0].isEmpty() && washer.tanks[1].getFluidAmount() == 500, "the wrong tank was emptied");
        helper.assertFalse(menu.clickMenuButton(player, 4) || menu.clickMenuButton(player, -1), "a button without a tank was accepted");
        helper.succeed();
    }

    // ---- Recipe data ----

    @GameTest(template = "arena")
    public static void everyRecipeFitsItsMachine(GameTestHelper helper) {
        Map<String, Integer> found = new HashMap<>();
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            MachineRecipe r = holder.value();
            MachineType type = Arrays.stream(MachineType.values()).filter(t -> t.id.equals(r.machine())).findFirst().orElse(null);
            helper.assertTrue(type != null && type.kind == MachineType.Kind.RECIPE, holder.id() + " is for unknown machine " + r.machine());
            helper.assertTrue(r.inputs().size() + (r.catalyst().isPresent() ? 1 : 0) <= type.itemsIn && r.outputs().size() <= type.itemsOut
                    && r.fluidInputs().size() <= type.tanksIn && r.fluidOutputs().size() <= type.tanksOut, holder.id() + " does not fit " + type.id);
            helper.assertTrue(r.energy() * 6 <= type.energy, holder.id() + " may need more aether per tick than the machine holds");
            for (var input : r.inputs()) helper.assertTrue(Arrays.stream(input.getItems()).noneMatch(s -> s.is(Items.BARRIER)), holder.id() + " uses an empty tag");
            found.merge(type.id, 1, Integer::sum);
        }
        for (MachineType type : MachineType.values())
            if (type.kind == MachineType.Kind.RECIPE && !type.smelts() && !found.containsKey(type.id)) {
                helper.fail(type.id + " has no recipes");
            }
        helper.succeed();
    }

    /** Every "kind name" of 0.2, with those of attachments, components, menus and the like, because all of them are in saves or packets. */
    static final Set<String> IDS_0_2 = ids("0_2"), IDS_0_3 = ids("0_3"), IDS_1_0 = ids("1_0");

    private static Set<String> ids(String version) {
        try (var in = MachineTests.class.getResourceAsStream("/data/aetherworks/ids_" + version + ".txt")) {
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).lines().collect(Collectors.toCollection(TreeSet::new));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Worlds from 0.1 hold these ids, so none may ever be renamed. The list was taken from the 0.1.0 jar, with the conduits and upgrades that came soon after. */
    @GameTest(template = "arena")
    public static void everyIdOfTheFirstVersionExists(GameTestHelper helper) {
        checkIds(helper, "0.1", ids("0_1"));
    }

    @GameTest(template = "arena")
    public static void everyIdOfTheSecondVersionExists(GameTestHelper helper) {
        helper.assertTrue(IDS_0_2.size() > 500, "only " + IDS_0_2.size() + " ids are listed");
        checkIds(helper, "0.2", IDS_0_2);
    }

    @GameTest(template = "arena")
    public static void everyIdOfTheThirdVersionExists(GameTestHelper helper) {
        helper.assertTrue(IDS_0_3.size() > 850 && IDS_0_3.containsAll(IDS_0_2), "only " + IDS_0_3.size() + " ids are listed, or some of 0.2 are not");
        checkIds(helper, "0.3", IDS_0_3);
    }

    @GameTest(template = "arena")
    public static void everyIdOfTheFourthVersionExists(GameTestHelper helper) {
        helper.assertTrue(IDS_1_0.size() > 1000 && IDS_1_0.containsAll(IDS_0_3), "only " + IDS_1_0.size() + " ids are listed, or some of 0.3 are not");
        checkIds(helper, "1.0", IDS_1_0);
    }

    private static void checkIds(GameTestHelper helper, String version, Set<String> ids) {
        List<String> missing = new ArrayList<>();
        for (String line : ids) {
            String[] parts = line.split(" ");
            var registry = switch (parts[0]) {
                case "item" -> BuiltInRegistries.ITEM;
                case "block" -> BuiltInRegistries.BLOCK;
                case "entity" -> BuiltInRegistries.ENTITY_TYPE;
                case "fluid" -> NeoForgeRegistries.FLUID_TYPES;
                case "block_entity" -> BuiltInRegistries.BLOCK_ENTITY_TYPE;
                case "menu" -> BuiltInRegistries.MENU;
                case "component" -> BuiltInRegistries.DATA_COMPONENT_TYPE;
                case "recipe_serializer" -> BuiltInRegistries.RECIPE_SERIALIZER;
                case "attachment" -> NeoForgeRegistries.ATTACHMENT_TYPES;
                default -> throw new IllegalStateException(line);
            };
            if (!registry.containsKey(Aetherworks.id(parts[1]))) missing.add(line);
        }
        helper.assertTrue(missing.isEmpty(), "gone since " + version + ": " + missing);
        helper.succeed();
    }

    /** A data pack may name more than a stack as a result, even for a machine with one slot for it. */
    @GameTest(template = "arena")
    public static void largeResultsFitOneSlot(GameTestHelper helper) {
        var items = new net.neoforged.neoforge.items.ItemStackHandler(2);
        List<ItemStack> buckets = List.of(new ItemStack(Items.WATER_BUCKET, 2)), iron = List.of(new ItemStack(Items.IRON_INGOT, 40));
        helper.assertTrue(OutputSlots.store(items, 1, 1, buckets, true) && items.getStackInSlot(1).isEmpty(), "two buckets do not fit, or trying it left something");
        helper.assertTrue(OutputSlots.store(items, 1, 1, buckets, false) && items.getStackInSlot(1).getCount() == 2 && items.getStackInSlot(0).isEmpty(), "two buckets were not stored");
        helper.assertFalse(OutputSlots.store(items, 1, 1, buckets, false), "a full slot takes more buckets");
        // Usual results still stop at a stack.
        helper.assertTrue(OutputSlots.store(items, 0, 1, iron, false), "iron does not fit");
        helper.assertFalse(OutputSlots.store(items, 0, 1, iron, false), "more than a stack of iron fits");
        helper.assertValueEqual(items.getStackInSlot(0).getCount(), 40, "iron");
        helper.succeed();
    }

    /** A crusher as 0.1 saved it halfway through a job: no essence slot, and none of the newer values. */
    @GameTest(template = "arena")
    public static void machinesOfTheFirstVersionLoad(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
        MachineBlockEntity crusher = helper.getBlockEntity(pos);
        CompoundTag tag;
        try {
            tag = net.minecraft.nbt.TagParser.parseTag("{Items:{Size:5,Items:[{Slot:0,id:\"minecraft:raw_iron\",count:3},{Slot:3,id:\"aetherworks:speed_upgrade\",count:2}]},Tanks:[],"
                    + "Energy:1234,Progress:7,MaxProgress:60,Recipe:\"aetherworks:crusher/raw_iron\",Sides:[B;0b,1b,2b,3b,0b,0b]}");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException(e);
        }
        crusher.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.assertTrue(crusher.items.getSlots() == MachineType.CRUSHER.slots() && crusher.items.getStackInSlot(0).getCount() == 3, "items were lost");
        helper.assertTrue(crusher.items.getStackInSlot(3).is(ModItems.SPEED_UPGRADE.get()) && crusher.energy.stored() == 1234 && crusher.progress() == 7, "values were lost");
        helper.assertTrue(crusher.side(Direction.UP) == SideMode.INPUT && crusher.side(Direction.NORTH) == SideMode.OUTPUT, "side settings were lost");
        MachineBlockEntity.serverTick(helper.getLevel(), crusher.getBlockPos(), crusher.getBlockState(), crusher);
        helper.assertValueEqual(crusher.progress(), 8, "progress after a tick");
        helper.succeed();
    }

    /** Ingots a form is worth on its best route. Raw ore is worth four because of the Leaching Vat. */
    private static double worth(Form form) {
        return switch (form) {
            case ORE, DEEPSLATE_ORE, NETHER_ORE, END_ORE, TARN_ORE, RAW -> 4;
            case CRUSHED -> 2;
            case BLOCK -> 9;
            case INGOT, DUST, PLATE -> 1;
            case GEAR -> 2;
            case ROD -> 1 / 2.0;
            case WIRE -> 1 / 3.0;
            case NUGGET -> 1 / 9.0;
            case CRYSTAL, SHEET, FIBER, MOTE -> 0; // never metal
        };
    }

    /** Recipes that take a metal out of something that is not metal. Each is a source, like an ore. */
    private static final Set<String> METAL_SOURCES = Set.of("chemical_reactor/aluminum_from_clay", "chemical_reactor/sludge_recovery",
            "centrifuge/brine", "electrolyser/brine", "leaching_vat/monazite", "chemical_reactor/lithium");

    /** Whether the other metals in this ore come out with this output of this recipe. */
    private static boolean isByproduct(String recipe, ItemStack output) {
        return Leaching.ALL.stream().filter(l -> l.recipeId().equals(recipe)).flatMap(l -> l.byproducts().stream())
                .anyMatch(b -> output.is(metal(b.metal(), Form.NUGGET)) && output.getCount() == b.nuggets());
    }

    /** If no recipe raises the total worth of its metal, then no chain of recipes can loop at a profit. */
    @GameTest(template = "arena")
    public static void noRecipeCreatesMetal(GameTestHelper helper) {
        Map<Item, Double> items = new HashMap<>();
        for (AetherMaterial m : AetherMaterial.values())
            if (m.kind.isMetal()) for (Form form : Form.values()) if (m.has(form)) items.put(metal(m, form), worth(form));
        items.put(Items.NETHER_GOLD_ORE, worth(Form.ORE)); // shares a tag with the other gold ores
        Map<Fluid, Double> fluids = new HashMap<>();
        AetherMaterial.ores().forEach(m -> {
            fluids.put(ModFluids.DIRTY.get(m).source().get(), 1 / 200.0);
            fluids.put(ModFluids.CLEAN.get(m).source().get(), 1 / 200.0);
        });

        var registries = helper.getLevel().registryAccess();
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            boolean ours = holder.id().getNamespace().equals(Aetherworks.MODID);
            if (ours && METAL_SOURCES.contains(holder.id().getPath())) continue;
            double in = 0, out = 0;
            if (holder.value() instanceof MachineRecipe r) {
                for (var input : r.inputs()) in += cheapest(input.ingredient(), items) * input.count();
                for (var input : r.fluidInputs())
                    in += Arrays.stream(input.getFluids()).mapToDouble(f -> fluids.getOrDefault(f.getFluid(), 0.0)).min().orElse(0) * input.amount();
                for (ItemStack output : r.outputs()) if (!ours || !isByproduct(holder.id().getPath(), output)) out += items.getOrDefault(output.getItem(), 0.0) * output.getCount();
                for (FluidStack output : r.fluidOutputs()) out += fluids.getOrDefault(output.getFluid(), 0.0) * output.getAmount();
            } else {
                ItemStack result = holder.value().getResultItem(registries);
                List<Ingredient> ingredients = holder.value().getIngredients().stream().filter(i -> !i.isEmpty()).toList();
                // Only metal to metal: melting an old sword for a nugget is not a loop we can judge here.
                if (ingredients.isEmpty() || !items.containsKey(result.getItem())
                        || ingredients.stream().anyMatch(i -> Arrays.stream(i.getItems()).anyMatch(s -> !items.containsKey(s.getItem())))) continue;
                for (Ingredient i : ingredients) in += cheapest(i, items);
                out = items.get(result.getItem()) * result.getCount();
            }
            helper.assertTrue(out <= in + 1e-6, holder.id() + " turns " + in + " ingots of metal into " + out);
        }
        helper.succeed();
    }

    private static double cheapest(Ingredient ingredient, Map<Item, Double> worth) {
        return Arrays.stream(ingredient.getItems()).mapToDouble(s -> worth.getOrDefault(s.getItem(), 0.0)).min().orElse(0);
    }

    /** Anything a machine makes from one ingredient must not turn back into more of that ingredient. */
    @GameTest(template = "arena")
    public static void noMachineLoopIsProfitable(GameTestHelper helper) {
        record Step(String id, Ingredient input, int used, ItemStack output) {}
        var registries = helper.getLevel().registryAccess();
        List<Step> machine = new ArrayList<>(), all = new ArrayList<>();
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            String id = holder.id().toString();
            if (holder.value() instanceof MachineRecipe r) {
                if (r.inputs().size() != 1) continue;
                for (ItemStack output : r.outputs()) machine.add(new Step(id, r.inputs().get(0).ingredient(), r.inputs().get(0).count(), output));
            } else {
                List<Ingredient> used = holder.value().getIngredients().stream().filter(i -> !i.isEmpty()).toList();
                ItemStack output = holder.value().getResultItem(registries);
                // Nine of one thing, for example, but not nine different things.
                if (used.isEmpty() || output.isEmpty() || used.stream().anyMatch(i -> !i.equals(used.get(0)))) continue;
                all.add(new Step(id, used.get(0), used.size(), output));
            }
        }
        all.addAll(machine);
        for (Step there : machine)
            for (Step back : all) {
                if (!back.input.test(there.output) || !there.input.test(back.output)) continue;
                double gain = there.output.getCount() / (double) there.used * back.output.getCount() / back.used;
                helper.assertTrue(gain <= 1 + 1e-6, there.id + " and " + back.id + " multiply items by " + gain);
            }
        helper.succeed();
    }
    /** The question a Foreman asks before it sends anything. */
    @GameTest(template = "arena")
    public static void machinesTellWhetherAJobFits(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, ModBlocks.MACHINES.get(MachineType.CRUSHER).get());
        MachineBlockEntity crusher = helper.getBlockEntity(pos);
        MachineRecipe raw = recipe(helper, "crusher/raw_iron"), acid = recipe(helper, "chemical_reactor/aqua_aetheris");
        int one = raw.inputs().getFirst().count();
        helper.assertTrue(crusher.canAccept(raw), "an empty machine is full");
        helper.assertFalse(crusher.canAccept(acid), "takes the job of another machine");
        crusher.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 64 - one));
        helper.assertTrue(crusher.canAccept(raw), "one more job does not fit");
        crusher.items.setStackInSlot(0, new ItemStack(Items.RAW_IRON, 65 - one));
        helper.assertFalse(crusher.canAccept(raw), "more than a stack fits");
        crusher.items.setStackInSlot(0, new ItemStack(Items.DIRT));
        helper.assertFalse(crusher.canAccept(raw), "two things fit in one slot");

        BlockPos other = new BlockPos(6, 2, 4);
        helper.setBlock(other, ModBlocks.MACHINES.get(MachineType.CHEMICAL_REACTOR).get());
        MachineBlockEntity reactor = helper.getBlockEntity(other);
        helper.assertTrue(reactor.canAccept(acid), "an empty reactor is full");
        var fluid = acid.fluidInputs().getFirst();
        reactor.tanks[0].setFluid(fluid.getFluids()[0].copyWithAmount(reactor.tanks[0].getCapacity() - fluid.amount()));
        helper.assertTrue(reactor.canAccept(acid), "the last of the tank does not count");
        reactor.tanks[0].setFluid(fluid.getFluids()[0].copyWithAmount(reactor.tanks[0].getCapacity() - fluid.amount() + 1));
        helper.assertFalse(reactor.canAccept(acid), "a tank takes more than it holds");
        reactor.tanks[0].setFluid(com.aetherworks.fluid.ModFluids.SLUDGE.stack(1));
        helper.assertFalse(reactor.canAccept(acid), "two fluids fit in one tank");
        reactor.tanks[0].setFluid(net.neoforged.neoforge.fluids.FluidStack.EMPTY);
        helper.succeed();
    }

    private static MachineRecipe recipe(GameTestHelper helper, String id) {
        return (MachineRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id(id)).orElseThrow().value();
    }

}
