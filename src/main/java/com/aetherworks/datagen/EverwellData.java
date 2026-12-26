package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellBlock;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.everwell.NodeIngredient;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModContent;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Data of the Everwell. */
final class EverwellData implements FeatureData {
    // ---- Model ----

    /** Twelve beams, eight corners and the star, which shines in the dark. */
    @Override
    public void blockStates(BlockStateProvider p) {
        BlockModelBuilder model = p.models().withExistingParent("everwell", "block/block").texture("frame", p.modLoc("block/everwell_frame"))
                .texture("star", p.modLoc("block/everwell_star")).texture("particle", p.modLoc("block/everwell_frame"));
        for (int a : new int[]{1, 13}) for (int b : new int[]{1, 13}) {
            box(model, 4, a, b, 12, a + 2, b + 2);
            box(model, a, 4, b, a + 2, 12, b + 2);
            box(model, a, b, 4, a + 2, b + 2, 12);
        }
        for (int x : new int[]{0, 12}) for (int y : new int[]{0, 12}) for (int z : new int[]{0, 12}) box(model, x, y, z, x + 4, y + 4, z + 4);
        model.element().from(5, 5, 5).to(11, 11, 11).allFaces((side, face) -> face.texture("#star")).shade(false).emissivity(15, 15);
        p.simpleBlockWithItem(EverwellContent.EVERWELL.get(), model);
    }

    private static void box(BlockModelBuilder model, int x0, int y0, int z0, int x1, int y1, int z1) {
        model.element().from(x0, y0, z0).to(x1, y1, z1).allFaces((side, face) -> face.texture("#frame"));
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.everwell", "Everwell");
        add.accept("tooltip.aetherworks.everwell", "Gives up to %s aether per tick on each side, for ever");
        add.accept("tooltip.aetherworks.everwell.output", "Set to %s%%");
        add.accept("tooltip.aetherworks.everwell.fluid", "Holds %s mB of Liquid Aether");
        add.accept("ritual.aetherworks.everwell", "Opening of the Everwell");
        add.accept("message.aetherworks.everwell_needs_reactor", "An Aether Reactor must have run at 100%% for a while within %s blocks");
        Steps.advancement(add, EverwellContent.ADVANCEMENT, "Nothing Left to Prove", "Open an Everwell, and never run out of aether again");
        add.accept("jei.aetherworks.everwell", "Made by a ritual within %s blocks of an Aether Reactor that has run at 100%% or more for %s seconds. The Node Jar must hold a bright node with a capacity of at least %s.");

        String gui = "gui.aetherworks.everwell.";
        add.accept(gui + "each_side", "Each side gives up to");
        add.accept(gui + "rate", "%s aether/t (%s%%)");
        add.accept(gui + "now", "All sides together give now");
        add.accept(gui + "given", "%s aether/t");
        add.accept(gui + "slider", "Drag, scroll or use the arrow keys");
        add.accept(gui + "fluid", "%s / %s mB");

        String guide = "guide.aetherworks.everwell.";
        add.accept(guide + "title", "The Everwell");
        add.accept("guide.aetherworks.ritual_effect.everwell", "Makes an Everwell. An Aether Reactor must run nearby.");
        add.accept(guide + "intro", "Everything you have built led here. An Everwell is a small star in a cage. It gives aether for ever, without fuel, without a node and without corruption.");
        add.accept(guide + "making", "Making it");
        add.accept(guide + "reactor", "The altar must stand within %s blocks of an Aether Reactor that has run at 100%% or more for %s seconds. Only the start of the ritual needs the reactor. The nodes around the altar must hold %s aether.");
        add.accept(guide + "node", "One pedestal takes a bright node with a capacity of at least %s. Such a node comes only from the Node Engineering Chamber. Bring it straight from there: a node that is let out and caught again gets smaller. The ritual uses up the node and its jar.");
        add.accept(guide + "coronium", "The empty buckets of the coronium stay on their pedestals.");
        add.accept(guide + "using", "Using it");
        add.accept(guide + "power", "Each of its six sides gives up to %s aether per tick, and fills machines and conduits beside it by itself. An advanced Aether Conduit carries %s, slower ones less. Use the slider to make it give less.");
        add.accept(guide + "fluid", "It also makes %s mB of Liquid Aether every second and holds up to %s mB. The slider does not change that. Take it out with a bucket or with a conduit set to extract.");
        add.accept(guide + "moving", "Sneak and use an Aether Wrench to pick it up. It keeps its Liquid Aether and its setting. As an item, neither fire nor explosions nor time can destroy it. The void still can.");
        add.accept(guide + "end", "Nothing left to prove");
        add.accept(guide + "end_text", "It began with an Aether Burner and a handful of coal. Now every machine you own can run at once, and nothing has to be fed. What you build with that is up to you.");
    }

    // ---- Everything else ----

    /** The exact items rather than tags, as for all rituals that ask for what only this mod makes. */
    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        Ingredient core = Ingredient.of(PartItems.ASCENDANT_CORE), coronium = Ingredient.of(ModFluids.of(AetherMaterial.CORONIUM).bucket().get());
        out.accept(Aetherworks.id(EverwellContent.RITUAL), new RitualRecipe(material(AetherMaterial.AXIOMITE, Form.CRYSTAL),
                List.of(new NodeIngredient(EverwellContent.NODE_TYPE, EverwellContent.NODE_CAPACITY).toVanilla(), core, coronium, Ingredient.of(PartItems.SUPERCONDUCTING_COIL),
                        material(AetherMaterial.STILLGOLD, Form.WIRE), material(AetherMaterial.HORALITE, Form.CRYSTAL), coronium, core),
                700, RitualRecipe.Effect.EVERWELL, new ItemStack(EverwellContent.EVERWELL)), null);
    }

    private static Ingredient material(AetherMaterial material, Form form) {
        return Ingredient.of(MaterialItems.item(material, form));
    }

    @Override
    public void tags(TagSink tags) {
        EverwellBlock well = EverwellContent.EVERWELL.get();
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, well);
        tags.block(BlockTags.WITHER_IMMUNE, well);
        tags.block(BlockTags.DRAGON_IMMUNE, well);
    }

    /** Always drops, together with what it holds and what it is set to. */
    @Override
    public void blockLoot(BlockLoot loot) {
        loot.add(EverwellContent.EVERWELL.get(), LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(EverwellContent.EVERWELL)
                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(EverwellContent.OUTPUT.get()).include(ModContent.FLUID.get())))));
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.all(save, Steps.step("unfinished"), EverwellContent.ADVANCEMENT, EverwellContent.EVERWELL, AdvancementType.CHALLENGE, 1000, EverwellContent.EVERWELL);
    }
}
