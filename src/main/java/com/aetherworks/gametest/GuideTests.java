package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.modulararms.ModularArmsHooks;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideContent;
import com.aetherworks.guide.PageFlow;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.node.CreativeNodeItem;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.structure.StructureContent;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class GuideTests {
    private static final Pattern PLACEHOLDER = Pattern.compile("%(\\d+\\$)?s");

    // ---- The free copy ----

    @GameTest(template = "arena")
    public static void eachPlayerGetsOneGuide(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(GuideContent.giveOnce(player), "a new player got no guide");
        helper.assertFalse(GuideContent.giveOnce(player), "a second guide was given");
        helper.assertValueEqual(player.getInventory().countItem(GuideContent.GUIDE.get()), 1, "guides held");

        // The note must outlast the book and a restart.
        player.getInventory().clearContent();
        CompoundTag saved = player.saveWithoutId(new CompoundTag());
        Player later = helper.makeMockPlayer(GameType.SURVIVAL);
        later.load(saved);
        helper.assertFalse(GuideContent.giveOnce(later), "a returning player was given another guide");
        helper.assertValueEqual(later.getInventory().countItem(GuideContent.GUIDE.get()), 0, "guides after loading");
        helper.succeed();
    }

    // ---- What the book says ----

    @GameTest(template = "arena")
    public static void everyGuideTextExists(GameTestHelper helper) {
        JsonObject lang = lang();
        Set<String> wrong = new TreeSet<>();
        for (var chapter : chapters(helper)) {
            checkText(lang, chapter.title(), wrong);
            for (var element : chapter.elements()) {
                switch (element) {
                    case GuideBook.Picture p -> helper.assertTrue(
                            GuideBook.class.getResource("/assets/" + p.texture().getNamespace() + "/" + p.texture().getPath()) != null, "no picture at " + p.texture());
                    case GuideBook.Heading h -> checkText(lang, h.text(), wrong);
                    case GuideBook.Text t -> checkText(lang, t.text(), wrong);
                    case GuideBook.Entry e -> {
                        checkText(lang, e.name(), wrong);
                        checkText(lang, e.text(), wrong);
                    }
                    case GuideBook.Layers l -> l.layers().forEach(layer -> checkText(lang, layer.name(), wrong));
                    case GuideBook.Ritual r -> {
                        checkText(lang, RitualContent.ritualName(r.id()), wrong);
                        checkText(lang, GuideBook.ritualEffect(r.recipe()), wrong);
                    }
                    case GuideBook.Crafting c -> {}
                    case GuideBook.Job j -> {}
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "missing or wrong text: " + wrong);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void everyItemHasAName(GameTestHelper helper) {
        JsonObject lang = lang();
        Set<String> wrong = new TreeSet<>();
        for (var item : ModItems.ITEMS.getEntries()) checkText(lang, new ItemStack(item.get()).getHoverName(), wrong);
        for (var block : ModBlocks.BLOCKS.getEntries()) checkText(lang, block.get().getName(), wrong);
        for (var fluid : ModFluids.all()) checkText(lang, fluid.stack(1).getHoverName(), wrong);
        for (var type : List.of(EntityContent.THRALL.get(), EntityContent.SHARDLING.get(), EntityContent.HOLLOW_ENGINEER.get()))
            checkText(lang, type.getDescription(), wrong);
        helper.assertTrue(wrong.isEmpty(), "missing names: " + wrong);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void everyRecipeInTheGuideExists(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        List<String> missing = new ArrayList<>();
        for (var chapter : chapters(helper))
            for (var element : chapter.elements())
                if (element instanceof GuideBook.Crafting crafting) crafting.recipes().forEach(id -> {
                    if (!(recipes.byKey(id).map(RecipeHolder::value).orElse(null) instanceof CraftingRecipe)) missing.add(id.toString());
                });
        helper.assertTrue(missing.isEmpty(), "no such recipes: " + missing);

        // The book leaves out machine recipes that are not loaded, so count them.
        helper.assertValueEqual(jobs(helper, "fluids"), 3L, "slurry steps shown");
        helper.assertValueEqual(jobs(helper, "forge"), (long) GuideBook.machineRecipes(recipes, MachineType.AETHER_FORGE).size(), "forge recipes shown");
        helper.assertValueEqual(jobs(helper, "materials"), 4L + GuideBook.machineRecipes(recipes, MachineType.ALLOY_KILN).size(), "material recipes shown");
        helper.assertTrue(jobs(helper, "forge") >= 2 && jobs(helper, "machines") > 0, "no forge or infuser recipes are loaded");
        helper.succeed();
    }

    /** The rituals chapter is made from data, so every effect must turn up in it. */
    @GameTest(template = "arena")
    public static void everyKindOfRitualIsListed(GameTestHelper helper) {
        Set<RitualRecipe.Effect> effects = new HashSet<>();
        elements(helper, "rituals").forEach(e -> {
            if (e instanceof GuideBook.Ritual ritual) effects.add(ritual.recipe().effect());
        });
        helper.assertValueEqual(effects, Set.of(RitualRecipe.Effect.values()), "effects listed");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void modularArmsChapterNeedsTheMod(GameTestHelper helper) {
        boolean shown = chapters(helper).stream().anyMatch(c -> c.id().equals("modular_arms"));
        helper.assertFalse(shown && !ModList.get().isLoaded(ModularArmsHooks.CORE), "the chapter is shown without Modular Arms");
        helper.succeed();
    }

    /** Builds the forge exactly as the book draws it. */
    @GameTest(template = "arena_large")
    public static void forgeLayersMakeAForge(GameTestHelper helper) {
        BlockPos controller = null;
        var layers = GuideBook.forgeLayers();
        for (int y = 0; y < layers.size(); y++) {
            for (int cell = 0; cell < 9; cell++) {
                if (!(layers.get(y).cells().get(cell).getItem() instanceof BlockItem item)) continue;
                BlockPos pos = new BlockPos(7 + cell % 3, 2 + y, 7 + cell / 3);
                BlockState state = item.getBlock().defaultBlockState();
                // The front is at the bottom of the drawing, which is south here.
                if (state.hasProperty(MachineBlock.FACING)) {
                    state = state.setValue(MachineBlock.FACING, Direction.SOUTH);
                    controller = helper.absolutePos(pos);
                }
                helper.setBlock(pos, state);
            }
        }
        helper.assertTrue(controller != null, "the drawing has no controller");
        var wrong = ForgePattern.mismatches(helper.getLevel(), controller, facing(helper, controller));
        helper.assertTrue(wrong.isEmpty(), "the drawing is not a complete forge: " + wrong);
        helper.succeed();
    }

    private static Direction facing(GameTestHelper helper, BlockPos absolute) {
        return helper.getLevel().getBlockState(absolute).getValue(MachineBlock.FACING);
    }

    // ---- Pages ----

    private record Box(int height, int gap, boolean keepWithNext) implements PageFlow.Block {}

    @GameTest(template = "arena")
    public static void pagesNeverOverflow(GameTestHelper helper) {
        RandomSource random = RandomSource.create(1234);
        for (int round = 0; round < 200; round++) {
            int height = 60 + random.nextInt(140);
            List<Box> boxes = new ArrayList<>();
            for (int i = random.nextInt(60); i >= 0; i--) boxes.add(new Box(5 + random.nextInt(25), random.nextInt(8), i > 0 && !lastKept(boxes) && random.nextInt(4) == 0));
            List<List<Box>> pages = PageFlow.pages(boxes, height);
            helper.assertValueEqual(pages.stream().flatMap(List::stream).toList(), boxes, "blocks after paging");
            for (List<Box> page : pages) {
                helper.assertTrue(PageFlow.height(page) <= height, "a page is " + PageFlow.height(page) + " high, but only " + height + " fits");
                helper.assertFalse(page.getLast().keepWithNext(), "a heading was left at the foot of a page");
            }
        }
        // A block that can never fit still has to be shown, and an empty chapter still has a page.
        helper.assertValueEqual(PageFlow.pages(List.of(new Box(10, 0, false), new Box(500, 0, false), new Box(10, 0, false)), 100).size(), 3, "pages around a tall block");
        helper.assertValueEqual(PageFlow.pages(List.<Box>of(), 100).size(), 1, "pages of an empty chapter");
        helper.succeed();
    }

    private static boolean lastKept(List<Box> boxes) {
        return !boxes.isEmpty() && boxes.getLast().keepWithNext();
    }

    // ---- Advancements ----

    @GameTest(template = "arena")
    public static void advancementsLeadToTheBoss(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getAdvancements();
        JsonObject lang = lang();
        Set<String> wrong = new TreeSet<>(), names = new HashSet<>();
        List<AdvancementHolder> all = manager.getAllAdvancements().stream()
                .filter(a -> a.id().getNamespace().equals(Aetherworks.MODID) && a.id().getPath().startsWith("progress/")).toList();
        for (AdvancementHolder a : all) {
            names.add(a.id().getPath());
            DisplayInfo display = a.value().display().orElseThrow();
            checkText(lang, display.getTitle(), wrong);
            checkText(lang, display.getDescription(), wrong);
            // Only what is made from the boss's own drop may follow it.
            if (!a.id().getPath().equals("progress/catalyst")) helper.assertFalse(a.value().parent().filter(Aetherworks.id("progress/hollow_engineer")::equals).isPresent(), a.id() + " comes after the boss");
        }
        helper.assertTrue(wrong.isEmpty(), "missing text: " + wrong);

        // Walk back from the boss to the start.
        List<String> path = new ArrayList<>();
        for (var at = manager.get(Aetherworks.id("progress/hollow_engineer")); at != null; at = at.value().parent().map(manager::get).orElse(null))
            path.addFirst(at.id().getPath().substring("progress/".length()));
        helper.assertValueEqual(path, List.of("root", "bronze", "machine_frame", "kiln", "alloys", "lens", "aetherium", "core", "forge", "steel", "voidsteel", "altar", "hollow_engineer"),
                "the way to the boss");
        helper.assertTrue(names.size() > path.size(), "the tree has no side branches");
        helper.succeed();
    }

    // ---- Progression ----

    /** Each feature that makes things in its own way has a rule here. */
    private static final List<ProgressRule> PROGRESS_RULES = List.of(new OilProgress(), new PlantProgress());

    /**
     * True while the feature packages of 0.2 are being built, because their recipes make the new materials and parts.
     * The last step of 0.2 sets this to false. Until then those items, and new machines without recipes, are only written to the log.
     */
    static final boolean INDUSTRY_UNFINISHED = false;

    /** Items of the new materials, parts, machines and structures. Everything of 0.1 must always be obtainable. */
    private static Set<Item> waitingForRecipes() {
        Set<Item> waiting = new HashSet<>();
        if (!INDUSTRY_UNFINISHED) return waiting;
        MaterialItems.forEachItem((m, form) -> {
            if (!m.isFirstVersion()) waiting.add(MaterialItems.item(m, form));
        });
        PartItems.parts().forEach(part -> waiting.add(part.get()));
        waiting.addAll(List.of(PartItems.COKE.get(), PartItems.COKE_BLOCK.asItem(), PartItems.WARD_UPGRADE.get()));
        ModFluids.PLAIN.values().forEach(fluid -> waiting.add(fluid.bucket().get()));
        OilFluids.all().forEach(fluid -> waiting.add(fluid.bucket().get()));
        for (MachineType type : MachineType.values()) if (type.ordinal() > MachineType.AETHER_FORGE.ordinal()) waiting.add(ModBlocks.MACHINES.get(type).asItem());
        waiting.addAll(List.of(StructureContent.PLANT_CASING.asItem(), StructureContent.PLANT_PORT.asItem(), StructureContent.AETHERGLASS.asItem()));
        return waiting;
    }

    /**
     * Starts with vanilla items and what can be mined, then uses every recipe whose ingredients and machine are at hand
     * until nothing new turns up. Whatever is left over cannot be made in a survival world.
     */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everythingCanBeObtained(GameTestHelper helper) {
        Progress progress = new Progress(PROGRESS_RULES);
        // Mined: raw metal, crystals or dust, or the ore itself with Silk Touch.
        Stream.of(AetherMaterial.values()).filter(AetherMaterial::hasOreBlock).forEach(m -> {
            progress.items.add(MaterialItems.item(m, m.oreDrop()));
            for (Form form : Form.values()) if (form.isOreBlock() && m.has(form)) progress.items.add(MaterialItems.item(m, form));
        });
        progress.fluids.add(Fluids.WATER);
        progress.fluids.add(Fluids.LAVA);
        var level = helper.getLevel();
        while (progress.step(level.getRecipeManager().getRecipes(), level.registryAccess())) {}

        Set<Item> expected = new HashSet<>();
        // Cast from Modular Arms' Smeltery, which may not be installed.
        ModFluids.MOLTEN.values().forEach(fluid -> expected.add(fluid.bucket().get()));
        Set<Item> waiting = waitingForRecipes();
        Set<String> missing = new TreeSet<>(), later = new TreeSet<>();
        for (var entry : ModItems.ITEMS.getEntries()) {
            Item item = entry.get();
            if (!progress.items.contains(item) && !expected.contains(item) && !(item instanceof SpawnEggItem) && !(item instanceof CreativeNodeItem))
                (waiting.contains(item) ? later : missing).add(entry.getId().getPath());
        }
        if (!later.isEmpty()) Aetherworks.LOGGER.info("Not obtainable until 0.2 is finished: {}", later);
        helper.assertTrue(missing.isEmpty(), "cannot be obtained: " + missing);
        helper.succeed();
    }

    // ---- Helpers ----

    private static List<GuideBook.Chapter> chapters(GameTestHelper helper) {
        return GuideBook.chapters(helper.getLevel().getRecipeManager());
    }

    private static List<GuideBook.Element> elements(GameTestHelper helper, String chapter) {
        return chapters(helper).stream().filter(c -> c.id().equals(chapter)).findFirst().orElseThrow().elements();
    }

    private static long jobs(GameTestHelper helper, String chapter) {
        return elements(helper, chapter).stream().filter(GuideBook.Job.class::isInstance).count();
    }

    /** The server does not always load a mod's language file, so it is read from the mod itself. */
    private static JsonObject lang() {
        var path = ModList.get().getModFileById(Aetherworks.MODID).getFile().findResource("assets", Aetherworks.MODID, "lang", "en_us.json");
        try (Reader reader = Files.newBufferedReader(path)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Notes a key that has no text, or whose text does not use every value it is given. Vanilla's own keys are left alone. */
    private static void checkText(JsonObject lang, Component text, Set<String> wrong) {
        if (text.getContents() instanceof TranslatableContents contents) {
            String key = contents.getKey();
            if (key.contains(Aetherworks.MODID)) {
                if (!lang.has(key)) wrong.add(key);
                else if (PLACEHOLDER.matcher(lang.get(key).getAsString()).results().count() != contents.getArgs().length) wrong.add(key + " (values)");
            }
            for (Object arg : contents.getArgs()) if (arg instanceof Component inner) checkText(lang, inner, wrong);
        }
        text.getSiblings().forEach(sibling -> checkText(lang, sibling, wrong));
    }

    private GuideTests() {}
}
