package com.aetherworks.node;

/** The six flavours of aether a node can hold. */
public enum Essence {
    EMBER("Ember", 0xFF6A2B), TIDE("Tide", 0x3C8CFF), TERRA("Terra", 0x6FBF3A),
    GALE("Gale", 0xF4F1A6), LUMEN("Lumen", 0xFFFFFF), UMBRA("Umbra", 0x7A3FB5);

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final String displayName;
    public final int color;

    Essence(String displayName, int color) {
        this.displayName = displayName;
        this.color = color;
    }
}
