package com.aetherworks.machine;

import net.minecraft.util.StringRepresentable;

/** Everything that differs between machines: slots, tanks, buffer size and behaviour. */
public enum MachineType implements StringRepresentable {
    AETHER_BURNER("Aether Burner", Kind.GENERATOR, 1, 1, 0, 0, 0, 40_000),
    CRUSHER("Crusher", Kind.RECIPE, 1, 1, 2, 0, 0, 20_000),
    ALLOY_KILN("Alloy Kiln", Kind.RECIPE, 1, 3, 1, 0, 0, 20_000),
    PRESS("Press", Kind.RECIPE, 1, 2, 1, 0, 0, 20_000),
    BATTERY("Aether Battery", Kind.BATTERY, 1, 1, 0, 0, 0, 1_000_000),
    NODE_TAP("Node Tap", Kind.TAP, 2, 0, 1, 0, 1, 100_000),
    INFUSER("Infuser", Kind.RECIPE, 2, 3, 1, 1, 0, 60_000),
    SLURRY_MIXER("Slurry Mixer", Kind.RECIPE, 2, 1, 0, 1, 1, 40_000),
    SLURRY_WASHER("Slurry Washer", Kind.RECIPE, 2, 0, 0, 2, 2, 40_000),
    CRYSTALLISER("Crystalliser", Kind.RECIPE, 2, 0, 1, 1, 0, 40_000),
    PURIFIER("Purifier", Kind.PURIFIER, 2, 0, 1, 1, 1, 60_000),
    AETHER_FORGE("Aether Forge", Kind.RECIPE, 2, 3, 1, 1, 0, 200_000);

    public enum Kind { RECIPE, GENERATOR, BATTERY, TAP, PURIFIER }

    public static final int TANK_CAPACITY = 8000;
    public static final int UPGRADES = 2;

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final String displayName;
    public final Kind kind;
    public final int tier, itemsIn, itemsOut, tanksIn, tanksOut, energy;

    MachineType(String displayName, Kind kind, int tier, int itemsIn, int itemsOut, int tanksIn, int tanksOut, int energy) {
        this.displayName = displayName;
        this.kind = kind;
        this.tier = tier;
        this.itemsIn = itemsIn;
        this.itemsOut = itemsOut;
        this.tanksIn = tanksIn;
        this.tanksOut = tanksOut;
        this.energy = energy;
    }

    public int slots() {
        return itemsIn + itemsOut + UPGRADES + 1;
    }

    public int firstUpgrade() {
        return itemsIn + itemsOut;
    }

    /** The last slot, for the essence shards that give the machine a bonus. */
    public int essenceSlot() {
        return firstUpgrade() + UPGRADES;
    }

    public int tanks() {
        return tanksIn + tanksOut;
    }

    /** Sources push their aether out and never accept it back through the network. */
    public boolean isSource() {
        return kind == Kind.GENERATOR || kind == Kind.TAP;
    }

    public boolean isMultiblock() {
        return this == AETHER_FORGE;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
