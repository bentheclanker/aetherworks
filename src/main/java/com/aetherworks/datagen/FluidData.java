package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.network.PipeBlock;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

final class FluidData implements FeatureData {
    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        pipe(p, ModBlocks.CONDUIT, true);
        pipe(p, ModBlocks.ITEM_PIPE, false);
        pipe(p, ModBlocks.FLUID_PIPE, false);

        // Glass and frame share a texture: the frame parts take its opaque edges, the panes its clear middle.
        BlockModelBuilder tank = p.models().withExistingParent("portable_tank", p.mcLoc("block/block")).renderType("cutout")
                .texture("particle", p.modLoc("block/portable_tank_top")).texture("side", p.modLoc("block/portable_tank_side")).texture("top", p.modLoc("block/portable_tank_top"));
        for (int y : new int[]{0, 14})
            tank.element().from(0, y, 0).to(16, y + 2, 16).allFaces((side, face) -> {
                boolean outer = side != (y == 0 ? Direction.UP : Direction.DOWN);
                face.texture(side.getAxis() == Direction.Axis.Y ? "#top" : "#side").cullface(outer ? side : null);
            });
        for (int x : new int[]{0, 14})
            for (int z : new int[]{0, 14})
                tank.element().from(x, 2, z).to(x + 2, 14, z + 2).allFacesExcept((side, face) -> face.texture("#side"), Set.of(Direction.UP, Direction.DOWN));
        tank.element().from(1, 2, 1).to(15, 14, 15).allFacesExcept((side, face) -> face.texture("#side"), Set.of(Direction.UP, Direction.DOWN));
        p.simpleBlockWithItem(ModBlocks.TANK.get(), tank);

