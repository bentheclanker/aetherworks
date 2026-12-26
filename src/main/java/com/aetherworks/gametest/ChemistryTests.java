package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Preset;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.machine.EngineFuel;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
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
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/**
 * Chemical machines and the acid stage. Assumes the Challenging preset. Machines are ticked by hand within one game tick,
 * and corruption is put back afterwards, because other tests share the chunk.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ChemistryTests {
    private static final BlockPos POS = new BlockPos(4, 2, 4);

    private static MachineBlockEntity place(GameTestHelper helper, MachineType type) {
        helper.setBlock(POS, Blocks.AIR);
        helper.setBlock(POS, ModBlocks.MACHINES.get(type).get());
        return helper.getBlockEntity(POS);
    }

    private static void run(GameTestHelper helper, MachineBlockEntity machine, int ticks) {
        var level = helper.getLevel();
        BlockPos at = machine.getBlockPos();
        float before = Corruption.get(level, at);
        for (int i = 0; i < ticks; i++) {
            machine.energy.set(machine.type.energy);
            MachineBlockEntity.serverTick(level, at, machine.getBlockState(), machine);
        }
        Corruption.set(level, at, before);
    }

    private static void put(MachineBlockEntity machine, int slot, ItemLike item, int count) {
        machine.items.setStackInSlot(slot, new ItemStack(item, count));
    }

    /** Through the pipe connection, so the machine chooses the tank itself. */
    private static void pour(GameTestHelper helper, MachineBlockEntity machine, FluidStack fluid) {
        helper.assertValueEqual(machine.fluidView(null).fill(fluid, FluidAction.EXECUTE), fluid.getAmount(), fluid.getHoverName().getString() + " accepted by " + machine.type.id);
    }

    private static int count(MachineBlockEntity machine, ItemLike item) {
        int count = 0;
        for (int i = 0; i < machine.type.firstUpgrade(); i++) if (machine.items.getStackInSlot(i).is(item.asItem())) count += machine.items.getStackInSlot(i).getCount();
        return count;
    }

    private static Item item(AetherMaterial m, Form form) {
        return MaterialItems.item(m, form);
    }

    private static FluidStack fluid(AetherMaterial m, int amount) {
        return ModFluids.of(m).stack(amount);
    }

    private static List<RecipeHolder<MachineRecipe>> jobs(GameTestHelper helper) {
        return helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get());
    }

    // ---- Every recipe ----

    /** Fills the machine with exactly what the recipe asks for. It must make exactly what the recipe says, and be empty after. */
    private static void checkJob(GameTestHelper helper, MachineBlockEntity machine, RecipeHolder<MachineRecipe> holder) {
        MachineRecipe r = holder.value();
        MachineType type = machine.type;
        for (int i = 0; i < r.inputs().size(); i++) put(machine, i, r.inputs().get(i).getItems()[0].getItem(), r.inputs().get(i).count());
        r.catalyst().ifPresent(c -> put(machine, type.itemsIn - 1, c.getItems()[0].getItem(), 1));
        for (int i = 0; i < r.fluidInputs().size(); i++) {
            FluidStack fluid = r.fluidInputs().get(i).getFluids()[0].copyWithAmount(r.fluidInputs().get(i).amount());
            pour(helper, machine, fluid);
            helper.assertValueEqual(machine.tanks[i].getFluidAmount(), fluid.getAmount(), holder.id() + " tank " + i);
        }
        // The Air Separator needs nothing, so it would go on and on.
        run(helper, machine, r.time());
        for (int i = 0; i < type.itemsIn; i++) {
            boolean catalyst = i == type.itemsIn - 1 && r.catalyst().isPresent();
            helper.assertValueEqual(machine.items.getStackInSlot(i).getCount(), catalyst ? 1 : 0, holder.id() + " leftovers in slot " + i);
        }
        for (int i = 0; i < type.tanksIn; i++) helper.assertTrue(machine.tanks[i].isEmpty(), holder.id() + " left some fluid");
        for (int i = 0; i < type.itemsOut; i++) {
            ItemStack expected = i < r.outputs().size() ? r.outputs().get(i) : ItemStack.EMPTY, found = machine.items.getStackInSlot(type.itemsIn + i);
            helper.assertTrue(ItemStack.matches(expected, found), holder.id() + " gave " + found + ", not " + expected);
            machine.items.setStackInSlot(type.itemsIn + i, ItemStack.EMPTY);
        }
        for (int i = 0; i < type.tanksOut; i++) {
            FluidStack expected = i < r.fluidOutputs().size() ? r.fluidOutputs().get(i) : FluidStack.EMPTY, found = machine.tanks[type.tanksIn + i].getFluid();
            helper.assertTrue(FluidStack.matches(expected, found), holder.id() + " gave " + found + ", not " + expected);
            machine.tanks[type.tanksIn + i].setFluid(FluidStack.EMPTY);
        }
        if (r.catalyst().isPresent()) machine.items.setStackInSlot(type.itemsIn - 1, ItemStack.EMPTY);
    }

    /** Also proves that no recipe is hidden by another one that wants the same things. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everyJobGivesWhatItSays(GameTestHelper helper) {
        for (MachineType type : MachineType.values()) {
            if (type.kind != MachineType.Kind.RECIPE || type.isMultiblock()) continue;
            MachineBlockEntity machine = place(helper, type);
            for (var holder : jobs(helper)) if (holder.value().machine().equals(type.id)) checkJob(helper, machine, holder);
        }
        helper.succeed();
    }

    private static final BlockPos FORGE = new BlockPos(4, 2, 4);

    /** A finished Aether Forge with its controller in the north. */
    private static MachineBlockEntity forge(GameTestHelper helper) {
        for (int y = 0; y < 4; y++)
            for (int x = -1; x <= 1; x++)
                for (int z = -1; z <= 1; z++) {
                    boolean core = x == 0 && z == 0 && (y == 1 || y == 2), vent = x == 0 && z == 0 && y == 3;
                    helper.setBlock(FORGE.offset(x, y, z), core ? Blocks.AIR : vent ? ForgeContent.VENT.get() : ForgeContent.CASING.get());
                }
        BlockPos controller = FORGE.above().north();
        helper.setBlock(controller, ModBlocks.MACHINES.get(MachineType.AETHER_FORGE).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH));
        return helper.getBlockEntity(controller);
    }

    @GameTest(template = "arena", batch = "aether_forge", timeoutTicks = 200)
    public static void everyForgeJobGivesWhatItSays(GameTestHelper helper) {
        MachineBlockEntity forge = forge(helper);
        int jobs = 0;
        for (var holder : jobs(helper)) {
            if (!holder.value().machine().equals(MachineType.AETHER_FORGE.id)) continue;
            checkJob(helper, forge, holder);
            jobs++;
        }
        helper.assertTrue(jobs >= 5, "only " + jobs + " forge recipes");

        // Coke is no coal: without oxygen it makes no steel.
        put(forge, 0, Items.IRON_INGOT, 4);
        put(forge, 1, PartItems.COKE, 4);
        pour(helper, forge, ModFluids.LIQUID_AETHER.stack(1000));
        run(helper, forge, 60);
        helper.assertValueEqual(forge.progress(), 0, "progress of steel from coke and Liquid Aether");
        helper.succeed();
    }

    // ---- Acid ----

    /** Two raw iron, crushed, dissolved and crystallised: four dust each, some chromium, and no sludge. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void leachingGivesFourDust(GameTestHelper helper) {
        MachineBlockEntity crusher = place(helper, MachineType.CRUSHER);
        put(crusher, 0, Items.RAW_IRON, 2);
        run(helper, crusher, 400);
        int crushed = count(crusher, item(IRON, CRUSHED));

        MachineBlockEntity vat = place(helper, MachineType.LEACHING_VAT);
        put(vat, 0, item(IRON, CRUSHED), crushed);
        pour(helper, vat, fluid(SULFURIC_ACID, 1000));
        run(helper, vat, 700);
        helper.assertValueEqual(count(vat, item(CHROMIUM, NUGGET)), 4, "chromium nuggets");
        helper.assertValueEqual(vat.tanks[0].getFluidAmount(), 600, "acid left");
        FluidStack slurry = vat.tanks[1].getFluid().copy();
        helper.assertTrue(slurry.is(ModFluids.CLEAN.get(IRON).source().get()), "the vat made " + slurry);

        MachineBlockEntity crystalliser = place(helper, MachineType.CRYSTALLISER);
        pour(helper, crystalliser, slurry);
        run(helper, crystalliser, 4000);
        helper.assertValueEqual(count(crystalliser, item(IRON, DUST)), 8, "iron dust from two raw iron");
        helper.assertTrue(crystalliser.tanks[0].isEmpty(), "slurry is left over");
        helper.succeed();
    }

    /** In a batch of its own, because the setting applies to the whole server. */
    @GameTest(template = "arena", batch = "aetherworks_slurry_yield")
    public static void slurryYieldAppliesToTheVat(GameTestHelper helper) {
        Preset before = AetherConfig.PRESET.get();
        MachineBlockEntity vat = place(helper, MachineType.LEACHING_VAT);
        put(vat, 0, item(IRON, CRUSHED), Leaching.CRUSHED);
        pour(helper, vat, fluid(SULFURIC_ACID, Leaching.ACID));
        try {
            AetherConfig.PRESET.set(Preset.RELAXED);
            run(helper, vat, 320);
        } finally {
            AetherConfig.PRESET.set(before);
        }
        helper.assertValueEqual(vat.tanks[1].getFluidAmount(), Leaching.SLURRY * 5 / 4, "slurry at a yield of 1.25");
        helper.assertValueEqual(count(vat, item(CHROMIUM, NUGGET)), 4, "nuggets, which no setting changes");
        helper.succeed();
    }

    /** Ichor also comes out of the vat, but no setting and no essence for slurry may add to it. */
    @GameTest(template = "arena", batch = "aetherworks_ichor_yield")
    public static void ichorIsNoSlurry(GameTestHelper helper) {
        Preset before = AetherConfig.PRESET.get();
        MachineBlockEntity vat = place(helper, MachineType.LEACHING_VAT);
        put(vat, 0, item(HOLLOWITE, CRYSTAL), 2);
        put(vat, vat.type.essenceSlot(), ModItems.essenceShard(Essence.TIDE), 1);
        pour(helper, vat, fluid(AQUA_AETHERIS, 500));
        try {
            AetherConfig.PRESET.set(Preset.RELAXED);
            run(helper, vat, 320);
        } finally {
            AetherConfig.PRESET.set(before);
        }
        helper.assertTrue(FluidStack.matches(vat.tanks[1].getFluid(), fluid(ICHOR, 1000)), "two hollowite gave " + vat.tanks[1].getFluid());
        helper.assertTrue(vat.items.getStackInSlot(vat.type.essenceSlot()).getCount() == 1 && vat.essenceUses() == 0, "the shard was wasted");
        helper.succeed();
    }

    /** The sieve chooses the gas and stays. Taking it out halfway costs nothing but time. */
    @GameTest(template = "arena")
    public static void sieveCatchesArgon(GameTestHelper helper) {
        MachineBlockEntity separator = place(helper, MachineType.AIR_SEPARATOR);
        put(separator, 0, item(ZEPHYRITE, CRYSTAL), 1);
        run(helper, separator, 200);
        helper.assertTrue(FluidStack.matches(separator.tanks[0].getFluid(), fluid(ARGON, 200)) && FluidStack.matches(separator.tanks[1].getFluid(), fluid(OXYGEN, 100)), "wrong gases");
        helper.assertValueEqual(count(separator, item(ZEPHYRITE, CRYSTAL)), 1, "zephyrite in the slot");
        run(helper, separator, 100);
        separator.items.setStackInSlot(0, ItemStack.EMPTY);
        run(helper, separator, 300);
        // Nitrogen has no place beside argon, so the machine waits.
        helper.assertTrue(FluidStack.matches(separator.tanks[0].getFluid(), fluid(ARGON, 200)) && separator.tanks[1].getFluidAmount() == 100, "gases were mixed or lost");
        helper.succeed();
    }

    // ---- Stops, breaks and reloads ----

    /** A vat with work for five jobs, stopped by whatever is full, and started again. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fullOutputsLoseNothing(GameTestHelper helper) {
        MachineBlockEntity vat = place(helper, MachineType.LEACHING_VAT);
        put(vat, 0, item(IRON, CRUSHED), 24);
        pour(helper, vat, fluid(SULFURIC_ACID, 2400));
        run(helper, vat, 6 * 320 + 50);
        // Five jobs fill the tank to its last drop.
        helper.assertValueEqual(vat.tanks[1].getFluidAmount(), 8000, "slurry in a full tank");
        helper.assertTrue(count(vat, item(IRON, CRUSHED)) == 4 && vat.tanks[0].getFluidAmount() == 400 && count(vat, item(CHROMIUM, NUGGET)) == 20, "a full tank cost something");
        vat.fluidView(null).drain(ModFluids.CLEAN.get(IRON).stack(8000), FluidAction.EXECUTE);

        for (int slot = 1; slot <= 3; slot++) put(vat, slot, Items.DIRT, 1);
        run(helper, vat, 400);
        helper.assertTrue(count(vat, item(IRON, CRUSHED)) == 4 && vat.tanks[0].getFluidAmount() == 400 && vat.tanks[1].isEmpty(), "full slots cost something");
        vat.items.setStackInSlot(2, ItemStack.EMPTY);
        run(helper, vat, 320);
        helper.assertTrue(count(vat, item(IRON, CRUSHED)) == 0 && vat.tanks[0].isEmpty() && vat.tanks[1].getFluidAmount() == 1600 && count(vat, item(CHROMIUM, NUGGET)) == 4,
                "the vat did not go on");

        // Two gases: the electrolyser must wait for both.
        MachineBlockEntity cell = place(helper, MachineType.ELECTROLYSER);
        put(cell, 2, item(IRON, ROD), 1);
        cell.tanks[2].setFluid(fluid(OXYGEN, 7800));
        pour(helper, cell, new FluidStack(Fluids.WATER, 1000));
        run(helper, cell, 300);
        helper.assertTrue(cell.tanks[0].getFluidAmount() == 1000 && cell.tanks[1].isEmpty() && cell.tanks[2].getFluidAmount() == 7800, "water was split without room for the oxygen");
        cell.tanks[2].setFluid(FluidStack.EMPTY);
        run(helper, cell, 200);
        helper.assertTrue(cell.tanks[1].getFluidAmount() == 1000 && cell.tanks[2].getFluidAmount() == 500, "the electrolyser did not go on");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void reactorGoesOnAfterAReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        MachineBlockEntity before = place(helper, MachineType.CHEMICAL_REACTOR);
        put(before, 0, item(TITANIUM, CRUSHED), 2);
        pour(helper, before, fluid(HYDROGEN, 100));
        pour(helper, before, fluid(CHLORINE, 500));
        run(helper, before, 150);
        helper.assertValueEqual(before.progress(), 150, "progress");
        var tag = before.saveWithFullMetadata(registries);
        MachineBlockEntity after = place(helper, MachineType.CHEMICAL_REACTOR);
        after.loadWithComponents(tag, registries);
        helper.assertTrue(after != before && count(after, item(TITANIUM, CRUSHED)) == 2 && after.tanks[1].getFluidAmount() == 500, "contents were lost");
        run(helper, after, 50);
        helper.assertValueEqual(count(after, item(TITANIUM, DUST)), 3, "titanium dust");
        helper.assertTrue(count(after, item(TITANIUM, CRUSHED)) == 0 && after.tanks[0].isEmpty() && after.tanks[1].isEmpty(), "the ingredients are still there");
        helper.succeed();
    }

    /** Broken halfway, a machine drops what it holds and nothing of the job. */
    @GameTest(template = "arena")
    public static void brokenAtWorkDropsItsContents(GameTestHelper helper) {
        MachineBlockEntity reactor = place(helper, MachineType.CHEMICAL_REACTOR);
        put(reactor, 0, item(TITANIUM, CRUSHED), 2);
        put(reactor, 2, PartItems.CATALYST_BED, 1);
        pour(helper, reactor, fluid(HYDROGEN, 100));
        pour(helper, reactor, fluid(CHLORINE, 500));
        run(helper, reactor, 100);
        helper.assertTrue(reactor.progress() > 0, "the reactor is not at work");
        helper.getLevel().destroyBlock(reactor.getBlockPos(), false);
        helper.assertItemEntityCountIs(item(TITANIUM, CRUSHED), POS, 3, 2);
        helper.assertItemEntityCountIs(PartItems.CATALYST_BED.get(), POS, 3, 1);
        helper.assertItemEntityNotPresent(item(TITANIUM, DUST), POS, 3);
        for (ItemEntity drop : helper.getEntities(EntityType.ITEM, POS, 3)) drop.discard();
        helper.succeed();
    }

    // ---- Rules ----

    /** The electrode chooses what the electrolyser does, and only the last slot counts. */
    @GameTest(template = "arena")
    public static void wrongElectrodeDoesNothing(GameTestHelper helper) {
        MachineBlockEntity cell = place(helper, MachineType.ELECTROLYSER);
        pour(helper, cell, new FluidStack(Fluids.WATER, 1000));
        run(helper, cell, 250);
        helper.assertValueEqual(cell.tanks[0].getFluidAmount(), 1000, "water without an electrode");
        put(cell, 2, item(COPPER, PLATE), 1);
        run(helper, cell, 250);
        helper.assertValueEqual(cell.tanks[0].getFluidAmount(), 1000, "water with a copper plate but no salt");
        put(cell, 0, item(SALT, DUST), 4);
        put(cell, 2, item(IRON, ROD), 1);
        run(helper, cell, 200);
        helper.assertTrue(cell.tanks[1].getFluid().is(ModFluids.of(HYDROGEN).source().get()) && cell.tanks[2].getFluid().is(ModFluids.of(OXYGEN).source().get()), "the iron rod made " + cell.tanks[2].getFluid());
        helper.assertValueEqual(count(cell, item(SALT, DUST)), 4, "salt beside an iron rod");
        helper.assertFalse(cell.acceptsItem(0, new ItemStack(item(IRON, ROD))), "an electrode fits the slots for ingredients");
        helper.succeed();
    }

    /** Water, air and what comes from them without any item may never become a fuel, or power would be free. */
    @GameTest(template = "arena")
    public static void waterGivesNoFuel(GameTestHelper helper) {
        Set<Fluid> known = new HashSet<>(Set.of(Fluids.WATER, Fluids.LAVA, ModFluids.LIQUID_AETHER.source().get(), ModFluids.SLUDGE.source().get()));
        boolean more = true;
        while (more) {
            more = false;
            for (var holder : jobs(helper)) {
                MachineRecipe r = holder.value();
                if (!r.inputs().isEmpty() || !r.fluidInputs().stream().allMatch(f -> Arrays.stream(f.getFluids()).anyMatch(s -> known.contains(s.getFluid())))) continue;
                for (FluidStack output : r.fluidOutputs()) more |= known.add(output.getFluid());
            }
        }
        helper.assertTrue(known.contains(ModFluids.of(HYDROGEN).source().get()), "water gives no hydrogen");
        for (Fluid fluid : known) helper.assertTrue(EngineFuel.of(new FluidStack(fluid, 1000)) == null, BuiltInRegistries.FLUID.getKey(fluid) + " burns");
        helper.succeed();
    }

    // ---- Essences ----

    /** With Terra, one salt in four jobs comes free, and never more than one for each. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void terraSpinsOutMoreSalt(GameTestHelper helper) {
        MachineBlockEntity centrifuge = place(helper, MachineType.CENTRIFUGE);
        put(centrifuge, centrifuge.type.essenceSlot(), ModItems.essenceShard(Essence.TERRA), 64);
        int salt = 0, magnesium = 0, jobs = 400;
        for (int i = 0; i < jobs; i++) {
            pour(helper, centrifuge, OilFluids.BRINE.stack(2000));
            run(helper, centrifuge, 100);
            int made = count(centrifuge, item(SALT, DUST));
            helper.assertTrue(made == 3 || made == 4, "one job gave " + made + " salt");
            salt += made;
            magnesium += count(centrifuge, item(MAGNESIUM, NUGGET));
            for (int slot = 1; slot <= 3; slot++) centrifuge.items.setStackInSlot(slot, ItemStack.EMPTY);
        }
        helper.assertValueEqual(magnesium, jobs, "magnesium, which is not the first product");
        // Far beyond five standard deviations of a chance of 25%.
        helper.assertTrue(salt > 3 * jobs + 50 && salt < 3 * jobs + 150, jobs + " jobs gave " + salt + " salt");
        helper.succeed();
    }

    /** The tide shard goes into jobs with Liquid Aether only. */
    @GameTest(template = "arena")
    public static void tideSparesLiquidAetherInTheInfuser(GameTestHelper helper) {
        MachineBlockEntity infuser = place(helper, MachineType.INFUSER);
        put(infuser, infuser.type.essenceSlot(), ModItems.essenceShard(Essence.TIDE), 64);
        int spared = 0, jobs = 400;
        for (int i = 0; i < jobs; i++) {
            put(infuser, 0, item(SALT, DUST), 2);
            pour(helper, infuser, ModFluids.LIQUID_AETHER.stack(100 - infuser.tanks[0].getFluidAmount()));
            run(helper, infuser, 100);
            helper.assertValueEqual(count(infuser, item(AETHER_SALT, DUST)), 2, "aether salt");
            infuser.items.setStackInSlot(infuser.type.itemsIn, ItemStack.EMPTY);
            if (infuser.tanks[0].getFluidAmount() == 100) spared++;
            else helper.assertTrue(infuser.tanks[0].isEmpty(), "part of the Liquid Aether was spared");
        }
        helper.assertTrue(spared > 50 && spared < 150, spared + " of " + jobs + " jobs were free");
        helper.succeed();
    }

    // ---- Order of progress ----

    /** What can be reached in a survival world without oil or large plants, with the recipes that pass the filter. */
    private static Progress reach(GameTestHelper helper, Predicate<RecipeHolder<?>> recipes) {
        Progress progress = new Progress(List.of());
        Stream.of(AetherMaterial.values()).filter(AetherMaterial::hasOreBlock).forEach(m -> progress.items.add(item(m, m.oreDrop())));
        progress.fluids.add(Fluids.WATER);
        var level = helper.getLevel();
        List<RecipeHolder<?>> allowed = level.getRecipeManager().getRecipes().stream().filter(recipes).toList();
        while (progress.step(allowed, level.registryAccess())) {}
        return progress;
    }

    private static boolean reached(Progress progress, AetherMaterial m) {
        if (m.kind.isFluid()) return progress.fluids.contains(ModFluids.of(m).source().get());
        return Stream.of(Form.values()).filter(m::has).anyMatch(form -> progress.items.contains(item(m, form)));
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everythingButPlasticComesBeforeOil(GameTestHelper helper) {
        Progress progress = reach(helper, r -> true);
        Set<AetherMaterial> missing = EnumSet.noneOf(AetherMaterial.class);
        for (AetherMaterial m : AetherMaterial.values()) if (!m.isFirstVersion() && !reached(progress, m)) missing.add(m);
        // The last six need a reactor, and so parts made of plastic.
        helper.assertValueEqual(missing, EnumSet.of(ETHYLENE, POLYETHYLENE, GLOAM_RESIN, POLYVINYL, EPOXY, AETHERWEAVE, POLYIMIDE, STARWEAVE,
                AETHER_PLASMA, SPENT_AETHERIUM, ASCENDIUM, CORONIUM, HORALITE, AXIOMITE), "materials that need oil");

        Set<String> gone = new TreeSet<>(), early = new TreeSet<>();
        MaterialItems.forEachItem((m, form) -> {
            if (!missing.contains(m) && !form.isOreBlock() && !progress.items.contains(item(m, form)) && !item(m, form).builtInRegistryHolder().key().location().getNamespace().equals("minecraft"))
                gone.add(form.id(m));
        });
        List<ItemLike> needed = List.of(PartItems.RUBBER_GASKET, PartItems.AETHER_MOTOR, PartItems.HEATING_COIL, PartItems.DRILL_HEAD, PartItems.CATALYST_BED, PartItems.COKE,
                PartItems.WARD_UPGRADE, StructureContent.PLANT_CASING, StructureContent.PLANT_PORT, StructureContent.AETHERGLASS);
        for (ItemLike item : needed) if (!progress.has(item)) gone.add(item.asItem().toString());
        for (MachineType type : MachineType.values()) if (!progress.has(ModBlocks.MACHINES.get(type))) gone.add(type.id);
        for (ItemLike item : List.<ItemLike>of(PartItems.CIRCUIT_BOARD, PartItems.ETCHED_CIRCUIT, PartItems.RESONANT_CIRCUIT, PartItems.MEMBRANE, PartItems.STORAGE_CELL))
            if (progress.has(item)) early.add(item.asItem().toString());
        helper.assertTrue(gone.isEmpty(), "cannot be made without oil: " + gone);
        helper.assertTrue(early.isEmpty(), "can be made without oil: " + early);
        helper.succeed();
    }

    /** Takes one machine away at a time. What it is meant to unlock must then be out of reach. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everyChemicalMachineIsNeeded(GameTestHelper helper) {
        checkWithout(helper, MachineType.ELECTROLYSER, TITANIUM, TUNGSTEN, HUSHSTEEL, MAGNESIUM, HYDROGEN, CHLORINE, PHLOGISTON, DEUTERIUM, HEAVY_AETHERIUM, BLACKFIRE);
        // Lithium from mud is a second way to duralumin since 1.0. The first one still needs the magnesium.
        Progress noLithium = reach(helper, r -> !r.id().getPath().equals("alloy_kiln/duralumin_lithium") && !(r.value() instanceof MachineRecipe job && job.machine().equals(MachineType.ELECTROLYSER.id)));
        helper.assertFalse(noLithium.items.contains(item(DURALUMIN, INGOT)), "duralumin needs neither the Electrolyser nor lithium");
        checkWithout(helper, MachineType.CHEMICAL_REACTOR, TUNGSTEN, HUSHSTEEL, SULFURIC_ACID, STAINLESS_STEEL, NICHROME, PHLOGISTON, AQUA_AETHERIS);
        checkWithout(helper, MachineType.LEACHING_VAT, CHROMIUM, MANGANESE, STAINLESS_STEEL, NICHROME, COBALT, PLATINUM, SOLDER, NEODYMIUM, ICHOR, OSMIUM, THORIUM, ZIRCONIUM, NIOBIUM);
        checkWithout(helper, MachineType.AIR_SEPARATOR, NITROGEN, RESONANT_SILICON, GALLIUM_NITRIDE, GRAPHITE, ARGON, NODEGLASS, NITRIC_ACID, OSMIUM, ALKAHEST);
        helper.succeed();
    }

    /** Ore and what grinding it gives do not count: the metal must be out of reach. */
    private static void checkWithout(GameTestHelper helper, MachineType type, AetherMaterial... blocked) {
        Progress progress = reach(helper, r -> !(r.value() instanceof MachineRecipe job && job.machine().equals(type.id)));
        for (AetherMaterial m : blocked)
            helper.assertFalse(m.has(INGOT) ? progress.items.contains(item(m, INGOT)) : reached(progress, m), m + " can be made without the " + type.displayName);
    }

    /** Stands for the Aether Reactor, so that the order below does not depend on how it is built: all that its blocks and its fuel are made of. */
    private static void reactor(Progress progress) {
        List<ItemLike> parts = List.of(PartItems.FUEL_CELL, PartItems.CONTROL_ROD, PartItems.SUPERCONDUCTING_COIL, PartItems.LOGIC_CORE, PartItems.DISPLAY_PANEL, PartItems.RESONANT_CIRCUIT,
                StructureContent.AETHERGLASS, item(DAWNSTEEL, PLATE), item(SUPERALLOY, PLATE), item(ECLIPSITE, CRYSTAL), item(MIRRORSTEEL, PLATE), item(NIOBIUM_TIN, WIRE));
        if (!parts.stream().allMatch(progress::has)) return;
        progress.fluids.add(ModFluids.of(AETHER_PLASMA).source().get());
        progress.items.add(item(SPENT_AETHERIUM, INGOT));
    }

    /** Stands for the last boss: its key, and the offerings that open the way. */
    private static void unfinished(Progress progress) {
        List<ItemLike> needed = List.of(ModFluids.of(BLACKFIRE).bucket(), ModItems.HOLLOW_CORE, item(MIRRORSTEEL, PLATE), item(QUINTESSENCE, MOTE), item(ASCENDIUM, PLATE), item(ECLIPSITE, CRYSTAL),
                item(MURKSTEEL, PLATE));
        if (needed.stream().allMatch(progress::has)) progress.items.addAll(List.of(PartItems.GODSPARK.get(), PartItems.UNFINISHED_PLATE.get()));
    }

    private static void checkMissing(GameTestHelper helper, String when, Predicate<AetherMaterial> mined, Predicate<RecipeHolder<?>> recipes, List<ProgressRule> more, Set<AetherMaterial> materials, Set<Item> parts) {
        List<ProgressRule> rules = new ArrayList<>(List.of(new OilProgress(), new PlantProgress(), new TarnishProgress(), new WellmawProgress()));
        rules.addAll(more);
        Progress progress = new Progress(rules);
        Stream.of(AetherMaterial.values()).filter(AetherMaterial::hasOreBlock).filter(mined).forEach(m -> progress.items.add(item(m, m.oreDrop())));
        progress.fluids.addAll(List.of(Fluids.WATER, Fluids.LAVA));
        var level = helper.getLevel();
        List<RecipeHolder<?>> allowed = level.getRecipeManager().getRecipes().stream().filter(recipes).toList();
        while (progress.step(allowed, level.registryAccess())) {}
        Set<AetherMaterial> missing = EnumSet.noneOf(AetherMaterial.class);
        // All forms, as an ore without its metal would not help.
        for (AetherMaterial m : AetherMaterial.values())
            if (m.kind.isFluid() ? !reached(progress, m) : Stream.of(Form.values()).anyMatch(f -> !f.isOreBlock() && m.has(f) && !progress.has(item(m, f)))) missing.add(m);
        helper.assertValueEqual(missing, materials, "materials out of reach " + when);
        Set<Item> missingParts = new HashSet<>();
        Stream.concat(PartItems.parts().stream(), Stream.of(PartItems.CHRONAL_UPGRADE)).forEach(part -> {
            if (!progress.has(part)) missingParts.add(part.get());
        });
        helper.assertValueEqual(missingParts, parts, "parts out of reach " + when);
    }

    /** The End, then the reactor, then the last boss: each step opens exactly what it should, and nothing needs what comes after it. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void ascendanceHasItsOrder(GameTestHelper helper) {
        ProgressRule reactor = ChemistryTests::reactor, boss = ChemistryTests::unfinished;
        Set<AetherMaterial> last = EnumSet.of(AXIOMITE), plasma = EnumSet.of(AETHER_PLASMA, SPENT_AETHERIUM, ASCENDIUM, CORONIUM, HORALITE, AXIOMITE), end = EnumSet.copyOf(plasma);
        end.addAll(EnumSet.of(IRIDIUM, OSMIUM, EMPYRIUM, NULLITE, QUINTESSENCE, PANACEA, STARWEAVE, STILLGOLD, SOARSTONE, ECLIPSITE, MIRRORSTEEL, BLACKFIRE));
        Set<Item> late = Set.of(PartItems.ASCENDANT_CORE.get(), PartItems.CHRONAL_UPGRADE.get());
        checkMissing(helper, "without the End", m -> !m.has(END_ORE), r -> true, List.of(reactor, boss), end,
                Set.of(PartItems.ASCENDANT_CORE.get(), PartItems.CHRONAL_UPGRADE.get(), PartItems.CONTROL_ROD.get(), PartItems.SUPERCONDUCTING_COIL.get(), PartItems.FLIGHT_CORE.get()));
        checkMissing(helper, "without a reactor", m -> true, r -> true, List.of(boss), plasma, late);
        checkMissing(helper, "before the last boss", m -> true, r -> true, List.of(reactor), last, Set.of());
        checkMissing(helper, "in the end", m -> true, r -> true, List.of(reactor, boss), Set.of(), Set.of());

        // Without the first blackfire from nullite, reactor and eclipsite would wait for each other.
        Set<AetherMaterial> circle = EnumSet.copyOf(plasma);
        circle.addAll(EnumSet.of(BLACKFIRE, ECLIPSITE));
        checkMissing(helper, "without the first blackfire", m -> true, r -> !r.id().getPath().equals("chemical_reactor/blackfire_first"), List.of(reactor, boss), circle,
                Set.of(PartItems.ASCENDANT_CORE.get(), PartItems.CHRONAL_UPGRADE.get(), PartItems.CONTROL_ROD.get()));
        helper.succeed();
    }

    /** What nine fuel cells leave must not make nine new ones, with or without essences. */
    @GameTest(template = "arena")
    public static void spentFuelNeverPaysForItself(GameTestHelper helper) {
        for (var holder : jobs(helper)) {
            MachineRecipe r = holder.value();
            int spent = r.inputs().stream().filter(i -> i.ingredient().test(new ItemStack(item(SPENT_AETHERIUM, INGOT)))).mapToInt(i -> i.count()).sum();
            int fresh = r.outputs().stream().filter(o -> o.is(item(HEAVY_AETHERIUM, INGOT))).mapToInt(ItemStack::getCount).sum();
            if (spent > 0) helper.assertTrue(fresh * 4 <= spent, holder.id() + " turns " + spent + " spent aetherium into " + fresh + " heavy aetherium");
        }
        // A cell takes as much heavy aetherium as it leaves spent, so nothing may give a cell for less.
        var cell = helper.getLevel().getRecipeManager().byKey(Aetherworks.id("fuel_cell")).orElseThrow().value();
        helper.assertValueEqual(cell.getIngredients().stream().filter(i -> i.test(new ItemStack(item(HEAVY_AETHERIUM, ROD)))).count(), 4L, "rods in a fuel cell");
        helper.succeed();
    }

    private ChemistryTests() {}
}
