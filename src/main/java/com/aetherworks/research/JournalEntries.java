package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The content of the journal. Names without a namespace belong to this mod. A name that does not exist stops the game at
 * once, so nothing here can point to something that is gone.
 * <p>
 * Ids are saved with every world: a changed one belongs into {@link Journal#RENAMED}.
 */
final class JournalEntries {
    private static final String[] TARNISH_CREATURES = {"hushling", "lampback", "rustling", "slagwalker", "weeper"};
    private static final String[] BULK_ORES = {"tin", "lead", "zinc", "silver", "nickel", "aluminum", "aetherium", "sulfur", "salt", "fluorite", "monazite", "titanium", "tungsten",
            "pyrelith", "tideglass", "zephyrite"};

    private final List<Draft> drafts = new ArrayList<>();
    private Chapter chapter;

    static List<Entry> all() {
        JournalEntries book = new JournalEntries();
        book.write();
        return book.drafts.stream().map(Draft::entry).toList();
    }

    private void write() {
        chapter = Chapter.FIRST_STEPS;
        main("ores").items("minecraft:raw_copper", "raw_tin", "minecraft:raw_iron").gives("minecraft:torch", 16);
        main("bronze", "ores").items("bronze_ingot").gives("minecraft:raw_copper", 6).proof("bronze");
        main("frame", "bronze").items("machine_frame").gives("minecraft:iron_ingot", 4).proof("machine_frame");
        main("burner", "frame").items("aether_burner", "crusher").gives("minecraft:coal", 8).proof("burner", "crusher");
        main("kiln", "burner").items("alloy_kiln").gives("minecraft:raw_copper", 6).proof("kiln");
        main("press", "kiln").items("press", "plate_die", "wire_die").gives("minecraft:iron_ingot", 4).proof("press");
        main("conduits", "press").items("aether_wrench", "aether_conduit").gives("minecraft:redstone", 4).proof("conduit");
        main("alloys", "conduits").items("brass_ingot", "invar_ingot", "electrum_ingot").gives("minecraft:coal", 16).perk(Perk.DEFT_HANDS).proof("alloys");
        side("battery", "alloys").items("battery").gives("minecraft:redstone", 4).proof("battery");

        chapter = Chapter.NODES;
        main("lens", "alloys").items("rod_die", "aether_lens").icon("aether_lens").gives("minecraft:torch", 16).proof("lens");
        main("first_node", "lens").goals(node()).gives(10);
        main("aetherium", "lens").goals(ore("aetherium")).gives("minecraft:amethyst_shard", 4).proof("aetherium");
        main("core", "aetherium", "first_node").items("aether_core").gives("minecraft:amethyst_shard", 4).unlocks("node_tap").proof("core");
        main("tap", "core").items("node_tap", "liquid_aether_bucket").gives("aether_conduit", 4).unlocks("infuser", "node_jar").proof("tap");
        main("infuser", "tap").items("infuser", "umbra_shard").gives("minecraft:amethyst_shard", 4).proof("infuser");
        main("altar", "infuser").items("ritual_altar", "ritual_pedestal").gives("minecraft:amethyst_shard", 4).proof("altar");
        main("slurry", "infuser").items("gear_die", "slurry_mixer", "slurry_washer", "crystalliser").icon("crystalliser").gives("minecraft:raw_iron", 8).proof("slurry");
        side("jar", "tap").items("node_jar").gives(10).proof("jar");
        side("upgrade", "infuser").goals(any(item("speed_upgrade"), item("efficiency_upgrade"), item("conduit_upgrade"))).gives("minecraft:lapis_lazuli", 4).proof("upgrade");

        chapter = Chapter.FORGE;
        main("forge_plan", "infuser").items("forge_casing").goals(some(2, "essences", essences())).gives("minecraft:brick", 8).unlocks("aether_forge");
        main("steel", "forge_plan").items("aether_forge", "forge_vent", "steel_ingot").icon("steel_ingot").gives("minecraft:coal", 16).proof("forge");
        main("voidsteel", "steel").items("voidsteel_ingot").gives("minecraft:amethyst_shard", 4);
        main("six_shards", "voidsteel", "altar").items("ember_shard", "tide_shard", "terra_shard", "gale_shard", "lumen_shard", "umbra_shard").goals(some(4, "essences", essences()))
                .gives(30).unlocks("hollow_summoning");
        main("hollow_engineer", "six_shards").milestone().goals(any(advancement("hollow_engineer", "hollow_core"), item("hollow_core"))).gives(100).proof("hollow_engineer");
        side("voidsteel_armour", "voidsteel").goals(advancement("voidsteel_armour", "voidsteel_chestplate")).gives(50).proof("voidsteel_armour");
        side("staff", "steel").items("aether_staff").gives(20).proof("staff");
        side("catalyst", "rift_theory").items("node_catalyst").gives(30).proof("catalyst");

        chapter = Chapter.CHEMISTRY;
        main("rubber", "steel").goals(ore("sulfur")).items("rubber_gasket").icon("rubber_gasket").gives("minecraft:slime_ball", 4).unlocks("chemical_reactor");
        main("reactions", "rubber").items("chemical_reactor").gives("minecraft:redstone", 4).proof("reactor_chem");
        main("gases", "reactions").items("gear_die", "electrolyser", "air_separator").icon("air_separator").gives("minecraft:copper_ingot", 4);
        main("acid", "gases").items("sulfuric_acid_bucket").gives(20).proof("acid");
        main("leaching", "acid", "slurry").items("leaching_vat", "chromium_nugget").gives("minecraft:raw_iron", 8).proof("byproduct");
        main("stainless", "leaching").items("stainless_steel_ingot").gives("minecraft:coal", 16);
        main("salt_water", "gases").goals(ore("salt")).items("magnesium_nugget", "caustic_soda_dust").gives(20);
        main("titanium", "salt_water", "stainless").goals(ore("titanium")).items("titanium_ingot").icon("titanium_ingot").gives(30).proof("titanium");
        main("tungsten", "titanium").goals(ore("tungsten")).items("tungsten_ingot").icon("tungsten_ingot").gives(20);

        chapter = Chapter.OIL;
        main("motor", "tungsten").items("aether_motor").gives("minecraft:copper_ingot", 6);
        main("prospecting", "motor").items("ley_sounder", "drill_head").gives(30).unlocks("pumpjack");
        main("crude_oil", "prospecting").items("pumpjack", "plant_casing", "plant_port", "well_pipe", "fluid_pipe").goals(study("crude_oil_bucket")).gives(40).unlocks("refinery");
        main("refinery", "crude_oil").items("refinery", "ember_coil", "fraction_tray").gives(30).proof("refinery");
        main("plastic", "refinery").items("catalyst_bed", "polyethylene_sheet").icon("polyethylene_sheet").gives(30).proof("plastic");
        main("circuits", "plastic").items("etched_circuit").gives("minecraft:quartz", 4);
        main("resonance", "circuits").items("resonant_circuit").gives(20);
        side("engine", "refinery").items("fuel_engine").gives("minecraft:cooked_beef", 8);
        side("bulk_plan", "circuits").goals(some(8, "ores", Stream.of(BULK_ORES).map(JournalEntries::ore).toList())).gives(20).unlocks("ore_plant");
        side("ore_plant", "bulk_plan").items("ore_plant", "ore_drum").gives(30).proof("ore_plant");
        side("vault_plan", "circuits").items("vault_casing", "portable_tank").gives(20).unlocks("tank_controller");
        side("giant_tank", "vault_plan").items("tank_controller", "vault_valve").gives(30).proof("giant_tank");
        side("cells", "resonance", "vault_plan").items("charge_cell").gives(20).unlocks("battery_controller");
        side("giant_battery", "cells").items("battery_controller", "battery_terminal").gives(30).proof("giant_battery");

        chapter = Chapter.ARCHIVE;
        main("better_plastics", "circuits").items("solder_ingot", "polyvinyl_sheet", "epoxy_bucket").icon("polyvinyl_sheet").gives(20);
        main("logic", "better_plastics").items("logic_core").gives(30).unlocks("archive_heart");
        side("archive", "logic").items("archive_heart", "archive_shelf", "memory_crystal_4k").gives(50).perk(Perk.LONG_ARM).proof("total_recall");
        side("desk", "archive").items("archive_desk").gives(30).proof("archive_desk");
        side("doors", "desk").items("archive_intake", "archive_dispatcher").gives("minecraft:redstone", 8);
        side("memory", "desk", "treasures", "motes").items("mnemosite_crystal").goals(block("dead_conduit")).gives(20).unlocks("crafting_archive_desk", "archive_assembler", "archive_foreman");
        side("busy_hands", "memory").items("blueprint", "crafting_archive_desk", "archive_assembler").icon("archive_assembler").gives("minecraft:paper", 8).unlocks("pocket_archive")
                .proof("crafting_archive_desk");
        side("delegation", "busy_hands").goals(advancement("delegation", "archive_foreman")).gives(60).unlocks("planning_core").proof("delegation");
        side("pocket", "busy_hands").items("pocket_archive").gives(20).proof("pocket_archive");

        chapter = Chapter.TARNISH;
        main("rift_theory", "hollow_engineer").goals(type(NodeType.TAINTED)).gives(30).unlocks("rift_anchor", "rift_anchor_from_murkite", "node_catalyst", "open_rift");
        main("other_side", "rift_theory").milestone().goals(any(item("rift_anchor"), advancement("other_side", "tarnstone")), advancement("other_side", "tarnstone")).gives(60).proof("other_side");
        main("murkite", "other_side", "slurry").goals(ore("murkite")).items("murkite_ingot").icon("murkite_ingot").gives("minecraft:coal", 16);
        main("treasures", "murkite").goals(ore("dusksilver"), ore("vexalite"), ore("hollowite")).gives(40);
        main("motes", "murkite").items("aether_salt_dust", "ember_mote").icon("ember_mote").gives(20);
        main("miasma", "murkite", "reactions").items("miasma_bucket").gives(20);
        main("murksteel", "motes", "miasma").items("murksteel_ingot").gives(40).perk(Perk.SURE_FOOT);
        main("last_well", "treasures", "murksteel").items("rift_compass").goals(some(2, "creatures", creatures())).gives("minecraft:arrow", 16).unlocks("well_offering");
        main("wellmaw", "last_well").milestone().goals(any(item("well_offering"), advancement("wellmaw", "wellmaw_trophy"), item("wellbone")), block("well_seal", "well_offering"),
                any(advancement("wellmaw", "wellmaw_trophy"), item("wellbone"))).icon("wellmaw_trophy").gives(100).proof("wellmaw");

        chapter = Chapter.CHAMBER;
        main("hallowbrass", "treasures", "motes", "resonance").items("hallowbrass_plate").gives(20);
        main("rare_earth", "hallowbrass").goals(ore("monazite")).items("neodymium_nugget").icon("neodymium_nugget").gives(20);
        main("optics", "rare_earth", "murksteel").items("focus_lens").goals(some(3, "types", types(NodeType.values()))).gives(30).unlocks("node_chamber");
        main("chamber", "optics").items("node_chamber", "chamber_focus", "chamber_casing", "chamber_window").gives(60);
        main("safe_hands", "chamber").milestone().items("stillwater_bucket").goals(advancement("safe_hands", "node_chamber")).gives(50).perk(Perk.GENTLE_HANDS).proof("safe_hands");

        chapter = Chapter.FAR_ORES;
        main("far_ores", "wellmaw").goals(ore("iridium"), ore("empyrium"), ore("nullite")).gives(50);
        main("sinter", "far_ores").items("iridium_ingot", "empyrium_ingot").gives(20);
        main("osmium", "sinter", "tungsten").items("nitric_acid_bucket", "osmium_nugget").icon("osmium_nugget").gives(20);
        main("dawnsteel", "osmium", "hallowbrass").items("dawnsteel_ingot").gives(30);
        main("superalloy", "osmium", "rare_earth").items("superalloy_ingot").gives(30);
        main("eclipse", "far_ores", "gases").items("blackfire_bucket", "eclipsite_crystal").icon("eclipsite_crystal").gives(30);
        main("winterbreath", "far_ores", "gases").items("stillwater_bucket", "winterbreath_bucket").icon("winterbreath_bucket").gives(30);
        main("coil", "winterbreath", "osmium", "plastic").items("mirrorsteel_ingot", "superconducting_coil").icon("superconducting_coil").gives(40);

        chapter = Chapter.REACTOR;
        main("walls", "dawnsteel", "superalloy", "eclipse").items("reactor_casing", "reactor_window", "reactor_port").gives(30);
        main("reactor_plan", "walls", "coil", "logic").items("control_rod", "display_panel").gives(40).unlocks("reactor_core", "aether_reactor");
        main("reactor", "reactor_plan").items("aether_reactor", "reactor_core", "reactor_coil", "reactor_vent").gives(40);
        main("heavy_fuel", "reactor").items("heavy_aetherium_ingot", "fuel_cell").icon("fuel_cell").gives(40);
        main("burn", "heavy_fuel").milestone().goals(advancement("controlled_burn", "aether_reactor")).gives(100).proof("controlled_burn");
        main("ascendium", "burn").goals(study("aether_plasma_bucket")).items("ascendium_ingot").icon("ascendium_ingot").gives(50).unlocks("aether_ring").proof("ascendium");
        side("ring", "ascendium").items("aether_ring").gives(30);
        side("quench", "heavy_fuel").items("quench_charge").gives(20);

        chapter = Chapter.UNFINISHED;
        main("quintessence", "ascendium").items("quintessence_mote").gives(40);
        main("crucible_plan", "quintessence", "wellmaw", "eclipse").goals(any(entity("hollow_engineer"), study("hollow_core")), any(entity("wellmaw"), study("wellbone")))
                .icon("crucible_key").gives(30).unlocks("crucible_key", "ascend");
        main("crucible_offerings", "crucible_plan").items("crucible_key", "ascendium_plate", "murksteel_plate").goals(any(ritual("ascend"), crucible())).icon("ritual_altar")
                .gives("minecraft:cooked_beef", 16);
        main("crucible", "crucible_offerings").goals(crucible()).gives(40);
        main("unfinished", "crucible").milestone().goals(any(advancement("unfinished", "unfinished_trophy"), item("unfinished_plate"))).gives(100).proof("unfinished");

        chapter = Chapter.ASCENDANT;
        main("horalite", "ascendium").items("coronium_bucket", "horalite_crystal").icon("horalite_crystal").gives(40).unlocks("ascendant_core");
        main("ascendant_core", "horalite").items("stillgold_wire", "ascendant_core").icon("ascendant_core").gives(50);
        side("ascendant_plan", "unfinished", "ascendant_core").goals(any(entity("unfinished"), study("unfinished_plate"))).icon("unfinished_plate").gives(50)
                .unlocks("ascendant_crown", "ascendant_plate", "ascendant_greaves", "ascendant_boots", "ascendant_tool", "ascendant_staff");
        side("four_pieces", "ascendant_plan").items("starweave_fiber", "soarstone_crystal", "ascendant_crown", "ascendant_plate", "ascendant_greaves", "ascendant_boots").icon("ascendant_plate").gives(100);
        side("flight", "four_pieces").goals(advancement("off_the_ground", "flight_core")).gives(100).proof("off_the_ground");
        side("one_for_all", "ascendant_plan").goals(any(item("ascendant_tool"), item("ascendant_staff"))).gives(40);

        chapter = Chapter.EVERWELL;
        main("axiomite", "unfinished", "horalite").items("axiomite_crystal").gives(60);
        main("great_node", "safe_hands", "axiomite").items("node_jar").goals(any(greatNode(), ritual("everwell"), item("everwell"))).gives(60).unlocks("everwell");
        main("everwell_offerings", "great_node", "ascendant_core").goals(any(ritual("everwell"), item("everwell"))).gives(60);
        main("everwell", "everwell_offerings").milestone().goals(any(advancement("nothing_left_to_prove", "everwell"), item("everwell"))).gives(100).proof("nothing_left_to_prove");
        side("everfull", "everwell").goals(event(Facts.EVERFULL, "axiomite_crystal")).gives(50);

        chapter = Chapter.FIELD_NOTES;
        side("six_lights", "first_node").goals(some(Essence.values().length, "essences", essences())).icon("lumen_shard").gives(50).perk(Perk.FAR_SIGHT);
        side("calm_nodes", "first_node").goals(type(NodeType.STABLE), type(NodeType.BRIGHT), type(NodeType.FADING)).gives(20).perk(Perk.QUICK_STUDY);
        side("troubled_nodes", "first_node").goals(some(2, "troubled", types(NodeType.VOLATILE, NodeType.TAINTED, NodeType.RAVENOUS))).gives(30).perk(Perk.THICK_SKIN);
        side("calmed", "altar").goals(event(Facts.STABILISED, "ritual_altar")).gives(20);
        side("crystals", "infuser").goals(any(item("pyrelith_crystal"), item("tideglass_crystal"), item("zephyrite_crystal"))).gives("minecraft:amethyst_shard", 4);
        side("six_motes", "motes").items("ember_mote", "tide_mote", "terra_mote", "gale_mote", "lumen_mote", "umbra_mote").icon("tide_mote").gives(50).proof("six_motes");
        side("gauge", "lens").items("corruption_gauge", "cleansing_salt").gives("minecraft:bone_meal", 4).proof("gauge");
        side("side_effects", "gauge").goals(entity("aether_thrall"), entity("shardling")).gives(30).proof("mutant");
        side("cleansed", "gauge", "altar").goals(event(Facts.CLEANSED, "cleansing_salt")).gives(20).perk(Perk.CLEAN_LUNGS);
        side("tarnish_life", "other_side").goals(some(TARNISH_CREATURES.length, "creatures", creatures())).gives(60).perk(Perk.SOFT_STEP);
        side("old_works", "other_side").goals(block("rust_plate"), block("dead_conduit"), block("hushwood_log")).gives(30);
        side("pipes", "conduits").items("item_pipe", "pipe_filter", "fluid_pipe").gives("minecraft:iron_nugget", 8);
        side("belts", "conduits").items("gear_die", "conveyor_belt", "belt_loader").icon("conveyor_belt").gives("minecraft:leather", 1).proof("belt");
    }

    // ---- Entries ----

    /** On the way to the Everwell. */
    private Draft main(String id, String... parents) {
        return new Draft(id, false, parents);
    }

    private Draft side(String id, String... parents) {
        return new Draft(id, true, parents);
    }

    private final class Draft {
        private final String id;
        private final boolean side;
        private final Chapter in = chapter;
        private final List<String> parents;
        private final List<Goal> goals = new ArrayList<>();
        private final List<ResourceLocation> unlocks = new ArrayList<>();
        private List<String> proofs = List.of();
        private Reward reward = new Reward(ItemStack.EMPTY, 0);
        private boolean milestone;
        @Nullable private ItemStack icon;
        @Nullable private Perk perk;

        Draft(String id, boolean side, String... parents) {
            this.id = id;
            this.side = side;
            this.parents = List.of(parents);
            drafts.add(this);
        }

        Draft goals(Goal... more) {
            goals.addAll(Arrays.asList(more));
            return this;
        }

        Draft items(String... names) {
            for (String name : names) goals.add(item(name));
            return this;
        }

        /** Without this, the picture of the first goal is used. */
        Draft icon(String item) {
            icon = stack(item);
            return this;
        }

        Draft gives(String item, int count) {
            reward = new Reward(stack(item).copyWithCount(count), 0);
            return this;
        }

        Draft gives(int experience) {
            reward = new Reward(ItemStack.EMPTY, experience);
            return this;
        }

        Draft unlocks(String... recipes) {
            for (String recipe : recipes) unlocks.add(Aetherworks.id(recipe));
            return this;
        }

        Draft perk(Perk perk) {
            this.perk = perk;
            return this;
        }

        Draft proof(String... advancements) {
            proofs = List.of(advancements);
            return this;
        }

        Draft milestone() {
            milestone = true;
            return this;
        }

        Entry entry() {
            return new Entry(id, in, side, milestone, icon != null ? icon : picture(goals.getFirst()), parents, goals, reward, unlocks, perk, proofs);
        }
    }

    private static ItemStack picture(Goal goal) {
        return switch (goal) {
            case Goal.Fact fact -> fact.icon();
            case Goal.Some some -> some.facts().getFirst().icon();
        };
    }

    // ---- Goals ----

    private static Goal.Fact item(String name) {
        ItemStack stack = stack(name);
        return new Goal.Fact(Facts.item(id(name).toString()), stack, stack.getHoverName());
    }

    private static Goal.Fact study(String name) {
        ItemStack stack = stack(name);
        return new Goal.Fact(Facts.study(id(name).toString()), stack, text("study", stack.getHoverName()));
    }

    private static Goal.Fact node() {
        return new Goal.Fact(Facts.NODE, new ItemStack(NodeFeatureContent.GOOD_NODE.get()), text("node"));
    }

    private static Goal.Fact greatNode() {
        return new Goal.Fact(Facts.GREAT_NODE, new ItemStack(NodeFeatureContent.JAR.get()), text("great_node", EverwellContent.NODE_TYPE.label(), String.format(Locale.ROOT, "%,d", EverwellContent.NODE_CAPACITY)));
    }

    private static Goal.Fact type(NodeType type) {
        ItemLike look = type.troubled ? NodeFeatureContent.BAD_NODE.get() : NodeFeatureContent.GOOD_NODE.get();
        return new Goal.Fact(Facts.nodeType(type.id), new ItemStack(look), text("type", type.label()));
    }

    private static List<Goal.Fact> types(NodeType... types) {
        return Stream.of(types).map(JournalEntries::type).toList();
    }

    private static List<Goal.Fact> essences() {
        return Stream.of(Essence.values()).map(e -> new Goal.Fact(Facts.essence(e.id), new ItemStack(ModItems.essenceShard(e)),
                text("essence", Component.translatable("essence.aetherworks." + e.id).withColor(e.color)))).toList();
    }

    private static Goal.Fact ore(String name) {
        AetherMaterial material = AetherMaterial.valueOf(name.toUpperCase(Locale.ROOT));
        Form rock = Stream.of(Form.values()).filter(form -> form.isOreBlock() && material.has(form)).findFirst().orElseThrow();
        ItemStack stack = new ItemStack(MaterialItems.item(material, rock));
        return new Goal.Fact(Facts.ore(name), stack, text("study", stack.getHoverName()));
    }

    private static Goal.Fact entity(String name) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(Aetherworks.id(name)).orElseThrow(() -> new IllegalStateException("no creature " + name));
        return new Goal.Fact(Facts.entity(name), stack(name + "_spawn_egg"), text("study", type.getDescription()));
    }

    private static List<Goal.Fact> creatures() {
        return Stream.of(TARNISH_CREATURES).map(JournalEntries::entity).toList();
    }

    private static Goal.Fact block(String name) {
        return block(name, name);
    }

    /** @param picture an item, for a block that has none of its own */
    private static Goal.Fact block(String name, String picture) {
        var block = BuiltInRegistries.BLOCK.getOptional(Aetherworks.id(name)).orElseThrow(() -> new IllegalStateException("no block " + name));
        return new Goal.Fact(Facts.block(name), stack(picture), text("study", block.getName()));
    }

    /** The advancement aetherworks:progress/(name). The text says what to do for it. */
    private static Goal.Fact advancement(String name, String picture) {
        return new Goal.Fact(Facts.advancement(name), stack(picture), text("advancement." + name));
    }

    private static Goal.Fact crucible() {
        return new Goal.Fact(Facts.CRUCIBLE, stack("crucible_key"), text("crucible"));
    }

    private static Goal.Fact ritual(String name) {
        return new Goal.Fact(Facts.ritual(name), stack("ritual_altar"), text("ritual", RitualContent.ritualName(Aetherworks.id(name))));
    }

    /** @param fact one of the constants of {@link Facts} that begin with "event:" */
    private static Goal.Fact event(String fact, String picture) {
        return new Goal.Fact(fact, stack(picture), text(fact.replace(':', '.')));
    }

    private static Goal any(Goal.Fact... facts) {
        Component text = facts[0].text();
        for (int i = 1; i < facts.length; i++) text = text("either", text, facts[i].text());
        return new Goal.Some(1, List.of(facts), text);
    }

    private static Goal some(int needed, String key, List<Goal.Fact> facts) {
        return new Goal.Some(needed, facts, text("some." + key, needed));
    }

    // ---- Help ----

    private static Component text(String key, Object... args) {
        return Component.translatable("journal.aetherworks.goal." + key, args);
    }

    private static ResourceLocation id(String name) {
        return name.indexOf(':') >= 0 ? ResourceLocation.parse(name) : Aetherworks.id(name);
    }

    private static ItemStack stack(String name) {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(id(name)).orElseThrow(() -> new IllegalStateException("no item " + name)));
    }
}
