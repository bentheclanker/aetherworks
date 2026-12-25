package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.multiblock.ForgePartBlock;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;

import java.util.function.BiConsumer;

final class ForgeData implements FeatureData {
    @Override
    public void blockStates(BlockStateProvider p) {
        p.simpleBlockWithItem(ForgeContent.CASING.get(), p.cubeAll(ForgeContent.CASING.get()));
        litBlock(p, ForgeContent.PORT.get(), p.cubeAll(ForgeContent.PORT.get()),
                p.models().cubeAll("forge_port_on", p.modLoc("block/forge_port_on")));
        litBlock(p, ForgeContent.VENT.get(), vent(p, ""), vent(p, "_on"));
    }

    /** Cutout, so the core can be seen between the bars. */
    private static ModelFile vent(BlockStateProvider p, String suffix) {
        return p.models().cubeColumn("forge_vent" + suffix, p.modLoc("block/forge_vent_side" + suffix), p.modLoc("block/forge_vent_top" + suffix))
                .renderType("cutout");
    }

    private static void litBlock(BlockStateProvider p, ForgePartBlock block, ModelFile off, ModelFile on) {
        p.getVariantBuilder(block).forAllStates(s -> ConfiguredModel.builder().modelFile(s.getValue(ForgePartBlock.LIT) ? on : off).build());
        p.simpleBlockItem(block, off);
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.forge_casing", "Forge Casing");
        add.accept("block.aetherworks.forge_port", "Forge Port");
        add.accept("block.aetherworks.forge_vent", "Forge Vent");
        add.accept("message.aetherworks.forge_missing", "The forge still needs: %s");
        add.accept("message.aetherworks.forge_count", "%s x %s");
        add.accept("message.aetherworks.forge_blocked", "an empty core");
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var invar = Form.INGOT.itemTag(AetherMaterial.INVAR);
        var invarPlate = Form.PLATE.itemTag(AetherMaterial.INVAR);
        var aetherium = Form.INGOT.itemTag(AetherMaterial.AETHERIUM);
        // A whole forge takes 32 casings, so one craft makes four.
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ForgeContent.CASING, 4)
                .pattern("DPD").pattern("IBI").pattern("DPD")
                .define('D', Items.DEEPSLATE_BRICKS).define('P', Form.PLATE.itemTag(AetherMaterial.BRONZE)).define('I', invar).define('B', Items.BRICKS)
                .unlockedBy("has_invar", DataGen.has(invar))
                .save(out, Aetherworks.id("forge_casing"));
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ForgeContent.VENT)
                .pattern("PBP").pattern("BAB").pattern("PBP")
                .define('P', invarPlate).define('B', Items.IRON_BARS).define('A', aetherium)
                .unlockedBy("has_aetherium", DataGen.has(aetherium))
                .save(out, Aetherworks.id("forge_vent"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ForgeContent.PORT)
                .requires(ForgeContent.CASING).requires(ModBlocks.CONDUIT).requires(ModBlocks.ITEM_PIPE).requires(ModBlocks.FLUID_PIPE)
                .unlockedBy("has_forge_casing", DataGen.has(ForgeContent.CASING))
                .save(out, Aetherworks.id("forge_port"));
    }

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ForgeContent.CASING.get(), ForgeContent.PORT.get(), ForgeContent.VENT.get());
        tags.block(BlockTags.NEEDS_IRON_TOOL, ForgeContent.CASING.get(), ForgeContent.PORT.get(), ForgeContent.VENT.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(ForgeContent.CASING.get());
        loot.dropSelf(ForgeContent.PORT.get());
        loot.dropSelf(ForgeContent.VENT.get());
    }
}
