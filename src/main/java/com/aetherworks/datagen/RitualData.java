package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.recipe.RitualRecipe.Effect;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

final class RitualData implements FeatureData {
    @Override
    public void blockStates(BlockStateProvider p) {
        BlockModelBuilder altar = holder(p, "ritual_altar");
        box(altar, 1, 0, 1, 15, 3, 15);
        box(altar, 3, 3, 3, 13, 11, 13);
        box(altar, 0, 11, 0, 16, 15, 16);
        p.simpleBlockWithItem(RitualContent.ALTAR.get(), altar);
        BlockModelBuilder pedestal = holder(p, "ritual_pedestal");
        box(pedestal, 3, 0, 3, 13, 3, 13);
        box(pedestal, 5, 3, 5, 11, 11, 11);
        box(pedestal, 3, 11, 3, 13, 14, 13);
        p.simpleBlockWithItem(RitualContent.PEDESTAL.get(), pedestal);
    }

    private static BlockModelBuilder holder(BlockStateProvider p, String name) {
        return p.models().withExistingParent(name, "block/block")
                .texture("top", p.modLoc("block/" + name + "_top")).texture("side", p.modLoc("block/" + name + "_side"))
                .texture("stone", p.modLoc("block/ritual_stone")).texture("particle", p.modLoc("block/ritual_stone"));
    }

    /** Boxes stack upwards. Only the last one shows its decorated top; the foot's rim is plain stone. */
    private static void box(BlockModelBuilder model, int x0, int y0, int z0, int x1, int y1, int z1) {
        model.element().from(x0, y0, z0).to(x1, y1, z1).allFaces((side, face) -> {
            boolean decorated = side == Direction.UP && y1 > 11;
            face.texture(decorated ? "#top" : side.getAxis().isVertical() ? "#stone" : "#side");
            if (side == Direction.DOWN && y0 == 0) face.cullface(Direction.DOWN);
        });
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.ritual_altar", "Ritual Altar");
        add.accept("block.aetherworks.ritual_pedestal", "Ritual Pedestal");

        ritual(add, "core_condensing", "Core Condensing");
        ritual(add, "pearl_weaving", "Pearl Weaving");
        ritual(add, "golden_blessing", "Golden Blessing");
        ritual(add, "life_binding", "Life Binding");
        ritual(add, "node_stabilising", "Node Stabilising");
        ritual(add, "land_cleansing", "Land Cleansing");
        ritual(add, "hollow_summoning", "Summoning of the Hollow Engineer");
        ritual(add, "quintessence", "Binding of the Six");

        message(add, "started", "%s has begun");
        message(add, "done", "%s is complete");
        message(add, "failed", "The ritual failed. %s");
        message(add, "busy", "A ritual is already under way");
        message(add, "empty", "Place an item on the altar and offerings on pedestals within 4 blocks");
        message(add, "unknown", "These offerings do not match any ritual");
        message(add, "needs_aether", "This ritual needs %s aether. Nodes within 16 blocks hold %s");
        message(add, "ran_out", "The nearby nodes ran out of aether");
        message(add, "disturbed", "An item or pedestal was disturbed");
        message(add, "no_node", "There is no aether node within %s blocks");
        message(add, "node_stable", "The nodes nearby are already stable");
        message(add, "clean", "This land is already clean");
        message(add, "peaceful", "Nothing will answer in Peaceful difficulty");
        message(add, "boss_near", "The Hollow Engineer is already here");
        message(add, "no_space", "There must be open space above the altar");
        message(add, "no_answer", "Nothing answered");
    }

    private static void ritual(BiConsumer<String, String> add, String id, String name) {
        add.accept(Aetherworks.id(id).toLanguageKey("ritual"), name);
    }

