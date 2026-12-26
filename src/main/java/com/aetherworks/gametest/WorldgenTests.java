package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.MaterialKind;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.worldgen.VeinFeature;
import com.aetherworks.worldgen.VeinFrequency;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.OrePlacements;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class WorldgenTests {
    private static final int SPLIT = 6;

    /** Stone above deepslate, with glass running through it: each rock gets its own ore and nothing else changes. */
    @GameTest(template = "arena_large")
    public static void veinReplacesOnlyRock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 15, 11, 15))
            helper.setBlock(pos, pos.getX() == 8 ? Blocks.GLASS : pos.getY() < SPLIT ? Blocks.DEEPSLATE : Blocks.STONE);

        var vein = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(Aetherworks.id("aetherium_vein"));
        helper.assertTrue(vein != null, "the aetherium vein is missing");
        // Even the largest preset keeps this vein inside the arena.
        boolean placed = vein.place(level, level.getChunkSource().getGenerator(), RandomSource.create(7), helper.absolutePos(new BlockPos(8, SPLIT, 8)));
        helper.assertTrue(placed, "the vein placed nothing");

        Block ore = MaterialItems.block(AetherMaterial.AETHERIUM, Form.ORE), deepOre = MaterialItems.block(AetherMaterial.AETHERIUM, Form.DEEPSLATE_ORE);
        int ores = 0, deepOres = 0;
        for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 15, 11, 15)) {
            Block block = helper.getBlockState(pos).getBlock();
            if (block == ore) ores++;
            if (block == deepOre) deepOres++;
            boolean deep = pos.getY() < SPLIT;
            helper.assertTrue(pos.getX() == 8 ? block == Blocks.GLASS : deep ? block == Blocks.DEEPSLATE || block == deepOre : block == Blocks.STONE || block == ore,
                    block + " should not be at " + pos);
        }
        helper.assertTrue(ores > 3 && deepOres > 3, "expected both ores but found " + ores + " and " + deepOres);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void veinDoesNothingInAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var vein = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE).get(Aetherworks.id("aetherium_vein"));
        helper.assertFalse(vein.place(level, level.getChunkSource().getGenerator(), RandomSource.create(7),
                helper.absolutePos(new BlockPos(4, 1, 4)).atY(level.getMaxBuildHeight() - 2)), "ore was placed in the air");
        helper.succeed();
    }

    /** Whatever the settings, a vein stays inside the area a feature may write to, and rates average out. */
    @GameTest(template = "arena")
    public static void veinSettingsStayInBounds(GameTestHelper helper) {
        helper.assertTrue(VeinFeature.radius(14, 10) == VeinFeature.MAX_RADIUS, "a vein can grow too large");
        helper.assertTrue(VeinFeature.radius(1, 0.1) == 1, "a vein can vanish");
        helper.assertTrue(VeinFeature.radius(5, 1.2) > 5 && VeinFeature.radius(5, 0.85) < 5, "vein size has no effect");
        RandomSource random = RandomSource.create(11);
        int total = 0;
        for (int i = 0; i < 10_000; i++) total += VeinFrequency.roll(random, 1.25);
        helper.assertTrue(Math.abs(total - 12_500) < 400, "10,000 rolls of 1.25 gave " + total);
        helper.assertTrue(VeinFrequency.roll(random, 0) == 0, "a zero rate still places veins");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void biomesUseVeinsInsteadOfVanillaOres(GameTestHelper helper) {
        // The later ores belong to certain biomes only.
        for (AetherMaterial m : AetherMaterial.ores().filter(m -> m != AetherMaterial.IRON && m.isFirstVersion()).toList())
            helper.assertTrue(generates(helper, Biomes.PLAINS, vein(m.id + "_vein")), "plains have no " + m.id);
        for (String place : List.of("shallow", "deep", "mountain"))
            helper.assertTrue(generates(helper, Biomes.PLAINS, vein("iron_vein_" + place)), "plains have no " + place + " iron");
        for (var old : List.of(OrePlacements.ORE_IRON_UPPER, OrePlacements.ORE_IRON_MIDDLE, OrePlacements.ORE_IRON_SMALL,
                OrePlacements.ORE_COPPER, OrePlacements.ORE_GOLD, OrePlacements.ORE_GOLD_LOWER))
            helper.assertFalse(generates(helper, Biomes.PLAINS, old), old.location() + " still generates");
        helper.assertFalse(generates(helper, Biomes.DRIPSTONE_CAVES, OrePlacements.ORE_COPPER_LARGE), "large copper still generates");
        helper.assertTrue(generates(helper, Biomes.BADLANDS, OrePlacements.ORE_GOLD_EXTRA), "badlands lost their extra gold");
        helper.assertFalse(generates(helper, Biomes.NETHER_WASTES, vein("tin_vein")), "tin generates in the Nether");
        helper.assertTrue(generates(helper, Biomes.PLAINS, OrePlacements.ORE_DIAMOND), "diamonds were removed");
        helper.succeed();
    }

    /** The biomes of each regional vein, and one where it must not be. Written out separately from the data generator. */
    @GameTest(template = "arena")
    public static void regionalVeins(GameTestHelper helper) {
        Map<String, List<ResourceKey<Biome>>> places = new HashMap<>(Map.of(
                "aluminum_vein", List.of(Biomes.JUNGLE, Biomes.SAVANNA, Biomes.BADLANDS, Biomes.SWAMP),
                "titanium_vein", List.of(Biomes.OCEAN, Biomes.BEACH, Biomes.RIVER),
                "tungsten_vein", List.of(Biomes.JAGGED_PEAKS, Biomes.WINDSWEPT_HILLS),
                "sulfur_vein", List.of(Biomes.BADLANDS, Biomes.DESERT),
                "sulfur_vein_nether", List.of(Biomes.NETHER_WASTES, Biomes.BASALT_DELTAS),
                "salt_vein", List.of(Biomes.OCEAN, Biomes.BADLANDS, Biomes.DESERT),
                "fluorite_vein", List.of(Biomes.FOREST, Biomes.TAIGA),
                "pyrelith_vein", List.of(Biomes.NETHER_WASTES, Biomes.CRIMSON_FOREST),
                "tideglass_vein", List.of(Biomes.WARM_OCEAN, Biomes.RIVER, Biomes.SWAMP),
                "zephyrite_vein", List.of(Biomes.JAGGED_PEAKS, Biomes.MEADOW)));
        places.put("monazite_vein", List.of(Biomes.FOREST, Biomes.DARK_FOREST, Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS));
        places.put("nullite_vein", List.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS));
        places.put("iridium_vein", List.of(Biomes.END_HIGHLANDS, Biomes.END_MIDLANDS));
        places.put("empyrium_vein", List.of(Biomes.END_HIGHLANDS));
        places.forEach((id, biomes) -> {
            for (var biome : biomes) helper.assertTrue(generates(helper, biome, vein(id)), biome.location() + " has no " + id);
            for (var biome : List.of(Biomes.PLAINS, Biomes.THE_END, Biomes.THE_VOID)) if (!biomes.contains(biome)) helper.assertFalse(generates(helper, biome, vein(id)), biome.location() + " has " + id);
        });
        helper.assertFalse(generates(helper, Biomes.DESERT, vein("sulfur_vein_nether")), "nether sulphur is in the desert");
        helper.assertFalse(generates(helper, Biomes.DESERT, vein("monazite_vein")), "monazite is in the desert");

        for (var biome : List.of(Biomes.END_BARRENS, Biomes.SMALL_END_ISLANDS)) helper.assertFalse(generates(helper, biome, vein("nullite_vein")), "nullite is in the " + biome.location());
        helper.assertFalse(generates(helper, Biomes.END_MIDLANDS, vein("empyrium_vein")), "empyrium is in the midlands");

        // The ores of the Tarnish are in all of its lands and nowhere else.
        List<String> tarnished = List.of("tarnished_murkite_vein", "tarnished_dusksilver_vein", "tarnished_vexalite_vein", "tarnished_hollowite_vein");
        for (String id : tarnished) {
            for (var biome : TarnishKeys.BIOMES) helper.assertTrue(generates(helper, biome, vein(id)), biome.location() + " has no " + id);
            for (var biome : List.of(Biomes.PLAINS, Biomes.NETHER_WASTES, Biomes.THE_END, Biomes.THE_VOID)) helper.assertFalse(generates(helper, biome, vein(id)), biome.location() + " has " + id);
        }

        // Every ore that came after 0.1 is somewhere, and no biome gets too much.
        for (AetherMaterial m : AetherMaterial.values())
            if (m.hasOreBlock() && !m.isFirstVersion()) helper.assertTrue(m.has(Form.TARN_ORE) ? tarnished.contains("tarnished_" + m.id + "_vein") : places.containsKey(m.id + "_vein"), "no vein is tested for " + m);
        var registries = helper.getLevel().registryAccess();
        var features = registries.registryOrThrow(Registries.PLACED_FEATURE);
        registries.registryOrThrow(Registries.BIOME).holders().forEach(biome -> {
            double sum = 0;
            for (String id : places.keySet()) if (biome.value().getGenerationSettings().hasFeature(features.getOrThrow(vein(id)))) sum += perChunk(helper, id);
            // The Tarnish has none of the older ores, so there may be more of its own.
            for (String id : tarnished) if (biome.value().getGenerationSettings().hasFeature(features.getOrThrow(vein(id)))) sum += perChunk(helper, id);
            double most = TarnishKeys.BIOMES.contains(biome.key()) ? 0.65 : 0.4;
            helper.assertTrue(sum <= most + 1e-4, biome.key().location() + " gains " + sum + " veins for each chunk");
        });
        helper.succeed();
    }

    /** The rate is private, so it is read the way a data pack would write it. */
    private static double perChunk(GameTestHelper helper, String id) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(vein(id)).placement().stream()
                .filter(VeinFrequency.class::isInstance).map(m -> VeinFrequency.CODEC.codec().encodeStart(JsonOps.INSTANCE, (VeinFrequency) m).getOrThrow())
                .mapToDouble(json -> json.getAsJsonObject().get("per_chunk").getAsDouble()).sum();
    }

    /** Each new vein in rock of every kind: it turns only its own rock into its own ore. */
    @GameTest(template = "arena_large", timeoutTicks = 200)
    public static void regionalVeinsKeepToTheirRock(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Block[] rocks = {Blocks.STONE, Blocks.DEEPSLATE, Blocks.NETHERRACK, Blocks.BASALT, Blocks.END_STONE, Blocks.DIRT};
        Map<String, List<Block>> hosts = new HashMap<>(Map.of("aluminum_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE), "titanium_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE),
                "tungsten_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE), "sulfur_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE), "sulfur_vein_nether", List.of(Blocks.NETHERRACK),
                "salt_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE), "fluorite_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE), "tideglass_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE),
                "pyrelith_vein", List.of(Blocks.NETHERRACK, Blocks.BASALT), "zephyrite_vein", List.of(Blocks.STONE)));
        hosts.put("monazite_vein", List.of(Blocks.STONE, Blocks.DEEPSLATE));
        for (String id : List.of("nullite_vein", "iridium_vein", "empyrium_vein")) hosts.put(id, List.of(Blocks.END_STONE));
        var veins = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        hosts.forEach((id, allowed) -> {
            Set<Block> replaced = new HashSet<>();
            for (int seed = 0; seed < 4; seed++) {
                for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 15, 11, 15)) helper.setBlock(pos, rocks[(pos.getX() + 2 * pos.getZ()) % rocks.length]);
                veins.getOrThrow(ResourceKey.create(Registries.CONFIGURED_FEATURE, Aetherworks.id(id)))
                        .place(level, level.getChunkSource().getGenerator(), RandomSource.create(seed), helper.absolutePos(new BlockPos(8, 6, 8)));
                for (BlockPos pos : BlockPos.betweenClosed(1, 1, 1, 15, 11, 15)) {
                    Block rock = rocks[(pos.getX() + 2 * pos.getZ()) % rocks.length], now = helper.getBlockState(pos).getBlock();
                    if (now == rock) continue;
                    replaced.add(rock);
                    AetherMaterial material = Stream.of(AetherMaterial.values()).filter(m -> id.startsWith(m.id + "_vein")).findFirst().orElseThrow();
                    Form form = rock == Blocks.STONE ? Form.ORE : rock == Blocks.DEEPSLATE ? Form.DEEPSLATE_ORE : rock == Blocks.END_STONE ? Form.END_ORE : Form.NETHER_ORE;
                    helper.assertTrue(allowed.contains(rock) && now == MaterialItems.block(material, form), id + " turned " + rock + " into " + now);
                }
            }
            helper.assertValueEqual(replaced, Set.copyOf(allowed), "rocks replaced by " + id);
        });
        helper.succeed();
    }

    /** Makes real land of the outer End. Its islands are thin, so a wrong height would leave most veins in the air. */
    @GameTest(template = "arena", batch = "end_ores", timeoutTicks = 400)
    public static void outerEndHoldsItsOres(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        helper.assertTrue(end != null, "there is no End");
        // Somewhere else each time, as the world of the tests may be kept and the veins below stay in it.
        var random = RandomSource.create();
        ChunkPos middle = null;
        // The middle of a large island, not its shore.
        for (int i = 0; i < 20_000 && middle == null; i++) {
            ChunkPos at = new ChunkPos(random.nextIntBetweenInclusive(250, 2500), random.nextIntBetweenInclusive(250, 2500));
            if (ChunkPos.rangeClosed(at, 1).allMatch(c -> end.getUncachedNoiseBiome(QuartPos.fromBlock(c.getMiddleBlockX()), QuartPos.fromBlock(60), QuartPos.fromBlock(c.getMiddleBlockZ())).is(Biomes.END_HIGHLANDS))) middle = at;
        }
        helper.assertTrue(middle != null, "no island of the End has nine chunks of highlands");
        Map<Block, Integer> ores = new HashMap<>();
        for (ChunkPos chunk : ChunkPos.rangeClosed(middle, 5).toList()) {
            LevelChunk made = end.getChunk(chunk.x, chunk.z);
            for (BlockPos pos : BlockPos.betweenClosed(chunk.getMinBlockX(), 0, chunk.getMinBlockZ(), chunk.getMaxBlockX(), 90, chunk.getMaxBlockZ()))
                if (!made.getBlockState(pos).isAir()) ores.merge(made.getBlockState(pos).getBlock(), 1, Integer::sum);
        }
        int stone = ores.getOrDefault(Blocks.END_STONE, 0);
        Map<AetherMaterial, Integer> veins = new HashMap<>();
        for (AetherMaterial m : List.of(AetherMaterial.NULLITE, AetherMaterial.IRIDIUM, AetherMaterial.EMPYRIUM)) {
            var feature = end.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(vein(m.id + "_vein"));
            for (int i = 0; i < 40; i++)
                for (ChunkPos chunk : ChunkPos.rangeClosed(middle, 2).toList())
                    if (feature.placeWithBiomeCheck(end, end.getChunkSource().getGenerator(), random, chunk.getWorldPosition())) veins.merge(m, 1, Integer::sum);
        }
        Aetherworks.LOGGER.info("Outer End around {}: {} end stone, natural ores {}, veins in 1,000 chunks {}", middle, stone,
                ores.entrySet().stream().filter(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).getPath().endsWith("_ore")).toList(), veins);
        helper.assertTrue(stone > 10_000, "only " + stone + " end stone");
        for (AetherMaterial m : List.of(AetherMaterial.NULLITE, AetherMaterial.IRIDIUM, AetherMaterial.EMPYRIUM))
            helper.assertTrue(veins.getOrDefault(m, 0) >= 10, "1,000 chunks hold " + veins.getOrDefault(m, 0) + " veins of " + m);
        helper.assertTrue(ores.keySet().stream().anyMatch(b -> b == MaterialItems.block(AetherMaterial.NULLITE, Form.END_ORE) || b == MaterialItems.block(AetherMaterial.IRIDIUM, Form.END_ORE)
                || b == MaterialItems.block(AetherMaterial.EMPYRIUM, Form.END_ORE)), "new land of the End has no ores");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void oreDropsAndToolLevels(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        var silkTouch = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        MaterialItems.forEachItem((m, form) -> {
            if (!form.block) return;
            Block block = MaterialItems.block(m, form);
            Item raw = form == Form.BLOCK ? block.asItem() : MaterialItems.item(m, m.oreDrop());
            ItemStack pick = new ItemStack(Items.NETHERITE_PICKAXE);
            assertDrops(helper, Block.getDrops(block.defaultBlockState(), level, pos, null, null, pick), raw);
            pick.enchant(silkTouch, 1);
            assertDrops(helper, Block.getDrops(block.defaultBlockState(), level, pos, null, null, pick), block.asItem());
        });
        var aetherium = MaterialItems.block(AetherMaterial.AETHERIUM, Form.DEEPSLATE_ORE).defaultBlockState();
        helper.assertFalse(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(aetherium), "a stone pickaxe mines aetherium");
        helper.assertTrue(new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(aetherium), "an iron pickaxe cannot mine aetherium");
        var tin = MaterialItems.block(AetherMaterial.TIN, Form.ORE).defaultBlockState();
        helper.assertFalse(new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(tin), "a wooden pickaxe mines tin");
        helper.assertTrue(new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(tin), "a stone pickaxe cannot mine tin");
        helper.assertTrue(MaterialItems.block(AetherMaterial.BRONZE, Form.BLOCK).defaultBlockState().is(BlockTags.BEACON_BASE_BLOCKS), "bronze blocks cannot power beacons");
        helper.succeed();
    }

    /** Nine of one make one of the other, and back, if both exist. */
    private static void assertPacks(GameTestHelper helper, AetherMaterial m, Form small, Form big) {
        if (!m.has(small) || !m.has(big)) return;
        Item one = MaterialItems.item(m, small), nine = MaterialItems.item(m, big);
        assertResult(helper, RecipeType.CRAFTING, filled(one, 9), nine, 1);
        assertResult(helper, RecipeType.CRAFTING, filled(nine, 1), one, 9);
    }

    @GameTest(template = "arena")
    public static void metalsSmeltAndPack(GameTestHelper helper) {
        for (AetherMaterial m : AetherMaterial.values()) {
            if (m.kind == MaterialKind.CRYSTAL) assertPacks(helper, m, Form.CRYSTAL, Form.BLOCK);
            if (m.kind == MaterialKind.MINERAL) assertPacks(helper, m, Form.DUST, Form.BLOCK);
            if (!m.kind.isMetal()) continue;
            Item ingot = MaterialItems.item(m, Form.INGOT);
            for (Form form : Form.values()) {
                if (!m.has(form) || !form.isOreBlock() && !List.of(Form.RAW, Form.CRUSHED, Form.DUST).contains(form)) continue;
                if (!m.furnaceSmelts()) continue; // MaterialTests.hotMetalsNeedMachines
                var input = new SingleRecipeInput(new ItemStack(MaterialItems.item(m, form)));
                assertResult(helper, RecipeType.SMELTING, input, ingot, 1);
                assertResult(helper, RecipeType.BLASTING, input, ingot, 1);
            }
            // Every metal of 0.1 has all these sizes. Later ones may lack a nugget or a block.
            helper.assertTrue(!m.isFirstVersion() || m.has(Form.NUGGET) && m.has(Form.BLOCK), m + " lost a size");
            assertPacks(helper, m, Form.NUGGET, Form.INGOT);
            assertPacks(helper, m, Form.INGOT, Form.BLOCK);
        }
        ItemStack copper = new ItemStack(Items.RAW_COPPER), tin = new ItemStack(MaterialItems.item(AetherMaterial.TIN, Form.RAW));
        assertResult(helper, RecipeType.CRAFTING, CraftingInput.of(2, 2, List.of(copper, copper, copper, tin)), MaterialItems.item(AetherMaterial.BRONZE, Form.DUST), 2);
        helper.assertTrue(helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING,
                CraftingInput.of(2, 2, List.of(copper, copper, tin, tin)), helper.getLevel()).isEmpty(), "bronze can be mixed in the wrong ratio");
        helper.succeed();
    }

    /** Hand crafting and furnaces may reshape forged metals, but never make them from something else. */
    @GameTest(template = "arena")
    public static void forgedMetalsCannotBeCraftedOrSmelted(GameTestHelper helper) {
        for (AetherMaterial m : List.of(AetherMaterial.STEEL, AetherMaterial.VOIDSTEEL)) {
            Set<Item> family = new HashSet<>();
            for (Form form : m.forms) family.add(MaterialItems.item(m, form));
            for (RecipeType<?> type : List.of(RecipeType.CRAFTING, RecipeType.SMELTING, RecipeType.BLASTING))
                checkFamily(helper, type, family);
        }
        helper.succeed();
    }

    /** With gating on, vanilla diamond recipes stop working and the new ones work. With it off, vanilla is untouched. */
    @GameTest(template = "arena")
    public static void diamondGearNeedsAetherium(GameTestHelper helper) {
        ItemStack d = new ItemStack(Items.DIAMOND), s = new ItemStack(Items.STICK), o = new ItemStack(Items.OBSIDIAN), b = new ItemStack(Items.BOOK), none = ItemStack.EMPTY;
        ItemStack plate = new ItemStack(MaterialItems.item(AetherMaterial.AETHERIUM, Form.PLATE)), core = new ItemStack(ModItems.AETHER_CORE.get());
        boolean gated = AetherConfig.recipeGating();
        assertCrafts(helper, List.of(d, d, d, none, s, none, none, s, none), Items.DIAMOND_PICKAXE, !gated);
        assertCrafts(helper, List.of(d, d, d, none, plate, none, none, s, none), Items.DIAMOND_PICKAXE, gated);
        assertCrafts(helper, List.of(d, none, d, d, d, d, d, d, d), Items.DIAMOND_CHESTPLATE, !gated);
        assertCrafts(helper, List.of(d, core, d, d, d, d, d, d, d), Items.DIAMOND_CHESTPLATE, gated);
        assertCrafts(helper, List.of(none, b, none, d, o, d, o, o, o), Items.ENCHANTING_TABLE, !gated);
        assertCrafts(helper, List.of(none, b, none, d, core, d, o, o, o), Items.ENCHANTING_TABLE, gated);
        ItemStack i = new ItemStack(Items.IRON_INGOT);
        assertCrafts(helper, List.of(i, i, i, none, s, none, none, s, none), Items.IRON_PICKAXE, true);
        helper.succeed();
    }

    private static ResourceKey<PlacedFeature> vein(String id) {
        return ResourceKey.create(Registries.PLACED_FEATURE, Aetherworks.id(id));
    }

    private static boolean generates(GameTestHelper helper, ResourceKey<Biome> biome, ResourceKey<PlacedFeature> feature) {
        var registries = helper.getLevel().registryAccess();
        return registries.registryOrThrow(Registries.BIOME).getOrThrow(biome).getGenerationSettings()
                .hasFeature(registries.registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(feature));
    }

    private static void assertDrops(GameTestHelper helper, List<ItemStack> drops, Item expected) {
        helper.assertTrue(drops.size() == 1 && drops.get(0).is(expected) && drops.get(0).getCount() == 1, "expected one " + expected + " but got " + drops);
    }

    private static CraftingInput filled(Item item, int count) {
        int size = count == 9 ? 3 : 1;
        return CraftingInput.of(size, size, Collections.nCopies(count, new ItemStack(item)));
    }

    private static <I extends RecipeInput, T extends Recipe<I>> void assertResult(
            GameTestHelper helper, RecipeType<T> type, I input, Item expected, int count) {
        ItemStack result = helper.getLevel().getRecipeManager().getRecipeFor(type, input, helper.getLevel())
                .map(r -> r.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
        helper.assertTrue(result.is(expected) && result.getCount() == count, type + " of " + input.getItem(0) + " gave " + result + ", not " + count + " " + expected);
    }

    private static void assertCrafts(GameTestHelper helper, List<ItemStack> grid, Item item, boolean expected) {
        CraftingInput input = CraftingInput.of(3, 3, grid);
        boolean crafts = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(r -> r.value().assemble(input, helper.getLevel().registryAccess()).is(item)).orElse(false);
        helper.assertTrue(crafts == expected, item + (expected ? " cannot be crafted from " : " can still be crafted from ") + grid);
    }

    private static void checkFamily(GameTestHelper helper, RecipeType<?> type, Set<Item> family) {
        for (var holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (holder.value().getType() != type || !family.contains(holder.value().getResultItem(helper.getLevel().registryAccess()).getItem())) continue;
            for (Ingredient ingredient : holder.value().getIngredients())
                for (ItemStack stack : ingredient.getItems())
                    helper.assertTrue(family.contains(stack.getItem()), holder.id() + " makes a forged metal from " + BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
    }

    private WorldgenTests() {}
}
