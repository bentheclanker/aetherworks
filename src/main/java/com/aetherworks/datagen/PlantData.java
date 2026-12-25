package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.Leaching;
import com.aetherworks.material.PartItems;
import com.aetherworks.machine.MachineType;
import com.aetherworks.plant.DrumBlock;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import com.aetherworks.plant.Stage;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.aetherworks.datagen.Job.in;
import static com.aetherworks.datagen.Job.save;
import static com.aetherworks.datagen.Job.shaped;

/** The ore plant with its parts, and what it makes of every ore. */
final class PlantData implements FeatureData {
    private static List<Block> blocks() {
        return List.of(PlantContent.ORE_PLANT.get(), PlantContent.ORE_DRUM.get(), PlantContent.SLURRY_DRUM.get(), PlantContent.LEACHING_RACK.get());
    }

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        Block plant = PlantContent.ORE_PLANT.get();
        var casing = p.modLoc("block/plant_casing");
        var off = p.models().orientable("ore_plant", casing, p.modLoc("block/ore_plant_front"), casing);
        var on = p.models().orientable("ore_plant_on", casing, p.modLoc("block/ore_plant_front_on"), casing);
        p.horizontalBlock(plant, state -> state.getValue(PlantControllerBlock.LIT) ? on : off);
        p.simpleBlockItem(plant, off);