    private static void message(BiConsumer<String, String> add, String key, String text) {
        add.accept("message.aetherworks.ritual_" + key, text);
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var brassPlate = Form.PLATE.itemTag(AetherMaterial.BRASS);
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, RitualContent.ALTAR)
                .pattern("PAP").pattern("DCD").pattern("DDD")
                .define('P', brassPlate).define('A', Items.AMETHYST_SHARD).define('D', Items.POLISHED_DEEPSLATE).define('C', ModItems.AETHER_CORE)
                .unlockedBy("has_aether_core", DataGen.has(ModItems.AETHER_CORE))
                .save(out, Aetherworks.id("ritual_altar"));
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, RitualContent.PEDESTAL, 2)
                .pattern("PAP").pattern(" D ").pattern("DDD")
                .define('P', brassPlate).define('A', Items.AMETHYST_SHARD).define('D', Items.POLISHED_DEEPSLATE)
                .unlockedBy("has_aether_core", DataGen.has(ModItems.AETHER_CORE))
                .save(out, Aetherworks.id("ritual_pedestal"));

        // Every cost stays within the safe 90% of an 800 node. Natural nodes hold 400 to 1600.
        Ingredient core = Ingredient.of(ModItems.AETHER_CORE);
        Ingredient aetherium = Ingredient.of(Form.INGOT.itemTag(AetherMaterial.AETHERIUM));
        Ingredient amethyst = Ingredient.of(Items.AMETHYST_BLOCK);
        Ingredient anyShard = Ingredient.of(Stream.of(Essence.values()).map(e -> new ItemStack(ModItems.essenceShard(e))));

        // Three cores per aetherium ingot, against two from the infuser.
        Ingredient electrumPlate = Ingredient.of(Form.PLATE.itemTag(AetherMaterial.ELECTRUM));
        save(out, "core_condensing", amethyst, 250, Effect.CRAFT, new ItemStack(ModItems.AETHER_CORE.get(), 6),
                aetherium, aetherium, electrumPlate, electrumPlate, anyShard, anyShard);
        save(out, "pearl_weaving", Ingredient.of(Items.OBSIDIAN), 200, Effect.CRAFT, new ItemStack(Items.ENDER_PEARL, 4),
                shard(Essence.UMBRA), shard(Essence.GALE), Ingredient.of(Items.AMETHYST_SHARD), Ingredient.of(Items.AMETHYST_SHARD));
        Ingredient goldBlock = Ingredient.of(Tags.Items.STORAGE_BLOCKS_GOLD);
        save(out, "golden_blessing", Ingredient.of(Items.GOLDEN_APPLE), 650, Effect.CRAFT, new ItemStack(Items.ENCHANTED_GOLDEN_APPLE),
                goldBlock, goldBlock, goldBlock, goldBlock, shard(Essence.LUMEN), shard(Essence.EMBER), aetherium, aetherium);
        Ingredient emerald = Ingredient.of(Tags.Items.GEMS_EMERALD);
        save(out, "life_binding", goldBlock, 500, Effect.CRAFT, new ItemStack(Items.TOTEM_OF_UNDYING),
                emerald, emerald, shard(Essence.LUMEN), shard(Essence.TERRA), shard(Essence.TIDE), core);

        Ingredient electrum = Ingredient.of(Form.INGOT.itemTag(AetherMaterial.ELECTRUM));
        Ingredient silver = Ingredient.of(Form.INGOT.itemTag(AetherMaterial.SILVER));
        save(out, "node_stabilising", core, 300, Effect.STABILISE, ItemStack.EMPTY,
                shard(Essence.LUMEN), shard(Essence.TERRA), electrum, electrum, silver, silver);
        Ingredient silverDust = Ingredient.of(Form.DUST.itemTag(AetherMaterial.SILVER));
        save(out, "land_cleansing", amethyst, 350, Effect.CLEANSE, ItemStack.EMPTY,
                shard(Essence.TIDE), shard(Essence.GALE), silverDust, silverDust, Ingredient.of(Items.BONE_MEAL), Ingredient.of(Items.BONE_MEAL));
        // The exact item rather than its tag, so no other mod's voidsteel skips the forge.
        Ingredient voidsteel = Ingredient.of(MaterialItems.item(AetherMaterial.VOIDSTEEL, Form.INGOT));
        save(out, "hollow_summoning", core, 700, Effect.SUMMON, ItemStack.EMPTY,
                Stream.concat(Stream.of(Essence.values()).map(RitualData::shard), Stream.of(voidsteel, voidsteel)).toArray(Ingredient[]::new));
        save(out, "quintessence", Ingredient.of(MaterialItems.item(AetherMaterial.NULLITE, Form.CRYSTAL)), 700, Effect.CRAFT, new ItemStack(MaterialItems.item(AetherMaterial.QUINTESSENCE, Form.MOTE)),
                Stream.of(Essence.values()).map(e -> Ingredient.of(MaterialItems.item(AetherMaterial.of(e), Form.MOTE))).toArray(Ingredient[]::new));
    }

    private static Ingredient shard(Essence essence) {
        Item item = ModItems.essenceShard(essence);
        return Ingredient.of(item);
    }

    private static void save(RecipeOutput out, String id, Ingredient centre, int aether, Effect effect, ItemStack result, Ingredient... pedestals) {
        out.accept(Aetherworks.id(id), new RitualRecipe(centre, List.of(pedestals), aether, effect, result), null);
    }

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, RitualContent.ALTAR.get(), RitualContent.PEDESTAL.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(RitualContent.ALTAR.get());
        loot.dropSelf(RitualContent.PEDESTAL.get());
    }
}
