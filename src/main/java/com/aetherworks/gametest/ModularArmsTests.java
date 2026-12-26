package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.modulararms.ModularArmsChecks;
import com.aetherworks.compat.modulararms.ModularArmsCondition;
import com.aetherworks.compat.modulararms.ModularArmsHooks;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.SideSettings;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Must not mention any Modular Arms class: this one is loaded without that mod too. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ModularArmsTests {
    @GameTest(template = "arena")
    public static void modularArmsConditionReads(GameTestHelper helper) {
        // Runs with or without Modular Arms: unreadable conditions would log an error for every connected file.
        helper.assertTrue(!matches("\"module\": \"not_a_real_mod\""), "a missing module passed");
        boolean core = matches("");
        helper.assertValueEqual(core, ModularArmsCondition.module(ModularArmsHooks.CORE).test(), "core condition");
        helper.assertValueEqual(matches("\"tier_limits\": true") || matches("\"tier_limits\": false"), core, "one tier limit setting applies");
        helper.assertTrue(!(matches("\"tier_limits\": true") && matches("\"tier_limits\": false")), "both tier limit settings apply");
        helper.succeed();
    }

    private static boolean matches(String fields) {
        String json = "{\"neoforge:conditions\": [{\"type\": \"aetherworks:modular_arms\"" + (fields.isEmpty() ? "" : ", " + fields) + "}]}";
        return ICondition.conditionsMatched(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @GameTest(template = "arena")
    public static void modularArmsMaterials(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.CORE)) return;
        ModularArmsChecks.materials(helper);
    }

    @GameTest(template = "arena")
    public static void modularArmsTraits(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.CORE)) return;
        ModularArmsChecks.traits(helper);
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void modularArmsAethericRepairsNearNode(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.CORE)) return;
        ModularArmsChecks.aethericRepairsNearNode(helper);
    }

    @GameTest(template = "arena")
    public static void modularArmsVoidboundHurtsOnlyCorrupted(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.CORE)) return;
        ModularArmsChecks.voidboundHurtsOnlyCorrupted(helper);
    }

    // ---- Smeltery. Its classes are not on our class path, so its recipes are read back as JSON. ----

    private static final int INGOT = 144;
    /** Left out of the JSON when a recipe uses it. */
    private static final int DEFAULT_TEMPERATURE = 800;

    /** Every alloy must give exactly as much metal as goes in, and none may skip the Aether Forge. */
    @GameTest(template = "arena")
    public static void smelteryAlloys(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        Map<String, Map<String, Integer>> found = new HashMap<>();
        for (JsonObject recipe : smelteryRecipes(helper, "alloy").values()) {
            JsonObject result = recipe.getAsJsonObject("result");
            Map<String, Integer> inputs = new HashMap<>();
            recipe.getAsJsonArray("inputs").forEach(e -> inputs.put(e.getAsJsonObject().get("id").getAsString(), e.getAsJsonObject().get("amount").getAsInt()));
            helper.assertValueEqual(result.get("amount").getAsInt(), inputs.values().stream().mapToInt(i -> i).sum(), "amount of " + result);
            found.put(result.get("id").getAsString(), inputs);
        }
        helper.assertValueEqual(found.get("aetherworks:molten_bronze"), Map.of("modulararms_smeltery:molten_copper", 3, "aetherworks:molten_tin", 1), "bronze ingredients");
        helper.assertValueEqual(found.keySet(), Set.of("aetherworks:molten_bronze", "aetherworks:molten_brass", "aetherworks:molten_invar", "aetherworks:molten_electrum"),
                "metals the smeltery can alloy");
        helper.succeed();
    }

    /** Each cast must use a real fluid, give a real item, and give back the same amount when melted. */
    @GameTest(template = "arena")
    public static void smelteryCastingRecipesResolve(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        List<Melting> melting = melting(helper);
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        // Of 0.1, 12 ingots, 12 nuggets and the copper nugget on the table; 12 blocks in the basin.
        // Then the ingots of the six metals of 0.2 that make parts, with nuggets and blocks of titanium and tungsten.
        // Of 1.0 five ingots, with nuggets and blocks of iridium and empyrium.
        Map.of("casting_table", 25 + 8 + 8 + 7, "casting_basin", 12 + 2 + 2 + 2).forEach((type, expected) -> {
            var recipes = smelteryRecipes(helper, type);
            helper.assertValueEqual(recipes.size(), expected, "number of " + type + " recipes");
            recipes.forEach((id, recipe) -> {
                FluidStack[] fluids = FluidIngredient.CODEC.parse(ops, recipe.get("fluid")).getOrThrow().getStacks();
                ItemStack result = ItemStack.CODEC.parse(ops, recipe.get("result")).getOrThrow();
                helper.assertTrue(fluids.length == 1 && !fluids[0].isEmpty(), id + " has no fluid");
                helper.assertValueEqual(melt(melting, result), recipe.get("amount").getAsInt(), "metal in the result of " + id);
            });
        });
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void smelteryMeltsEveryForm(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        List<Melting> melting = melting(helper);
        for (AetherMaterial metal : AetherMaterial.values()) {
            boolean melts = !metal.vanillaForms.isEmpty() || metal.hasOwnMoltenFluid();
            for (Form form : Form.values()) {
                if (!metal.has(form)) continue;
                // Ore and dust of the hot metals must not skip their chemistry. Materials without a molten fluid never melt.
                boolean skipsChemistry = !metal.furnaceSmelts() && (form.isOreBlock() || form == Form.RAW || form == Form.CRUSHED || form == Form.DUST);
                helper.assertValueEqual(melt(melting, stack(metal, form)) > 0, melts && !skipsChemistry, "whether " + form.id(metal) + " melts");
            }
            if (!melts) continue;
            helper.assertValueEqual(melt(melting, stack(metal, Form.INGOT)), INGOT, metal + " ingot");
            if (metal.has(Form.BLOCK)) helper.assertValueEqual(melt(melting, stack(metal, Form.BLOCK)), INGOT * 9, metal + " block");
            if (metal.isOre() && metal.furnaceSmelts()) helper.assertValueEqual(melt(melting, stack(metal, Form.RAW)), INGOT * 2, "raw " + metal);
        }
        helper.succeed();
    }

    /** Crushing or pressing something and then melting it must not give more than melting it straight away. */
    @GameTest(template = "arena")
    public static void smelteryGivesNoFreeMetal(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        List<Melting> melting = melting(helper);
        for (var recipe : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            MachineRecipe data = recipe.value();
            if (!data.machine().equals(MachineType.PRESS.id) && !data.machine().equals(MachineType.CRUSHER.id)) continue;
            int in = data.inputs().stream().mapToInt(i -> i.count() * melt(melting, i.ingredient().getItems()[0])).sum();
            int out = data.outputs().stream().mapToInt(o -> o.getCount() * melt(melting, o)).sum();
            helper.assertTrue(in == 0 || out <= in, recipe.id() + " turns " + in + " mB of metal into " + out + " mB");
        }
        helper.succeed();
    }

    /** All tool metals can be cast into parts, and Liquid Aether is hot enough to melt anything. */
    @GameTest(template = "arena")
    public static void smelteryPartFluidsAndFuel(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        Set<String> bound = new HashSet<>();
        smelteryRecipes(helper, "material_fluid").values().forEach(r -> bound.add(r.get("material").getAsString()));
        helper.assertValueEqual(bound, ModularArmsHooks.PART_MATERIALS.stream().map(m -> "aetherworks:" + m.id).collect(Collectors.toSet()), "metals that can be cast into parts");
        var fuels = smelteryRecipes(helper, "fuel").values();
        helper.assertValueEqual(fuels.size(), 1, "number of Aetherworks fuels");
        int heat = fuels.iterator().next().get("temperature").getAsInt();
        for (Melting m : melting(helper)) helper.assertTrue(m.temperature <= heat, "Liquid Aether is too cold for a recipe that needs " + m.temperature);
        helper.succeed();
    }

    /** The basin needs no cast, so it shows that a poured metal is accepted, and only up to one block. */
    @GameTest(template = "arena")
    public static void castingBasinTakesOneBlockOfBronze(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, block(ModularArmsHooks.SMELTERY, "casting_basin"));
        IFluidHandler basin = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(basin != null, "the casting basin does not accept fluids");
        helper.assertValueEqual(basin.fill(ModFluids.SLUDGE.stack(2000), IFluidHandler.FluidAction.EXECUTE), 0, "sludge accepted by the basin");
        helper.assertValueEqual(basin.fill(ModFluids.MOLTEN.get(AetherMaterial.BRONZE).stack(2000), IFluidHandler.FluidAction.EXECUTE), INGOT * 9, "bronze accepted by the basin");
        helper.succeed();
    }

    private record Melting(Ingredient ingredient, int amount, int temperature) {}

    /** Every melting recipe, including Modular Arms' own ones for iron, gold and copper. */
    private static List<Melting> melting(GameTestHelper helper) {
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        return allSmelteryRecipes(helper, "melting").values().stream().map(r -> new Melting(Ingredient.CODEC.parse(ops, r.get("ingredient")).getOrThrow(),
                r.getAsJsonObject("result").get("amount").getAsInt(),
                r.has("temperature") ? r.get("temperature").getAsInt() : DEFAULT_TEMPERATURE)).toList();
    }

    private static int melt(List<Melting> recipes, ItemStack stack) {
        return recipes.stream().filter(m -> m.ingredient.test(stack)).mapToInt(m -> m.amount).max().orElse(0);
    }

    private static ItemStack stack(AetherMaterial metal, Form form) {
        return new ItemStack(MaterialItems.item(metal, form));
    }

    private static Map<ResourceLocation, JsonObject> smelteryRecipes(GameTestHelper helper, String type) {
        var recipes = allSmelteryRecipes(helper, type);
        recipes.keySet().removeIf(id -> !id.getNamespace().equals(Aetherworks.MODID));
        return recipes;
    }

    private static Map<ResourceLocation, JsonObject> allSmelteryRecipes(GameTestHelper helper, String type) {
        var recipeType = BuiltInRegistries.RECIPE_TYPE.get(ResourceLocation.fromNamespaceAndPath(ModularArmsHooks.SMELTERY, type));
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        Map<ResourceLocation, JsonObject> found = new HashMap<>();
        for (var recipe : helper.getLevel().getRecipeManager().getRecipes())
            if (recipe.value().getType() == recipeType) found.put(recipe.id(), Recipe.CODEC.encodeStart(ops, recipe.value()).getOrThrow().getAsJsonObject());
        return found;
    }

    // ---- Power and fluids ----

    /** Fuel Generator, three conduits, Aether Battery. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void modularArmsGeneratorChargesBattery(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.POWER)) return;
        BlockPos generator = new BlockPos(1, 2, 4), battery = new BlockPos(5, 2, 4);
        helper.setBlock(generator, block(ModularArmsHooks.POWER, "generator"));
        for (int x = 2; x <= 4; x++) helper.setBlock(new BlockPos(x, 2, 4), ModBlocks.CONDUIT.get());
        helper.setBlock(battery, ModBlocks.MACHINES.get(MachineType.BATTERY).get().defaultBlockState().setValue(MachineBlock.FACING, Direction.EAST));
        var slots = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(generator), Direction.UP);
        helper.assertTrue(slots != null, "the generator has no item slots");
        helper.assertTrue(ItemHandlerHelper.insertItem(slots, new ItemStack(Items.COAL), false).isEmpty(), "the generator refused coal");
        helper.runAfterDelay(100, () -> {
            int stored = helper.<MachineBlockEntity>getBlockEntity(battery).energy.stored();
            helper.assertTrue(stored > 0, "nothing reached the battery");
            // One piece of coal lasts 1600 / 4 ticks at 40 FE by default; allow for changed settings but not for copies.
            var source = helper.getLevel().getCapability(CoreEnergy.BLOCK, helper.absolutePos(generator), Direction.UP);
            long kept = source.stored();
            helper.runAfterDelay(20, () -> {
                int later = helper.<MachineBlockEntity>getBlockEntity(battery).energy.stored();
                helper.assertTrue(later > stored, "the battery stopped charging");
                helper.assertTrue(kept <= source.capacity() / 2, "energy is stuck in the generator");
                helper.succeed();
            });
        });
    }

    /** Seared Tank, two fluid pipes, portable tank: all of the fluid must arrive. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void fluidPipeEmptiesSearedTank(GameTestHelper helper) {
        if (missing(helper, ModularArmsHooks.SMELTERY)) return;
        BlockPos seared = new BlockPos(2, 2, 4), pipe = new BlockPos(3, 2, 4), tank = new BlockPos(5, 2, 4);
        helper.setBlock(seared, block(ModularArmsHooks.SMELTERY, "seared_tank"));
        helper.setBlock(pipe, ModBlocks.FLUID_PIPE.get());
        helper.setBlock(pipe.east(), ModBlocks.FLUID_PIPE.get());
        helper.setBlock(tank, ModBlocks.TANK.get());
        IFluidHandler source = helper.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, helper.absolutePos(seared), Direction.EAST);
        helper.assertTrue(source != null, "the Seared Tank does not accept pipes");
        var bronze = ModFluids.MOLTEN.get(AetherMaterial.BRONZE).stack(1000);
        helper.assertValueEqual(source.fill(bronze, IFluidHandler.FluidAction.EXECUTE), 1000, "molten bronze accepted by the Seared Tank");
        helper.<PipeBlockEntity>getBlockEntity(pipe).first().setMode(Direction.WEST, SideSettings.Mode.EXTRACT);
        helper.succeedWhen(() -> {
            var moved = helper.<TankBlockEntity>getBlockEntity(tank).tank.getFluid();
            helper.assertTrue(source.getFluidInTank(0).isEmpty() && moved.is(bronze.getFluid()), "the bronze has not moved");
            helper.assertValueEqual(moved.getAmount(), 1000, "bronze after the move");
        });
    }

    private static Block block(String mod, String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(mod, path));
    }

    /** Passes the test when the module it needs is not installed or the connection is switched off. */
    private static boolean missing(GameTestHelper helper, String module) {
        if (ModularArmsCondition.module(module).test()) return false;
        Aetherworks.LOGGER.info("Skipped a test because {} is not connected", module);
        helper.succeed();
        return true;
    }

    private ModularArmsTests() {}
}
