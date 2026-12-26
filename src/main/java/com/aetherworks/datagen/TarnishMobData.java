package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.tarnish.Rustling;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.entity.tarnish.TarnishSounds;
import com.aetherworks.entity.tarnish.WellSealBlock;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.entity.tarnish.TarnishMobContent.*;

/** The creatures of the Tarnish and the Wellmaw, with their loot, their voices and where they appear. */
final class TarnishMobData implements FeatureData {
    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        p.getVariantBuilder(WELL_SEAL.get()).forAllStates(s -> {
            String name = "well_seal_" + s.getValue(WellSealBlock.STATE).getSerializedName();
            var model = p.models().withExistingParent(name, p.mcLoc("block/block")).texture("top", p.modLoc("block/" + name)).texture("side", p.modLoc("block/well_seal_side")).texture("particle", "#side");
            model.element().from(0, 0, 0).to(16, 6, 16).allFaces((d, f) -> {
                if (d.getAxis() == Direction.Axis.Y) f.uvs(0, 0, 16, 16).texture(d == Direction.UP ? "#top" : "#side");
                else f.uvs(0, 10, 16, 16).texture("#side");
                if (d != Direction.UP) f.cullface(d);
            });
            return ConfiguredModel.builder().modelFile(model).build();
        });
        p.horizontalBlock(WELLMAW_TROPHY.get(), trophy(p));
        p.simpleBlockItem(WELLMAW_TROPHY.get(), trophy(p));
    }

    /** A likeness of the boss that looks north. */
    private static BlockModelBuilder trophy(BlockStateProvider p) {
        BlockModelBuilder m = p.models().withExistingParent("wellmaw_trophy", p.mcLoc("block/block")).texture("particle", p.modLoc("block/wellmaw_trophy_bronze"));
        for (String part : List.of("bronze", "bone", "bark", "whirl")) m.texture(part, p.modLoc("block/wellmaw_trophy_" + part));
        box(m, "bronze", 2, 0, 2, 14, 2, 14);
        box(m, "bronze", 3, 2, 3, 13, 3, 13);
        // Roots, then the body.
        box(m, "bark", 5, 3, 6, 11, 6, 11);
        box(m, "bark", 3, 3, 5, 5, 4.5f, 7);
        box(m, "bark", 11, 3, 5, 13, 4.5f, 7);
        box(m, "bark", 4, 3, 10, 6, 5, 12.5f);
        box(m, "bark", 10, 3, 10, 12, 5, 12.5f);
        box(m, "bark", 6.5f, 3, 4, 9.5f, 4.5f, 6);
        box(m, "bark", 3.5f, 6, 6.5f, 12.5f, 12, 11);
        box(m, "bark", 5, 5, 6.5f, 11, 13.5f, 11);
        m.element().from(5, 6, 6).to(11, 12, 6.5f).face(Direction.NORTH).uvs(2, 2, 14, 14).texture("#whirl").emissivity(12, 0).end();
        // A ring of bone with four teeth.
        box(m, "bone", 5.5f, 12, 4.5f, 10.5f, 13, 7);
        box(m, "bone", 5.5f, 5, 4.5f, 10.5f, 6, 7);
        box(m, "bone", 4, 6.5f, 4.5f, 5, 11.5f, 7);
        box(m, "bone", 11, 6.5f, 4.5f, 12, 11.5f, 7);
        box(m, "bone", 4.6f, 11.1f, 4.8f, 5.9f, 12.4f, 7);
        box(m, "bone", 10.1f, 11.1f, 4.8f, 11.4f, 12.4f, 7);
        box(m, "bone", 4.6f, 5.6f, 4.8f, 5.9f, 6.9f, 7);
        box(m, "bone", 10.1f, 5.6f, 4.8f, 11.4f, 6.9f, 7);
        for (float x : new float[]{6.2f, 9}) {
            box(m, "bone", x, 10.7f, 5, x + 0.8f, 12, 5.8f);
            box(m, "bone", x, 6, 5, x + 0.8f, 7.2f, 5.8f);
        }
        // Horns, seen from the front: the tall one is on the left.
        box(m, "bone", 9.2f, 12.5f, 7.5f, 10.7f, 16, 9);
        box(m, "bone", 5.5f, 12.5f, 7.5f, 6.8f, 14.6f, 8.8f);
        box(m, "bronze", 7.2f, 12.2f, 4, 8.8f, 14, 5.5f);
        box(m, "bronze", 3, 8.2f, 4.2f, 4.4f, 9.8f, 8);
        box(m, "bronze", 11.6f, 8.2f, 4.2f, 13, 9.8f, 8);
        return m;
    }

    private static void box(BlockModelBuilder m, String texture, float x, float y, float z, float toX, float toY, float toZ) {
        m.element().from(x, y, z).to(toX, toY, toZ).allFaces((d, f) -> f.texture("#" + texture)).end();
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(WELLBONE.get());
        p.basicItem(WELL_OFFERING.get());
        for (var egg : List.of(RUSTLING_EGG, SLAGWALKER_EGG, WEEPER_EGG, HUSHLING_EGG, LAMPBACK_EGG, WELLMAW_EGG)) p.spawnEggItem(egg.get());
    }

    // ---- Texts ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        String[][] mobs = {{"rustling", "Rustling"}, {"slagwalker", "Slagwalker"}, {"weeper", "Weeper"}, {"hushling", "Hushling"}, {"lampback", "Lampback"}, {"wellmaw", "The Wellmaw"}};
        for (String[] mob : mobs) {
            add.accept("entity.aetherworks." + mob[0], mob[1]);
            add.accept("item.aetherworks." + mob[0] + "_spawn_egg", mob[1].replace("The ", "") + " Spawn Egg");
        }
        add.accept("entity.aetherworks.well_anchor", "Well Anchor");
        add.accept("entity.aetherworks.tarn_bolt", "Crystal Splinter");
        for (TarnishSounds.Voice voice : TarnishSounds.VOICES) add.accept(subtitle(voice), voice.subtitle());

        add.accept("item.aetherworks.wellbone", "Wellbone");
        add.accept("item.aetherworks.wellbone.tooltip", "The Wellmaw leaves it to everyone who fought it");
        add.accept("item.aetherworks.well_offering", "Well Offering");
        add.accept("item.aetherworks.well_offering.tooltip", "Use it on the seal of a Last Well to wake what sleeps there");
        add.accept("block.aetherworks.well_seal", "Well Seal");
        add.accept("block.aetherworks.wellmaw_trophy", "Wellmaw Trophy");

        message(add, "well_asleep", "Something breathes below. It waits for a Well Offering");
        message(add, "well_awake", "The well is open");
        message(add, "well_spent", "The well is silent. It can be woken again in %s minutes");
        message(add, "well_peaceful", "Nothing wakes in a peaceful world");
        message(add, "well_no_room", "Clear the space around the seal first");
        message(add, "well_guarded", "The Wellmaw holds this place together while it is awake");
        message(add, "well_too_far", "The Wellmaw feels nothing from more than %s blocks away");
        message(add, "well_share", "The well kept your share of the last fight");

        Steps.advancement(add, "wellmaw", "Well Fed", "Defeat the Wellmaw in a Last Well");

        guide(add);
        for (String[] text : new String[][]{
                {"wellbone", "Dropped by the Wellmaw, for everyone who took part in the fight. Use a Well Offering on the seal in a Last Well to call it."},
                {"wellmaw_trophy", "One for everyone who took part in a fight against the Wellmaw."},
                {"rustling_drops", "Dropped by rustlings in the Tarnish."},
                {"slagwalker_drops", "Dropped by slagwalkers in the Tarnish."},
                {"weeper_drops", "Dropped by weepers in the Tarnish."},
                {"hushling_drops", "Dropped by hushlings in the Quiet Wood of the Tarnish."}}) add.accept("jei.aetherworks." + text[0], text[1]);
    }

    private static void message(BiConsumer<String, String> add, String key, String text) {
        add.accept("message.aetherworks." + key, text);
    }

    private static void guide(BiConsumer<String, String> add) {
        String[][] texts = {
                {"title", "The Wellmaw"},
                {"intro", "The Tarnish has creatures of its own. Lamps keep them from appearing near your camp. In the middle of every Last Well sleeps the worst of them."},
                {"creatures", "Creatures"},
                {"rustling", "Rustlings: beetles of scrap that come in swarms of %s to %s. Each has %s health and hits for %s. They drop iron and murkite nuggets."},
                {"rustling_eats", "In this world they also eat ingots, nuggets and raw metal that lie on the ground."},
                {"slagwalker", "Slagwalkers: slow, with %s health, and they hit for %s. The plate in front lets only %s%% of your damage through. The open furnace in the back takes %s times as much. Embers glow for %s seconds where they walk and set fire to whoever steps on them, but never to blocks."},
                {"weeper", "Weepers: they float over the Weeping Spires with %s health, gather light and shoot %s splinters for %s damage each. Go behind something while they gather. Closer than %s blocks they back away."},
                {"hushling", "Hushlings: in the Quiet Wood they look like stumps. They have %s health and hit for %s. They hear you run within %s blocks and break a block within %s. Walk, or sneak past close ones. After %s seconds of quiet they lose you."},
                {"lampback", "Lampbacks: gentle, with %s health. Hushwood leaves lure and breed them. Each takes %s corruption from its chunk every minute, but only %s in one chunk count."},
                {"well", "The Last Well"},
                {"call", "Use a Well Offering on the seal in the middle of a Last Well. The Rift Compass shows the way to one. While the boss is awake, nobody can change a block in the well, and nothing it does breaks one either."},
                {"boss", "It has %s health when one player fights it, and more for each further player. It cannot leave its place. Harm from more than %s blocks away does nothing to it or its anchors: smoke rises where it hits. The same goes for pets, golems and machines that fight while you stay away."},
                {"phase_1", "First it sends out lines of roots: %s damage. The floor stirs where they will come up. When a ring of roots runs outwards, jump over it: %s damage. It also calls rustlings."},
                {"reach", "No place near it is safe. If you stand where its roots do not come, such as on a pillar, in a pit or down a passage, light gathers in a ring under your feet. Step out of the ring, or roots break out there: %s damage. Walls do not stop them."},
                {"phase_2", "Below %s%% of its health, %s anchors by the walls keep all harm off. Break every one of them. Aether bolts do %s times the damage to them. If one still stands %s seconds after the first broke, the broken ones return, but only once. It now also shoots splinters in circles: %s damage."},
                {"phase_3", "Below %s%% it is hungry. It draws everyone in and then bites: %s damage. Stand behind a pillar, or run against the pull. While this lasts, corruption rises in its chunk, and goes away again when the fight is over."},
                {"share", "Everyone who dealt or took damage gets a share of their own. If you were not there at the end, use the seal to get yours."},
                {"again", "The well can be woken again after %s minutes. If all fighters are gone for %s seconds, the boss goes back to sleep and leaves the offering on the seal. Use the seal to call it again, or sneak and use it to take the offering back."},
                {"trophy", "A likeness of the boss, for your wall of deeds."}};
        for (String[] text : texts) add.accept("guide.aetherworks.wellmaw." + text[0], text[1]);
    }

    private static String subtitle(TarnishSounds.Voice voice) {
        return voice.event().getId().toLanguageKey("subtitles");
    }

    // ---- Rules ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        save(out, shaped(WELL_OFFERING, 1, " H ", "UMU", "UHU").define('U', shard(Essence.UMBRA)).define('H', in(AetherMaterial.HOLLOWITE, Form.CRYSTAL)).define('M', in(AetherMaterial.MURKITE, Form.BLOCK)),
                MaterialItems.item(AetherMaterial.HOLLOWITE, Form.CRYSTAL));
    }

    @Override
    public void tags(TagSink tags) {
        EntityType<?>[] all = {RUSTLING.get(), SLAGWALKER.get(), WEEPER.get(), HUSHLING.get(), WELLMAW.get(), WELL_ANCHOR.get()};
        tags.entity(EntityContent.CORRUPTED, all);
        tags.entity(EntityTypeTags.CAN_BREATHE_UNDER_WATER, all);
        tags.entity(Tags.EntityTypes.BOSSES, WELLMAW.get());
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, WELLMAW_TROPHY.get());
        tags.itemTag(RUSTLING_FOOD, Tags.Items.INGOTS);
        tags.itemTag(RUSTLING_FOOD, Tags.Items.NUGGETS);
        tags.itemTag(RUSTLING_FOOD, Tags.Items.RAW_MATERIALS);
        tags.item(LAMPBACK_FOOD, TarnishContent.HUSHWOOD_LEAVES);
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(WELLMAW_TROPHY.get());
    }

    @Override
    public void entityLoot(BiConsumer<EntityType<?>, LootTable.Builder> add, HolderLookup.Provider registries) {
        add.accept(RUSTLING.get(), LootTable.lootTable().withPool(some(registries, Items.IRON_NUGGET, 0, 2)).withPool(some(registries, MaterialItems.item(AetherMaterial.MURKITE, Form.NUGGET), 0, 1)));
        add.accept(SLAGWALKER.get(), LootTable.lootTable().withPool(some(registries, MaterialItems.item(AetherMaterial.PYRELITH, Form.CRYSTAL), 0, 2))
                .withPool(some(registries, MaterialItems.item(AetherMaterial.STEEL, Form.INGOT), 0, 1)));
        add.accept(WEEPER.get(), LootTable.lootTable().withPool(some(registries, MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), 0, 1)).withPool(some(registries, ModItems.essenceShard(Essence.TIDE), 0, 1)));
        add.accept(HUSHLING.get(), LootTable.lootTable().withPool(some(registries, MaterialItems.item(AetherMaterial.AETHER_SALT, Form.DUST), 0, 2)).withPool(some(registries, ModItems.essenceShard(Essence.UMBRA), 0, 1)));
        add.accept(LAMPBACK.get(), LootTable.lootTable().withPool(some(registries, Items.LEATHER, 0, 2)).withPool(some(registries, Items.GLOWSTONE_DUST, 1, 2)));
        // The share of one player.
        add.accept(WELLMAW.get(), LootTable.lootTable().withPool(exactly(WELLBONE, 4, 6)).withPool(exactly(MaterialItems.item(AetherMaterial.HOLLOWITE, Form.CRYSTAL), 2, 2))
                .withPool(exactly(MaterialItems.item(AetherMaterial.MNEMOSITE, Form.CRYSTAL), 1, 1)).withPool(exactly(WELLMAW_TROPHY, 1, 1)));
        add.accept(WELL_ANCHOR.get(), LootTable.lootTable());
    }

    private static LootPool.Builder exactly(net.minecraft.world.level.ItemLike item, int least, int most) {
        return LootPool.lootPool().add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most))));
    }

    private static LootPool.Builder some(HolderLookup.Provider registries, Item item, int least, int most) {
        return LootPool.lootPool().add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(UniformGenerator.between(least, most)))
                .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, UniformGenerator.between(0, 1))));
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.display(Steps.step("other_side"), "wellmaw", WELLMAW_TROPHY, AdvancementType.CHALLENGE).addCriterion("killed", Steps.killed(WELLMAW.get())).save(save, Steps.id("wellmaw"));
    }

    // ---- Where they live ----

    @Override
    public void biomeModifiers(BootstrapContext<BiomeModifier> c) {
        spawns(c, TarnishKeys.RUST_FLATS, new SpawnerData(RUSTLING.get(), 14, Rustling.SWARM_MIN, Rustling.SWARM_MAX), new SpawnerData(SLAGWALKER.get(), 10, 1, 1));
        spawns(c, TarnishKeys.DROWNED_WORKS, new SpawnerData(SLAGWALKER.get(), 16, 1, 2), new SpawnerData(RUSTLING.get(), 8, Rustling.SWARM_MIN, Rustling.SWARM_MAX));
        spawns(c, TarnishKeys.WEEPING_SPIRES, new SpawnerData(WEEPER.get(), 30, 1, 3));
        spawns(c, TarnishKeys.QUIET_WOOD, new SpawnerData(HUSHLING.get(), 40, 1, 2), new SpawnerData(LAMPBACK.get(), 10, 2, 3));
    }

    private static void spawns(BootstrapContext<BiomeModifier> c, ResourceKey<Biome> biome, SpawnerData... spawns) {
        c.register(ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, Aetherworks.id("creatures_" + biome.location().getPath())),
                new BiomeModifiers.AddSpawnsBiomeModifier(HolderSet.direct(c.lookup(Registries.BIOME).getOrThrow(biome)), List.of(spawns)));
    }

    /** FeatureData has no hook for sounds, so this feature adds its own provider. */
    @EventBusSubscriber(modid = Aetherworks.MODID)
    static final class Sounds {
        @SubscribeEvent
        static void gather(GatherDataEvent event) {
            event.getGenerator().addProvider(event.includeClient(), new SoundDefinitionsProvider(event.getGenerator().getPackOutput(), Aetherworks.MODID, event.getExistingFileHelper()) {
                @Override
                public void registerSounds() {
                    for (TarnishSounds.Voice voice : TarnishSounds.VOICES) {
                        SoundDefinition definition = definition().subtitle(subtitle(voice));
                        for (TarnishSounds.Part part : voice.parts())
                            definition.with(sound(part.sound().get().getLocation(), SoundDefinition.SoundType.EVENT).volume(part.volume()).pitch(part.pitch()));
                        add(voice.event(), definition);
                    }
                }
            });
        }
    }
}
