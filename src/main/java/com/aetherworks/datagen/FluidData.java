package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlock;
import com.aetherworks.network.PipeKind;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.CustomLoaderBuilder;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.loaders.DynamicFluidContainerModelBuilder;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

final class FluidData implements FeatureData {
    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        ModBlocks.allConduits().forEach(block -> conduit(p, block));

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

    /** Placed conduits are drawn by ConduitModel. Only the item has a model of its own. */
    private static void conduit(BlockStateProvider p, PipeBlock block) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        boolean glows = block.kind == PipeKind.POWER;
        BlockModelBuilder placed = p.models().withExistingParent(name, p.mcLoc("block/block")).texture("particle", p.modLoc("block/" + name));
        placed.customLoader((parent, files) -> new CustomLoaderBuilder<BlockModelBuilder>(Aetherworks.id("conduits"), parent, files, false) {});
        p.simpleBlock(block, placed);

        BlockModelBuilder item = pipeModel(p, name, "_inventory", glows);
        core(item, glows);
        arm(item, false, glows);
        arm(item, true, glows);
        // Conduits are thin, so show them larger than a full block in the inventory.
        item.transforms().transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.9f).end().end();
        p.simpleBlockItem(block, item);
    }

    private static BlockModelBuilder pipeModel(BlockStateProvider p, String name, String suffix, boolean glows) {
        var model = p.models().withExistingParent(name + suffix, p.mcLoc("block/block"))
                .texture("particle", p.modLoc("block/" + name)).texture("pipe", p.modLoc("block/" + name));
        return glows ? model.texture("glow", p.modLoc("block/aether_conduit_glow")).renderType("cutout") : model;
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
        p.basicItem(ModItems.FACADE.get());
        for (ModFluids.Entry fluid : ModFluids.all())
            p.getBuilder(fluid.bucket().getId().getPath()).parent(new ModelFile.UncheckedModelFile("neoforge:item/default"))
                    .texture("base", p.modLoc("item/fluid_bucket")).texture("fluid", p.modLoc("item/fluid_bucket_fluid"))
                    .customLoader(DynamicFluidContainerModelBuilder::begin).fluid(fluid.source().get()).flipGas(fluid.isGas());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        for (ModFluids.Entry fluid : ModFluids.all()) {
            add.accept("fluid_type.aetherworks." + fluid.id(), fluid.name());
            add.accept("item.aetherworks." + fluid.id() + "_bucket", fluid.isGas() ? "Canister of " + fluid.name() : fluid.name() + " Bucket");
        }
        conduitText(add);
        add.accept("block.aetherworks.portable_tank", "Portable Tank");
        add.accept("block.aetherworks.pump", "Pump");
        add.accept("block.aetherworks.fluid_drain", "Fluid Drain");

        add.accept("message.aetherworks.tank", "%s: %s / %s mB");
        add.accept("message.aetherworks.tank_empty", "Empty");
        add.accept("message.aetherworks.pump", "%s. Aether: %s / %s");
        add.accept("message.aetherworks.filter_set", "%s: only %s may pass");
        add.accept("message.aetherworks.filter_cleared", "%s: filter cleared");
        add.accept("message.aetherworks.filter_no_fluid", "%s does not hold a fluid");

        tooltip(add, "portable_tank", "%s: %s / %s mB");
        tooltip(add, "portable_tank_empty", "Empty. Holds %s mB");
        tooltip(add, "portable_tank_keeps", "Keeps its contents when broken");
        tooltip(add, "pump", "Uses aether to lift fluid from the pool below");
        tooltip(add, "fluid_drain", "Destroys any fluid piped into it");
        tooltip(add, "fluid_drain_hazard", "Needs a redstone signal to accept Aether Sludge and other fluids that corrupt the land");
        tooltip(add, "hazardous_bucket", "Pouring this out corrupts the land");
        add.accept("item.aetherworks.panacea_bucket.tooltip", "Use it to remove %s corruption from each of the %s chunks around you");
    }

    private static void conduitText(BiConsumer<String, String> add) {
        Map<PipeKind, String> names = Map.of(PipeKind.POWER, "Aether Conduit", PipeKind.ITEM, "Item Pipe", PipeKind.FLUID, "Fluid Pipe",
                PipeKind.AETHER, "Liquid Aether Conduit", PipeKind.REDSTONE, "Redstone Conduit");
        ModBlocks.allConduits().forEach(block -> add.accept(block.getDescriptionId(), switch (block.tier) {
            case BASIC -> "";
            case IMPROVED -> "Improved ";
            case ADVANCED -> "Advanced ";
        } + names.get(block.kind)));
        add.accept(PipeKind.POWER.translationKey() + ".tooltip", "Carries aether between machines, and to machines of other mods that use FE");
        add.accept(PipeKind.ITEM.translationKey() + ".tooltip", "Moves items between inventories");
        add.accept(PipeKind.FLUID.translationKey() + ".tooltip", "Moves fluids between tanks and machines");
        add.accept(PipeKind.AETHER.translationKey() + ".tooltip", "Moves only Liquid Aether, apart from other fluids");
        add.accept(PipeKind.REDSTONE.translationKey() + ".tooltip", "Carries 16 separate redstone signals");
        tooltip(add, "conduit.speed", "Moves %s times as much as the basic one");
        tooltip(add, "conduit.share", "Different conduits can share one block. Sneak-click to swap tiers");
        tooltip(add, "conduit.wrench", "Wrench: open the settings of a side. Sneak + wrench: change its mode");
        tooltip(add, "conduit.redstone", "Lets other conduits in its block obey a chosen colour");
        add.accept("item.aetherworks.conduit_facade", "Conduit Facade");
        add.accept("item.aetherworks.conduit_facade.tooltip", "Right-click a conduit while holding a full block in your other hand. The block is not used up.");

        add.accept("message.aetherworks.conduit_side", "%s, %s");
        add.accept("message.aetherworks.filter_none", "%s cannot be filtered");
        add.accept("message.aetherworks.facade_sample", "Hold a full block in your other hand for the facade to copy");
        add.accept("message.aetherworks.pipe_mode.insert", "Insert");
        add.accept("message.aetherworks.pipe_mode.extract", "Extract");
        add.accept("message.aetherworks.pipe_mode.both", "Insert and extract");
        add.accept("message.aetherworks.pipe_mode.off", "Off");
        add.accept("message.aetherworks.pipe_mode.signal_insert", "Send signal");
        add.accept("message.aetherworks.pipe_mode.signal_extract", "Read signal");

        String gui = "gui.aetherworks.conduit.";
        String[][] sides = {{"down", "D"}, {"up", "U"}, {"north", "N"}, {"south", "S"}, {"west", "W"}, {"east", "E"}};
        for (String[] side : sides) add.accept(gui + "side." + side[0], side[1]);
        add.accept(gui + "mode", "Mode");
        add.accept(gui + "mode.hint", "Insert fills the block on this side. Extract takes from it.");
        add.accept(gui + "mode.redstone.hint", "Read takes the signal of the block on this side. Send passes the signal on to it.");
        add.accept(gui + "priority", "Priority");
        add.accept(gui + "priority.hint", "Sides with a higher priority are filled first.");
        add.accept(gui + "channel", "Colour");
        add.accept(gui + "channel.hint", "Things only travel between sides of the same colour. Right-click to go back.");
        add.accept(gui + "control", "Works");
        add.accept(gui + "control.hint", "Whether this side needs a redstone signal, next to this block or from a Redstone Conduit in it.");
        add.accept(gui + "control.always", "Always");
        add.accept(gui + "control.with_signal", "With signal");
        add.accept(gui + "control.without_signal", "Without signal");
        add.accept(gui + "signal.hint", "The colour of the Redstone Conduit that this side obeys. Right-click to go back.");
        add.accept(gui + "allow", "Allow listed");
        add.accept(gui + "deny", "Block listed");
        add.accept(gui + "deny.hint", "Whether only the things in the filter may pass, or everything else. An empty filter lets everything pass.");
        add.accept(gui + "same_item", "Ignore details");
        add.accept(gui + "exact", "Match details");
        add.accept(gui + "exact.hint", "Whether names, enchantments and wear must match too.");
        add.accept(gui + "filter.hint", "Click with an item to add it to the filter. The item is not used up.");
        add.accept(gui + "filter.fluid.hint", "Click with a filled bucket or tank to add its fluid to the filter. It is not used up.");
    }

    private static void tooltip(BiConsumer<String, String> add, String key, String text) {
        add.accept("tooltip.aetherworks." + key, text);
    }

    // ---- Recipes, tags and loot ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        TagKey<Item> copperWire = Form.WIRE.itemTag(AetherMaterial.COPPER);
        TagKey<Item> tin = Form.PLATE.itemTag(AetherMaterial.TIN), lead = Form.PLATE.itemTag(AetherMaterial.LEAD);
        TagKey<Item> bronze = Form.PLATE.itemTag(AetherMaterial.BRONZE), copper = Form.PLATE.itemTag(AetherMaterial.COPPER);
        TagKey<Item> gear = Form.GEAR.itemTag(AetherMaterial.BRONZE);

        TagKey<Item> aetherium = Form.PLATE.itemTag(AetherMaterial.AETHERIUM), voidsteel = Form.PLATE.itemTag(AetherMaterial.VOIDSTEEL);
        conduit(ModBlocks.CONDUIT, 8, "CCC", "BRB", "CCC").define('C', copperWire).define('B', bronze).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_copper_wire", DataGen.has(copperWire)).save(out);
        conduit(ModBlocks.ITEM_PIPE, 8, "BGB", " T ").define('B', bronze).define('T', tin).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_bronze_plate", DataGen.has(bronze)).save(out);
        conduit(ModBlocks.FLUID_PIPE, 8, "BGB", " C ").define('B', bronze).define('C', copper).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_bronze_plate", DataGen.has(bronze)).save(out);
        TagKey<Item> dust = Form.DUST.itemTag(AetherMaterial.AETHERIUM);
        conduit(ModBlocks.LIQUID_AETHER_CONDUIT, 8, "BGB", " A ").define('B', bronze).define('A', dust).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_aetherium_dust", DataGen.has(dust)).save(out);
        conduit(ModBlocks.REDSTONE_CONDUIT, 8, "RBR", "BGB", "RBR").define('B', bronze).define('R', Tags.Items.DUSTS_REDSTONE).define('G', Tags.Items.GLASS_BLOCKS_CHEAP)
                .unlockedBy("has_bronze_plate", DataGen.has(bronze)).save(out);
        ModBlocks.CONDUITS.values().stream().filter(tiers -> tiers.size() > 1).forEach(tiers -> {
            var basic = tiers.get(ConduitTier.BASIC);
            var improved = tiers.get(ConduitTier.IMPROVED);
            conduit(improved, 8, "PPP", "PMP", "PPP").define('P', basic).define('M', aetherium).unlockedBy("has_basic", DataGen.has(basic)).save(out);
            conduit(tiers.get(ConduitTier.ADVANCED), 8, "PPP", "PMP", "PPP").define('P', improved).define('M', voidsteel).unlockedBy("has_improved", DataGen.has(improved)).save(out);
        });
        ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, ModItems.FACADE, 8)
                .pattern("NPN").pattern("P P").pattern("NPN").define('N', Tags.Items.NUGGETS_IRON).define('P', Items.PAPER)
                .unlockedBy("has_conduit", DataGen.has(ModBlocks.CONDUIT)).save(out);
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

    private static ShapedRecipeBuilder conduit(ItemLike result, int count, String... rows) {
        var builder = ShapedRecipeBuilder.shaped(RecipeCategory.REDSTONE, result, count).group(DataGen.name(result));
        for (String row : rows) builder.pattern(row);
        return builder;
    }

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.allConduits().toArray(Block[]::new));
        for (ModFluids.Entry fluid : ModFluids.all()) tags.item(Tags.Items.BUCKETS, fluid.bucket());
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.TANK.get(), ModBlocks.PUMP.get(), ModBlocks.DRAIN.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        ModBlocks.allConduits().forEach(loot::dropSelf);
        loot.dropSelf(ModBlocks.PUMP.get());
        loot.dropSelf(ModBlocks.DRAIN.get());
        loot.add(ModBlocks.TANK.get(), LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(ModBlocks.TANK)
                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(ModContent.FLUID.get())))));
    }

    /** Lets other mods find our molten metals as c:molten_(metal), and tell gases from liquids. FeatureData has no hook for fluid tags. */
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
                    ModFluids.all().stream().filter(ModFluids.Entry::isGas).forEach(fluid -> tag(Tags.Fluids.GASEOUS).add(fluid.source().get(), fluid.flowing().get()));
                }
            });
        }

        private FluidTags() {}
    }
}
