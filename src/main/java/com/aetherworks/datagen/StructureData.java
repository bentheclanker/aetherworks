package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.structure.PortBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.common.Tags;

import java.util.function.BiConsumer;

import static com.aetherworks.datagen.Job.*;

/** Blocks shared by all structures. The helpers are for other classes with structures of their own. */
final class StructureData implements FeatureData {
    /** The same picture on all sides, with (id)_on while the port is connected. */
    static void port(BlockStateProvider p, Block port) {
        String id = DataGen.name(port);
        var off = p.cubeAll(port);
        var on = p.models().cubeAll(id + "_on", p.modLoc("block/" + id + "_on"));
        p.getVariantBuilder(port).forAllStates(s -> ConfiguredModel.builder().modelFile(s.getValue(PortBlock.LIT) ? on : off).build());
        p.simpleBlockItem(port, off);
    }

    /** What nearly every block of a structure needs: a pickaxe, of iron or better, and itself as loot. */
    static void tags(TagSink tags, Block... blocks) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, blocks);
        tags.block(BlockTags.NEEDS_IRON_TOOL, blocks);
    }

    @Override
    public void blockStates(BlockStateProvider p) {
        p.simpleBlockWithItem(StructureContent.PLANT_CASING.get(), p.cubeAll(StructureContent.PLANT_CASING.get()));
        port(p, StructureContent.PLANT_PORT.get());
        p.simpleBlockWithItem(StructureContent.AETHERGLASS.get(), p.models().cubeAll("aetherglass", p.modLoc("block/aetherglass")).renderType("translucent"));
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.plant_casing", "Plant Casing");
        add.accept("block.aetherworks.plant_port", "Plant Port");
        add.accept("block.aetherworks.aetherglass", "Aetherglass");
        add.accept("port_mode.aetherworks.all", "Everything");
        add.accept("tooltip.aetherworks.port", "Lets pipes reach into the structure it is part of. An Aether Wrench chooses what goes through.");
        add.accept("tooltip.aetherworks.structure_controller", "Sneak and right-click it with empty hands to see what the structure still needs.");
        add.accept("message.aetherworks.port", "Port: %s");
        add.accept("message.aetherworks.port_alone", "This port is not part of a finished structure");
        add.accept("message.aetherworks.structure_missing", "%s still needs: %s");
        add.accept("message.aetherworks.structure_blocked", "free space where the red dust is");
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        save(out, shaped(StructureContent.PLANT_CASING, 4, "SAS", "AFA", "SAS").define('S', in(AetherMaterial.STAINLESS_STEEL, Form.PLATE))
                .define('A', in(AetherMaterial.ALUMINUM, Form.PLATE)).define('F', ModBlocks.MACHINE_FRAME), MaterialItems.item(AetherMaterial.STAINLESS_STEEL, Form.PLATE));
        save(out, shaped(StructureContent.AETHERGLASS, 8, "GGG", "GTG", "GGG").define('G', Tags.Items.GLASS_BLOCKS)
                .define('T', in(AetherMaterial.TIDEGLASS, Form.CRYSTAL)), MaterialItems.item(AetherMaterial.TIDEGLASS, Form.CRYSTAL));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, StructureContent.PLANT_PORT)
                .requires(StructureContent.PLANT_CASING).requires(ModBlocks.CONDUIT).requires(ModBlocks.ITEM_PIPE).requires(ModBlocks.FLUID_PIPE)
                .unlockedBy("has_plant_casing", DataGen.has(StructureContent.PLANT_CASING))
                .save(out, Aetherworks.id("plant_port"));
    }

    @Override
    public void tags(TagSink tags) {
        tags(tags, StructureContent.PLANT_CASING.get(), StructureContent.PLANT_PORT.get());
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, StructureContent.AETHERGLASS.get());
        tags.block(BlockTags.IMPERMEABLE, StructureContent.AETHERGLASS.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(StructureContent.PLANT_CASING.get());
        loot.dropSelf(StructureContent.PLANT_PORT.get());
        loot.dropSelf(StructureContent.AETHERGLASS.get());
    }
}
