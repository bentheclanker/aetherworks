package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.EverfullRecipe;
import com.aetherworks.fluid.Hazards;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.Leaching;
import com.aetherworks.material.MaterialKind;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.Plant;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/** The rules that every row of the material list must keep. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class MaterialTests {
    @GameTest(template = "arena")
    public static void kindsMatchForms(GameTestHelper helper) {
        for (AetherMaterial m : AetherMaterial.values()) {
            helper.assertValueEqual(m.has(Form.INGOT), m.kind.isMetal(), "whether " + m + " has an ingot");
            helper.assertValueEqual(m.has(Form.CRYSTAL), m.kind == MaterialKind.CRYSTAL, "whether " + m + " has a crystal");
            helper.assertValueEqual(m.has(Form.MOTE), m.kind == MaterialKind.ESSENCE, "whether " + m + " has a mote");
            helper.assertValueEqual(m.has(Form.SHEET) || m.has(Form.FIBER), m.kind == MaterialKind.POLYMER, "whether " + m + " has a sheet or fibre");
            helper.assertValueEqual(m.forms.isEmpty() && m.vanillaForms.isEmpty(), m.kind.isFluid(), "whether " + m + " has no items");
            helper.assertValueEqual(ModFluids.PLAIN.containsKey(m), m.kind.isFluid(), "whether " + m + " is a fluid");
            helper.assertValueEqual(ModFluids.MOLTEN.containsKey(m), m.hasOwnMoltenFluid(), "whether " + m + " has a molten fluid");
            helper.assertTrue(m.miningTag != null || m.forms.stream().noneMatch(f -> f.block), m + " has blocks but no mining tag");
            if (m.hasOreBlock()) helper.assertTrue(m.has(m.oreDrop()), m + " ore drops nothing");
        }
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void coloursDiffer(GameTestHelper helper) {
        Map<String, AetherMaterial> seen = new HashMap<>();
        for (AetherMaterial m : AetherMaterial.values()) {
            AetherMaterial other = seen.put(m.kind + " " + m.color, m);
            helper.assertTrue(other == null, m + " looks like " + other);
        }
        helper.succeed();
    }

    /** Otherwise a furnace could skip the chemistry of these metals. */
    @GameTest(template = "arena")
    public static void hotMetalsNeedMachines(GameTestHelper helper) {
        Set<Item> hot = new HashSet<>();
        for (AetherMaterial m : AetherMaterial.values())
            if (m.kind.isMetal() && !m.furnaceSmelts()) for (Form form : m.forms) hot.add(MaterialItems.item(m, form));
        helper.assertTrue(hot.contains(MaterialItems.item(AetherMaterial.TITANIUM, Form.INGOT)) && hot.contains(MaterialItems.item(AetherMaterial.TUNGSTEN, Form.INGOT))
                && hot.contains(MaterialItems.item(AetherMaterial.MURKITE, Form.INGOT)), "titanium, tungsten or murkite can be smelted");
        for (var holder : helper.getLevel().getRecipeManager().getRecipes())
            if (holder.value() instanceof AbstractCookingRecipe recipe)
                helper.assertFalse(hot.contains(recipe.getResultItem(helper.getLevel().registryAccess()).getItem()), holder.id() + " smelts a metal that is too hot for it");
        helper.succeed();
    }

    /** Every metal ore has exactly one acid. */
    @GameTest(template = "arena")
    public static void everyOreCanBeLeached(GameTestHelper helper) {
        helper.assertValueEqual(Leaching.ALL.stream().map(Leaching::ore).toList().size(), (int) AetherMaterial.ores().count(), "ores that acid dissolves");
        AetherMaterial.ores().forEach(m -> {
            Leaching leaching = Leaching.of(m);
            helper.assertTrue(leaching != null, "nothing dissolves " + m);
            ModFluids.of(leaching.acid());
            for (var byproduct : leaching.byproducts()) helper.assertTrue(byproduct.metal() != m && byproduct.metal().has(Form.NUGGET), m + " gives a wrong byproduct");
        });
        helper.succeed();
    }

    /** The End was there in 0.1, so only the look of its ores is new: they need diamond, and their metal its acid. */
    @GameTest(template = "arena")
    public static void oresOfTheEnd(GameTestHelper helper) {
        for (AetherMaterial m : List.of(AetherMaterial.IRIDIUM, AetherMaterial.EMPYRIUM, AetherMaterial.NULLITE)) {
            var ore = MaterialItems.block(m, Form.END_ORE).defaultBlockState();
            helper.assertFalse(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore), "an iron pickaxe mines " + m);
            helper.assertTrue(new ItemStack(Items.DIAMOND_PICKAXE).isCorrectToolForDrops(ore), "a diamond pickaxe cannot mine " + m);
            helper.assertFalse(m.furnaceSmelts(), "a furnace smelts " + m);
        }
        helper.assertValueEqual(Leaching.of(AetherMaterial.IRIDIUM).acid(), AetherMaterial.NITRIC_ACID, "acid for iridium");
        helper.assertValueEqual(Leaching.of(AetherMaterial.EMPYRIUM).acid(), AetherMaterial.ALKAHEST, "acid for empyrium");
        helper.assertTrue(EssenceBonus.shard(new ItemStack(MaterialItems.item(AetherMaterial.QUINTESSENCE, Form.MOTE))) == null, "quintessence counts as an essence");
        for (var item : List.of(PartItems.UNFINISHED_PLATE, PartItems.GODSPARK)) helper.assertTrue(new ItemStack(item.get()).has(DataComponents.FIRE_RESISTANT), item.getId() + " burns");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void cokeAndPyrelithBurn(GameTestHelper helper) {
        Map.of(PartItems.COKE.get(), 3200, PartItems.COKE_BLOCK.asItem(), 28_800, MaterialItems.item(AetherMaterial.PYRELITH, Form.CRYSTAL), 2400)
                .forEach((item, time) -> helper.assertValueEqual(new ItemStack(item).getBurnTime(null), time, "burning time of " + item));
        helper.assertFalse(new ItemStack(PartItems.COKE.get()).is(net.minecraft.tags.ItemTags.COALS), "coke counts as coal");
        helper.succeed();
    }

    /** Follows the model of each item to its textures. */
    @GameTest(template = "arena")
    public static void everyItemHasATexture(GameTestHelper helper) {
        Set<String> missing = new TreeSet<>();
        for (var item : ModItems.ITEMS.getEntries()) checkModel("item/" + item.getId().getPath(), missing);
        for (var fluid : ModFluids.all())
            for (String suffix : List.of("", "_flow")) checkFile("textures/" + fluid.texture().getPath() + suffix + ".png", missing);
        helper.assertTrue(missing.isEmpty(), "missing files: " + missing);
        helper.succeed();
    }

    private static void checkModel(String model, Set<String> missing) {
        String path = "models/" + model + ".json";
        checkFile(path, missing);
        if (missing.contains(path)) return;
        JsonObject json;
        try (Reader reader = Files.newBufferedReader(asset(path))) {
            json = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (json.has("textures")) for (var texture : json.getAsJsonObject("textures").entrySet()) {
            String name = texture.getValue().getAsString();
            if (name.startsWith(Aetherworks.MODID + ":")) checkFile("textures/" + ResourceLocation.parse(name).getPath() + ".png", missing);
        }
        if (json.has("parent") && json.get("parent").getAsString().startsWith(Aetherworks.MODID + ":"))
            checkModel(ResourceLocation.parse(json.get("parent").getAsString()).getPath(), missing);
    }

    private static void checkFile(String path, Set<String> missing) {
        if (!Files.exists(asset(path))) missing.add(path);
    }

    private static Path asset(String path) {
        return ModList.get().getModFileById(Aetherworks.MODID).getFile().findResource(("assets/" + Aetherworks.MODID + "/" + path).split("/"));
    }

    /** Tags let recipes, filters and other mods find a material. */
    @GameTest(template = "arena")
    public static void everyMaterialAndPartHasATag(GameTestHelper helper) {
        Set<Item> items = new HashSet<>();
        MaterialItems.forEachItem((m, form) -> {
            Item item = MaterialItems.item(m, form);
            items.add(item);
            helper.assertTrue(new ItemStack(item).is(form.itemTag(m)) && new ItemStack(item).is(form.parentItemTag()), form.id(m) + " lacks its tag");
        });
        PartItems.parts().forEach(part -> items.add(part.get()));
        items.addAll(List.of(PartItems.COKE.get(), PartItems.COKE_BLOCK.asItem(), PartItems.WARD_UPGRADE.get(), PartItems.CHRONAL_UPGRADE.get()));
        for (var fluid : ModFluids.all()) {
            items.add(fluid.bucket().get());
            helper.assertTrue(fluid.source().get().is(Tags.Fluids.GASEOUS) == fluid.isGas(), fluid.id() + " is wrongly tagged as a gas or liquid");
        }
        for (Item item : items) {
            helper.assertTrue(item != Items.AIR, "an item is not registered");
            helper.assertTrue(new ItemStack(item).getTags().findAny().isPresent(), BuiltInRegistries.ITEM.getKey(item) + " has no tag");
        }
        helper.succeed();
    }

    // ---- Recipes ----

    /** How often a material is used in a way that is no recipe: engine fuel, a bucket on the ground, and inside a chamber or reactor once that exists. */
    private static int otherUses(AetherMaterial m) {
        if (m == AetherMaterial.PHLOGISTON || m.kind.isFluid() && Hazards.cleanses(ModFluids.of(m).source().get())) return 1;
        if (m == AetherMaterial.DEUTERIUM || m == AetherMaterial.WINTERBREATH) return Plant.AETHER_REACTOR.block().isPresent() ? 1 : 0;
        boolean inChamber = Stream.of(Essence.values()).anyMatch(e -> AetherMaterial.of(e) == m) || m == AetherMaterial.STILLWATER || m == AetherMaterial.RADIANCE;
        return inChamber && Plant.NODE_CHAMBER.block().isPresent() ? 1 : 0;
    }

    /** What a recipe takes and gives. Molten metals are left out, because they belong to the Smeltery. */
    private record Work(String id, Set<Item> itemsIn, Set<Fluid> fluidsIn, Set<Item> itemsOut) {}

    private static List<Work> recipes(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        List<Work> all = new ArrayList<>();
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            Recipe<?> recipe = holder.value();
            Set<Item> in = new HashSet<>(), out = new HashSet<>();
            Set<Fluid> fluids = new HashSet<>();
            if (recipe instanceof MachineRecipe r) {
                r.inputs().forEach(i -> Stream.of(i.getItems()).forEach(s -> in.add(s.getItem())));
                r.catalyst().ifPresent(c -> Stream.of(c.getItems()).forEach(s -> in.add(s.getItem())));
                r.fluidInputs().forEach(f -> Stream.of(f.getFluids()).forEach(s -> fluids.add(s.getFluid())));
                r.outputs().forEach(s -> out.add(s.getItem()));
            } else if (recipe instanceof RitualRecipe r) {
                Stream.concat(Stream.of(r.center()), r.pedestals().stream()).forEach(i -> Stream.of(i.getItems()).forEach(s -> in.add(s.getItem())));
                out.add(r.result().getItem());
            } else if (recipe instanceof EverfullRecipe) {
                in.add(MaterialItems.item(AetherMaterial.AXIOMITE, Form.CRYSTAL));
                AscendantContent.armour().forEach(piece -> out.add(piece.get()));
                out.addAll(List.of(AscendantContent.STAFF.get(), AscendantContent.TOOL.get()));
            } else if (!recipe.isSpecial()) {
                recipe.getIngredients().forEach(i -> Stream.of(i.getItems()).forEach(s -> in.add(s.getItem())));
                out.add(recipe.getResultItem(registries).getItem());
            }
            all.add(new Work(holder.id().toString(), in, fluids, out));
        }
        return all;
    }

    private static Set<Item> family(AetherMaterial m) {
        Set<Item> family = new HashSet<>();
        for (Form form : Form.values()) if (m.has(form)) family.add(MaterialItems.item(m, form));
        return family;
    }

    /** Turning a material into another shape of itself is no use. A recipe that only gives a fluid is one. */
    @GameTest(template = "arena")
    public static void everyMaterialHasTwoUses(GameTestHelper helper) {
        List<Work> recipes = recipes(helper);
        Set<String> wrong = new TreeSet<>();
        for (AetherMaterial m : AetherMaterial.values()) {
            Set<Item> family = family(m);
            long uses = recipes.stream().filter(r -> m.kind.isFluid() ? r.fluidsIn.contains(ModFluids.of(m).source().get()) || r.itemsIn.contains(ModFluids.of(m).bucket().get())
                    : r.itemsIn.stream().anyMatch(family::contains) && (r.itemsOut.isEmpty() || !family.containsAll(r.itemsOut))).count() + otherUses(m);
            if (uses < 2) wrong.add(m.id + " (" + uses + ")");
        }
        helper.assertTrue(wrong.isEmpty(), "materials with less than two uses: " + wrong);
        helper.succeed();
    }

    /** Blocks are for building, so they need nothing else. */
    @GameTest(template = "arena")
    public static void everyFormIsUsed(GameTestHelper helper) {
        Set<Item> used = new HashSet<>();
        for (Work r : recipes(helper)) {
            used.addAll(r.itemsIn);
            used.addAll(r.itemsOut);
        }
        Set<String> wrong = new TreeSet<>();
        MaterialItems.forEachItem((m, form) -> {
            if (form != Form.BLOCK && !used.contains(MaterialItems.item(m, form))) wrong.add(form.id(m));
        });
        helper.assertTrue(wrong.isEmpty(), "forms in no recipe: " + wrong);
        helper.succeed();
    }

    /** Pipes fill the first tank that takes a fluid. If a fluid had two places, it could end up in the wrong one and block the machine. */
    @GameTest(template = "arena")
    public static void fluidsKeepTheirTank(GameTestHelper helper) {
        Map<String, Integer> places = new HashMap<>();
        for (var holder : helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get())) {
            MachineRecipe r = holder.value();
            for (int tank = 0; tank < r.fluidInputs().size(); tank++)
                for (var fluid : r.fluidInputs().get(tank).getFluids()) {
                    Integer other = places.put(r.machine() + " " + BuiltInRegistries.FLUID.getKey(fluid.getFluid()), tank);
                    helper.assertTrue(other == null || other == tank, holder.id() + " takes " + fluid.getHoverName().getString() + " by another tank than other recipes");
                }
        }
        helper.succeed();
    }

    /** If a bigger job holds everything that a smaller one needs, it must also count as bigger for the machine. */
    @GameTest(template = "arena")
    public static void noRecipeHidesAnother(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager().getAllRecipesFor(ModContent.MACHINE_RECIPE.get());
        for (var big : recipes)
            for (var small : recipes) {
                if (big == small || !big.value().machine().equals(small.value().machine()) || !covers(big.value(), small.value())) continue;
                helper.assertTrue(size(big.value()) > size(small.value()), small.id() + " can take the place of " + big.id());
            }
        helper.succeed();
    }

    private static int size(MachineRecipe r) {
        return r.inputs().size() + r.fluidInputs().size() + (r.catalyst().isPresent() ? 1 : 0);
    }

    /** Whether a machine that holds just what the first needs could also do the second. */
    private static boolean covers(MachineRecipe has, MachineRecipe wants) {
        if (wants.fluidInputs().size() > has.fluidInputs().size() || wants.inputs().size() > has.inputs().size()) return false;
        if (wants.catalyst().isPresent() && (has.catalyst().isEmpty() || Stream.of(has.catalyst().get().getItems()).noneMatch(wants.catalyst().get()))) return false;
        for (int i = 0; i < wants.fluidInputs().size(); i++) {
            var need = wants.fluidInputs().get(i);
            int held = has.fluidInputs().get(i).amount();
            if (Stream.of(has.fluidInputs().get(i).getFluids()).noneMatch(f -> need.test(f.copyWithAmount(held)))) return false;
        }
        return wants.inputs().stream().allMatch(need -> has.inputs().stream().anyMatch(held -> Stream.of(held.getItems()).anyMatch(s -> need.test(s.copyWithCount(held.count())))));
    }

    private MaterialTests() {}
}
