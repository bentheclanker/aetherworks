package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

import static com.aetherworks.material.Form.*;

/** Everything that follows directly from the material list. Machine recipes are in MachineData. */
final class MaterialData implements FeatureData {
    @Override
    public void blockStates(BlockStateProvider p) {
        MaterialItems.forEachItem((m, form) -> {
            if (!form.block) return;
            Block block = MaterialItems.block(m, form);
            p.simpleBlockWithItem(block, p.cubeAll(block));
        });
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        MaterialItems.forEachItem((m, form) -> {
            if (!form.block) p.basicItem(MaterialItems.item(m, form));
        });
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        MaterialItems.forEachItem((m, form) -> add.accept((form.block ? "block." : "item.") + Aetherworks.MODID + "." + form.id(m), form.displayName(m)));
    }

    @Override
    public void tags(TagSink tags) {
        Set<TagKey<?>> linked = new HashSet<>(); // both ore blocks share one tag, which should join its parent once
        MaterialItems.forEachItem((m, form) -> {
            Item item = MaterialItems.item(m, form);
            tags.item(form.itemTag(m), item);
            if (linked.add(form.itemTag(m))) tags.itemTag(form.parentItemTag(), form.itemTag(m));
            if (!form.block) return;

            Block block = MaterialItems.block(m, form);
            tags.block(form.blockTag(m), block);
            if (linked.add(form.blockTag(m))) tags.blockTag(form.parentBlockTag(), form.blockTag(m));
            tags.block(BlockTags.MINEABLE_WITH_PICKAXE, block);
            tags.block(m.miningTag, block);
            if (form == BLOCK) {
                tags.block(BlockTags.BEACON_BASE_BLOCKS, block);
            } else {
                boolean deep = form == DEEPSLATE_ORE;
                tags.block(deep ? Tags.Blocks.ORES_IN_GROUND_DEEPSLATE : Tags.Blocks.ORES_IN_GROUND_STONE, block);
                tags.item(deep ? Tags.Items.ORES_IN_GROUND_DEEPSLATE : Tags.Items.ORES_IN_GROUND_STONE, item);
                tags.block(Tags.Blocks.ORE_RATES_SINGULAR, block);
                tags.item(Tags.Items.ORE_RATES_SINGULAR, item);
            }
        });
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        MaterialItems.forEachItem((m, form) -> {
            if (form == BLOCK) loot.dropSelf(MaterialItems.block(m, form));
            else if (form.block) loot.dropOre(MaterialItems.block(m, form), MaterialItems.item(m, RAW));
        });
    }

    /**
     * Recipes use exact items rather than tags. Another mod's steel dust or nuggets must not become our steel,
     * because steel and voidsteel may only be made in the Aether Forge.
     */
    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        for (AetherMaterial m : AetherMaterial.values()) {
            smelt(out, m, ORE, 0.7f);
            smelt(out, m, DEEPSLATE_ORE, 0.7f);
            smelt(out, m, RAW, 0.7f);
            smelt(out, m, CRUSHED, 0.35f);
            smelt(out, m, DUST, 0.1f);
            pack(out, m, NUGGET, INGOT);
            pack(out, m, INGOT, BLOCK);
        }
        // Deliberately wasteful: the Alloy Kiln gets far more from the same metal.
        Item tin = MaterialItems.item(AetherMaterial.TIN, RAW);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, MaterialItems.item(AetherMaterial.BRONZE, DUST), 2)
                .requires(MaterialItems.item(AetherMaterial.COPPER, RAW), 3).requires(tin)
                .unlockedBy("has_tin", DataGen.has(tin)).save(out, Aetherworks.id("bronze_dust_by_hand"));
    }

    /** Vanilla already smelts its own forms, so only ours are added. */
    private static void smelt(RecipeOutput out, AetherMaterial m, Form form, float experience) {
        if (!m.forms.contains(form)) return;
        Item input = MaterialItems.item(m, form), ingot = MaterialItems.item(m, INGOT);
        String name = DataGen.name(ingot) + "_from_" + DataGen.name(input), criterion = "has_" + DataGen.name(input);
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), RecipeCategory.MISC, ingot, experience, 200)
                .unlockedBy(criterion, DataGen.has(input)).save(out, Aetherworks.id("smelting/" + name));
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), RecipeCategory.MISC, ingot, experience, 100)
                .unlockedBy(criterion, DataGen.has(input)).save(out, Aetherworks.id("blasting/" + name));
    }

    /** Nine small to one big and back, unless both are vanilla items that already convert. */
    private static void pack(RecipeOutput out, AetherMaterial m, Form small, Form big) {
        if (!m.forms.contains(small) && !m.forms.contains(big)) return;
        Item one = MaterialItems.item(m, small), nine = MaterialItems.item(m, big);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, nine).pattern("###").pattern("###").pattern("###").define('#', one)
                .unlockedBy("has_" + DataGen.name(one), DataGen.has(one)).save(out, Aetherworks.id("storage/" + DataGen.name(nine) + "_from_" + DataGen.name(one)));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, one, 9).requires(nine)
                .unlockedBy("has_" + DataGen.name(nine), DataGen.has(nine)).save(out, Aetherworks.id("storage/" + DataGen.name(one) + "_from_" + DataGen.name(nine)));
    }
}
