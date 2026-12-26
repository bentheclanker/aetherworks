package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.node.Essence;
import com.aetherworks.material.Form;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.tarnish.RiftBlock;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishHazards;
import com.aetherworks.tarnish.TarnishKeys;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.critereon.ChangeDimensionTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.SingleItemRecipeBuilder;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetComponentsFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.IntStream;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.tarnish.TarnishContent.*;

/** The corrupted dimension: its blocks, the way there, structures and chests. The land itself is in {@link TarnishLand}. */
final class TarnishData implements FeatureData {
    private static final String TOOLTIP = ".tooltip";
    /** The compass has this many pictures of its needle. */
    private static final int NEEDLES = 16;
    private static final int LORE_PAGES = 3;

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        for (Block block : List.of(TARNSTONE.get(), POLISHED_TARNSTONE.get(), TARNSTONE_BRICKS.get(), DEEP_TARNSTONE.get(), RUST_PLATE.get(), ASH_SOIL.get(), SLUDGE_ICE.get(), HUSHWOOD_PLANKS.get()))
            p.simpleBlockWithItem(block, p.cubeAll(block));
        p.simpleBlock(TARN_SLUDGE.get(), p.models().cubeAll("tarn_sludge", p.modLoc("block/tarn_sludge")).renderType("translucent"));
        // The game draws the fluid itself; the model only supplies the particle.
        p.simpleBlock(TarnishContent.ICHOR.get(), p.models().getBuilder("ichor").texture("particle", p.modLoc("block/fluid/liquid")));

        stone(p, TARNSTONE_STAIRS.get(), TARNSTONE_SLAB.get(), TARNSTONE_WALL.get(), "tarnstone");
        stone(p, TARNSTONE_BRICK_STAIRS.get(), TARNSTONE_BRICK_SLAB.get(), TARNSTONE_BRICK_WALL.get(), "tarnstone_bricks");
        var planks = p.modLoc("block/hushwood_planks");
        p.stairsBlock(HUSHWOOD_STAIRS.get(), planks);
        p.slabBlock(HUSHWOOD_SLAB.get(), planks, planks);
        p.logBlock(HUSHWOOD_LOG.get());
        p.logBlock(STRIPPED_HUSHWOOD_LOG.get());
        for (Block block : List.of(HUSHWOOD_STAIRS.get(), HUSHWOOD_SLAB.get(), HUSHWOOD_LOG.get(), STRIPPED_HUSHWOOD_LOG.get())) item(p, block, DataGen.name(block));
        p.doorBlockWithRenderType(HUSHWOOD_DOOR.get(), p.modLoc("block/hushwood_door_bottom"), p.modLoc("block/hushwood_door_top"), "cutout");
        p.trapdoorBlockWithRenderType(HUSHWOOD_TRAPDOOR.get(), p.modLoc("block/hushwood_trapdoor"), true, "cutout");
        item(p, HUSHWOOD_TRAPDOOR.get(), "hushwood_trapdoor_bottom");
        p.simpleBlockWithItem(HUSHWOOD_LEAVES.get(), p.models().singleTexture("hushwood_leaves", p.mcLoc("block/leaves"), "all", p.modLoc("block/hushwood_leaves")).renderType("cutout_mipped"));
        p.simpleBlock(HUSHWOOD_SAPLING.get(), p.models().cross("hushwood_sapling", p.modLoc("block/hushwood_sapling")).renderType("cutout"));

        p.directionalBlock(VEXALITE_CLUSTER.get(), p.models().cross("vexalite_cluster", p.modLoc("block/vexalite_cluster")).renderType("cutout"));
        p.axisBlock(DEAD_CONDUIT.get(), conduit(p), conduit(p));
        item(p, DEAD_CONDUIT.get(), "dead_conduit");
        var standing = lantern(p, "quiet_lantern", "block/template_lantern");
        var hanging = lantern(p, "quiet_lantern_hanging", "block/template_hanging_lantern");
        p.getVariantBuilder(QUIET_LANTERN.get()).forAllStatesExcept(s -> ConfiguredModel.builder().modelFile(s.getValue(LanternBlock.HANGING) ? hanging : standing).build(), LanternBlock.WATERLOGGED);

