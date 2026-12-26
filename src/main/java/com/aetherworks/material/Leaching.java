package com.aetherworks.material;

import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.aetherworks.material.AetherMaterial.*;

/**
 * What acid makes of each crushed ore: its clean slurry, and a fixed amount of other metals.
 * The recipes, the guide and the tests all read this table.
 */
public record Leaching(AetherMaterial ore, AetherMaterial acid, List<Byproduct> byproducts) {
    /** Nuggets of another metal from one job. */
    public record Byproduct(AetherMaterial metal, int nuggets) {}

    /** One job turns this much crushed ore and acid into this much clean slurry. */
    public static final int CRUSHED = 4, ACID = 400, SLURRY = 1600;

    public static final List<Leaching> ALL = List.of(
            of(IRON, SULFURIC_ACID, new Byproduct(CHROMIUM, 4)),
            of(ZINC, SULFURIC_ACID, new Byproduct(MANGANESE, 4), new Byproduct(INDIUM, 1)),
            of(COPPER, SULFURIC_ACID, new Byproduct(GOLD, 1)),
            of(GOLD, SULFURIC_ACID, new Byproduct(SILVER, 2)),
            of(NICKEL, SULFURIC_ACID, new Byproduct(COBALT, 4), new Byproduct(PLATINUM, 1)),
            of(LEAD, SULFURIC_ACID, new Byproduct(BISMUTH, 4)),
            of(TIN, SULFURIC_ACID, new Byproduct(TANTALUM, 2)),
            of(ALUMINUM, SULFURIC_ACID, new Byproduct(GALLIUM, 2)),
            of(SILVER, SULFURIC_ACID),
            of(TITANIUM, SULFURIC_ACID, new Byproduct(ZIRCONIUM, 4)),
            of(TUNGSTEN, SULFURIC_ACID, new Byproduct(NIOBIUM, 2)),
            of(AETHERIUM, AQUA_AETHERIS),
            of(MURKITE, AQUA_AETHERIS),
            of(DUSKSILVER, AQUA_AETHERIS),
            of(IRIDIUM, NITRIC_ACID, new Byproduct(OSMIUM, 4)),
            of(EMPYRIUM, ALKAHEST));

    private static Leaching of(AetherMaterial ore, AetherMaterial acid, Byproduct... byproducts) {
        return new Leaching(ore, acid, List.of(byproducts));
    }

    /** Null if nothing dissolves it. */
    @Nullable
    public static Leaching of(AetherMaterial ore) {
        return ALL.stream().filter(l -> l.ore == ore).findFirst().orElse(null);
    }

    /** Path of its recipe. */
    public String recipeId() {
        return "leaching_vat/" + ore.id;
    }
}
