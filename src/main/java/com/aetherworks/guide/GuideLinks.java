package com.aetherworks.guide;

import com.aetherworks.research.Entry;

/** Which chapter of the guide says more about an entry of the journal. */
public final class GuideLinks {
    /** The id of a chapter in {@link GuideBook#chapters}. */
    public static String chapter(Entry entry) {
        return switch (entry.id()) {
            // Entries that the guide explains elsewhere than the rest of their chapter.
            case "conduits", "pipes" -> "pipes";
            case "alloys", "aetherium", "voidsteel" -> "materials";
            case "battery", "core", "tap", "infuser", "upgrade" -> "machines";
            case "slurry" -> "fluids";
            case "altar", "calmed" -> "rituals";
            case "six_shards", "hollow_engineer", "voidsteel_armour", "staff" -> "equipment";
            case "catalyst" -> "nodes";
            case "bulk_plan", "ore_plant" -> "plants";
            case "vault_plan", "giant_tank", "cells", "giant_battery" -> "vaults";
            case "motor", "engine", "plastic", "circuits", "resonance", "better_plastics", "logic", "motes", "miasma", "murksteel", "crystals", "six_motes",
                 "hallowbrass", "rare_earth", "quintessence", "horalite", "axiomite" -> "chemistry";
            case "memory", "busy_hands", "delegation" -> "autocrafting";
            case "last_well", "wellmaw" -> "wellmaw";
            case "gauge", "side_effects", "cleansed" -> "corruption";
            case "tarnish_life", "old_works" -> "tarnish";
            case "belts" -> "belts";
            default -> switch (entry.chapter()) {
                case FIRST_STEPS -> "start";
                case NODES, FIELD_NOTES -> "nodes";
                case FORGE -> "forge";
                case CHEMISTRY, FAR_ORES -> "chemistry";
                case OIL -> "oil";
                case ARCHIVE -> "archive";
                case TARNISH -> "tarnish";
                case CHAMBER -> "chamber";
                case REACTOR -> "reactor";
                case UNFINISHED -> "finale";
                case ASCENDANT -> "ascendant";
                case EVERWELL -> "everwell";
            };
        };
    }

    private GuideLinks() {}
}