        p.getVariantBuilder(RIFT.get()).forAllStates(s -> ConfiguredModel.builder().modelFile(rift(p, s.getValue(RiftBlock.HALF) == DoubleBlockHalf.LOWER, s.getValue(RiftBlock.OPEN))).build());
    }

    private static void item(BlockStateProvider p, Block block, String model) {
        p.simpleBlockItem(block, new ModelFile.UncheckedModelFile(p.modLoc("block/" + model)));
    }

    private static void stone(BlockStateProvider p, net.minecraft.world.level.block.StairBlock stairs, net.minecraft.world.level.block.SlabBlock slab, net.minecraft.world.level.block.WallBlock wall, String of) {
        var texture = p.modLoc("block/" + of);
        p.stairsBlock(stairs, texture);
        p.slabBlock(slab, texture, texture);
        p.wallBlock(wall, texture);
        item(p, stairs, DataGen.name(stairs));
        item(p, slab, DataGen.name(slab));
        p.simpleBlockItem(wall, p.models().wallInventory(DataGen.name(wall) + "_inventory", texture));
    }

    private static ModelFile lantern(BlockStateProvider p, String id, String parent) {
        return p.models().withExistingParent(id, p.mcLoc(parent)).texture("lantern", p.modLoc("block/quiet_lantern")).renderType("cutout");
    }

    /** Stands upright; the block state turns it. */
    private static ModelFile conduit(BlockStateProvider p) {
        var model = p.models().getBuilder("dead_conduit").parent(new ModelFile.UncheckedModelFile("block/block"))
                .texture("side", p.modLoc("block/dead_conduit")).texture("end", p.modLoc("block/dead_conduit_end")).texture("particle", p.modLoc("block/dead_conduit"));
        model.element().from(4, 0, 4).to(12, 16, 12).allFaces((side, face) -> {
            if (side.getAxis().isVertical()) face.uvs(4, 4, 12, 12).texture("#end").cullface(side);
            else face.uvs(0, 0, 16, 8).rotation(net.neoforged.neoforge.client.model.generators.ModelBuilder.FaceRotation.CLOCKWISE_90).texture("#side");
        }).end();
        return model;
    }

    /** Half the width of the tear at each height of two pixels, from the ground up. */
    private static final int[] TEAR = {1, 2, 4, 3, 5, 6, 5, 6, 6, 5, 6, 4, 5, 3, 2, 1};

    /** Jagged light on two crossed planes, narrow at both ends. */
    private static ModelFile rift(BlockStateProvider p, boolean lower, boolean open) {
        var model = p.models().getBuilder("tarnish_rift" + (lower ? "_lower" : "_upper") + (open ? "" : "_dormant")).ao(false).renderType("translucent")
                .texture("tear", p.modLoc(open ? "block/tarnish_rift" : "block/tarnish_rift_dormant")).texture("particle", "#tear");
        for (int step = 0; step < 8; step++) {
            int half = TEAR[lower ? step : step + 8], y = step * 2;
            // Every second step leans to one side.
            int lean = step % 2 == 0 ? 0 : 1;
            for (boolean alongX : new boolean[]{true, false}) {
                float a = 8 - half + lean, b = 8 + half + lean;
                var element = model.element().from(alongX ? a : 7.75f, y, alongX ? 7.75f : a).to(alongX ? b : 8.25f, y + 2, alongX ? 8.25f : b).shade(false);
                element.allFaces((side, face) -> face.texture("#tear"));
                if (open) element.emissivity(15, 15);
                element.end();
            }
        }
        return model;
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(HUSHWOOD_DOOR_ITEM.get());
        p.basicItem(RIFT_ANCHOR.get());
        p.basicItem(HOMEWARD_BELL.get());
        p.basicItem(QUIET_LANTERN.asItem());
        for (Block flat : List.of(HUSHWOOD_SAPLING.get(), VEXALITE_CLUSTER.get()))
            p.withExistingParent(DataGen.name(flat), "item/generated").texture("layer0", p.modLoc("block/" + DataGen.name(flat)));
        var compass = p.withExistingParent("rift_compass", "item/generated").texture("layer0", p.modLoc("item/rift_compass_00"));
        // Each picture stands for the angles around it, so the first one is needed at both ends.
        for (int i = 0; i <= NEEDLES; i++) {
            String picture = "rift_compass_%02d".formatted(i % NEEDLES);
            if (i < NEEDLES) p.withExistingParent(picture, "item/generated").texture("layer0", p.modLoc("item/" + picture));
            compass.override().predicate(p.mcLoc("angle"), i == 0 ? 0 : (i - 0.5f) / NEEDLES).model(new ModelFile.UncheckedModelFile(p.modLoc("item/" + picture))).end();
        }
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        block(add, TARNSTONE.get(), "Tarnstone");
        block(add, TARNSTONE_STAIRS.get(), "Tarnstone Stairs");
        block(add, TARNSTONE_SLAB.get(), "Tarnstone Slab");
        block(add, TARNSTONE_WALL.get(), "Tarnstone Wall");
        block(add, POLISHED_TARNSTONE.get(), "Polished Tarnstone");
        block(add, TARNSTONE_BRICKS.get(), "Tarnstone Bricks");
        block(add, TARNSTONE_BRICK_STAIRS.get(), "Tarnstone Brick Stairs");
        block(add, TARNSTONE_BRICK_SLAB.get(), "Tarnstone Brick Slab");
        block(add, TARNSTONE_BRICK_WALL.get(), "Tarnstone Brick Wall");
        block(add, DEEP_TARNSTONE.get(), "Deep Tarnstone");
        block(add, RUST_PLATE.get(), "Rust Plate");
        block(add, ASH_SOIL.get(), "Ash Soil");
        block(add, SLUDGE_ICE.get(), "Sludge Ice");
        block(add, TARN_SLUDGE.get(), "Tarn Sludge");
        block(add, TarnishContent.ICHOR.get(), "Ichor");
        block(add, HUSHWOOD_LOG.get(), "Hushwood Log");
        block(add, STRIPPED_HUSHWOOD_LOG.get(), "Stripped Hushwood Log");
        block(add, HUSHWOOD_PLANKS.get(), "Hushwood Planks");
        block(add, HUSHWOOD_STAIRS.get(), "Hushwood Stairs");
        block(add, HUSHWOOD_SLAB.get(), "Hushwood Slab");
        block(add, HUSHWOOD_DOOR.get(), "Hushwood Door");
        block(add, HUSHWOOD_TRAPDOOR.get(), "Hushwood Trapdoor");
        block(add, HUSHWOOD_LEAVES.get(), "Hushwood Leaves");
        block(add, HUSHWOOD_SAPLING.get(), "Hushwood Sapling");
        block(add, VEXALITE_CLUSTER.get(), "Vexalite Cluster");
        block(add, DEAD_CONDUIT.get(), "Dead Conduit");
        block(add, QUIET_LANTERN.get(), "Quiet Lantern");
        block(add, RIFT.get(), "Tarnish Rift");
        tooltip(add, QUIET_LANTERN, "Keeps storms, falling crystals and the dark of the Quiet Wood %s blocks away");
        tooltip(add, DEAD_CONDUIT, "It carries nothing any more");

        item(add, RIFT_ANCHOR, "Rift Anchor");
        tooltip(add, RIFT_ANCHOR, "Place it on a Ritual Altar near a Tainted node to open the way to the Tarnish");
        item(add, HOMEWARD_BELL, "Homeward Bell");
        tooltip(add, HOMEWARD_BELL, "Hold use for %s seconds in the Tarnish to go back to your rift");
        item(add, RIFT_COMPASS, "Rift Compass");
        tooltip(add, RIFT_COMPASS, "Use in the Tarnish to point it at the nearest Last Well");

        add.accept("biome.aetherworks.rust_flats", "Rust Flats");
        add.accept("biome.aetherworks.weeping_spires", "Weeping Spires");
        add.accept("biome.aetherworks.drowned_works", "Drowned Works");
        add.accept("biome.aetherworks.quiet_wood", "Quiet Wood");
        add.accept("dimension.aetherworks.tarnish", "The Tarnish");
        add.accept(Aetherworks.id("open_rift").toLanguageKey("ritual"), "Opening the Rift");

        message(add, "rift_here", "You are already in the Tarnish");
        message(add, "rift_no_node", "There is no Tainted node within %s blocks");
        message(add, "rift_no_space", "There must be 3 by 3 blocks of free, level ground within %s blocks of the altar, and 4 blocks of air above it");
        message(add, "rift_opening", "The rift is still opening");
        message(add, "rift_open", "The rift is open. Stand in it to go through");
        message(add, "rift_dormant", "The rift is dormant. It needs a Tainted node within %s blocks");
        message(add, "rift_back", "This is the way back");
        message(add, "rift_fading", "The other end is closed. This one will vanish soon");
        message(add, "rift_other_side", "The rift can only be closed from the other side");
        message(add, "rift_close", "Use the wrench again to close the rift for good");
        message(add, "rift_closed", "The rift is closed");
        message(add, "bell_nowhere", "The bell only rings in the Tarnish");
        message(add, "compass_nowhere", "The needle only turns in the Tarnish");
        message(add, "compass_none", "There is no Last Well in reach");
        message(add, "compass_found", "The nearest Last Well is %s blocks away");
        message(add, "rust_storm", "A rust storm is coming. Find a roof!");
        message(add, "quiet_dark", "The wood swallows the light. Lamps brighter than 9 will not burn here");

        death(add, "tarn_sludge", "%1$s sank into the sludge", "%1$s sank into the sludge while fighting %2$s");
        death(add, "rust_storm", "%1$s was scoured away by a rust storm", "%1$s was scoured away by a rust storm while fighting %2$s");
        death(add, "falling_crystal", "%1$s was struck by a falling crystal", "%1$s was struck by a falling crystal while fighting %2$s");

        add.accept("book.aetherworks.tarnish_log.1", "Day 9. The wells run dry one after the other. The foreman says we only have to dig deeper.\n\nThe pipes hum at night, though nothing flows in them.");
        add.accept("book.aetherworks.tarnish_log.2", "Day 31. Rust falls from the sky now. We work in two pieces of voidsteel or we do not work.\n\nThose who went to the wood came back without a voice.");
        add.accept("book.aetherworks.tarnish_log.3", "Day 40. We have reached the bottom of the last well.\n\nWe should have asked what the node was feeding.\n\nIf you find this, ring the bell and go home.");
        Steps.advancement(add, "other_side", "Other Side", "Go through a rift to the Tarnish");
        jei((key, text) -> add.accept("jei.aetherworks." + key, text));
        guide((key, text) -> add.accept("guide.aetherworks.tarnish." + key, text));
    }

    private static void jei(BiConsumer<String, String> add) {
        add.accept("ichor", "Lies in small pools on the islands of the Drowned Works in the Tarnish. A pump or a bucket takes it. The pools do not fill up again.");
        add.accept("tarnstone", "The rock of the Tarnish.");
        add.accept("deep_tarnstone", "The rock at the bottom of the Tarnish.");
        add.accept("rust_plate", "Covers much of the Rust Flats in the Tarnish. The huge gears there are made of it too.");
        add.accept("ash_soil", "The ground of the Tarnish. Hushwood grows on it.");
        add.accept("sludge_ice", "Floats on the sludge of the Drowned Works in the Tarnish.");
        add.accept("hushwood_log", "The pale trees of the Quiet Wood in the Tarnish.");
        add.accept("hushwood_leaves", "The pale trees of the Quiet Wood in the Tarnish.");
        add.accept("hushwood_sapling", "Falls from hushwood leaves now and then.");
        add.accept("vexalite_cluster", "Grows on the rock of the Weeping Spires in the Tarnish. Only Silk Touch keeps it whole.");
        add.accept("dead_conduit", "Old pipes that lie about in the Rust Flats and the Drowned Works of the Tarnish.");
        add.accept("homeward_bell", "Every chest in the ruins of the Tarnish holds one.");
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "The Tarnish");
        add.accept("intro", "Behind a Tainted node lies the place that its corruption comes from. The ores there make the best metals, but the land itself is against you.");
        add.accept("way", "The way in and out");
        add.accept("open", "Place a Rift Anchor on a Ritual Altar and the other offerings on pedestals. The ritual needs a Tainted node within %s blocks, and flat, free ground of 3 by 3 blocks beside the ring of pedestals. The chapter on rituals lists the offerings.");
        add.accept("pass", "The rift first looks for safe ground on the other side. When it is open, stand in it for %s seconds. The way back stands where you arrive, and it always works.");
        add.accept("dormant", "The rift goes dormant when there is no Tainted node within %s blocks of it any more, and wakes when there is one again. If your rift is gone when you come back, you arrive where it was.");
        add.accept("close", "Sneak and use an Aether Wrench on it twice to close a rift for good. The other end lasts %s more minutes.");
        add.accept("bell", "Ring it for %s seconds in the Tarnish. It takes you back to the rift you came by, wherever you are.");
        add.accept("land", "Four lands");
        add.accept("corrupted", "The whole Tarnish is corrupted by nature. Cleansing lowers it by %s at most, and it comes back slowly. Some parts lie close to %s of %s, where creatures begin to change. Beds explode here.");
        add.accept("rust_flats", "Rust Flats. Every %s to %s minutes a rust storm blows for %s to %s seconds. In the open it slows you and deals %s damage every %s seconds. Find a roof, or wear %s pieces of voidsteel or murksteel.");
        add.accept("weeping_spires", "Weeping Spires. Crystals fall from above and deal %s damage. Dust falls %s second before, so step aside. A roof within %s blocks above you keeps them off. Rising air can carry you up between the pillars; sneak to stay down.");
        add.accept("drowned_works", "Drowned Works. The sludge slows you and deals %s damage every %s seconds, unless you wear murksteel boots. Hold jump to climb out. Pumps get nothing from it.");
        add.accept("quiet_wood", "Quiet Wood. Hardly a sound is heard, and lamps brighter than %s cannot be placed. Creatures notice you only from %s%% of the usual distance, unless you run.");
        add.accept("lantern", "Within %s blocks of it there are no storms and no falling crystals, and lamps of any kind can be placed in the Quiet Wood.");
        add.accept("finds", "Worth the trip");
        add.accept("ores", "Murkite, dusksilver, vexalite and hollowite are found only here. Hollowite lies deepest. All of them need a diamond pickaxe or better.");
        add.accept("ichor", "Lies in small pools on the islands of the Drowned Works. The pools do not fill up again.");
        add.accept("nodes", "Most nodes here are Tainted, but all hold %s%% more aether than elsewhere.");
        add.accept("rock", "Tarnstone, and deep tarnstone further down, serve like cobblestone for tools and furnaces. Tarnstone also gives stairs, slabs and walls, on a crafting table or a stonecutter. Rust plates, ash soil and sludge ice are good for building too.");
        add.accept("wood", "The trees of the Quiet Wood give planks, stairs, slabs, doors and trapdoors. An axe strips the logs. The leaves drop saplings, which also grow at home. Lampbacks eat the leaves.");
        add.accept("scrap", "Old pipes that carry nothing any more. They break into iron nuggets, or come whole with Silk Touch.");
        add.accept("ruins", "Those who were here before");
        add.accept("ruins_text", "Rusted Outposts stand in the Rust Flats and the Quiet Wood, and Drowned Foundries in the sludge. Every chest there holds a Homeward Bell. Small houses with a stair that leads down mark the Last Wells. Go well armed.");
        add.accept("compass", "Use it to point it at the nearest Last Well within %s blocks. Then it needs %s seconds to settle.");
    }

    private static void block(BiConsumer<String, String> add, Block block, String name) {
        add.accept(block.getDescriptionId(), name);
    }

    private static void item(BiConsumer<String, String> add, ItemLike item, String name) {
        add.accept(item.asItem().getDescriptionId(), name);
    }

    private static void tooltip(BiConsumer<String, String> add, ItemLike item, String text) {
        add.accept(item.asItem().getDescriptionId() + TOOLTIP, text);
    }

    private static void message(BiConsumer<String, String> add, String key, String text) {
        add.accept("message.aetherworks." + key, text);
    }

    private static void death(BiConsumer<String, String> add, String id, String alone, String fighting) {
        add.accept("death.attack.aetherworks." + id, alone);
        add.accept("death.attack.aetherworks." + id + ".player", fighting);
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        Ingredient voidsteel = in(VOIDSTEEL, Form.INGOT);
        save(out, shaped(RIFT_ANCHOR, 1, " V ", "VHV", "EV ").define('V', voidsteel).define('H', ModItems.HOLLOW_CORE).define('E', Items.ENDER_EYE), ModItems.HOLLOW_CORE);
        // The way back in, for those who are there already.
        shaped(RIFT_ANCHOR, 1, " M ", "MCM", "EM ").define('M', in(MURKITE, Form.PLATE)).define('C', ModItems.AETHER_CORE).define('E', Items.ENDER_EYE)
                .unlockedBy("has_murkite", DataGen.has(Form.PLATE.itemTag(MURKITE))).save(out, Aetherworks.id("rift_anchor_from_murkite"));
        save(out, shaped(HOMEWARD_BELL, 1, " M ", "GBG").define('M', in(MURKITE, Form.INGOT)).define('G', Tags.Items.INGOTS_GOLD).define('B', Items.BELL), MaterialItems.item(MURKITE, Form.INGOT));
        save(out, shaped(RIFT_COMPASS, 1, " X ", "MCM").define('X', in(VEXALITE, Form.CRYSTAL)).define('M', in(MURKITE, Form.INGOT)).define('C', Items.COMPASS), MaterialItems.item(VEXALITE, Form.CRYSTAL));
        save(out, shaped(QUIET_LANTERN, 1, " P ", "SLS", " P ").define('P', in(HALLOWBRASS, Form.PLATE)).define('S', in(AETHER_SALT, Form.DUST)).define('L', Items.LANTERN), MaterialItems.item(HALLOWBRASS, Form.PLATE));

        save(out, shaped(POLISHED_TARNSTONE, 4, "##", "##").define('#', TARNSTONE), TARNSTONE);
        save(out, shaped(TARNSTONE_BRICKS, 4, "##", "##").define('#', POLISHED_TARNSTONE), POLISHED_TARNSTONE);
        shapes(out, TARNSTONE, TARNSTONE_STAIRS, TARNSTONE_SLAB, TARNSTONE_WALL);
        shapes(out, TARNSTONE_BRICKS, TARNSTONE_BRICK_STAIRS, TARNSTONE_BRICK_SLAB, TARNSTONE_BRICK_WALL);
        for (ItemLike of : List.of(POLISHED_TARNSTONE, TARNSTONE_BRICKS)) cut(out, TARNSTONE, of, 1);
        cut(out, POLISHED_TARNSTONE, TARNSTONE_BRICKS, 1);

        Ingredient logs = Ingredient.of(HUSHWOOD_LOG, STRIPPED_HUSHWOOD_LOG);
        net.minecraft.data.recipes.ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, HUSHWOOD_PLANKS, 4).requires(logs)
                .unlockedBy("has_log", DataGen.has(HUSHWOOD_LOG)).save(out, Aetherworks.id("hushwood_planks"));
        save(out, shaped(HUSHWOOD_STAIRS, 4, "#  ", "## ", "###").define('#', HUSHWOOD_PLANKS), HUSHWOOD_PLANKS);
        save(out, shaped(HUSHWOOD_SLAB, 6, "###").define('#', HUSHWOOD_PLANKS), HUSHWOOD_PLANKS);
        save(out, shaped(HUSHWOOD_DOOR, 3, "##", "##", "##").define('#', HUSHWOOD_PLANKS), HUSHWOOD_PLANKS);
        save(out, shaped(HUSHWOOD_TRAPDOOR, 2, "###", "###").define('#', HUSHWOOD_PLANKS), HUSHWOOD_PLANKS);

        Ingredient umbra = shard(Essence.UMBRA);
        out.accept(Aetherworks.id("open_rift"), new RitualRecipe(Ingredient.of(RIFT_ANCHOR), List.of(umbra, umbra, umbra, umbra, voidsteel, voidsteel,
                Ingredient.of(Items.CRYING_OBSIDIAN), Ingredient.of(Items.ENDER_PEARL)), 500, RitualRecipe.Effect.OPEN_RIFT, ItemStack.EMPTY), null);
    }

    private static void shapes(RecipeOutput out, ItemLike of, ItemLike stairs, ItemLike slab, ItemLike wall) {
        save(out, shaped(stairs, 4, "#  ", "## ", "###").define('#', of), of);
        save(out, shaped(slab, 6, "###").define('#', of), of);
        save(out, shaped(wall, 6, "###", "###").define('#', of), of);
        cut(out, of, stairs, 1);
        cut(out, of, slab, 2);
        cut(out, of, wall, 1);
    }

    private static void cut(RecipeOutput out, ItemLike from, ItemLike to, int count) {
        SingleItemRecipeBuilder.stonecutting(Ingredient.of(from), RecipeCategory.BUILDING_BLOCKS, to, count).unlockedBy("has_" + DataGen.name(from), DataGen.has(from))
                .save(out, Aetherworks.id(DataGen.name(to) + "_from_" + DataGen.name(from) + "_stonecutting"));
    }

    // ---- Tags ----

    @Override
    public void tags(TagSink tags) {
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, TARNSTONE.get(), TARNSTONE_STAIRS.get(), TARNSTONE_SLAB.get(), TARNSTONE_WALL.get(), POLISHED_TARNSTONE.get(), TARNSTONE_BRICKS.get(),
                TARNSTONE_BRICK_STAIRS.get(), TARNSTONE_BRICK_SLAB.get(), TARNSTONE_BRICK_WALL.get(), DEEP_TARNSTONE.get(), RUST_PLATE.get(), SLUDGE_ICE.get(), VEXALITE_CLUSTER.get(),
                DEAD_CONDUIT.get(), QUIET_LANTERN.get());
        tags.block(BlockTags.MINEABLE_WITH_SHOVEL, ASH_SOIL.get());
        tags.block(BlockTags.MINEABLE_WITH_HOE, HUSHWOOD_LEAVES.get());
        tags.block(BlockTags.LOGS_THAT_BURN, HUSHWOOD_LOG.get(), STRIPPED_HUSHWOOD_LOG.get());
        tags.item(ItemTags.LOGS_THAT_BURN, HUSHWOOD_LOG, STRIPPED_HUSHWOOD_LOG);
        tags.block(BlockTags.PLANKS, HUSHWOOD_PLANKS.get());
        tags.item(ItemTags.PLANKS, HUSHWOOD_PLANKS);
        tags.block(BlockTags.WOODEN_STAIRS, HUSHWOOD_STAIRS.get());
        tags.item(ItemTags.WOODEN_STAIRS, HUSHWOOD_STAIRS);
        tags.block(BlockTags.WOODEN_SLABS, HUSHWOOD_SLAB.get());
        tags.item(ItemTags.WOODEN_SLABS, HUSHWOOD_SLAB);
        tags.block(BlockTags.WOODEN_DOORS, HUSHWOOD_DOOR.get());
        tags.item(ItemTags.WOODEN_DOORS, HUSHWOOD_DOOR_ITEM);
        tags.block(BlockTags.WOODEN_TRAPDOORS, HUSHWOOD_TRAPDOOR.get());
        tags.item(ItemTags.WOODEN_TRAPDOORS, HUSHWOOD_TRAPDOOR);
        tags.block(BlockTags.LEAVES, HUSHWOOD_LEAVES.get());
        tags.item(ItemTags.LEAVES, HUSHWOOD_LEAVES);
        tags.block(BlockTags.SAPLINGS, HUSHWOOD_SAPLING.get());
        tags.item(ItemTags.SAPLINGS, HUSHWOOD_SAPLING);
        tags.block(BlockTags.STAIRS, TARNSTONE_STAIRS.get(), TARNSTONE_BRICK_STAIRS.get());
        tags.item(ItemTags.STAIRS, TARNSTONE_STAIRS, TARNSTONE_BRICK_STAIRS);
        tags.block(BlockTags.SLABS, TARNSTONE_SLAB.get(), TARNSTONE_BRICK_SLAB.get());
        tags.item(ItemTags.SLABS, TARNSTONE_SLAB, TARNSTONE_BRICK_SLAB);
        tags.block(BlockTags.WALLS, TARNSTONE_WALL.get(), TARNSTONE_BRICK_WALL.get());
        tags.item(ItemTags.WALLS, TARNSTONE_WALL, TARNSTONE_BRICK_WALL);
        // Whoever loses everything there can still make stone tools.
        tags.item(ItemTags.STONE_TOOL_MATERIALS, TARNSTONE, DEEP_TARNSTONE);
        tags.item(ItemTags.STONE_CRAFTING_MATERIALS, TARNSTONE, DEEP_TARNSTONE);
        tags.block(Tags.Blocks.STONES, TARNSTONE.get(), DEEP_TARNSTONE.get());
        tags.item(Tags.Items.STONES, TARNSTONE, DEEP_TARNSTONE);
        tags.block(BlockTags.DIRT, ASH_SOIL.get());

        // Climbable, so that whoever sinks into it can come up again.
        tags.block(BlockTags.CLIMBABLE, TARN_SLUDGE.get());
        tags.block(TarnishKeys.ORE_REPLACEABLES, TARNSTONE.get(), DEEP_TARNSTONE.get(), net.minecraft.world.level.block.Blocks.STONE, net.minecraft.world.level.block.Blocks.DEEPSLATE);
        tags.block(TARNISH_GROUND, TARNSTONE.get(), DEEP_TARNSTONE.get(), RUST_PLATE.get(), ASH_SOIL.get());
        for (var tag : List.of(BlockTags.WITHER_IMMUNE, BlockTags.DRAGON_IMMUNE, BlockTags.FEATURES_CANNOT_REPLACE, Tags.Blocks.RELOCATION_NOT_SUPPORTED)) tags.block(tag, RIFT.get());

        tags.biome(TarnishKeys.IS_TARNISH, TarnishKeys.BIOMES);
    }

    /** FeatureData has no hook for damage type tags, so this feature adds its own provider. */
    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class DamageTags {
        @SubscribeEvent
        static void gather(GatherDataEvent event) {
            event.getGenerator().addProvider(event.includeServer(), new TagsProvider<DamageType>(event.getGenerator().getPackOutput(),
                    Registries.DAMAGE_TYPE, event.getLookupProvider(), Aetherworks.MODID, event.getExistingFileHelper()) {
                @Override
                protected void addTags(HolderLookup.Provider provider) {
                    // Optional, because this lookup does not contain damage types made in the same run.
                    tag(DamageTypeTags.NO_KNOCKBACK).addOptional(TarnishHazards.SLUDGE_DAMAGE.location()).addOptional(TarnishHazards.STORM_DAMAGE.location());
                }

                @Override
                public String getName() {
                    return "Aetherworks Tarnish damage tags";
                }
            });
        }
    }

    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        // Difficulty is already applied by Knob.TARNISH_HAZARDS.
        for (var key : List.of(TarnishHazards.SLUDGE_DAMAGE, TarnishHazards.STORM_DAMAGE, TarnishHazards.CRYSTAL_DAMAGE))
            c.register(key, new DamageType("aetherworks." + key.location().getPath(), DamageScaling.NEVER, 0.1f));
    }

    // ---- Loot ----

    /** Lends vanilla's tables for leaves, doors and slabs. */
    private static final class Tables extends BlockLootSubProvider {
        Tables(HolderLookup.Provider registries) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
        }

        @Override
        protected void generate() {}

        LootTable.Builder slab(Block block) {
            return createSlabItemTable(block);
        }

        LootTable.Builder door(Block block) {
            return createDoorTable(block);
        }

        LootTable.Builder leaves(Block block, Block sapling) {
            return createLeavesDrops(block, sapling, NORMAL_LEAVES_SAPLING_CHANCES);
        }

        LootTable.Builder orElse(Block block, ItemLike item, int count) {
            return createSingleItemTableWithSilkTouch(block, item, ConstantValue.exactly(count));
        }
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        Tables tables = new Tables(loot.registries());
        for (var block : TarnishContent.building()) {
            if (block.get() instanceof net.minecraft.world.level.block.SlabBlock slab) loot.add(slab, tables.slab(slab));
            else if (block == HUSHWOOD_DOOR) loot.add(block.get(), tables.door(block.get()));
            else loot.dropSelf(block.get());
        }
        for (Block block : List.of(RUST_PLATE.get(), ASH_SOIL.get(), SLUDGE_ICE.get(), HUSHWOOD_SAPLING.get(), QUIET_LANTERN.get())) loot.dropSelf(block);
        loot.add(HUSHWOOD_LEAVES.get(), tables.leaves(HUSHWOOD_LEAVES.get(), HUSHWOOD_SAPLING.get()));
        loot.add(VEXALITE_CLUSTER.get(), tables.orElse(VEXALITE_CLUSTER.get(), MaterialItems.item(VEXALITE, Form.CRYSTAL), 1));
        loot.add(DEAD_CONDUIT.get(), tables.orElse(DEAD_CONDUIT.get(), Items.IRON_NUGGET, 2));
    }

    private static ResourceKey<LootTable> chest(String id) {
        return ResourceKey.create(Registries.LOOT_TABLE, Aetherworks.id("chests/" + id));
    }

    @Override
    public void chestLoot(BiConsumer<ResourceKey<LootTable>, LootTable.Builder> add, HolderLookup.Provider registries) {
        var blueprint = CraftContent.BLUEPRINT.get();
        add.accept(chest("rusted_outpost"), LootTable.lootTable().withPool(always(HOMEWARD_BELL)).withPool(LootPool.lootPool().add(log()))
                .withPool(some(3, 5, loot(MaterialItems.item(STEEL, Form.INGOT), 4, 2, 5), loot(MaterialItems.item(STAINLESS_STEEL, Form.INGOT), 3, 1, 4), loot(MaterialItems.item(INVAR, Form.INGOT), 3, 2, 5),
                        loot(MaterialItems.item(VOIDSTEEL, Form.INGOT), 1, 1, 2), loot(blueprint, 4, 2, 6), loot(Items.IRON_NUGGET, 4, 4, 12), loot(MaterialItems.item(AETHER_SALT, Form.DUST), 2, 1, 3))));
        add.accept(chest("drowned_foundry"), LootTable.lootTable().withPool(always(HOMEWARD_BELL))
                .withPool(some(4, 6, loot(MaterialItems.item(STEEL, Form.INGOT), 4, 3, 8), loot(MaterialItems.item(MURKITE, Form.INGOT), 3, 1, 3), loot(MaterialItems.item(DUSKSILVER, Form.INGOT), 2, 1, 3),
                        loot(ForgeContent.CASING, 2, 1, 2), loot(blueprint, 3, 2, 6), loot(Items.COAL, 4, 4, 12), loot(MaterialItems.item(PYRELITH, Form.CRYSTAL), 2, 1, 3))));
        add.accept(chest("last_well"), LootTable.lootTable().withPool(always(HOMEWARD_BELL)).withPool(LootPool.lootPool().add(log()))
                .withPool(some(4, 7, loot(MaterialItems.item(MURKITE, Form.INGOT), 4, 2, 5), loot(MaterialItems.item(VEXALITE, Form.CRYSTAL), 3, 1, 4), loot(MaterialItems.item(HOLLOWITE, Form.CRYSTAL), 1, 1, 1),
                        loot(ModItems.essenceShard(Essence.UMBRA), 3, 2, 5), loot(Items.GOLDEN_APPLE, 2, 1, 2), loot(Items.ARROW, 3, 8, 24), loot(Items.GOLDEN_CARROT, 3, 3, 8))));
    }

    private static LootPool.Builder always(ItemLike item) {
        return LootPool.lootPool().add(LootItem.lootTableItem(item));
    }

    private static net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder<?> loot(ItemLike item, int weight, int from, int to) {
        return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(UniformGenerator.between(from, to)));
    }

    private static LootPool.Builder some(int from, int to, net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder<?>... entries) {
        var pool = LootPool.lootPool().setRolls(UniformGenerator.between(from, to));
        for (var entry : entries) pool.add(entry);
        return pool;
    }

    /** A few pages by someone who worked here. */
    private static net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder<?> log() {
        List<Filterable<Component>> pages = IntStream.rangeClosed(1, LORE_PAGES).mapToObj(i -> Filterable.passThrough((Component) Component.translatable("book.aetherworks.tarnish_log." + i))).toList();
        return LootItem.lootTableItem(Items.WRITTEN_BOOK).apply(SetComponentsFunction.setComponent(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough("Log of the Works"), "?", 2, pages, true)));
    }

    // ---- Advancements ----

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.display(Steps.step("hollow_engineer"), "other_side", RIFT_ANCHOR, AdvancementType.GOAL)
                .addCriterion("entered", ChangeDimensionTrigger.TriggerInstance.changedDimensionTo(TarnishKeys.LEVEL)).save(save, Steps.id("other_side"));
    }

    // ---- The land ----

    @Override public void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> c) { TarnishLand.configuredFeatures(c); }
    @Override public void placedFeatures(BootstrapContext<PlacedFeature> c) { TarnishLand.placedFeatures(c); }
    @Override public void biomeModifiers(BootstrapContext<BiomeModifier> c) { TarnishLand.biomeModifiers(c); }
    @Override public void biomes(BootstrapContext<Biome> c) { TarnishLand.biomes(c); }
    @Override public void noiseSettings(BootstrapContext<NoiseGeneratorSettings> c) { TarnishLand.noiseSettings(c); }
    @Override public void dimensionTypes(BootstrapContext<DimensionType> c) { TarnishLand.dimensionTypes(c); }
    @Override public void levelStems(BootstrapContext<LevelStem> c) { TarnishLand.levelStems(c); }
    @Override public void templatePools(BootstrapContext<StructureTemplatePool> c) { TarnishLand.templatePools(c); }
    @Override public void structures(BootstrapContext<Structure> c) { TarnishLand.structures(c); }
    @Override public void structureSets(BootstrapContext<StructureSet> c) { TarnishLand.structureSets(c); }
}
