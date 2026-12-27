package com.aetherworks.machine;

import net.minecraft.util.StringRepresentable;

/** Everything that differs between machines: slots, tanks, buffer size and behaviour. */
public enum MachineType implements StringRepresentable {
    AETHER_BURNER("Aether Burner", Kind.GENERATOR, 1, 1, 0, 0, 0, 40_000),
    CRUSHER("Crusher", Kind.RECIPE, 1, 1, 2, 0, 0, 20_000),
    ALLOY_KILN("Alloy Kiln", Kind.RECIPE, 1, 3, 1, 0, 0, 20_000),
    PRESS("Press", Kind.RECIPE, 1, 2, 1, 0, 0, 20_000, true),
    BATTERY("Aether Battery", Kind.BATTERY, 1, 1, 0, 0, 0, 1_000_000),
    NODE_TAP("Node Tap", Kind.TAP, 2, 0, 1, 0, 1, 100_000),
    INFUSER("Infuser", Kind.RECIPE, 2, 3, 1, 1, 0, 60_000),
    SLURRY_MIXER("Slurry Mixer", Kind.RECIPE, 2, 1, 0, 1, 1, 40_000),
    SLURRY_WASHER("Slurry Washer", Kind.RECIPE, 2, 0, 0, 2, 2, 40_000),
    CRYSTALLISER("Crystalliser", Kind.RECIPE, 2, 0, 1, 1, 0, 40_000),
    PURIFIER("Purifier", Kind.PURIFIER, 2, 0, 1, 1, 1, 60_000),
    AETHER_FORGE("Aether Forge", Kind.RECIPE, 2, 3, 1, 1, 0, 200_000),
    LEACHING_VAT("Leaching Vat", Kind.RECIPE, 2, 1, 3, 1, 1, 60_000),
    CENTRIFUGE("Centrifuge", Kind.RECIPE, 2, 1, 3, 1, 1, 40_000),
    CHEMICAL_REACTOR("Chemical Reactor", Kind.RECIPE, 2, 3, 1, 2, 1, 60_000, true),
    ELECTROLYSER("Electrolyser", Kind.RECIPE, 2, 3, 2, 1, 2, 100_000, true),
    AIR_SEPARATOR("Air Separator", Kind.RECIPE, 2, 1, 0, 0, 2, 60_000, true),
    FUEL_ENGINE("Fuel Engine", Kind.ENGINE, 2, 0, 0, 1, 0, 200_000),
    AETHER_FURNACE("Aether Furnace", Kind.RECIPE, 1, 1, 1, 0, 0, 20_000);

    public enum Kind { RECIPE, GENERATOR, BATTERY, TAP, PURIFIER, ENGINE }

    public static final int TANK_CAPACITY = 8000;
    /** Upgrade slots of a plant, and of a machine that was never raised. */
    public static final int UPGRADES = 2;
    /** How often a machine can be raised. Each time gives one more upgrade slot. */
    public static final int MAX_LEVEL = 3;
    /** How many hundredths faster a machine is for each level. A job still costs the same. */
    public static final int SPEED_PER_LEVEL = 20;

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final String displayName;
    public final Kind kind;
    public final int tier, itemsIn, itemsOut, tanksIn, tanksOut, energy;
    /** Whether the last input slot holds something that chooses the recipe and is not used up, such as a die or an electrode. */
    public final boolean catalyst;

    MachineType(String displayName, Kind kind, int tier, int itemsIn, int itemsOut, int tanksIn, int tanksOut, int energy) {
        this(displayName, kind, tier, itemsIn, itemsOut, tanksIn, tanksOut, energy, false);
    }

    MachineType(String displayName, Kind kind, int tier, int itemsIn, int itemsOut, int tanksIn, int tanksOut, int energy, boolean catalyst) {
        this.displayName = displayName;
        this.kind = kind;
        this.tier = tier;
        this.itemsIn = itemsIn;
        this.itemsOut = itemsOut;
        this.tanksIn = tanksIn;
        this.tanksOut = tanksOut;
        this.energy = energy;
        this.catalyst = catalyst;
    }

    public int slots() {
        return essenceSlot() + 1 + MAX_LEVEL;
    }

    public int firstUpgrade() {
        return itemsIn + itemsOut;
    }

    /** The slot for the essence shards that give the machine a bonus. The upgrade slots of higher levels follow it, so that older machines keep everything in its place. */
    public int essenceSlot() {
        return firstUpgrade() + UPGRADES;
    }

    /** All upgrade slots, also those that a machine of a lower level does not have yet. */
    public int[] upgradeSlots() {
        int[] slots = new int[UPGRADES + MAX_LEVEL];
        for (int i = 0; i < slots.length; i++) slots[i] = i < UPGRADES ? firstUpgrade() + i : essenceSlot() + 1 + i - UPGRADES;
        return slots;
    }

    /** The level at which a machine has that slot. */
    public int levelOf(int slot) {
        return Math.max(0, slot - essenceSlot());
    }

    /** Buffers and tanks hold as many times more at that level. */
    public static int storage(int level) {
        return 1 + level;
    }

    public int tanks() {
        return tanksIn + tanksOut;
    }

    /** Sources push their aether out and never accept it back through the network. */
    public boolean isSource() {
        return kind == Kind.GENERATOR || kind == Kind.TAP || kind == Kind.ENGINE;
    }

    /** Runs the smelting recipes of the vanilla furnace instead of recipes of its own. */
    public boolean smelts() {
        return this == AETHER_FURNACE;
    }

    public boolean isMultiblock() {
        return this == AETHER_FORGE;
    }

    @Override
    public String getSerializedName() {
        return id;
    }
}
