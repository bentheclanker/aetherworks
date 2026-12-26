package com.aetherworks.datagen;

import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.function.BiConsumer;

final class EquipmentData implements FeatureData {
    @Override
    public void itemModels(ItemModelProvider p) {
        for (GearSet set : GearSet.values()) {
            set.tools().forEach(i -> p.handheldItem(i.get()));
            set.armor().forEach(i -> p.basicItem(i.get()));
        }
        p.handheldItem(EquipmentContent.STAFF.get());
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        for (GearSet set : GearSet.values()) {
            String[] names = {"Sword", "Pickaxe", "Axe", "Shovel", "Hoe", "Helmet", "Chestplate", "Leggings", "Boots"};
            for (String name : names) add.accept("item.aetherworks." + set.material.id + "_" + name.toLowerCase(java.util.Locale.ROOT), set.material.displayName + " " + name);
        }
        add.accept("item.aetherworks.aether_staff", "Aether Staff");
        add.accept("tooltip.aetherworks.staff_aether", "Aether: %s / %s");
        add.accept("tooltip.aetherworks.staff_use", "Right-click to fire a bolt. Uses %s aether.");
        add.accept("tooltip.aetherworks.staff_charge", "Charge it in an Aether Battery.");
        add.accept("message.aetherworks.staff_empty", "The staff needs charging.");
        add.accept("tooltip.aetherworks.voidsteel_tool", "Extra damage to corrupted creatures");
        add.accept("tooltip.aetherworks.voidsteel_armor", "Full set: corruption hurts half as much");
        add.accept("tooltip.aetherworks.murksteel_armor", "Full set: only the worst corruption hurts, and you see in the dark of the Tarnish");
    }

    @Override
    public void tags(TagSink tags) {
        for (GearSet s : GearSet.values()) {
            tags.item(ItemTags.SWORDS, s.sword);
            tags.item(ItemTags.PICKAXES, s.pickaxe);
            tags.item(ItemTags.CLUSTER_MAX_HARVESTABLES, s.pickaxe);
            tags.item(ItemTags.AXES, s.axe);
            tags.item(ItemTags.SHOVELS, s.shovel);
            tags.item(ItemTags.HOES, s.hoe);
            tags.item(ItemTags.HEAD_ARMOR, s.helmet);
            tags.item(ItemTags.CHEST_ARMOR, s.chestplate);
            tags.item(ItemTags.LEG_ARMOR, s.leggings);
            tags.item(ItemTags.FOOT_ARMOR, s.boots);
            tags.item(ItemTags.TRIMMABLE_ARMOR, s.helmet, s.chestplate, s.leggings, s.boots);
            tags.item(Tags.Items.MELEE_WEAPON_TOOLS, s.sword, s.axe);
            tags.item(Tags.Items.MINING_TOOL_TOOLS, s.pickaxe);
        }
        tags.item(Tags.Items.RANGED_WEAPON_TOOLS, EquipmentContent.STAFF);
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        for (GearSet s : GearSet.values()) {
            shaped(out, s, RecipeCategory.COMBAT, s.sword, "P", "P", "R");
            shaped(out, s, RecipeCategory.TOOLS, s.pickaxe, "PIP", " R ", " R ");
            shaped(out, s, RecipeCategory.TOOLS, s.axe, "PI", "PR", " R");
            shaped(out, s, RecipeCategory.TOOLS, s.shovel, "P", "R", "R");
            shaped(out, s, RecipeCategory.TOOLS, s.hoe, "PI", " R", " R");
            shaped(out, s, RecipeCategory.COMBAT, s.helmet, "PIP", "P P");
            shaped(out, s, RecipeCategory.COMBAT, s.chestplate, "P P", "PIP", "PIP");
            shaped(out, s, RecipeCategory.COMBAT, s.leggings, "PIP", "P P", "P P");
            shaped(out, s, RecipeCategory.COMBAT, s.boots, "P P", "I I");
        }
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, EquipmentContent.STAFF)
                .pattern(" AC").pattern(" RA").pattern("R  ")
                .define('A', Form.PLATE.itemTag(AetherMaterial.AETHERIUM)).define('C', ModItems.AETHER_CORE).define('R', Form.ROD.itemTag(AetherMaterial.STEEL))
                .unlockedBy("has_aether_core", DataGen.has(ModItems.AETHER_CORE)).save(out);
    }

    /** P is a plate, I an ingot and R a rod of the set's metal. Unused letters must not be defined. */
    private static void shaped(RecipeOutput out, GearSet set, RecipeCategory category, ItemLike result, String... rows) {
        var recipe = ShapedRecipeBuilder.shaped(category, result);
        for (String row : rows) recipe.pattern(row);
        String all = String.join("", rows);
        define(recipe, all, 'P', Form.PLATE.itemTag(set.material));
        define(recipe, all, 'I', Form.INGOT.itemTag(set.material));
        define(recipe, all, 'R', Form.ROD.itemTag(set.material));
        recipe.unlockedBy("has_" + set.material.id, DataGen.has(Form.INGOT.itemTag(set.material))).save(out);
    }

    private static void define(ShapedRecipeBuilder recipe, String pattern, char key, TagKey<Item> tag) {
        if (pattern.indexOf(key) >= 0) recipe.define(key, tag);
    }
}
