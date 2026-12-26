package com.aetherworks.node.aura;

import com.aetherworks.node.Essence;

/** Which node effect of each essence somebody is under. Two bits for each essence. */
public record AuraState(int packed) {
    public static final AuraState EMPTY = new AuraState(0);
    private static final AuraLevel[] LEVELS = AuraLevel.values();

    public AuraLevel level(Essence essence) {
        return LEVELS[packed >>> 2 * essence.ordinal() & 3];
    }

    public AuraState with(Essence essence, AuraLevel level) {
        int shift = 2 * essence.ordinal();
        return new AuraState(packed & ~(3 << shift) | level.ordinal() << shift);
    }
}
