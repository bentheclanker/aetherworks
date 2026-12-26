package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.corruption.CorruptionStage;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.function.BiConsumer;

final class CorruptionData implements FeatureData {
    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(CorruptionContent.CLEANSING_SALT.get());
        p.basicItem(CorruptionContent.CORRUPTION_GAUGE.get());
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("item.aetherworks.cleansing_salt", "Cleansing Salt");
        add.accept("item.aetherworks.cleansing_salt.tooltip", "Use on the ground to remove a little corruption");
        add.accept("item.aetherworks.cleansing_salt.clean", "There is no corruption here");
        add.accept("item.aetherworks.corruption_gauge", "Corruption Gauge");
        add.accept("item.aetherworks.corruption_gauge.tooltip", "Use to measure the corruption around you");

        add.accept("corruption.aetherworks.report", "Corruption: %s of %s (%s)");
        add.accept("corruption.aetherworks.off", "Corruption is switched off in this world");
        add.accept("corruption.aetherworks.unloaded", "That chunk is not loaded");
        stage(add, CorruptionStage.CLEAR, "no effects", "The air clears");
        stage(add, CorruptionStage.HAZE, "haze", "A purple haze hangs in the air");
        stage(add, CorruptionStage.CROPS, "crops struggle", "The soil is sick. Crops will struggle here");
        stage(add, CorruptionStage.MUTATION, "mutated monsters", "The corruption is changing the creatures here");
        stage(add, CorruptionStage.DAMAGE, "harmful", "The corruption is hurting you. Leave this place!");

        add.accept("death.attack.aetherworks.corruption", "%1$s was consumed by corruption");
        add.accept("death.attack.aetherworks.corruption.player", "%1$s was consumed by corruption while fighting %2$s");
    }

    private static void stage(BiConsumer<String, String> add, CorruptionStage stage, String name, String warning) {
        add.accept(stage.nameKey(), name);
        add.accept(stage.warningKey(), warning);
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var silverDust = Form.DUST.itemTag(AetherMaterial.SILVER);
        var bronzePlate = Form.PLATE.itemTag(AetherMaterial.BRONZE);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, CorruptionContent.CLEANSING_SALT, 4)
                .requires(silverDust).requires(Items.BONE_MEAL, 2).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_silver_dust", DataGen.has(silverDust))
                .save(out, Aetherworks.id("cleansing_salt"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, CorruptionContent.CORRUPTION_GAUGE)
                .pattern(" G ").pattern("BAB").pattern(" R ")
                .define('G', Tags.Items.GLASS_PANES).define('B', bronzePlate).define('A', Items.AMETHYST_SHARD).define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_bronze_plate", DataGen.has(bronzePlate))
                .save(out, Aetherworks.id("corruption_gauge"));
    }

    @Override
    public void tags(TagSink tags) {
        tags.damageType(DamageTypeTags.BYPASSES_ARMOR, List.of(CorruptionContent.DAMAGE));
    }

    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        // Difficulty is already applied by Knob.CORRUPTION_DAMAGE.
        c.register(CorruptionContent.DAMAGE, new DamageType("aetherworks.corruption", DamageScaling.NEVER, 0.1f));
    }
}
