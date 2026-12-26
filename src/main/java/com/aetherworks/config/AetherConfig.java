package com.aetherworks.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AetherConfig {
    public enum Gating { PRESET, ON, OFF }

    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec SERVER_SPEC;
    public static final ModConfigSpec CLIENT_SPEC;

    // Common
    public static final ModConfigSpec.EnumValue<Preset> GLOBAL_PRESET;
    public static final ModConfigSpec.EnumValue<Gating> RECIPE_GATING;
    public static final ModConfigSpec.BooleanValue MODULAR_ARMS;
    public static final ModConfigSpec.BooleanValue MODULAR_ARMS_TIERS;

    // Server
    public static final ModConfigSpec.EnumValue<Preset> PRESET;
    public static final ModConfigSpec.BooleanValue CORRUPTION;
    public static final ModConfigSpec.BooleanValue NODE_DEGRADES;
    public static final ModConfigSpec.BooleanValue MUTATED_MOBS;
    public static final ModConfigSpec.BooleanValue RAVENOUS_NODES;
    public static final ModConfigSpec.BooleanValue DISCHARGE_BLOCK_DAMAGE;
    public static final ModConfigSpec.BooleanValue LENS_FINDS_PLACED;
    public static final ModConfigSpec.BooleanValue OIL_DEPLETES;
    public static final ModConfigSpec.BooleanValue GAS_HAZARDS;
    public static final ModConfigSpec.BooleanValue BELTS_MOVE_CREATURES;
    public static final ModConfigSpec.BooleanValue RUSTLINGS_EAT_METAL;
    public static final ModConfigSpec.BooleanValue REACTOR_MELTDOWN;
    public static final ModConfigSpec.BooleanValue REACTOR_BLOCK_DAMAGE;
    public static final ModConfigSpec.BooleanValue KEEP_ITEMS_IN_CRUCIBLE;
    public static final ModConfigSpec.BooleanValue NODE_EFFECTS;
    public static final ModConfigSpec.BooleanValue HARMFUL_NODE_EFFECTS;
    public static final ModConfigSpec.BooleanValue RESEARCH_LOCKS;
    public static final ModConfigSpec.BooleanValue SHARED_RESEARCH;
    /** Asked at every transfer between aether and FE, so the flow changes at once. Conduits only look connected or not after the world is opened again. */
    public static final ModConfigSpec.BooleanValue FE_BRIDGE;
    /** Longest side of a giant tank or battery, walls included. Never more than {@link #VAULT_LIMIT}. */
    public static final ModConfigSpec.IntValue MAX_VAULT_SIZE;
    /** 30 x 30 x 30 inner blocks of 64,000 mB still fit an int. */
    public static final int VAULT_LIMIT = 32;

    // Client. Only read these on a client, where the file is loaded.
    public static final ModConfigSpec.IntValue BELT_ITEM_DISTANCE;
    public static final ModConfigSpec.IntValue BELT_MODEL_DISTANCE;
    public static final ModConfigSpec.IntValue BELT_ITEM_LIMIT;
    public static final ModConfigSpec.BooleanValue NODE_EFFECT_ICONS;
    public static final ModConfigSpec.BooleanValue JOURNAL_TOASTS;

    static {
        var c = new ModConfigSpec.Builder();
        GLOBAL_PRESET = c.comment("Preset for world generation and recipe gating. CUSTOM uses the worldgen values below.")
                .translation(key("globalPreset")).worldRestart().defineEnum("globalPreset", Preset.CHALLENGING);
        RECIPE_GATING = c.comment("Whether diamond gear and some key vanilla recipes need Aetherworks materials.",
                        "PRESET: off for RELAXED, on for everything else.")
                .translation(key("recipeGating")).worldRestart().defineEnum("recipeGating", Gating.PRESET);
        c.translation(key("section.worldgen")).push("worldgen");
        defineKnobs(c, "worldgen");
        c.pop();
        c.translation(key("section.modularArms")).push("modularArms");
        MODULAR_ARMS = c.comment("Connect to Modular Arms when it is installed.")
                .translation(key("modularArms.enabled")).worldRestart().define("enabled", true);
        MODULAR_ARMS_TIERS = c.comment("Tier 2 metals cannot be shaped in the Modular Arms part builder and must be cast.")
                .translation(key("modularArms.tierLimits")).worldRestart().define("tierLimits", true);
        c.pop();
        COMMON_SPEC = c.build();

        var s = new ModConfigSpec.Builder();
        PRESET = s.comment("Difficulty preset for this world. CUSTOM uses the individual values below.")
                .translation(key("preset")).defineEnum("preset", Preset.CHALLENGING);
        s.translation(key("section.features")).push("features");
        CORRUPTION = s.comment("Machines and damaged nodes corrupt the land.").translation(key("corruption")).define("corruption", true);
        NODE_DEGRADES = s.comment("Over-drained nodes can be permanently weakened.").translation(key("nodeDegradation")).define("nodeDegradation", true);
        MUTATED_MOBS = s.comment("Corrupted land spawns mutated mobs.").translation(key("mutatedMobs")).define("mutatedMobs", true);
        RAVENOUS_NODES = s.comment("Ravenous nodes pull in and hurt nearby creatures.").translation(key("ravenousNodes")).define("ravenousNodes", true);
        DISCHARGE_BLOCK_DAMAGE = s.comment("Volatile node discharges can break blocks.").translation(key("dischargeBlockDamage")).define("dischargeBlockDamage", false);
        LENS_FINDS_PLACED = s.comment("The Aether Lens also points to nodes that players have placed.").translation(key("lensFindsPlacedNodes")).define("lensFindsPlacedNodes", false);
        OIL_DEPLETES = s.comment("Wells give less as their oil field runs dry.").translation(key("oilDepletes")).define("oilDepletes", true);
        GAS_HAZARDS = s.comment("Chlorine that gets out poisons nearby creatures.").translation(key("gasHazards")).define("gasHazards", true);
        BELTS_MOVE_CREATURES = s.comment("Conveyor belts carry players and creatures.").translation(key("beltsMoveCreatures")).define("beltsMoveCreatures", true);
        RUSTLINGS_EAT_METAL = s.comment("Rustlings in the Tarnish eat metal items that lie on the ground.").translation(key("rustlingsEatMetal")).define("rustlingsEatMetal", false);
        REACTOR_MELTDOWN = s.comment("An Aether Reactor that overheats explodes. Otherwise it only ruins its core.").translation(key("reactorMeltdown")).define("reactorMeltdown", true);
        REACTOR_BLOCK_DAMAGE = s.comment("The blasts of a meltdown break blocks.").translation(key("reactorBlockDamage")).define("reactorBlockDamage", true);
        KEEP_ITEMS_IN_CRUCIBLE = s.comment("Players who die in the Crucible get their items back.").translation(key("keepItemsInCrucible")).define("keepItemsInCrucible", true);
        NODE_EFFECTS = s.comment("Nodes affect the players and crops near them.").translation(key("nodeEffects")).define("nodeEffects", true);
        HARMFUL_NODE_EFFECTS = s.comment("Volatile, tainted and ravenous nodes hinder players near them.").translation(key("harmfulNodeEffects")).define("harmfulNodeEffects", true);
        RESEARCH_LOCKS = s.comment("Some recipes and rituals need an entry of the journal first.").translation(key("researchLocks")).define("researchLocks", true);
        SHARED_RESEARCH = s.comment("Members of a team share what they learn.").translation(key("sharedResearch")).define("sharedResearch", true);
        FE_BRIDGE = s.comment("Machines, batteries and items of other mods that use FE can trade it with aether, one for one.").translation(key("feBridge")).define("feBridge", true);
        MAX_VAULT_SIZE = s.comment("Longest side of a giant tank or battery, walls included.").translation(key("maxVaultSize")).defineInRange("maxVaultSize", 24, 5, VAULT_LIMIT);
        s.pop();
        for (String section : new String[]{"machines", "fluids", "nodes", "corruption", "combat", "archive", "tarnish", "reactor", "equipment"}) {
            s.translation(key("section." + section)).push(section + "Multipliers");
            defineKnobs(s, section);
            s.pop();
        }
        SERVER_SPEC = s.build();

        var d = new ModConfigSpec.Builder();
        BELT_ITEM_DISTANCE = d.comment("Items on belts are drawn up to this many blocks away. 0 hides them.")
                .translation(key("beltItemDistance")).defineInRange("beltItemDistance", 48, 0, 96);
        BELT_MODEL_DISTANCE = d.comment("Up to this many blocks away, items on belts are drawn as full models. Farther ones are flat pictures.")
                .translation(key("beltModelDistance")).defineInRange("beltModelDistance", 12, 0, 48);
        BELT_ITEM_LIMIT = d.comment("Most items on belts drawn at once, nearest first.")
                .translation(key("beltItemLimit")).defineInRange("beltItemLimit", 4096, 256, 16384);
        NODE_EFFECT_ICONS = d.comment("Shows the node effects you are under at the edge of the screen.").translation(key("nodeEffectIcons")).define("nodeEffectIcons", true);
        JOURNAL_TOASTS = d.comment("Shows a note when an entry of the journal is finished.").translation(key("journalToasts")).define("journalToasts", true);
        CLIENT_SPEC = d.build();
    }

    private static void defineKnobs(ModConfigSpec.Builder b, String section) {
        for (Knob knob : Knob.values()) {
            if (!knob.section.equals(section)) continue;
            b.comment(knob.description + " Multiplier, used only when the preset is CUSTOM.",
                    "Relaxed " + knob.forPreset(Preset.RELAXED) + ", Challenging " + knob.forPreset(Preset.CHALLENGING)
                            + ", Hardcore " + knob.forPreset(Preset.HARDCORE)).translation(key(knob.key()));
            if (knob.isCommon()) b.worldRestart();
            knob.value = b.defineInRange(knob.key(), 1.0, 0.1, knob.max());
        }
    }

    public static String key(String name) {
        return "aetherworks.configuration." + name;
    }

    public static boolean recipeGating() {
        return switch (RECIPE_GATING.get()) {
            case ON -> true;
            case OFF -> false;
            case PRESET -> GLOBAL_PRESET.get() != Preset.RELAXED;
        };
    }

    private AetherConfig() {}
}
