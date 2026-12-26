package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeFrequencyFilter;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.BiConsumer;

final class NodeData implements FeatureData {
    /**
     * Average chunks per node. Within 200 blocks there are about 490 chunks, so around 7 nodes, two thirds of them on
     * the surface; the nearest is usually well inside that.
     */
    private static final int CHUNKS_PER_NODE = 70;

    private static final ResourceKey<ConfiguredFeature<?, ?>> CONFIGURED = ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id("aether_node"));
    private static final ResourceKey<PlacedFeature> PLACED = ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id("aether_node"));

    @Override
    public void blockStates(BlockStateProvider p) {
        // The renderer draws the node; the model only supplies the break particle.
        p.simpleBlock(NodeFeatureContent.NODE.get(), p.models().getBuilder("aether_node").texture("particle", p.modLoc("block/aether_node")));
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(NodeFeatureContent.LENS.get());
        p.basicItem(NodeFeatureContent.CATALYST.get());
        p.basicItem(NodeFeatureContent.GOOD_NODE.get());
        p.basicItem(NodeFeatureContent.BAD_NODE.get());
        var filled = p.withExistingParent("node_jar_filled", "item/generated")
                .texture("layer0", p.modLoc("item/node_jar")).texture("layer1", p.modLoc("item/node_jar_glow"));
        p.basicItem(NodeFeatureContent.JAR.get()).override().predicate(Aetherworks.id("filled"), 1).model(filled);
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.aether_node", "Aether Node");
        add.accept("item.aetherworks.aether_lens", "Aether Lens");
        add.accept("item.aetherworks.node_jar", "Node Jar");
        add.accept("item.aetherworks.node_jar.filled", "Filled Node Jar");
        add.accept("item.aetherworks.node_catalyst", "Node Catalyst");
        add.accept("tooltip.aetherworks.node_catalyst", "Use on a node to improve it for good. Used up.");
        add.accept("tooltip.aetherworks.node_catalyst.steps", "Troubled becomes stable, stable becomes bright.");
        add.accept("message.aetherworks.catalyst.improved", "%s Node, capacity %s");
        add.accept("message.aetherworks.catalyst.perfect", "This node cannot get any better");
        add.accept("item.aetherworks.creative_good_node", "Good Node");
        add.accept("item.aetherworks.creative_good_node.tooltip", "Places a random stable or bright node.");
        add.accept("item.aetherworks.creative_bad_node", "Bad Node");
        add.accept("item.aetherworks.creative_bad_node.tooltip", "Places a random troubled node.");
        add.accept("tooltip.aetherworks.creative_only", "Only from creative mode or commands");
        for (NodeType type : NodeType.values()) add.accept(type.translationKey(), type.displayName);
        for (Essence e : Essence.values()) add.accept("essence.aetherworks." + e.id, e.displayName);

        add.accept("hud.aetherworks.node", "%s Node");
        add.accept("hud.aetherworks.links", "Ley lines: %s");
        add.accept("tooltip.aetherworks.node.aether", "Aether: %s / %s");
        add.accept("tooltip.aetherworks.node.degraded", "Degraded: refills at %s%% speed");
        add.accept("tooltip.aetherworks.node.essence", "%s: %s");
        add.accept("tooltip.aetherworks.node_jar", "Use on a node to pick it up. Each move costs it a little capacity.");
        add.accept("tooltip.aetherworks.aether_lens", "Hold or wear to see nodes and ley lines clearly.");
        add.accept("tooltip.aetherworks.aether_lens.use", "Use to find the nearest natural node. Sneak and use to wear.");

        add.accept("message.aetherworks.lens.none", "No node within %s blocks");
        add.accept("message.aetherworks.lens.none_natural", "No natural node within %s blocks");
        add.accept("message.aetherworks.lens.found", "Node %1$s blocks %2$s");
        add.accept("message.aetherworks.lens.found_above", "Node %1$s blocks %2$s, %3$s up");
        add.accept("message.aetherworks.lens.found_below", "Node %1$s blocks %2$s, %3$s down");
        add.accept("message.aetherworks.lens.column", "There is a node right here");
        add.accept("message.aetherworks.lens.column_above", "Node %3$s blocks straight up");
        add.accept("message.aetherworks.lens.column_below", "Node %3$s blocks straight down");
        for (String d : AetherLensItem.DIRECTIONS) add.accept("direction.aetherworks." + d, d.replace('_', '-'));

        add.accept("death.attack.aetherworks.node", "%1$s was torn apart by an aether node");
        add.accept("death.attack.aetherworks.node.player", "%1$s was torn apart by an aether node while fighting %2$s");
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        // Tier 1 parts only, because the lens is what leads players to Tier 2.
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, NodeFeatureContent.LENS)
                .pattern("EBE").pattern("BGB").pattern(" R ")
                .define('E', Form.WIRE.itemTag(AetherMaterial.ELECTRUM)).define('B', Form.PLATE.itemTag(AetherMaterial.BRASS))
                .define('G', Tags.Items.GLASS_BLOCKS).define('R', Form.ROD.itemTag(AetherMaterial.IRON))
                .unlockedBy("has_electrum", DataGen.has(Form.INGOT.itemTag(AetherMaterial.ELECTRUM)))
                .save(out, Aetherworks.id("aether_lens"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, NodeFeatureContent.JAR)
                .pattern("PCP").pattern("G G").pattern("WGW")
                .define('P', Form.PLATE.itemTag(AetherMaterial.AETHERIUM)).define('C', ModItems.AETHER_CORE)
                .define('G', Tags.Items.GLASS_BLOCKS).define('W', Form.WIRE.itemTag(AetherMaterial.AETHERIUM))
                .unlockedBy("has_core", DataGen.has(ModItems.AETHER_CORE))
                .save(out, Aetherworks.id("node_jar"));
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, NodeFeatureContent.CATALYST, 2)
                .pattern("PCP").pattern("AHA").pattern("PCP")
                .define('P', Form.PLATE.itemTag(AetherMaterial.VOIDSTEEL)).define('C', ModItems.AETHER_CORE)
                .define('A', Form.INGOT.itemTag(AetherMaterial.AETHERIUM)).define('H', ModItems.HOLLOW_CORE)
                .unlockedBy("has_hollow_core", DataGen.has(ModItems.HOLLOW_CORE))
                .save(out, Aetherworks.id("node_catalyst"));
    }

    @Override
    public void tags(TagSink tags) {
        var node = NodeFeatureContent.NODE.get();
        tags.block(BlockTags.WITHER_IMMUNE, node);
        tags.block(BlockTags.DRAGON_IMMUNE, node);
        tags.block(BlockTags.FEATURES_CANNOT_REPLACE, node);
        // Moving a node takes a jar, not another mod's block mover.
        tags.block(Tags.Blocks.RELOCATION_NOT_SUPPORTED, node);
    }

    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        c.register(NodeFeatureContent.NODE_DAMAGE, new DamageType("aetherworks.node", 0.1f));
    }

    @Override
    public void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) {
        c.register(CONFIGURED, new ConfiguredFeature<>(NodeFeatureContent.NODE_FEATURE.get(), NoneFeatureConfiguration.INSTANCE));
    }

    @Override
    public void placedFeatures(BootstrapContext<PlacedFeature> c) {
        c.register(PLACED, new PlacedFeature(c.lookup(Registries.CONFIGURED_FEATURE).getOrThrow(CONFIGURED),
                List.of(new NodeFrequencyFilter(CHUNKS_PER_NODE), InSquarePlacement.spread())));
    }

    @Override
    public void biomeModifiers(BootstrapContext<BiomeModifier> c) {
        addTo(c, "overworld", BiomeTags.IS_OVERWORLD);
        addTo(c, "nether", BiomeTags.IS_NETHER);
        addTo(c, "end", BiomeTags.IS_END);
    }

    /** Last of all decoration steps, so that nothing else is placed over a node. */
    private static void addTo(BootstrapContext<BiomeModifier> c, String name, TagKey<Biome> biomes) {
        c.register(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Aetherworks.id("aether_node_" + name)),
                new BiomeModifiers.AddFeaturesBiomeModifier(c.lookup(Registries.BIOME).getOrThrow(biomes),
                        HolderSet.direct(c.lookup(Registries.PLACED_FEATURE).getOrThrow(PLACED)), GenerationStep.Decoration.TOP_LAYER_MODIFICATION));
    }
}
