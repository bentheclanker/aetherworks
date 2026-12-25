package com.aetherworks.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class AetherConfig {
    public enum Gating { PRESET, ON, OFF }

    public static final ModConfigSpec COMMON_SPEC;
    public static final ModConfigSpec SERVER_SPEC;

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
        s.pop();
        for (String section : new String[]{"machines", "fluids", "nodes", "corruption", "combat"}) {
            s.translation(key("section." + section)).push(section + "Multipliers");
            defineKnobs(s, section);
            s.pop();
        }
        SERVER_SPEC = s.build();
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