        for (DeferredBlock<?> block : new DeferredBlock<?>[]{ModBlocks.PUMP, ModBlocks.DRAIN}) {
            String texture = "block/" + block.getId().getPath();
            p.simpleBlockWithItem(block.get(), p.models().cubeBottomTop(block.getId().getPath(),
                    p.modLoc(texture + "_side"), p.modLoc(texture + "_bottom"), p.modLoc(texture + "_top")));
        }
    }

    private static void pipe(BlockStateProvider p, DeferredBlock<PipeBlock> block, boolean glows) {
        String name = block.getId().getPath();
        BlockModelBuilder core = pipeModel(p, name, "_core", glows), arm = pipeModel(p, name, "_arm", glows), item = pipeModel(p, name, "_inventory", glows);
        core(core, glows);
        arm(arm, false, glows);
        core(item, glows);
        arm(item, false, glows);
        arm(item, true, glows);
        // Pipes are thin, so show them larger than a full block in the inventory.
        item.transforms().transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.9f).end().end();

        var states = p.getMultipartBuilder(block.get());
        states.part().modelFile(core).addModel().end();
        for (Direction side : Direction.values()) {
            int x = side == Direction.DOWN ? 90 : side == Direction.UP ? 270 : 0;
            int y = side.getAxis() == Direction.Axis.Y ? 0 : ((int) side.toYRot() + 180) % 360;
            states.part().modelFile(arm).rotationX(x).rotationY(y).addModel().condition(PipeBlock.SIDES.get(side), true).end();
        }
        p.simpleBlockItem(block.get(), item);
    }

    private static BlockModelBuilder pipeModel(BlockStateProvider p, String name, String suffix, boolean glows) {
        var model = p.models().withExistingParent(name + suffix, p.mcLoc("block/block"))
                .texture("particle", p.modLoc("block/" + name)).texture("pipe", p.modLoc("block/" + name));
        return glows ? model.texture("glow", p.modLoc("block/" + name + "_glow")).renderType("cutout") : model;
    }

    /** The texture layout used here is described in tools/textures/fluids.py. */
    private static void core(BlockModelBuilder model, boolean glows) {
        model.element().from(5, 5, 5).to(11, 11, 11).allFaces((side, face) -> face.texture("#pipe").uvs(0, 0, 6, 6));
        if (glows) model.element().from(5.5f, 5.5f, 5.5f).to(10.5f, 10.5f, 10.5f).textureAll("#glow").shade(false).emissivity(15, 15);
    }

    /** An arm to the north, or to the south. Texture coordinates are turned so that its collar is always at the outer end. */
    private static void arm(BlockModelBuilder model, boolean south, boolean glows) {
        float from = south ? 11 : 0, to = from + 5;
        model.element().from(6, 6, from).to(10, 10, to).allFacesExcept((side, face) -> {
            face.texture("#pipe");
            switch (side) {
                case UP -> { if (south) face.uvs(6, 5, 10, 0); else face.uvs(6, 0, 10, 5); }
                case DOWN -> { if (south) face.uvs(6, 0, 10, 5); else face.uvs(6, 5, 10, 0); }
                case EAST -> { if (south) face.uvs(5, 6, 0, 10); else face.uvs(0, 6, 5, 10); }
                case WEST -> { if (south) face.uvs(0, 6, 5, 10); else face.uvs(5, 6, 0, 10); }
                default -> face.uvs(10, 0, 14, 4).cullface(side);
            }
        }, Set.of(south ? Direction.NORTH : Direction.SOUTH));
        if (glows) model.element().from(6.4f, 6.4f, from).to(9.6f, 9.6f, to)
                .allFacesExcept((side, face) -> face.texture("#glow"), Set.of(Direction.NORTH, Direction.SOUTH)).shade(false).emissivity(15, 15);
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        for (ModFluids.Entry fluid : ModFluids.all())
            p.getBuilder(fluid.bucket().getId().getPath()).parent(new ModelFile.UncheckedModelFile("neoforge:item/default"))
                    .texture("base", p.modLoc("item/fluid_bucket")).texture("fluid", p.modLoc("item/fluid_bucket_fluid"))
                    .customLoader(DynamicFluidContainerModelBuilder::begin).fluid(fluid.source().get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        for (ModFluids.Entry fluid : ModFluids.all()) {
            add.accept("fluid_type.aetherworks." + fluid.id(), fluid.name());
            add.accept("item.aetherworks." + fluid.id() + "_bucket", fluid.name() + " Bucket");
        }
        add.accept("block.aetherworks.aether_conduit", "Aether Conduit");
        add.accept("block.aetherworks.item_pipe", "Item Pipe");
        add.accept("block.aetherworks.fluid_pipe", "Fluid Pipe");
        add.accept("block.aetherworks.portable_tank", "Portable Tank");
        add.accept("block.aetherworks.pump", "Pump");
        add.accept("block.aetherworks.fluid_drain", "Fluid Drain");

        add.accept("message.aetherworks.tank", "%s: %s / %s mB");
        add.accept("message.aetherworks.tank_empty", "Empty");
        add.accept("message.aetherworks.pump", "%s. Aether: %s / %s");
        add.accept("message.aetherworks.filter_set", "%s: only %s may pass");
        add.accept("message.aetherworks.filter_cleared", "%s: filter cleared");
        add.accept("message.aetherworks.filter_no_fluid", "%s does not hold a fluid");
        add.accept("message.aetherworks.priority", "%s: priority %s");
        add.accept("message.aetherworks.pipe_mode.insert", "insert");
        add.accept("message.aetherworks.pipe_mode.extract", "extract");
        add.accept("message.aetherworks.pipe_mode.off", "off");

        tooltip(add, "portable_tank", "%s: %s / %s mB");
        tooltip(add, "portable_tank_empty", "Empty. Holds %s mB");
        tooltip(add, "portable_tank_keeps", "Keeps its contents when broken");
        tooltip(add, "aether_conduit", "Carries aether between machines");
        tooltip(add, "aether_conduit_wrench", "Wrench: switch a side on or off");
        tooltip(add, "item_pipe", "Moves items between inventories");
        tooltip(add, "fluid_pipe", "Moves fluids between tanks and machines");
        tooltip(add, "pipe_wrench", "Wrench: set a side to insert, extract or off");
        tooltip(add, "pipe_priority", "Sneak + wrench: set priority. Higher fills first");
        tooltip(add, "pipe_filter", "Pipe Filter: only pass the sample in your off hand");
        tooltip(add, "pump", "Uses aether to lift fluid from the pool below");
        tooltip(add, "fluid_drain", "Destroys any fluid piped into it");
        tooltip(add, "fluid_drain_sludge", "Needs a redstone signal to accept Aether Sludge, which corrupts the land");
        tooltip(add, "aether_sludge_bucket", "Pouring this out corrupts the land");
    }

    private static void tooltip(BiConsumer<String, String> add, String key, String text) {
        add.accept("tooltip.aetherworks." + key, text);
    }

    // ---- Recipes, tags and loot ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        TagKey<Item> copperWire = Form.WIRE.itemTag(AetherMaterial.COPPER), goldWire = Form.WIRE.itemTag(AetherMaterial.GOLD);
        TagKey<Item> tin = Form.PLATE.itemTag(AetherMaterial.TIN), lead = Form.PLATE.itemTag(AetherMaterial.LEAD);
        TagKey<Item> bronze = Form.PLATE.itemTag(AetherMaterial.BRONZE), copper = Form.PLATE.itemTag(AetherMaterial.COPPER);
        TagKey<Item> gear = Form.GEAR.itemTag(AetherMaterial.BRONZE);

        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.CONDUIT, 8)
                .pattern("CCC").pattern("GRG").pattern("CCC")
                .define('C', copperWire).define('G', goldWire).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_copper_wire", DataGen.has(copperWire)).save(out, Aetherworks.id("aether_conduit"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.ITEM_PIPE, 6)
                .pattern("PGP").define('P', tin).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_tin_plate", DataGen.has(tin)).save(out, Aetherworks.id("item_pipe"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.FLUID_PIPE, 6)
                .pattern("PGP").define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .define('P', Ingredient.fromValues(Stream.of(new Ingredient.TagValue(bronze), new Ingredient.TagValue(copper))))
                .unlockedBy("has_bronze_plate", DataGen.has(bronze)).unlockedBy("has_copper_plate", DataGen.has(copper))
                .save(out, Aetherworks.id("fluid_pipe"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.TANK)
                .pattern("PGP").pattern("G G").pattern("PGP").define('P', tin).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_tin_plate", DataGen.has(tin)).save(out, Aetherworks.id("portable_tank"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.PUMP)
                .pattern("IGI").pattern("FBF").pattern("IGI")
                .define('I', Tags.Items.INGOTS_IRON).define('G', gear).define('F', ModBlocks.FLUID_PIPE).define('B', Items.BUCKET)
                .unlockedBy("has_bronze_gear", DataGen.has(gear)).save(out, Aetherworks.id("pump"));
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModBlocks.DRAIN)
                .pattern("PIP").pattern("PBP").define('P', lead).define('I', Items.IRON_BARS).define('B', Items.BUCKET)
                .unlockedBy("has_lead_plate", DataGen.has(lead)).save(out, Aetherworks.id("fluid_drain"));
    }

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.CONDUIT.get(), ModBlocks.ITEM_PIPE.get(), ModBlocks.FLUID_PIPE.get(),
                ModBlocks.TANK.get(), ModBlocks.PUMP.get(), ModBlocks.DRAIN.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(ModBlocks.CONDUIT.get());
        loot.dropSelf(ModBlocks.ITEM_PIPE.get());
        loot.dropSelf(ModBlocks.FLUID_PIPE.get());
        loot.dropSelf(ModBlocks.PUMP.get());
        loot.dropSelf(ModBlocks.DRAIN.get());
        loot.add(ModBlocks.TANK.get(), LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(ModBlocks.TANK)
                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(ModContent.FLUID.get())))));
    }

    /** Lets other mods find our molten metals as c:molten_(metal). FeatureData has no hook for fluid tags. */
    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class FluidTags {
        @SubscribeEvent
        static void gather(GatherDataEvent event) {
            event.getGenerator().addProvider(event.includeServer(), new FluidTagsProvider(event.getGenerator().getPackOutput(),
                    event.getLookupProvider(), Aetherworks.MODID, event.getExistingFileHelper()) {
                @Override
                protected void addTags(HolderLookup.Provider provider) {
                    ModFluids.MOLTEN.values().forEach(fluid -> tag(TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", fluid.id())))
                            .add(fluid.source().get(), fluid.flowing().get()));
                }
            });
        }

        private FluidTags() {}
    }
}
