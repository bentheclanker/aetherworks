package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.MaterialKind;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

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
        p.simpleBlockWithItem(PartItems.COKE_BLOCK.get(), p.cubeAll(PartItems.COKE_BLOCK.get()));
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        MaterialItems.forEachItem((m, form) -> {
            if (!form.block) p.basicItem(MaterialItems.item(m, form));
        });
        PartItems.parts().forEach(part -> p.basicItem(part.get()));
        p.basicItem(PartItems.COKE.get());
        p.basicItem(PartItems.WARD_UPGRADE.get());
        p.basicItem(PartItems.CHRONAL_UPGRADE.get());
        p.basicItem(PartItems.UNFINISHED_PLATE.get());
        p.basicItem(PartItems.GODSPARK.get());
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        MaterialItems.forEachItem((m, form) -> add.accept((form.block ? "block." : "item.") + Aetherworks.MODID + "." + form.id(m), form.displayName(m)));
        // Parts are called what their id says: rubber_gasket is "Rubber Gasket".
        PartItems.parts().forEach(part -> add.accept(part.get().getDescriptionId(), Stream.of(part.getId().getPath().split("_"))
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(Collectors.joining(" "))));
        add.accept("item.aetherworks.coke", "Coke");
        add.accept("block.aetherworks.coke_block", "Block of Coke");
        add.accept("item.aetherworks.ward_upgrade", "Ward Upgrade");
        add.accept("item.aetherworks.ward_upgrade.tooltip", "Machine causes 40%% less corruption.");
        add.accept("item.aetherworks.chronal_upgrade", "Chronal Upgrade");
        add.accept("item.aetherworks.chronal_upgrade.tooltip", "Machine works %1$s%% faster and uses %1$s%% more aether. Only one fits.");
        add.accept("item.aetherworks.unfinished_plate", "Unfinished Plate");
        add.accept("item.aetherworks.unfinished_plate.tooltip", "Part of a god that was never completed.");
        add.accept("item.aetherworks.godspark", "Godspark");
        add.accept("item.aetherworks.godspark.tooltip", "It was meant to start something much larger.");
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
                if (m.kind.isMetal()) tags.block(BlockTags.BEACON_BASE_BLOCKS, block);
            } else {
                switch (form) {
                    case ORE -> ground(tags, Tags.Blocks.ORES_IN_GROUND_STONE, Tags.Items.ORES_IN_GROUND_STONE, block);
                    case DEEPSLATE_ORE -> ground(tags, Tags.Blocks.ORES_IN_GROUND_DEEPSLATE, Tags.Items.ORES_IN_GROUND_DEEPSLATE, block);
                    case NETHER_ORE -> ground(tags, Tags.Blocks.ORES_IN_GROUND_NETHERRACK, Tags.Items.ORES_IN_GROUND_NETHERRACK, block);
                    default -> {} // no common tag for the End and the Tarnish
                }
                tags.block(Tags.Blocks.ORE_RATES_SINGULAR, block);
                tags.item(Tags.Items.ORE_RATES_SINGULAR, item);
            }
        });

        tags.item(PartItems.PART_TAG, PartItems.parts().toArray(ItemLike[]::new));
        tags.item(PartItems.UPGRADE_TAG, ModItems.SPEED_UPGRADE, ModItems.EFFICIENCY_UPGRADE, ModItems.CONDUIT_UPGRADE,
                ModItems.PRESERVATION_UPGRADE, ModItems.SIPHON_UPGRADE, PartItems.WARD_UPGRADE, PartItems.CHRONAL_UPGRADE);
        for (Upgrades.Kind kind : Upgrades.Kind.values()) for (int step = 1; step < Upgrades.STEPS; step++) tags.item(PartItems.UPGRADE_TAG, kind.item(step));
        // Not in minecraft:coals, or coke would match the ordinary steel recipe.
        tags.item(common("coal_coke"), PartItems.COKE);
        tags.item(common("storage_blocks/coal_coke"), PartItems.COKE_BLOCK);
        tags.itemTag(Tags.Items.STORAGE_BLOCKS, common("storage_blocks/coal_coke"));
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, PartItems.COKE_BLOCK.get());
    }

    private static TagKey<Item> common(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    private static void ground(TagSink tags, TagKey<Block> blockTag, TagKey<Item> itemTag, Block block) {
        tags.block(blockTag, block);
        tags.item(itemTag, block);
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(PartItems.COKE_BLOCK.get());
        MaterialItems.forEachItem((m, form) -> {
            if (form == BLOCK) loot.dropSelf(MaterialItems.block(m, form));
            else if (form.block) loot.dropOre(MaterialItems.block(m, form), MaterialItems.item(m, m.oreDrop()));
        });
    }

    /**
     * Recipes use exact items rather than tags. Another mod's steel dust or nuggets must not become our steel,
     * because steel and voidsteel may only be made in the Aether Forge.
     */
    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        for (AetherMaterial m : AetherMaterial.values()) {
            for (Form form : Form.values()) if (form.isOreBlock()) smelt(out, m, form, 0.7f);
            smelt(out, m, RAW, 0.7f);
            smelt(out, m, CRUSHED, 0.35f);
            smelt(out, m, DUST, 0.1f);
            pack(out, m, NUGGET, INGOT);
            pack(out, m, INGOT, BLOCK);
            if (m.kind == MaterialKind.CRYSTAL) pack(out, m, CRYSTAL, BLOCK);
            if (m.kind == MaterialKind.MINERAL) pack(out, m, DUST, BLOCK);
        }
        pack(out, PartItems.COKE, PartItems.COKE_BLOCK);
        // Deliberately wasteful: the Alloy Kiln gets far more from the same metal.
        Item tin = MaterialItems.item(AetherMaterial.TIN, RAW);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, MaterialItems.item(AetherMaterial.BRONZE, DUST), 2)
                .requires(MaterialItems.item(AetherMaterial.COPPER, RAW), 3).requires(tin)
                .unlockedBy("has_tin", DataGen.has(tin)).save(out, Aetherworks.id("bronze_dust_by_hand"));
    }

    /** Vanilla already smelts its own forms, so only ours are added. */
    private static void smelt(RecipeOutput out, AetherMaterial m, Form form, float experience) {
        if (!m.forms.contains(form) || !m.furnaceSmelts()) return;
        Item input = MaterialItems.item(m, form), ingot = MaterialItems.item(m, INGOT);
        String name = DataGen.name(ingot) + "_from_" + DataGen.name(input), criterion = "has_" + DataGen.name(input);
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(input), RecipeCategory.MISC, ingot, experience, 200)
                .unlockedBy(criterion, DataGen.has(input)).save(out, Aetherworks.id("smelting/" + name));
        SimpleCookingRecipeBuilder.blasting(Ingredient.of(input), RecipeCategory.MISC, ingot, experience, 100)
                .unlockedBy(criterion, DataGen.has(input)).save(out, Aetherworks.id("blasting/" + name));
    }

    /** Nine small to one big and back, unless both are vanilla items that already convert. */
    private static void pack(RecipeOutput out, AetherMaterial m, Form small, Form big) {
        if (!m.has(small) || !m.has(big) || !m.forms.contains(small) && !m.forms.contains(big)) return;
        pack(out, MaterialItems.item(m, small), MaterialItems.item(m, big));
    }

    private static void pack(RecipeOutput out, ItemLike one, ItemLike nine) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, nine).pattern("###").pattern("###").pattern("###").define('#', one)
                .unlockedBy("has_" + DataGen.name(one), DataGen.has(one)).save(out, Aetherworks.id("storage/" + DataGen.name(nine) + "_from_" + DataGen.name(one)));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, one, 9).requires(nine)
                .unlockedBy("has_" + DataGen.name(nine), DataGen.has(nine)).save(out, Aetherworks.id("storage/" + DataGen.name(one) + "_from_" + DataGen.name(nine)));
    }
}
