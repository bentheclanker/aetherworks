package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.guide.GuideContent;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.aetherworks.datagen.Steps.*;

/** The guide book, its text, and the advancement tree. */
final class GuideData implements FeatureData {
    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(GuideContent.GUIDE.get());
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, GuideContent.GUIDE)
                .requires(Items.BOOK).requires(Tags.Items.INGOTS_COPPER)
                .unlockedBy("has_copper", DataGen.has(Tags.Items.INGOTS_COPPER))
                .save(out, Aetherworks.id("aether_guide"));
    }

    @Override
    public void tags(TagSink tags) {
        tags.item(ItemTags.BOOKSHELF_BOOKS, GuideContent.GUIDE);
    }

    // ---- Advancements ----

    /** Follows the order of progression. Each branch hangs from the step that makes it possible. */
    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        AdvancementHolder root = Advancement.Builder.advancement()
                .display(GuideContent.GUIDE, title("root"), description("root"), Aetherworks.id("textures/gui/advancements.png"), AdvancementType.TASK, false, false, false)
                .addCriterion("guide", DataGen.has(GuideContent.GUIDE)).save(save, id("root"));

        // Tier 1
        var bronze = item(save, root, "bronze", metal(AetherMaterial.BRONZE), AdvancementType.TASK);
        var frame = item(save, bronze, "machine_frame", ModBlocks.MACHINE_FRAME, AdvancementType.TASK);
        var burner = item(save, frame, "burner", machine(MachineType.AETHER_BURNER), AdvancementType.TASK);
        item(save, burner, "conduit", ModBlocks.CONDUIT, AdvancementType.TASK);
        item(save, burner, "battery", machine(MachineType.BATTERY), AdvancementType.TASK);
        item(save, frame, "crusher", machine(MachineType.CRUSHER), AdvancementType.TASK);
        item(save, frame, "press", machine(MachineType.PRESS), AdvancementType.TASK);
        var kiln = item(save, frame, "kiln", machine(MachineType.ALLOY_KILN), AdvancementType.TASK);
        var alloys = all(save, kiln, "alloys", metal(AetherMaterial.ELECTRUM), AdvancementType.GOAL, 0,
                metal(AetherMaterial.BRASS), metal(AetherMaterial.INVAR), metal(AetherMaterial.ELECTRUM));

        // Tier 2
        var lens = item(save, alloys, "lens", NodeFeatureContent.LENS, AdvancementType.TASK);
        var aetherium = item(save, lens, "aetherium", MaterialItems.item(AetherMaterial.AETHERIUM, Form.RAW), AdvancementType.TASK);
        var core = item(save, aetherium, "core", ModItems.AETHER_CORE, AdvancementType.GOAL);
        var tap = item(save, core, "tap", machine(MachineType.NODE_TAP), AdvancementType.TASK);
        item(save, tap, "jar", NodeFeatureContent.JAR, AdvancementType.TASK);
        var shards = Stream.of(Essence.values()).map(ModItems::essenceShard).toArray(ItemLike[]::new);
        var shard = any(save, tap, "shard", ModItems.essenceShard(Essence.LUMEN), AdvancementType.TASK, shards);
        all(save, shard, "all_shards", ModItems.essenceShard(Essence.UMBRA), AdvancementType.GOAL, 50, shards);
        var infuser = item(save, tap, "infuser", machine(MachineType.INFUSER), AdvancementType.TASK);
        any(save, infuser, "upgrade", ModItems.SPEED_UPGRADE, AdvancementType.TASK, ModItems.SPEED_UPGRADE, ModItems.EFFICIENCY_UPGRADE, ModItems.CONDUIT_UPGRADE);
        var slurry = all(save, core, "slurry", machine(MachineType.SLURRY_WASHER), AdvancementType.GOAL, 50,
                machine(MachineType.SLURRY_MIXER), machine(MachineType.SLURRY_WASHER), machine(MachineType.CRYSTALLISER));
        item(save, slurry, "purifier", machine(MachineType.PURIFIER), AdvancementType.TASK);
        var gauge = item(save, frame, "gauge", CorruptionContent.CORRUPTION_GAUGE, AdvancementType.TASK);
        display(gauge, "mutant", CorruptionContent.CLEANSING_SALT, AdvancementType.TASK).requirements(AdvancementRequirements.Strategy.OR)
                .addCriterion("aether_thrall", killed(EntityContent.THRALL.get()))
                .addCriterion("shardling", killed(EntityContent.SHARDLING.get())).save(save, id("mutant"));

        // The forge, rituals and the boss
        var forge = all(save, core, "forge", machine(MachineType.AETHER_FORGE), AdvancementType.TASK, 0,
                machine(MachineType.AETHER_FORGE), ForgeContent.CASING, ForgeContent.VENT);
        var steel = item(save, forge, "steel", metal(AetherMaterial.STEEL), AdvancementType.GOAL);
        item(save, steel, "staff", EquipmentContent.STAFF, AdvancementType.TASK);
        var voidsteel = item(save, steel, "voidsteel", metal(AetherMaterial.VOIDSTEEL), AdvancementType.GOAL);
        all(save, voidsteel, "voidsteel_armour", GearSet.VOIDSTEEL.chestplate, AdvancementType.CHALLENGE, 100,
                GearSet.VOIDSTEEL.helmet, GearSet.VOIDSTEEL.chestplate, GearSet.VOIDSTEEL.leggings, GearSet.VOIDSTEEL.boots);
        var altar = all(save, voidsteel, "altar", RitualContent.ALTAR, AdvancementType.TASK, 0, RitualContent.ALTAR, RitualContent.PEDESTAL);
        var boss = display(altar, "hollow_engineer", ModItems.HOLLOW_CORE, AdvancementType.CHALLENGE).rewards(AdvancementRewards.Builder.experience(200))
                .addCriterion("hollow_engineer", killed(EntityContent.HOLLOW_ENGINEER.get())).save(save, id("hollow_engineer"));
        item(save, boss, "catalyst", NodeFeatureContent.CATALYST, AdvancementType.GOAL);
    }

    private static ItemLike metal(AetherMaterial m) {
        return MaterialItems.item(m, Form.INGOT);
    }

    private static ItemLike machine(MachineType type) {
        return ModBlocks.MACHINES.get(type);
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("item.aetherworks.aether_guide", "Aetherworks Guide");
        add.accept("tooltip.aetherworks.aether_guide", "Everything you need to know, from first ore to final battle");
        advancementLang(add);
        shared(add);
        start(new Text(add, "start"));
        materials(new Text(add, "materials"));
        machines(new Text(add, "machines"));
        fluids(new Text(add, "fluids"));
        pipes(new Text(add, "pipes"));
        nodes(new Text(add, "nodes"));
        corruption(new Text(add, "corruption"));
        forge(new Text(add, "forge"));
        rituals(new Text(add, "rituals"));
        equipment(new Text(add, "equipment"));
        settings(new Text(add, "settings"));
        modularArms(new Text(add, "modular_arms"));
    }

    /** Adds text for one chapter. */
    private record Text(BiConsumer<String, String> add, String chapter) {
        Text put(String key, String text) {
            add.accept("guide.aetherworks." + chapter + "." + key, text);
            return this;
        }
    }

    private static void advancementLang(BiConsumer<String, String> add) {
        advancement(add, "root", "Aetherworks", "Magic, meet machinery");
        advancement(add, "bronze", "First Alloy", "Make a bronze ingot from copper and tin");
        advancement(add, "machine_frame", "Under Construction", "Craft a Machine Frame");
        advancement(add, "burner", "Pilot Light", "Build an Aether Burner to make your first aether");
        advancement(add, "conduit", "Joined Up", "Craft Aether Conduits to carry aether between machines");
        advancement(add, "battery", "Saved for Later", "Build an Aether Battery");
        advancement(add, "crusher", "Two for One", "Build a Crusher and double your ore");
        advancement(add, "press", "Pressing Matters", "Build a Press for plates, gears, rods and wires");
        advancement(add, "kiln", "Good Mixer", "Build an Alloy Kiln");
        advancement(add, "alloys", "Metallurgist", "Make brass, invar and electrum");
        advancement(add, "lens", "Second Sight", "Craft an Aether Lens and go looking for nodes");
        advancement(add, "aetherium", "Deep Glow", "Mine raw aetherium deep underground");
        advancement(add, "core", "Beating Heart", "Craft an Aether Core");
        advancement(add, "tap", "On Tap", "Build a Node Tap");
        advancement(add, "jar", "Node to Go", "Craft a Node Jar");
        advancement(add, "catalyst", "Better Than Nature", "Craft a Node Catalyst from a Hollow Core");
        advancement(add, "shard", "Essentially Yours", "Collect an essence shard");
        advancement(add, "all_shards", "Full Spectrum", "Collect a shard of all six essences");
        advancement(add, "infuser", "Steeped", "Build an Infuser");
        advancement(add, "upgrade", "Fine Tuning", "Infuse a machine upgrade");
        advancement(add, "slurry", "The Long Way Round", "Build a Slurry Mixer, Slurry Washer and Crystalliser");
        advancement(add, "purifier", "Clean Conscience", "Build a Purifier to deal with sludge and corruption");
        advancement(add, "gauge", "Something in the Air", "Craft a Corruption Gauge");
        advancement(add, "mutant", "Side Effects", "Kill an Aether Thrall or a Shardling");
        advancement(add, "forge", "Some Assembly Required", "Craft an Aether Forge, Forge Casing and a Forge Vent");
        advancement(add, "steel", "Forged", "Make steel in the Aether Forge");
        advancement(add, "staff", "Point and Click", "Craft an Aether Staff");
        advancement(add, "voidsteel", "Darker Metal", "Make voidsteel in the Aether Forge");
        advancement(add, "voidsteel_armour", "Dressed for the Void", "Craft every piece of voidsteel armour");
        advancement(add, "altar", "Set the Stage", "Craft a Ritual Altar and Ritual Pedestals");
        advancement(add, "hollow_engineer", "Hollow Victory", "Summon the Hollow Engineer and defeat it");
    }

    private static void shared(BiConsumer<String, String> add) {
        add.accept("guide.aetherworks.job", "%s s, %s aether");
        add.accept("guide.aetherworks.amount", "%s mB");
        add.accept("guide.aetherworks.ritual_effect.craft", "Makes the item shown.");
        add.accept("guide.aetherworks.ritual_effect.stabilise", "Makes the nearest troubled node within %s blocks stable.");
        add.accept("guide.aetherworks.ritual_effect.cleanse", "Removes corruption from the land around the altar.");
        add.accept("guide.aetherworks.ritual_effect.summon", "Summons the Hollow Engineer above the altar.");
        add.accept("guide.aetherworks.ritual_effect.open_rift", "Opens a rift to the Tarnish.");
        add.accept("jei.aetherworks.rituals", "Rituals");
        add.accept("jei.aetherworks.not_used", "Not used up");
        add.accept("jei.aetherworks.corrupts", "Causes a little corruption");
        add.accept("jei.aetherworks.shard", "Sometimes made by a Node Tap on a node whose strongest essence is %s. Mutated monsters can also drop it.");
        add.accept("jei.aetherworks.aetherium_dust", "The Purifier sometimes makes this from Aether Sludge.");
        add.accept("jei.aetherworks.hollow_core", "Dropped by the Hollow Engineer.");
        add.accept("jei.aetherworks.altar", "Place the main item on the altar and the offerings on pedestals around it, then use an Aether Wrench on the altar.");
    }

    private static void start(Text t) {
        t.put("title", "Getting started")
                .put("intro", "Aether is a natural energy. It gathers in nodes, sleeps in crystals and drives machines. This guide covers all of Aetherworks in the order you will need it.")
                .put("journal", "Not sure what to do next? The journal takes you through the mod one step at a time. Press %s, sneak and use this book, or follow the bookmark.")
                .put("first", "First steps")
                .put("ores", "Find copper, tin and iron. Most metals now form large veins that are further apart than usual, so take plenty when you find one.")
                .put("bronze", "Mix raw copper and raw tin by hand to make bronze dust, then smelt the dust into ingots. It wastes metal, but the Alloy Kiln does it better.")
                .put("frame", "Every machine starts with a Machine Frame. Build an Aether Burner first, then a Crusher, an Alloy Kiln and a Press.")
                .put("power", "The Burner turns furnace fuel into aether. It feeds machines it touches, and Aether Conduits carry aether further.")
                .put("dies", "The Press needs a die for each shape. Dies never wear out.")
                .put("next", "The road ahead")
                .put("step1", "1. Make brass, invar and electrum in the Alloy Kiln.")
                .put("step2", "2. Craft an Aether Lens and use it to find a node.")
                .put("step3", "3. Mine aetherium deep underground with an iron pickaxe, and craft Aether Cores.")
                .put("step4", "4. Build a Node Tap on your node, then the other Tier 2 machines.")
                .put("step5", "5. Build the Aether Forge to make steel, then voidsteel.")
                .put("step6", "6. Raise a Ritual Altar and learn its rituals.")
                .put("step7", "7. Summon the Hollow Engineer when you are ready, and defeat it.")
                .put("step8", "8. Its Hollow Core opens a rift to the Tarnish, where the best metals lie. An Archive for all your goods can be built before that.")
                .put("step9", "9. With the metals of the Tarnish, look for iridium, empyrium and nullite in the outer islands of the End.")
                .put("step10", "10. Build the Aether Reactor. It gives far more aether than anything before it, and plasma to forge ascendium.")
                .put("step11", "11. With the reactor at full power, a ritual leads to the last boss, the Unfinished. What it leaves is needed for the ascendant gear and for the Everwell, which gives aether for ever.")
                .put("research", "Research")
                .put("research_text", "The journal fills itself. It notices what you have made or held once, what you have done and what you have studied. Things that go straight into a chest or an archive only count once you take them out.")
                .put("study", "To study something, hold or wear an Aether Lens, look at it and hold %s until the ring is full. This works on nodes, ores, creatures and a few other things. You can also study what is in your other hand, even a node in its jar.")
                .put("locks", "Some recipes and rituals need an entry of the journal first. A padlock then shows on the empty result, and names the entry. Nothing is used up, and what you have already built goes on working.")
                .put("locks_off", "In this world no recipe is locked, so you can use the journal just as a guide.")
                .put("found", "Finished entries give a reward, which you collect in the journal, and some give a small lasting bonus. Afterwards they also show a few notes.")
                .put("teams", "Players in the same team share what they learn, even while some of them are away. Each of them still gets every reward.")
                .put("lost", "Lost this book? Make another one.");
    }

    private static void materials(Text t) {
        t.put("title", "Materials")
                .put("intro", "Ore can go straight in a furnace, but machines get more from it.")
                .put("yields", "One raw ore gives 1 ingot smelted, %s crushed first, or %s through the slurry machines.")
                .put("ores", "Ores")
                .put("copper", "Between heights 0 and 96. Used for wire, conduits and alloys.")
                .put("iron", "Almost anywhere, and most often in mountains. Used in every machine.")
                .put("gold", "Below height 20, and in badlands. Used for electrum and conduits.")
                .put("tin", "Between heights 8 and 84. Used for bronze, pipes and tanks.")
                .put("lead", "Between heights -40 and 40. Used for batteries and drains.")
                .put("zinc", "Between heights -16 and 64. Used for brass.")
                .put("silver", "Between heights -48 and 24. Needs an iron pickaxe. Used for electrum and cleansing.")
                .put("nickel", "Below height 16. Needs an iron pickaxe. Used for invar.")
                .put("aetherium", "Between heights -60 and -16, and rare. Needs an iron pickaxe. The key to Tier 2.")
                .put("aluminum", "In jungles, savannas, badlands and swamps, between heights 32 and 110. Used for light casings and duralumin.")
                .put("titanium", "Under oceans, beaches and rivers, between heights 0 and 60. Needs an iron pickaxe. No furnace is hot enough for it.")
                .put("tungsten", "Under mountains and hills, below height 32. Needs an iron pickaxe. No furnace is hot enough for it.")
                .put("sulfur", "In the Nether, and under deserts and badlands below height 40. Used for acid and rubber.")
                .put("salt", "Under oceans, deserts and badlands, between heights 10 and 62. Used for brine and aether salt.")
                .put("fluorite", "Under forests and taiga, between heights -40 and 30. Needs an iron pickaxe. Used for dawnglass.")
                .put("pyrelith", "In the Nether, between heights 10 and 100. Needs an iron pickaxe. Its crystals also burn as fuel.")
                .put("tideglass", "Under oceans, rivers and swamps, between heights -20 and 50. Needs an iron pickaxe.")
                .put("zephyrite", "High in mountains, between heights 90 and 220. Needs an iron pickaxe.")
                .put("monazite", "Under forests and plains, between heights -60 and 0. Needs an iron pickaxe. Holds neodymium for strong magnets.")
                .put("murkite", "In the Tarnish, almost everywhere. Needs a diamond pickaxe. Used for murksteel, the best metal for tools and armour.")
                .put("vexalite", "In the Tarnish. Needs a diamond pickaxe. Used for memory crystals and in the Node Engineering Chamber.")
                .put("hollowite", "In the Tarnish, below height 40, and rare. Needs a diamond pickaxe. Holds ichor.")
                .put("dusksilver", "In the Tarnish, below height 100. Needs a diamond pickaxe. Used for wire in the finer machines.")
                .put("iridium", "In the outer islands of the End, between heights 10 and 60, and rare. Needs a diamond pickaxe. Used for control rods and ascendium.")
                .put("empyrium", "In the highlands of the outer End, between heights 10 and 60, and rare. Needs a diamond pickaxe. Used for ascendium, stillgold and starweave.")
                .put("nullite", "In the outer islands of the End, between heights 10 and 60. Needs a diamond pickaxe. Used for eclipsite, quintessence and the first blackfire.")
                .put("alloys", "Alloys")
                .put("kiln", "The Alloy Kiln melts things together. Most metals can go in as ingots or dusts:")
                .put("forged", "Steel, voidsteel, hushsteel, murksteel, dawnsteel, heavy aetherium, stillgold and ascendium can only be made in the Aether Forge.")
                .put("shapes", "Shapes")
                .put("press", "The Press shapes ingots with a die. Some examples:")
                .put("vanilla", "Vanilla recipes")
                .put("gating", "Diamond tools and armour, enchanting tables, ender chests and beacons also need Aetherworks materials. To turn this off, set Harder vanilla recipes to OFF in the shared settings and restart.");
    }

    private static void machines(Text t) {
        t.put("title", "Machines")
                .put("intro", "Right-click a machine to open it. Its front lights up while it works.")
                .put("sides", "Every side lets things in and out. Use the Aether Wrench on a side to change that, or sneak to change the far side.")
                .put("breaking", "A broken machine drops its items, but fluids and aether inside it are lost. Only the Aether Battery keeps its aether. A machine that was raised with a kit keeps its level.")
                .put("tier1", "Tier 1")
                .put("aether_burner", "Burns furnace fuel to make aether. Stops burning while it is full.")
                .put("crusher", "Crushes raw ore into two crushed ores, and ingots into dust.")
                .put("alloy_kiln", "Melts metals together into alloys.")
                .put("press", "Presses ingots into plates, gears, rods and wires. The die goes in the lowest slot.")
                .put("battery", "Holds %s aether. It gives aether out through its front and takes it in on every other side. It can also charge an Aether Staff.")
                .put("aether_furnace", "Smelts everything that a furnace can, with aether instead of fuel and in half the time. It gives no experience.")
                .put("tier2", "Tier 2")
                .put("core", "Every Tier 2 machine except the Fuel Engine needs an Aether Core.")
                .put("node_tap", "Draws aether from a node within %s blocks. It also makes Liquid Aether, and now and then an essence shard.")
                .put("infuser", "Soaks items in Liquid Aether to change them.")
                .put("slurry_mixer", "Mixes crushed ore and water into dirty slurry.")
                .put("slurry_washer", "Washes dirty slurry clean. Leaves Aether Sludge.")
                .put("crystalliser", "Grows metal dust from clean slurry.")
                .put("purifier", "Uses aether to clean sludge and the land around it.")
                .put("leaching_vat", "Dissolves crushed ore in acid. Gives more than washing, leaves no sludge, and finds other metals in the ore.")
                .put("centrifuge", "Spins things until they separate.")
                .put("chemical_reactor", "Lets items and fluids react. The lowest input slot holds what chooses the reaction and is not used up.")
                .put("electrolyser", "Splits fluids with aether. The electrode goes in the lowest input slot and never wears out.")
                .put("air_separator", "Takes nitrogen and oxygen out of plain air. It needs only aether, and its slot can stay empty.")
                .put("fuel_engine", "Burns liquid and gas fuels to make far more aether than a burner. Stops burning while it is full.")
                .put("infusing", "Infuser recipes")
                .put("upgrades", "Upgrades")
                .put("slots", "The tab beside a new machine has %s upgrade slots, and each kit adds one. Each slot holds two upgrades. Speed and efficiency only help machines that run recipes.")
                .put("levels", "Machine levels")
                .put("levels_text", "Right-click a machine with a kit to raise it by one level, up to level %s. Each level gives one more upgrade slot, more room for aether and fluids, and makes the machine %s%% faster at the same cost for each job. Everything in it stays. Plants cannot be raised.")
                .put("kit", "Raises a machine from level %s to level %s.")
                .put("better", "Better upgrades")
                .put("better_text", "Speed, Efficiency, Siphon and Ward Upgrades come in two better versions, each made from the one before in the Infuser. Version II needs a machine of level 2, and version III one of level 3. Plants take all of them except siphons. Efficiency Upgrades together never save more than %s%%.")
                .put("better_line", "Works in any slot of a machine of level %s or higher.")
                .put("conduit_upgrade", "Fits every machine, and one is enough. The machine becomes part of the conduits it touches, so aether can pass through it to other machines. It still takes its own share. A row of such machines needs no conduits between them.")
                .put("preservation_upgrade", "Only fits a Node Tap. A redstone signal still makes the tap use the last tenth of a node, at half speed, but the node never degrades. The land is still corrupted.")
                .put("siphon_upgrade", "Fits every machine except burners, engines and taps. The machine fills itself from a node within %s blocks, as fast as a Node Tap for each upgrade. It never takes the last tenth.")
                .put("ward_upgrade", "Fits every machine that runs recipes or burns fuel. It causes 40%% less corruption, and two cause 64%% less.")
                .put("chronal_upgrade", "Fits every machine and plant that speed upgrades help. It works %s%% faster and uses as much more aether. Only one fits in each, and a speed upgrade can go beside it.")
                .put("essence", "Essences")
                .put("essence_text", "The lowest slot in the tab takes essence shards. Each shard gives a bonus for a number of jobs, or for some time. Every machine and plant can use two of the six essences, and item pipes can bring them.")
                .put("essence_line", "%s: %s. %s: %s.")
                .put("speed", "Works faster, but uses more aether in all.")
                .put("efficiency", "Uses less aether at the same speed.");
    }

    private static void fluids(Text t) {
        t.put("title", "Fluids and slurry")
                .put("intro", "Turning ore into slurry gives %s dust from each raw ore, against %s from the Crusher alone. All ores of metal work the same way. This is iron:")
                .put("mix", "Crush raw ore, then mix the crushed ore with water.")
                .put("wash", "Wash the dirty slurry with more water. Pipe the sludge away, because a full tank stops the machine.")
                .put("crystallise", "Grow dust from the clean slurry, then smelt it.")
                .put("sludge", "Aether Sludge")
                .put("sludge_text", "Sludge is safe in tanks and pipes. Spilling a bucket of it, emptying it from a machine or breaking a machine that holds it adds %s corruption.")
                .put("purify", "Turns sludge into water, and sometimes a little aetherium dust. The water can go back to the Mixer.")
                .put("handling", "Moving and storing")
                .put("pump", "Place it on top of a pool. It uses %s aether for each bucket and pushes the fluid into tanks and pipes beside or above it.")
                .put("tank", "Holds %s mB and keeps it when broken. A comparator reads how full it is.")
                .put("drain", "Destroys any fluid piped into it. Sludge, oil and acids corrupt the land, so it only takes those while it has a redstone signal.")
                .put("buckets", "Buckets work on tanks and machines. Shift-click a tank in a machine's screen to empty it.")
                .put("liquid", "Liquid Aether")
                .put("liquid_text", "Made by the Node Tap. Used by the Infuser, for some reactions in the Chemical Reactor, and to forge voidsteel and hushsteel.");
    }

    private static void pipes(Text t) {
        t.put("title", "Pipes and conduits")
                .put("intro", "Each kind connects to its own kind and to anything that can use it, including other mods' machines. Different kinds can share one block.")
                .put("conduit", "Carries up to %s aether each tick and shares it evenly between sides of the same priority. Machines that use FE can be connected too: 1 aether is worth 1 FE.")
                .put("item", "Moves items between machines and chests.")
                .put("fluid", "Moves fluids between machines and tanks.")
                .put("liquid_aether", "Moves only Liquid Aether, so it never mixes with other fluids.")
                .put("redstone", "Carries 16 redstone signals, one for each colour. Set a side to read a signal, and the others send it on.")
                .put("sharing", "Several in one block")
                .put("adding", "Use a conduit on a block that holds other kinds to add it. Breaking the block takes out only the one you look at.")
                .put("facade", "Hides conduits behind the look of a full block in your other hand. Break the block once to take the facade off.")
                .put("tiers", "Faster conduits")
                .put("improved", "Moves %s times as much. A line is only as fast as its slowest piece. Sneak and use a conduit on another tier to swap them.")
                .put("advanced", "Moves %s times as much as the basic one.")
                .put("settings", "Pipe settings")
                .put("modes", "Use it on the side of a conduit to open its settings. Sneak and use it to change only the mode.")
                .put("extract", "Machines and chests do not push things out. Set the side that touches them to extract.")
                .put("priority", "Sides with a higher priority, from 0 to 9, are filled first.")
                .put("filter", "Sets a filter without opening the settings: use it on a side with a sample in your other hand. The settings hold up to nine samples and can block them instead.")
                .put("colours", "Things only travel between sides of the same colour, so one line can carry 16 separate routes.")
                .put("control", "A side can work always, only with a redstone signal, or only without one. A Redstone Conduit in the same block lets you choose a colour to obey.");
    }

    private static void nodes(Text t) {
        t.put("title", "Nodes")
                .put("intro", "Nodes are knots of aether that float above ground, in caves and in other dimensions. They are hard to see without help.")
                .put("lens", "Hold or wear it to see nodes, their contents and their ley lines. Use it to point to the nearest natural node within %s blocks. Nodes that players have placed are left out. Sneak and use to put it on.")
                .put("using", "Using a node")
                .put("tap", "Place a Node Tap within %s blocks. It stops when %s of the node's aether is left, and the node slowly refills.")
                .put("overdrain", "A redstone signal makes the tap take everything. That corrupts the land and can weaken the node for good.")
                .put("degraded", "Such a node is degraded and refills at %s of its speed. A Node Catalyst or the Node Engineering Chamber mends it.")
                .put("ley", "Nodes within %s blocks of each other are joined by ley lines, up to %s for each node. Every line makes a node refill faster.")
                .put("jar", "Use it on a node to pick the node up, and use it again to place it. Each move costs the node a little capacity.")
                .put("catalyst", "Use it on a node to improve it for good. A troubled node becomes stable, and a stable one becomes bright. Each use also mends the node, fills it and adds a quarter to its capacity, up to %s.")
                .put("types", "Types of node")
                .put("type.stable", "%s: steady and safe.")
                .put("type.bright", "%s: large, and refills twice as fast.")
                .put("type.fading", "%s: hardly refills at all.")
                .put("type.volatile", "%s: now and then strikes everything in sight nearby.")
                .put("type.tainted", "%s: slowly corrupts the land.")
                .put("type.ravenous", "%s: pulls creatures in and hurts them. Stay behind a wall.")
                .put("troubled", "The last four are troubled. The Node Stabilising ritual makes them stable.")
                .put("effects", "What nodes do to you")
                .put("effects_text", "A node also affects the players and crops around it, by its strongest essence and its type. It costs the node nothing.")
                .put("effects_range", "Its effect reaches %s to %s blocks, and further the larger the node is. Bright nodes reach %s blocks further, but not beyond that limit.")
                .put("effect", "Stable or bright: %s.\nFading: %s.\nTroubled: %s.")
                .put("effect_harmless", "Stable or bright: %s.\nFading: %s.")
                .put("effects_off", "In this world nodes have no effect on those near them.")
                .put("effects_nearest", "Several nodes of the same essence do not add up. The nearest one decides, so a calm node placed closer helps against a bad one. Different essences work side by side.")
                .put("effects_cure", "Troubled means volatile, tainted or ravenous here. Their effects begin after a few seconds and end when you walk away. To be rid of them, move the node in a jar, or make it stable with the Node Stabilising ritual.")
                .put("effects_limits", "Walls do not stop these effects. Animals, villagers and machines feel nothing of them, and within %s blocks of a boss nobody does.")
                .put("essences", "Essences")
                .put("essence_use", "Each node holds a mix of six essences, set by its surroundings. A Node Tap only makes shards of the strongest one. The Node Engineering Chamber can change which that is.")
                .put("essence.ember", "Most common in the Nether, badlands and hot lands.")
                .put("essence.tide", "Most common in oceans, rivers, beaches and swamps.")
                .put("essence.terra", "Most common in forests, jungles and taiga.")
                .put("essence.gale", "Most common in mountains, windswept hills and the End.")
                .put("essence.lumen", "Most common in plains, deserts, snow and flowers.")
                .put("essence.umbra", "Most common deep underground, in dark forests and in the End. The Infuser can also make it from an ender pearl.");
    }

    private static void corruption(Text t) {
        t.put("title", "Corruption")
                .put("intro", "Careless use of aether corrupts the land. Each chunk has its own level, which slowly spreads to the chunks around it.")
                .put("causes", "It comes from spilt sludge, some machines, over-drained nodes, tainted nodes and failed rituals.")
                .put("gauge", "Shows the corruption where you stand, from 0 to %s.")
                .put("effects", "Effects")
                .put("haze", "From %s: a purple haze.")
                .put("crops", "From %s: crops grow slowly.")
                .put("mutation", "From %s: mutated monsters replace normal ones.")
                .put("damage", "From %s: the air itself hurts you, and armour does not help.")
                .put("cleaning", "Cleaning up")
                .put("decay", "Corruption fades by itself, but slowly. These are faster:")
                .put("salt", "Use it on the ground to remove %s corruption from that chunk.")
                .put("purifier", "Cleans its own chunk and the eight around it while it has aether.")
                .put("ritual", "The Land Cleansing ritual clears a wide area at once.");
    }

    private static void forge(Text t) {
        t.put("title", "Aether Forge")
                .put("intro", "The Aether Forge is a structure, 3 by 3 blocks and 4 high. It is the only way to make steel, voidsteel, hushsteel and murksteel.")
                .put("build", "Build these layers from the bottom up, with %s Forge Casings. They are seen from above, with the front at the bottom.")
                .put("layer", "Layer %s")
                .put("front", "The controller sits in the middle of the front, in layer 2, facing out. The two blocks inside must be empty.")
                .put("ports", "Pipes and conduits connect to the controller or to Forge Ports. Up to %s casings can be ports. A port lights up when the forge is complete.")
                .put("help", "Stuck? Sneak and use the controller with a wrench or empty hands. It shows what is missing.")
                .put("making", "What it makes")
                .put("making_text", "Forging is slow and takes a lot of aether, so keep a full battery beside it.");
    }

    private static void rituals(Text t) {
        t.put("title", "Rituals")
                .put("intro", "Rituals use the aether of nearby nodes to do what machines cannot.")
                .put("setup", "Place the main item on a Ritual Altar and each offering on its own pedestal. Pedestals must be within %s blocks of the altar and no more than one higher or lower. Up to %s are used.")
                .put("begin", "Use an Aether Wrench on the altar to begin. Nodes within %s blocks must hold enough aether between them.")
                .put("fail", "Do not touch anything until it ends, or the offerings it has already used are lost. A failed ritual corrupts the land.")
                .put("list", "Known rituals")
                .put("cost", "Uses %s aether. %s");
    }

    private static void equipment(Text t) {
        t.put("title", "Equipment and the boss")
                .put("intro", "Metal from the Aether Forge makes the best gear in Aetherworks.")
                .put("steel", "Between iron and diamond. Like iron, it cannot mine obsidian.")
                .put("voidsteel", "A little better than diamond. Tools and swords do %s more damage to corrupted creatures, and a full set of armour blocks %s of the harm from corruption.")
                .put("murksteel", "A little better than netherite. With a full set of armour, corruption below %s does not hurt you, and you can see in the dark of the Tarnish.")
                .put("shapes", "Voidsteel and murksteel gear use the same recipes as steel. The other tools and armour follow the usual shapes, using plates, ingots and rods.")
                .put("staff", "Fires bolts that do %s damage. Each uses %s of the %s aether it holds. Charge it in an Aether Battery.")
                .put("mobs", "Mutated monsters")
                .put("thrall", "Aether Thralls hit hard and wear down your armour.")
                .put("shardling", "Shardlings are weak, but fast. Both kinds drop essence shards.")
                .put("boss", "The Hollow Engineer")
                .put("summon", "An empty suit of brass armour, still following its last orders. Summon it with a ritual, in the open and well away from your base.")
                .put("health", "In this world it has %s health and three phases.")
                .put("phase1", "1. It swings its hammer and fires bolts. It stands still before each attack, so watch and move.")
                .put("phase2", "2. It hides behind a shield and calls thralls. Kill them all to break the shield early.")
                .put("phase3", "3. It speeds up and slams the ground. Get out of the ring of particles.")
                .put("leave", "If everyone goes further than %s blocks away, it heals and starts again.")
                .put("drops", "Always dropped by the boss, along with voidsteel and shards. It makes Node Catalysts, which improve nodes for good, and the first Rift Anchor.");
    }

    private static void settings(Text t) {
        t.put("title", "Settings")
                .put("intro", "You can change how hard Aetherworks is. Open the Mods list, choose Aetherworks and press Config.")
                .put("current", "This world's own settings use the %s preset.")
                .put("presets", "Presets")
                .put("preset.relaxed", "Relaxed")
                .put("preset.challenging", "Challenging")
                .put("preset.hardcore", "Hardcore")
                .put("preset.custom", "Custom")
                .put("preset.relaxed.text", "%s: faster machines, weaker monsters and little corruption. As the shared preset: richer veins and normal vanilla recipes.")
                .put("preset.challenging.text", "%s: the normal game.")
                .put("preset.hardcore.text", "%s: slow machines, strong monsters and fast corruption. As the shared preset: rare veins.")
                .put("preset.custom.text", "%s: uses the numbers you set yourself.")
                .put("where", "Two sets of settings")
                .put("world", "World settings belong to one world. They cover machines, fluids, nodes, archives, corruption, combat, the Tarnish, the reactor and equipment, and most changes work at once.")
                .put("shared", "Shared settings have their own preset, called World generation preset. They cover ores, nodes in new land, vanilla recipes and Modular Arms. Changes to them need a restart, and only new chunks get different ores.")
                .put("switches", "You can also turn off node effects or only the harmful ones, locked recipes, shared research, corruption, node damage, mutated monsters, ravenous nodes, and reactor meltdowns or their block damage completely.");
    }

    private static void modularArms(Text t) {
        t.put("title", "Modular Arms")
                .put("intro", "Modular Arms is installed, so the two mods work together. The Weaponsmith's Manual has a chapter with the details.")
                .put("parts", "Lead, bronze, nickel, brass, silver, invar, electrum, aetherium, titanium, tungsten, steel, stainless steel, voidsteel, hushsteel, starbrass, emberbronze, cobalt, murkite, dusksilver, murksteel, hallowbrass, iridium, superalloy, dawnsteel, empyrium and ascendium all make tool parts.")
                .put("traits", "Aetherium, starbrass and empyrium parts repair themselves near a node. Voidsteel, murksteel and ascendium parts hit corrupted creatures harder.")
                .put("smeltery", "Smeltery")
                .put("melting", "Every metal that makes tool parts can be melted and cast. Titanium, tungsten, murkite, iridium and empyrium melt as ingots, not as ore or dust. The Smeltery can also make bronze, brass, invar and electrum.")
                .put("forged", "It cannot make steel, voidsteel, hushsteel, murksteel, dawnsteel or ascendium, which need the Aether Forge, or the newer alloys, which need the Alloy Kiln.")
                .put("fuel", "Liquid Aether is a hot, long-lasting fuel.")
                .put("cast_only", "Parts of aetherium, steel, voidsteel and the newer metals must be cast.")
                .put("power", "Power")
                .put("power_text", "Its generators, solar panels and batteries use FE. Conduits connect to them and trade 1 FE for 1 aether.");
    }
}
