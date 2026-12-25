package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.refinery.RefiningRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** Oil: names, models, recipes, seeps and tar sand. */
final class OilData implements FeatureData {
    private static final ResourceKey<ConfiguredFeature<?, ?>> SEEP = ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id("oil_seep"));
    private static final ResourceKey<PlacedFeature> PLACED_SEEP = ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id("oil_seep"));

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        p.simpleBlockWithItem(OilContent.TAR_SAND.get(), p.cubeAll(OilContent.TAR_SAND.get()));
        p.simpleBlockWithItem(OilContent.EMBER_COIL.get(), p.cubeAll(OilContent.EMBER_COIL.get()));
        controller(p, OilContent.PUMPJACK.get(), "pumpjack_top");
        controller(p, OilContent.REFINERY.get(), "plant_casing");
        for (Block tray : List.of(OilContent.FRACTION_TRAY.get(), OilContent.WASHING_TRAY.get(), OilContent.CRACKING_TRAY.get()))
            p.simpleBlockWithItem(tray, parts(p, DataGen.name(tray), "tray_side", new int[]{0, 4, 0, 16, 9, 16}, new int[]{5, 0, 5, 11, 16, 11}));

        int[][] flare = {{3, 0, 3, 13, 3, 13}, {5, 3, 5, 11, 12, 11}, {4, 12, 4, 12, 16, 12}};
        ModelFile off = parts(p, "flare_stack", "flare_stack_side", flare);
        // The flame itself is made of particles.
        p.simpleBlock(OilContent.FLARE_STACK.get(), off);
        p.simpleBlockItem(OilContent.FLARE_STACK.get(), off);
    }

    private static void controller(BlockStateProvider p, Block block, String top) {
        String id = DataGen.name(block);
        var side = p.modLoc("block/plant_casing");
        var off = p.models().orientable(id, side, p.modLoc("block/" + id + "_front"), p.modLoc("block/" + top));
        var on = p.models().orientable(id + "_on", side, p.modLoc("block/" + id + "_front_on"), p.modLoc("block/" + top));
        p.horizontalBlock(block, state -> state.getValue(PlantControllerBlock.LIT) ? on : off);
        p.simpleBlockItem(block, off);
    }

    /** A model of boxes that shows the part of its pictures that each box covers: one from the side, and (id) from above. */
    private static ModelFile parts(BlockStateProvider p, String id, String side, int[]... boxes) {
        BlockModelBuilder model = p.models().withExistingParent(id, "block/block").renderType("cutout")
                .texture("side", p.modLoc("block/" + side)).texture("top", p.modLoc("block/" + id)).texture("particle", p.modLoc("block/" + id));
        for (int[] b : boxes)
            model.element().from(b[0], b[1], b[2]).to(b[3], b[4], b[5]).allFaces((face, builder) -> {
                builder.texture(face.getAxis() == Direction.Axis.Y ? "#top" : "#side");
                if (face == Direction.DOWN ? b[1] == 0 : face == Direction.UP && b[4] == 16) builder.cullface(face);
            }).end();
        return model;
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(OilContent.LEY_SOUNDER.get());
        p.basicItem(OilContent.WELL_PIPE.get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        block(add, "tar_sand", "Tar Sand", "Marks the middle of an oil field.");
        add.accept("block.aetherworks.pumpjack", "Pumpjack");
        add.accept("block.aetherworks.refinery", "Refinery");
        block(add, "ember_coil", "Ember Coil", "Heats the bottom of a refinery.");
        block(add, "fraction_tray", "Fraction Tray", "Makes a refinery faster and splits oil more finely.");
        block(add, "washing_tray", "Washing Tray", "Washes sulphur out of the oil with caustic soda. That halves the corruption.");
        block(add, "cracking_tray", "Cracking Tray", "Breaks residue up into naphtha, diesel and a little coke.");
        block(add, "flare_stack", "Flare Stack", "Burns gas that a refinery has no room for.");
        add.accept("item.aetherworks.ley_sounder", "Ley Sounder");
        add.accept("item.aetherworks.well_pipe", "Well Pipe");
        add.accept("item.aetherworks.well_pipe.tooltip", "A pumpjack lowers one into the ground for every 10 metres.");
        add.accept("tooltip.aetherworks.ley_sounder", "Hold right-click to listen for oil. Uses %s aether.");
        add.accept("message.aetherworks.sounder_empty", "The Ley Sounder needs more aether");

        add.accept("message.aetherworks.oil.none", "There is no oil below this chunk");
        add.accept("message.aetherworks.oil.here", "%s: %s of %s buckets left, %s mB a tick, %s metres deep, %s chunks");
        add.accept("message.aetherworks.oil.set", "This field now holds %s buckets");
        add.accept("oil_field.aetherworks.plain", "Plain oil field");
        add.accept("oil_field.aetherworks.gassy", "Gassy oil field");
        add.accept("oil_field.aetherworks.briny", "Briny oil field");

        add.accept("gui.aetherworks.survey.none", "No oil on this map.");
        add.accept("gui.aetherworks.survey.north", "North");
        add.accept("gui.aetherworks.survey.nothing", "Nothing within %s chunks either.");
        add.accept("gui.aetherworks.survey.nearest", "The nearest field is about %s blocks %s.");
        add.accept("gui.aetherworks.survey.place", "Middle: X %s, Z %s");
        add.accept("gui.aetherworks.survey.flow", "Flow: %s mB a tick");
        add.accept("gui.aetherworks.survey.depth", "Depth: %s metres");

        status(add, "not_formed", "Not finished");
        status(add, "no_oil", "No oil below");
        status(add, "no_pipe", "Needs Well Pipes");
        status(add, "no_aether", "Needs aether");
        status(add, "full", "A tank or slot is full");
        status(add, "drilling", "Drilling");
        status(add, "pumping", "Pumping");
        status(add, "too_few_trays", "Needs more Fraction Trays");
        status(add, "no_crude", "Needs crude oil");
        status(add, "refining", "Refining");
        add.accept("gui.aetherworks.oil.no_oil.hint", "Use a Ley Sounder to find a field.");
        add.accept("gui.aetherworks.oil.empty", "Empty (%s)");
        add.accept("gui.aetherworks.oil.upgrades", "Takes Speed, Efficiency and Ward Upgrades.");
        add.accept("gui.aetherworks.oil.depth", "Drilled %s of %s metres");
        add.accept("gui.aetherworks.oil.left", "Left: %s of %s buckets");
        add.accept("gui.aetherworks.oil.pressure", "Pressure: %s%%");
        add.accept("gui.aetherworks.oil.rate", "%s mB a tick");
        add.accept("gui.aetherworks.oil.wells", "Wells at work: %s");
        add.accept("gui.aetherworks.oil.trays", "Trays: %s");
        slot(add, "pipe_slot", "Well Pipes", "One for every %s metres. They come back if the pumpjack is broken.");
        slot(add, "soda_slot", "Caustic soda", "For Washing Trays.");
        slot(add, "coke_slot", "Coke", "From Cracking Trays.");
        slot(add, "sulfur_slot", "Sulphur", "From Washing Trays.");

        mode(add, "input", "Input");
        mode(add, "items", "Items");
        mode(add, "crude", "Oil");
        mode(add, "gas", "Gas");
        mode(add, "brine", "Brine");
        mode(add, "naphtha", "Naphtha");
        mode(add, "diesel", "Diesel");
        mode(add, "lubricant", "Lubricant");
        mode(add, "residue", "Residue");

        add.accept("jei.aetherworks.min_trays", "At least %s Fraction Trays");
        add.accept("jei.aetherworks.crude_oil", "Pumped out of oil fields by a pumpjack. A Ley Sounder finds the fields, and tar sand on the ground marks their middle.");
        add.accept("jei.aetherworks.brine", "Comes up with the oil of a pumpjack. The emptier the field, the more of it there is.");
        add.accept("jei.aetherworks.blight_oil", "A pumpjack brings this up instead of crude oil where corruption is very high.");
        add.accept("jei.aetherworks.tar_sand", "Found on the ground, or on the sea floor, above the middle of an oil field.");
        add.accept("jei.aetherworks.cracking_tray", "In a refinery, each one turns 5 mB of the residue of a batch into 2 mB of naphtha and 2 mB of diesel. Ten times that also leaves a piece of coke.");
        add.accept("jei.aetherworks.washing_tray", "In a refinery, one caustic soda dust lasts for ten batches and leaves one sulphur dust. The corruption is halved. A second tray washes twice as much sulphur out, but a third does nothing.");

        Steps.advancement(add, "sounder", "Deep Listening", "Craft a Ley Sounder and find out what lies below");
        Steps.advancement(add, "oil", "Black Gold", "Fill a bucket with crude oil");
        Steps.advancement(add, "refinery", "Boiling Point", "Craft a Refinery, an Ember Coil and a Fraction Tray");
        guide((key, text) -> add.accept("guide.aetherworks.oil." + key, text));
    }

    private static void block(BiConsumer<String, String> add, String id, String name, String tooltip) {
        add.accept("block.aetherworks." + id, name);
        add.accept("block.aetherworks." + id + ".tooltip", tooltip);
    }

    private static void status(BiConsumer<String, String> add, String id, String text) {
        add.accept("gui.aetherworks.oil.status." + id, text);
    }

    private static void slot(BiConsumer<String, String> add, String id, String name, String hint) {
        add.accept("gui.aetherworks.oil." + id, name);
        add.accept("gui.aetherworks.oil." + id + ".hint", hint);
    }

    private static void mode(BiConsumer<String, String> add, String id, String text) {
        add.accept("port_mode.aetherworks.oil_" + id, text);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "Oil");
        add.accept("intro", "Crude oil lies in fields deep below the ground. It is in old land as well as new, and there is more of it below deserts, badlands, swamps and oceans.");
        add.accept("find", "Finding a field");
        add.accept("seep", "In newly made land, a dark patch of tar sand lies above the middle of each field. Look for it on the sea floor too.");
        add.accept("sounder", "Hold right-click to listen. The map shows %s chunks on every side, and points to the nearest field within %s chunks if there is none on it. Each use takes %s aether. Charge it in an Aether Battery.");
        add.accept("pumpjack", "Pumpjack");
        add.accept("pumpjack_text", "Build it in any chunk of a field. The Pumpjack itself is the wellhead at the front. The space around the beam must stay free.");
        add.accept("pumpjack_layer", "Layer %s");
        add.accept("ports", "It has one or two ports. Everything goes in and out through them, and an Aether Wrench chooses what a port is for.");
        add.accept("drill", "First it drills. That takes %s aether for each metre, and one Well Pipe for every %s metres. Fields are 40 to 90 metres deep.");
        add.accept("pump", "Then it pumps for %s aether a tick. A little lubricant makes it %s%% faster.");
        add.accept("wells", "Several pumpjacks on one field get more out of it together, but each gets less. A fourth adds nothing.");
        add.accept("deplete", "Running dry");
        add.accept("deplete_text", "As a field empties, its pressure falls and the oil comes more slowly. An empty field still gives a trickle for ever. A comparator on the Pumpjack shows the pressure.");
        add.accept("endless", "In this world, oil fields never run dry.");
        add.accept("brine", "Brine comes up as well, and more of it as the pressure falls. A pumpjack stops when its oil or brine tank is full, so give the brine somewhere to go.");
        add.accept("gas", "Every field also gives some petroleum gas, and gassy fields give much more. If its tank is full, the gas is burnt off at the wellhead, which adds to the corruption.");
        add.accept("blight", "Where corruption reaches %s, blight oil comes up instead of crude oil.");
        add.accept("refinery", "Refinery");
        add.accept("refinery_text", "The Refinery splits crude oil. Its tower has %s to %s trays, one above the other. The walls around them may be Aetherglass. It can have two more ports than it has trays.");
        add.accept("refinery_layer", "Layer %s");
        add.accept("refinery_tray", "Layers 2 to %s");
        add.accept("trays", "Trays");
        add.accept("fraction", "Each adds %s mB of crude oil a tick. Enough of them also split the oil more finely.");
        add.accept("yield", "With %s Fraction Trays, %s mB of crude oil give %s.");
        add.accept("amount", "%s %s");
        add.accept("cracking", "Each turns %s mB of the residue in a batch into %s mB of naphtha and as much diesel. It also makes a little coke.");
        add.accept("washing", "Needs caustic soda. It halves the corruption and makes a little sulphur. Only the first %s in a tower do anything.");
        add.accept("energy", "Every tray of any kind takes %s aether a tick.");
        add.accept("full", "The tower stops when any product has no room left. Use or store them all.");
        add.accept("flare", "In the middle of the top layer. It burns gas that has no room, so that the tower can go on. That adds to the corruption. Casing also fits there.");
        add.accept("essences", "Essences");
        add.accept("essences_text", "A shard in the essence slot helps for as long as the plant works. The slot shows which ones fit.");
        add.accept("essence_pumpjack", "Terra empties the field more slowly, and Gale makes the pumpjack faster.");
        add.accept("essence_refinery", "Lumen takes away most of the corruption, and Ember makes the refinery faster.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var steel = in(AetherMaterial.STEEL, Form.PLATE);
        var stainless = in(AetherMaterial.STAINLESS_STEEL, Form.PLATE);
        var stainlessPlate = MaterialItems.item(AetherMaterial.STAINLESS_STEEL, Form.PLATE);
        save(out, shaped(OilContent.LEY_SOUNDER, 1, "WRW", "GAG", "WCW").define('W', in(AetherMaterial.LEYGOLD, Form.WIRE)).define('R', in(AetherMaterial.RESONANT_SILICON, Form.CRYSTAL))
                .define('G', in(AetherMaterial.STARBRASS, Form.GEAR)).define('A', ModItems.AETHER_CORE).define('C', Items.COMPARATOR), MaterialItems.item(AetherMaterial.STARBRASS, Form.GEAR));
        save(out, shaped(OilContent.PUMPJACK, 1, "SAS", "MFM", "SDS").define('S', stainless).define('A', ModItems.AETHER_CORE).define('M', PartItems.AETHER_MOTOR)
                .define('F', ModBlocks.MACHINE_FRAME).define('D', PartItems.DRILL_HEAD), PartItems.DRILL_HEAD);
        save(out, shaped(OilContent.WELL_PIPE, 4, "P P", "PRP", "P P").define('P', steel).define('R', in(AetherMaterial.IRON, Form.ROD)), MaterialItems.item(AetherMaterial.STEEL, Form.PLATE));
        save(out, shaped(OilContent.REFINERY, 1, "SAS", "HFH", "SBS").define('S', stainless).define('A', ModItems.AETHER_CORE).define('H', PartItems.HEATING_COIL)
                .define('F', ModBlocks.MACHINE_FRAME).define('B', Items.BLAST_FURNACE), PartItems.HEATING_COIL);
        save(out, shaped(OilContent.EMBER_COIL, 1, "EWE", "WBW", "EWE").define('E', in(AetherMaterial.EMBERBRONZE, Form.INGOT)).define('W', in(AetherMaterial.NICHROME, Form.WIRE))
                .define('B', Items.BLAZE_POWDER), MaterialItems.item(AetherMaterial.EMBERBRONZE, Form.INGOT));
        save(out, shaped(OilContent.FRACTION_TRAY, 2, "SBS", "BSB", "SBS").define('S', stainless).define('B', Items.IRON_BARS), stainlessPlate);
        save(out, shaped(OilContent.WASHING_TRAY, 1, " C ", "PTP", " G ").define('C', in(AetherMaterial.TIDEGLASS, Form.CRYSTAL)).define('P', in(AetherMaterial.TITANIUM, Form.PLATE))
                .define('T', OilContent.FRACTION_TRAY).define('G', PartItems.RUBBER_GASKET), OilContent.FRACTION_TRAY);
        save(out, shaped(OilContent.CRACKING_TRAY, 1, " B ", "GTG").define('B', PartItems.CATALYST_BED).define('G', in(AetherMaterial.GLOAM_RESIN, Form.SHEET))
                .define('T', OilContent.FRACTION_TRAY), OilContent.FRACTION_TRAY);
        save(out, shaped(OilContent.FLARE_STACK, 1, "SFS", "S S", "SPS").define('S', steel).define('F', Items.FLINT_AND_STEEL).define('P', ModBlocks.FLUID_PIPE), OilContent.FRACTION_TRAY);

        // Gas, naphtha, diesel, lubricant and residue from 100 mB.
        refining(out, 3, 10, 20, 0, 0, 60);
        refining(out, 4, 12, 23, 25, 0, 35);
        refining(out, 5, 13, 25, 33, 6, 20);
        refining(out, 8, 14, 27, 37, 8, 14);
    }

    private static void refining(RecipeOutput out, int trays, int... amounts) {
        var outputs = new ArrayList<FluidStack>();
        for (int i = 0; i < amounts.length; i++) if (amounts[i] > 0) outputs.add(RefiningRecipe.PRODUCTS.get(i).stack(amounts[i]));
        out.accept(Aetherworks.id("refining/crude_oil_" + trays), new RefiningRecipe(SizedFluidIngredient.of(OilFluids.CRUDE_OIL.stack(100)), trays, outputs, 0.06f), null);
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_SHOVEL, OilContent.TAR_SAND.get());
        StructureData.tags(tags, OilContent.PUMPJACK.get(), OilContent.REFINERY.get(), OilContent.EMBER_COIL.get(), OilContent.FRACTION_TRAY.get(), OilContent.WASHING_TRAY.get(),
                OilContent.CRACKING_TRAY.get(), OilContent.FLARE_STACK.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        for (Block block : List.of(OilContent.TAR_SAND.get(), OilContent.PUMPJACK.get(), OilContent.REFINERY.get(), OilContent.EMBER_COIL.get(), OilContent.FRACTION_TRAY.get(),
                OilContent.WASHING_TRAY.get(), OilContent.CRACKING_TRAY.get(), OilContent.FLARE_STACK.get())) loot.dropSelf(block);
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.item(save, Steps.step("infuser"), "sounder", OilContent.LEY_SOUNDER, AdvancementType.TASK);
        var oil = Steps.item(save, Steps.step("titanium"), "oil", OilFluids.CRUDE_OIL.bucket().get(), AdvancementType.TASK);
        Steps.all(save, oil, "refinery", OilContent.REFINERY, AdvancementType.GOAL, 0, OilContent.REFINERY, OilContent.EMBER_COIL, OilContent.FRACTION_TRAY);
    }

    @Override
    public void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {
        c.register(SEEP, new ConfiguredFeature<>(OilContent.SEEP.get(), FeatureConfiguration.NONE));
    }

    /** No placement at all: it is asked once for each chunk and looks for the middle of a field itself. */
    @Override
    public void placedFeatures(BootstrapContext<PlacedFeature> c) {
        c.register(PLACED_SEEP, new PlacedFeature(c.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(SEEP), List.of()));
    }

    @Override
    public void biomeModifiers(BootstrapContext<BiomeModifier> c) {
        c.register(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Aetherworks.id("add_oil_seep")), new BiomeModifiers.AddFeaturesBiomeModifier(
                c.lookup(Registries.BIOME).getOrThrow(OilContent.HAS_OIL), HolderSet.direct(c.lookup(Registries.PLACED_FEATURE).getOrThrow(PLACED_SEEP)), GenerationStep.Decoration.LOCAL_MODIFICATIONS));
    }
}