        for (Block drum : List.of(PlantContent.ORE_DRUM.get(), PlantContent.SLURRY_DRUM.get())) {
            String id = DataGen.name(drum);
            // A stand, a plate at each end, and three boxes that make a drum with eight sides. The turning shell just fits around them.
            ModelFile model = boxes(p, id, id + "_side", id + "_top", id + "_end", "plant_casing", new float[][]{{0, 0, 0, 16, 1, 16}, {2, 1, 0, 14, 14, 1.5f}, {2, 1, 14.5f, 14, 14, 16},
                    {2.5f, 6.7f, 1.5f, 13.5f, 11.3f, 14.5f}, {5.7f, 3.5f, 1.5f, 10.3f, 14.5f, 14.5f}, {4, 5, 1.5f, 12, 13, 14.5f}});
            p.getVariantBuilder(drum).forAllStates(s -> ConfiguredModel.builder().modelFile(model).rotationY(s.getValue(DrumBlock.AXIS) == Direction.Axis.X ? 90 : 0).build());
            p.simpleBlockItem(drum, model);
        }
        p.simpleBlockWithItem(PlantContent.LEACHING_RACK.get(), boxes(p, "leaching_rack", "leaching_rack_side", "leaching_rack", "leaching_rack_side", "leaching_rack", new float[][]{
                {0, 2, 0, 16, 5, 16}, {0, 8, 0, 16, 11, 16}, {0, 0, 0, 2, 14, 2}, {14, 0, 0, 16, 14, 2}, {0, 0, 14, 2, 14, 16}, {14, 0, 14, 16, 14, 16}}));
    }

    /** A model of boxes that shows the part of its pictures that each box covers. End is for north and south, side for east and west, base for what stands on the ground. */
    private static ModelFile boxes(BlockStateProvider p, String id, String side, String top, String end, String base, float[][] boxes) {
        BlockModelBuilder model = p.models().withExistingParent(id, "block/block").renderType("cutout").texture("side", p.modLoc("block/" + side))
                .texture("top", p.modLoc("block/" + top)).texture("end", p.modLoc("block/" + end)).texture("base", p.modLoc("block/" + base)).texture("particle", p.modLoc("block/" + end));
        for (float[] b : boxes)
            model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5]).allFaces((face, builder) -> {
                builder.texture(face.getAxis() == Direction.Axis.Y ? b[1] == 0 ? "#base" : "#top" : face.getAxis() == Direction.Axis.X ? "#side" : "#end");
                if (face == Direction.DOWN && b[1] == 0) builder.cullface(face);
            }).end();
        return model;
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.ore_plant", "Ore Plant");
        block(add, "ore_drum", "Ore Drum", "First in a lane of an ore plant. Crushes ore.");
        block(add, "slurry_drum", "Slurry Drum", "Second in a lane of an ore plant. Washes the crushed ore with water.");
        block(add, "leaching_rack", "Leaching Rack", "Third in a lane of an ore plant. Dissolves the ore in acid instead, which gives the most.");

        BiConsumer<String, String> gui = (key, text) -> add.accept("gui.aetherworks.ore_plant." + key, text);
        gui.accept("stage.crush", "Crushing");
        gui.accept("stage.wash", "Washing");
        gui.accept("stage.leach", "Leaching");
        gui.accept("status.no_drum", "No Ore Drum in this lane");
        gui.accept("status.no_ore", "Waiting for ore");
        gui.accept("status.not_full", "Waiting for a full stack");
        gui.accept("status.no_lubricant", "Needs lubricant");
        gui.accept("status.no_water", "Needs water");
        gui.accept("status.no_acid", "Needs acid");
        gui.accept("status.no_aether", "Needs aether");
        gui.accept("status.sludge_full", "The sludge tank is full");
        gui.accept("status.results_full", "No room for the results");
        gui.accept("status.working", "Working");
        gui.accept("status.not_formed", "Not finished");
        gui.accept("lane", "Lane %s: %s");
        gui.accept("batch", "%s x %s");
        gui.accept("progress", "%s%%, %s s left");
        gui.accept("needs", "Needs %s");
        gui.accept("best", "Best stage");
        gui.accept("best.hint", "Each lane goes as far as its drums can, if the tanks hold enough for its batch when it starts. All lanes share the tanks, so keep them filled.");
        gui.accept("only", "%s only");
        gui.accept("only.hint", "Lanes go no further than this, and wait for the fluids it takes.");
        gui.accept("click", "Click to change");
        gui.accept("wait_on", "Waits for full stacks");
        gui.accept("wait_off", "Starts at once");
        gui.accept("wait.hint", "A batch takes just as long with one ore as with a full stack. A smaller one still starts when no ore has come for %s seconds.");
        gui.accept("tank.water", "Empty (water)");
        gui.accept("tank.acid", "Empty (acid)");
        gui.accept("tank.lubricant", "Empty (lubricant)");
        gui.accept("tank.sludge", "Empty (Aether Sludge)");
        gui.accept("upgrades", "Takes Speed, Efficiency and Ward Upgrades. They count from the next batch on.");

        add.accept("port_mode.aetherworks.ore_input", "Input");
        add.accept("port_mode.aetherworks.ore_results", "Results");
        add.accept("port_mode.aetherworks.ore_sludge", "Aether Sludge");

        add.accept("jei.aetherworks.ore_plant.batch", "Up to 64 ores in %s s");
        add.accept("jei.aetherworks.ore_plant.energy", "%s aether for each ore");

        Steps.advancement(add, "ore_plant", "Bulk Order", "Craft the controller of an Ore Plant");
        guide((key, text) -> add.accept("guide.aetherworks.plants." + key, text));
    }

    private static void block(BiConsumer<String, String> add, String id, String name, String tooltip) {
        add.accept("block.aetherworks." + id, name);
        add.accept("block.aetherworks." + id + ".tooltip", tooltip);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "Ore Plant");
        add.accept("intro", "The Ore Plant works up whole stacks of ore. It gives as much as the single machines do, for half the aether.");
        add.accept("build", "Building it");
        add.accept("build_text", "The Ore Plant itself goes in the middle of the front, in layer 2. All walls may be Aetherglass, apart from the upright edges. Up to %s of the wall blocks in layers 2 and 3 may be Plant Ports.");
        add.accept("layer", "Layer %s");
        add.accept("lanes", "Lanes");
        add.accept("lanes_text", "Three lanes run from the front to the back, and each has a slot of its own. The middle lane needs an Ore Drum. All other drums and racks can be left out or added later.");
        add.accept("ore_drum", "Crushes. One ore gives %s crushed ore for %s aether. It takes a little lubricant, as does every stage.");
        add.accept("slurry_drum", "Washes as well. One ore gives %s dust for %s aether and %s mB of water, and leaves Aether Sludge.");
        add.accept("leaching_rack", "Uses acid in place of water. One ore gives %s dust for %s aether and %s mB of acid, along with the same other metals as in a Leaching Vat.");
        add.accept("order", "A Slurry Drum only works behind an Ore Drum, and a Leaching Rack only behind both.");
        add.accept("batches", "Batches");
        add.accept("batches_text", "A lane takes the whole stack from its slot. The batch takes just as long with one ore as with 64, so full stacks are much faster. The upper button chooses the stage, and the lower one makes the lanes wait for full stacks.");
        add.accept("fluids", "There are two tanks for acid, because aetherium needs another one than most ores. Lubricant comes from a refinery.");
        add.accept("broken", "If the plant is broken while it works, you get the ore of the unfinished batches back. The fluids and aether they have used are lost.");
        add.accept("ports", "Ports");
        add.accept("ports_text", "Everything goes in and out through the ports. An Aether Wrench sets each one to everything, input, results or Aether Sludge.");
        add.accept("essences", "Essences");
        add.accept("essences_text", "Terra gives %s%% more dust when washing or leaching, and Lumen saves aether. One shard lasts for %s batches.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var stainless = in(AetherMaterial.STAINLESS_STEEL, Form.PLATE);
        var motor = PartItems.AETHER_MOTOR;
        save(out, shaped(PlantContent.ORE_PLANT, 1, "SAS", "MFM", "SCS").define('S', stainless).define('A', ModItems.AETHER_CORE).define('M', motor)
                .define('F', ModBlocks.MACHINE_FRAME).define('C', PartItems.ETCHED_CIRCUIT), PartItems.ETCHED_CIRCUIT);
        save(out, shaped(PlantContent.ORE_DRUM, 1, "TGT", "PMP", "TGT").define('T', in(AetherMaterial.TUNGSTEN, Form.INGOT)).define('G', in(AetherMaterial.STEEL, Form.GEAR))
                .define('P', in(AetherMaterial.STEEL, Form.PLATE)).define('M', motor), MaterialItems.item(AetherMaterial.TUNGSTEN, Form.INGOT));
        save(out, shaped(PlantContent.SLURRY_DRUM, 1, "SMS", "RCR", "SGS").define('S', stainless).define('M', motor).define('R', PartItems.RUBBER_GASKET)
                .define('C', Items.CAULDRON).define('G', in(AetherMaterial.BRONZE, Form.GEAR)), PlantContent.ORE_DRUM);
        save(out, shaped(PlantContent.LEACHING_RACK, 1, "LML", "TVT", "LML").define('L', in(AetherMaterial.LEAD, Form.PLATE)).define('M', PartItems.MEMBRANE)
                .define('T', in(AetherMaterial.TITANIUM, Form.PLATE)).define('V', ModBlocks.MACHINES.get(MachineType.LEACHING_VAT)), PlantContent.ORE_DRUM);
        AetherMaterial.ores().forEach(m -> ore(out, m));
    }

    /** The yields of the single machines for half their aether. The tests compare the two. */
    private static void ore(RecipeOutput out, AetherMaterial m) {
        Ingredient ore = Ingredient.fromValues(Stream.of(in(m, Form.RAW), in(m, Form.ORE)).flatMap(i -> Stream.of(i.getValues())));
        plant(out, m, new PlantRecipe(ore, Stage.CRUSH, new ItemStack(MaterialItems.item(m, Form.CRUSHED), 2), List.of(), 0, FluidStack.EMPTY, 1, 0, 1_200, 200, 0));
        ItemStack dust = new ItemStack(MaterialItems.item(m, Form.DUST));
        plant(out, m, new PlantRecipe(ore, Stage.WASH, dust.copyWithCount(3), List.of(), 1_200, FluidStack.EMPTY, 2, 150, 14_400, 600, 0.15f));
        Leaching leaching = Leaching.of(m);
        if (leaching == null) return;
        // Two ores make the crushed ore of one job in the Leaching Vat.
        var byproducts = leaching.byproducts().stream().map(b -> new ItemStack(MaterialItems.item(b.metal(), Form.NUGGET), b.nuggets())).toList();
        plant(out, m, new PlantRecipe(ore, Stage.LEACH, dust.copyWithCount(4), byproducts, 0, ModFluids.of(leaching.acid()).stack(Leaching.ACID / 2), 2, 0, 14_000, 800, 0.05f));
    }

    private static void plant(RecipeOutput out, AetherMaterial m, PlantRecipe recipe) {
        out.accept(Aetherworks.id("ore_plant/" + m.id + "_" + recipe.stage().id), recipe, null);
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, blocks().toArray(Block[]::new));
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        blocks().forEach(loot::dropSelf);
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.all(save, Steps.step("plastic"), "ore_plant", PlantContent.ORE_PLANT, AdvancementType.CHALLENGE, 100, PlantContent.ORE_PLANT);
    }
}
