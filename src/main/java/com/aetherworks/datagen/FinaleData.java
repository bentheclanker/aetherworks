package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.FinaleMobContent;
import com.aetherworks.entity.finale.Unfinished;
import com.aetherworks.finale.CoolantValveBlock;
import com.aetherworks.finale.Crucible;
import com.aetherworks.finale.CrucibleGateBlock;
import com.aetherworks.finale.CrucibleKeys;
import com.aetherworks.finale.CrucibleTileBlock;
import com.aetherworks.finale.SpoilsChestBlock;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.neoforged.neoforge.client.model.generators.BlockModelBuilder;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.finale.FinaleContent.*;

/** Data of the Crucible and the Unfinished: the ritual, the dimension, the blocks of the arena, the boss and what it leaves. */
final class FinaleData implements FeatureData {
    /** Unfinished plates in the share of one player. */
    private static final int PLATES = 6;
    private static final int HEIGHT = 128;

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        for (var tile : List.of(CRUCIBLE_TILE, CRUCIBLE_INLAY)) {
            String name = tile.getId().getPath();
            p.getVariantBuilder(tile.get()).forAllStates(s -> {
                String model = s.getValue(CrucibleTileBlock.CRACKED) ? name + "_cracked" : name;
                return ConfiguredModel.builder().modelFile(p.models().cubeAll(model, p.modLoc("block/" + model))).build();
            });
        }
        p.simpleBlock(CRUCIBLE_FRAME.get());
        p.simpleBlock(CRUCIBLE_LIGHT.get());
        p.getVariantBuilder(COOLANT_VALVE.get()).forAllStates(s -> {
            String mode = s.getValue(CoolantValveBlock.MODE).getSerializedName();
            BlockModelBuilder m = model(p, "coolant_valve_" + mode, "coolant_valve_" + mode, "coolant_valve_top_" + mode);
            full(m, 2, 0, 2, 14, 16, 14);
            return ConfiguredModel.builder().modelFile(m).build();
        });
        p.getVariantBuilder(CRUCIBLE_GATE.get()).forAllStates(s -> {
            String name = "crucible_gate_" + (s.getValue(CrucibleGateBlock.OPEN) ? "open" : "shut");
            BlockModelBuilder m = model(p, name, name, name);
            full(m, 1, 0, 1, 15, 16, 15);
            return ConfiguredModel.builder().modelFile(m).build();
        });
        ModelFile shut = chest(p, false), open = chest(p, true);
        p.horizontalBlock(SPOILS_CHEST.get(), s -> s.getValue(SpoilsChestBlock.OPEN) ? open : shut);
        p.horizontalBlock(UNFINISHED_TROPHY.get(), trophy(p));
        p.simpleBlockItem(UNFINISHED_TROPHY.get(), trophy(p));
    }

    private static BlockModelBuilder model(BlockStateProvider p, String name, String side, String top) {
        return p.models().withExistingParent(name, p.mcLoc("block/block")).texture("side", p.modLoc("block/" + side)).texture("top", p.modLoc("block/" + top)).texture("particle", "#side");
    }

    /** One box whose faces each show a whole picture. */
    private static void full(BlockModelBuilder m, float x, float y, float z, float toX, float toY, float toZ) {
        m.element().from(x, y, z).to(toX, toY, toZ).allFaces((d, f) -> f.uvs(0, 0, 16, 16).texture(d.getAxis() == Direction.Axis.Y ? "#top" : "#side")).end();
    }

    private static BlockModelBuilder chest(BlockStateProvider p, boolean open) {
        BlockModelBuilder m = model(p, open ? "spoils_chest_open" : "spoils_chest", "spoils_chest_side", "spoils_chest_side").texture("front", p.modLoc("block/spoils_chest_front")).texture("inside", p.modLoc("block/spoils_chest_inside"));
        m.element().from(1, 0, 1).to(15, open ? 8 : 12, 15).allFaces((d, f) -> {
            if (d.getAxis() == Direction.Axis.Y) f.uvs(1, 1, 15, 15).texture(open && d == Direction.UP ? "#inside" : "#side");
            else f.uvs(1, open ? 8 : 4, 15, 16).texture(d == Direction.NORTH && !open ? "#front" : "#side");
        }).end();
        // The lid stands up behind it.
        if (open) box(m, "side", 1, 8, 12, 15, 16, 15);
        return m;
    }

    /** A likeness of the boss that looks north. */
    private static BlockModelBuilder trophy(BlockStateProvider p) {
        BlockModelBuilder m = p.models().withExistingParent("unfinished_trophy", p.mcLoc("block/block")).texture("particle", p.modLoc("block/unfinished_trophy_plate"));
        for (String part : List.of("plate", "bronze", "core")) m.texture(part, p.modLoc("block/unfinished_trophy_" + part));
        box(m, "bronze", 2, 0, 2, 14, 2, 14);
        box(m, "plate", 3, 2, 3, 13, 3, 13);
        // A post, then the body round its core.
        box(m, "bronze", 7, 3, 7, 9, 5, 9);
        box(m, "bronze", 5, 5, 7, 11, 10, 9.5f);
        m.element().from(6, 6, 6.4f).to(10, 9.6f, 7).allFaces((d, f) -> f.uvs(2, 2, 14, 14).texture("#core").emissivity(13, 0)).end();
        box(m, "bronze", 7.7f, 5.5f, 6, 8.3f, 10, 6.4f);
        box(m, "bronze", 6.5f, 7.8f, 6, 9.5f, 8.4f, 6.4f);
        box(m, "plate", 6, 4.4f, 6.2f, 10, 5.8f, 7);
        // Seen from the front, the finished shoulder is on the left.
        box(m, "plate", 10.4f, 7.5f, 6, 14, 11, 10);
        box(m, "plate", 10.8f, 5.6f, 6.4f, 13.2f, 7.5f, 9);
        box(m, "bronze", 3, 8.6f, 7, 5, 9.4f, 9);
        box(m, "plate", 3.6f, 9.4f, 7, 5, 10.4f, 9);
        // Half a face, and the works behind the other half.
        box(m, "plate", 8, 10.6f, 6.6f, 9.8f, 14, 9);
        box(m, "bronze", 6.6f, 10.6f, 7.2f, 8, 13.4f, 8.6f);
        // What there is of the halo.
        box(m, "plate", 8.4f, 15, 9.4f, 11.4f, 16, 10);
        box(m, "plate", 11.2f, 13.6f, 9.4f, 12.6f, 15.2f, 10);
        box(m, "plate", 12.2f, 11.6f, 9.4f, 13.2f, 13.6f, 10);
        box(m, "bronze", 3.8f, 13, 9.4f, 4.6f, 14.6f, 10);
        box(m, "bronze", 3, 10.6f, 9.4f, 3.8f, 13, 10);
        return m;
    }

    private static void box(BlockModelBuilder m, String texture, float x, float y, float z, float toX, float toY, float toZ) {
        m.element().from(x, y, z).to(toX, toY, toZ).allFaces((d, f) -> f.texture("#" + texture)).end();
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(CRUCIBLE_KEY.get());
        p.spawnEggItem(FinaleMobContent.UNFINISHED_EGG.get());
    }

    // ---- Texts ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        String[][] names = {
                {"entity.aetherworks.unfinished", "The Unfinished"}, {"entity.aetherworks.godhand", "Godhand"}, {"entity.aetherworks.falling_plate", "Falling Plate"},
                {"item.aetherworks.unfinished_spawn_egg", "Unfinished Spawn Egg"},
                {"item.aetherworks.crucible_key", "Crucible Key"}, {"item.aetherworks.crucible_key.tooltip", "For the ritual that leads to the Unfinished. It comes back if nobody goes"},
                {"block.aetherworks.crucible_tile", "Crucible Tile"}, {"block.aetherworks.crucible_inlay", "Crucible Inlay"}, {"block.aetherworks.crucible_frame", "Crucible Frame"},
                {"block.aetherworks.crucible_light", "Crucible Light"}, {"block.aetherworks.coolant_valve", "Coolant Valve"}, {"block.aetherworks.crucible_gate", "Crucible Gate"},
                {"block.aetherworks.spoils_chest", "Spoils Chest"}, {"block.aetherworks.unfinished_trophy", "Unfinished Trophy"},
                {"biome.aetherworks.crucible", "The Crucible"}, {"dimension.aetherworks.crucible", "The Crucible"},
                {"ritual.aetherworks.ascend", "Ascend"},
                {"death.attack.aetherworks.crucible_fall", "%1$s fell out of the Crucible"}, {"death.attack.aetherworks.crucible_fall.player", "%1$s was driven out of the Crucible by %2$s"},
                {"death.attack.aetherworks.unfinished", "%1$s was crushed by %2$s"}, {"death.attack.aetherworks.unfinished.player", "%1$s was crushed while fighting %2$s"},
                {"gui.aetherworks.crucible.title", "The Crucible is open"},
                {"gui.aetherworks.crucible.text", "The Unfinished waits on the other side. Will you go and fight it? If you die there, you cannot return to this fight. %s seconds left."},
                {"gui.aetherworks.crucible.go", "Go"}, {"gui.aetherworks.crucible.stay", "Stay"}};
        for (String[] name : names) add.accept(name[0], name[1]);

        String[][] messages = {
                {"crucible_opens", "The way is being built. Stay by the altar"},
                {"crucible_too_far", "You are too far from the altar"},
                {"crucible_enter", "It is putting itself together"},
                {"crucible_nobody", "Nobody went. The Crucible Key returns to the altar"},
                {"crucible_called_off", "The fight is over without an end. The Crucible Key returns to the altar"},
                {"crucible_won", "The Unfinished has fallen. A chest waits for each of you, and the gate at the edge leads back"},
                {"crucible_asking", "The way is already open"},
                {"crucible_no_reactor", "It needs an Aether Reactor within %s blocks that has run at 100%% or more for the last %s seconds"},
                {"crucible_no_energy", "The reactor must hold %s AE"},
                {"crucible_nobody_near", "Somebody must stand within %s blocks of the altar"},
                {"crucible_gate", "The gate is shut. Sneak and use it to give up. You get no share then"},
                {"crucible_solid", "Nothing can be built or broken here"},
                {"crucible_given", "What you left in the Crucible has come back to you"},
                {"spoils_other", "This chest belongs to somebody else"},
                {"unfinished_open", "Its plates are open for %s seconds. Strike now"},
                {"unfinished_other_hand", "One hand hangs limp. Now the other"},
                {"unfinished_essence", "It takes up %s. %s hurts it more"},
                {"unfinished_fed", "%s only feeds it"},
                {"unfinished_heat", "It overheats. Open all four valves at the edge within %s seconds"},
                {"unfinished_cooled", "It is cooled down and helpless for %s seconds"},
                {"unfinished_last", "It is coming apart. Watch the floor"},
                {"unfinished_too_far", "The Unfinished feels nothing from more than %s blocks away"},
                {"unfinished_closed", "Its plates are shut. Strike the hands until both hang limp"},
                {"valve_turns", "Keep holding: %s%%"},
                {"valve_open", "A valve is open. %s left"}};
        for (String[] message : messages) add.accept("message.aetherworks." + message[0], message[1]);

        Steps.advancement(add, "unfinished", "Finished", "Defeat the Unfinished in the Crucible");

        add.accept("jei.aetherworks.crucible_key", "Lay it on a ritual altar near an Aether Reactor (at most %s blocks away) for the ritual Ascend, which leads to the Unfinished. The key is used up only if somebody goes.");
        add.accept("jei.aetherworks.unfinished_plate", "Left by the Unfinished: some for everyone who fought it.");
        add.accept("jei.aetherworks.godspark", "Left by the Unfinished: one for everyone who fought it.");
        add.accept("jei.aetherworks.unfinished_trophy", "Left by the Unfinished: one for everyone who fought it.");
        guide(add);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("guide.aetherworks.ritual_effect.ascend", "Opens the way to the Crucible, where the Unfinished waits.");
        String[][] texts = {
                {"title", "The Unfinished"},
                {"intro", "The Hollow Engineer was ordered to build a god. The work was never completed, but it still waits in the Crucible, a place outside the world. This is the last and hardest fight."},
                {"way", "The way there"},
                {"key", "Lies on the altar in the ritual Ascend."},
                {"ritual", "Build the altar within %s blocks of an Aether Reactor. The reactor must have run at 100%% or more for the last %s seconds and must hold %s AE, which the ritual takes."},
                {"question", "Everyone within %s blocks of the altar is asked whether they want to go, and has %s seconds to say yes. The key is used up only if somebody goes. If nobody does, it comes back to the altar."},
                {"rules", "Nothing can be built or broken in the Crucible. Whoever falls off takes %s damage and is set back on the edge. The gate at the edge leads home: sneak and use it to give up, but then you get no share."},
                {"death_kept", "If you die there, you wake up at your own bed, and everything you carried comes back to you. You cannot return to the same fight, but if the others win, your share is sent to you."},
                {"death_lost", "If you die there, you wake up at your own bed. In this world, what you carried stays where you fell until the fight is over, and is then sent to the altar. You cannot return to the same fight, but if the others win, your share is sent to you."},
                {"leaving", "A fight ends when nobody has been there for %s seconds. Everybody and everything loose returns to the altar, and the key is lost. After a restart of the server the fight waits %s minutes, and if nobody comes back, the key returns too."},
                {"fight", "The fight"},
                {"boss", "It has %s health when one player fights it, and more for each further player. It hangs in the middle and never leaves its place. Harm from more than %s blocks away does nothing to it. No place is safe: plates fall on everyone, wherever they stand."},
                {"attacks", "Everything it does is announced. A thin line shows where the beam starts and a glow which way it turns: %s damage. Jump over it or stand behind a pillar. Close to the boss it passes slowly: jump towards it as it comes, or run ahead of it. Rings on the floor show where plates come down: %s damage. A ring of light that runs outwards does %s damage. Jump over it. A shield stops one blow and then fails for a while, but plates and the boil-over go through it."},
                {"phase_1", "First it is shut. Its two godhands have %s health each. They hang over somebody for a moment and then strike: %s damage. When both hang limp, its plates open for %s seconds. Only then can you hurt it."},
                {"phase_2", "Below %s%% of its health it takes up an essence, and another one every %s seconds. The colour of its rings shows which. A blow counts as an essence if you hold a shard of it in either hand. The same essence heals it. The opposite one does %s times the damage: ember and tide, terra and gale, lumen and umbra. Without a shard, weapons work as usual."},
                {"phase_3", "Below %s%% it overheats. Hold each of the four valves at the edge for %s seconds to open it. If all are open within %s seconds, it is helpless for %s seconds. If not, it boils over: %s damage to everyone, wherever they are."},
                {"phase_4", "At %s%%, and once it no longer overheats, it comes apart. It is faster and burns with two beams, and its godhands crumble when they go limp. Parts of the floor crack, fall %s seconds later and return after %s seconds. The middle and the edge always stay."},
                {"share", "When it falls, a chest appears for everyone who is still there. Only the owner can open it. If you leave without opening yours, it is sent after you. It holds unfinished plates for ascendant gear and one godspark."},
                {"godspark", "One in every share. It is needed for axiomite."},
                {"trophy", "A likeness of the boss, for your wall of deeds."},
                {"again", "With a new key you can fight it again."}};
        for (String[] text : texts) add.accept("guide.aetherworks.finale." + text[0], text[1]);
    }

    // ---- Rules ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        save(out, shaped(CRUCIBLE_KEY, 1, " Q ", "MHM", "W B").define('Q', in(AetherMaterial.QUINTESSENCE, Form.MOTE)).define('M', in(AetherMaterial.MIRRORSTEEL, Form.PLATE)).define('H', ModItems.HOLLOW_CORE)
                .define('W', TarnishMobContent.WELLBONE).define('B', ModFluids.of(AetherMaterial.BLACKFIRE).bucket()), TarnishMobContent.WELLBONE);
        Ingredient ascendium = in(AetherMaterial.ASCENDIUM, Form.PLATE), eclipsite = in(AetherMaterial.ECLIPSITE, Form.CRYSTAL), murksteel = in(AetherMaterial.MURKSTEEL, Form.PLATE);
        out.accept(Aetherworks.id("ascend"), new RitualRecipe(Ingredient.of(CRUCIBLE_KEY), List.of(ascendium, eclipsite, ascendium, murksteel, ascendium, eclipsite, ascendium, murksteel), 700,
                RitualRecipe.Effect.ASCEND, ItemStack.EMPTY), null);
    }

    @Override
    public void tags(TagSink tags) {
        EntityType<?>[] all = {FinaleMobContent.UNFINISHED.get(), FinaleMobContent.UNFINISHED_HAND.get()};
        tags.entity(EntityTypeTags.CAN_BREATHE_UNDER_WATER, all);
        tags.entity(Tags.EntityTypes.BOSSES, FinaleMobContent.UNFINISHED.get());
        tags.entity(Tags.EntityTypes.CAPTURING_NOT_SUPPORTED, all);
        tags.entity(Tags.EntityTypes.TELEPORTING_NOT_SUPPORTED, all);
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, UNFINISHED_TROPHY.get());
        Block[] arena = {CRUCIBLE_TILE.get(), CRUCIBLE_INLAY.get(), CRUCIBLE_FRAME.get(), CRUCIBLE_LIGHT.get(), COOLANT_VALVE.get(), CRUCIBLE_GATE.get(), SPOILS_CHEST.get()};
        tags.block(BlockTags.DRAGON_IMMUNE, arena);
        tags.block(BlockTags.WITHER_IMMUNE, arena);
        tags.block(Tags.Blocks.RELOCATION_NOT_SUPPORTED, arena);
        tags.damageType(DamageTypeTags.NO_KNOCKBACK, List.of(Crucible.FALL));
        tags.damageType(DamageTypeTags.BYPASSES_ARMOR, List.of(Crucible.FALL));
        tags.damageType(DamageTypeTags.BYPASSES_SHIELD, List.of(Unfinished.CRUSH));
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(UNFINISHED_TROPHY.get());
    }

    @Override
    public void entityLoot(BiConsumer<EntityType<?>, LootTable.Builder> add, HolderLookup.Provider registries) {
        // The share of one player.
        add.accept(FinaleMobContent.UNFINISHED.get(), LootTable.lootTable().withPool(exactly(PartItems.UNFINISHED_PLATE, PLATES)).withPool(exactly(PartItems.GODSPARK, 1)).withPool(exactly(UNFINISHED_TROPHY, 1)));
        add.accept(FinaleMobContent.UNFINISHED_HAND.get(), LootTable.lootTable());
    }

    private static LootPool.Builder exactly(ItemLike item, int count) {
        return LootPool.lootPool().add(LootItem.lootTableItem(item).apply(SetItemCountFunction.setCount(ConstantValue.exactly(count))));
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.display(Steps.step("ascendium"), "unfinished", UNFINISHED_TROPHY, AdvancementType.CHALLENGE).rewards(AdvancementRewards.Builder.experience(200))
                .addCriterion("killed", Steps.killed(FinaleMobContent.UNFINISHED.get())).save(save, Steps.id("unfinished"));
    }

    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        c.register(Crucible.FALL, new DamageType("aetherworks." + Crucible.FALL.location().getPath(), DamageScaling.NEVER, 0.1f));
        c.register(Unfinished.CRUSH, new DamageType("aetherworks." + Unfinished.CRUSH.location().getPath(), 0.1f));
    }

    // ---- The dimension ----

    @Override
    public void dimensionTypes(BootstrapContext<DimensionType> c) {
        // Beds do not work there, and nobody can set their spawn. Some light everywhere, so that nobody fights in the dark.
        c.register(CrucibleKeys.TYPE, new DimensionType(OptionalLong.of(18_000), false, false, false, false, 1, false, false, 0, HEIGHT, HEIGHT, BlockTags.INFINIBURN_OVERWORLD,
                CrucibleKeys.CRUCIBLE, 0.35f, new DimensionType.MonsterSettings(false, false, ConstantInt.of(0), 0)));
    }

    @Override
    public void biomes(BootstrapContext<Biome> c) {
        var effects = new BiomeSpecialEffects.Builder().fogColor(0x0B1416).skyColor(0x0B1416).waterColor(0x2BC4B4).waterFogColor(0x0E3D3E);
        c.register(CrucibleKeys.BIOME, new Biome.BiomeBuilder().hasPrecipitation(false).temperature(0.5f).downfall(0).specialEffects(effects.build()).mobSpawnSettings(MobSpawnSettings.EMPTY)
                .generationSettings(BiomeGenerationSettings.EMPTY).build());
    }

    @Override
    public void levelStems(BootstrapContext<LevelStem> c) {
        // Without layers and without structures there is nothing but air.
        var settings = new FlatLevelGeneratorSettings(Optional.of(HolderSet.direct()), c.lookup(Registries.BIOME).getOrThrow(CrucibleKeys.BIOME), List.of());
        c.register(CrucibleKeys.STEM, new LevelStem(c.lookup(Registries.DIMENSION_TYPE).getOrThrow(CrucibleKeys.TYPE), new FlatLevelSource(settings)));
    }
}
