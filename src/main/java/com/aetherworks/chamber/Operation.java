package com.aetherworks.chamber;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What the chamber can do with a node. The figures are those before the world's settings, upgrades and essences. */
public enum Operation {
    MERGE(8, 600, 2_000, 4_000, 0),
    GROW(2, 400, 1_500, 2_000, 0),
    RESHAPE(6, 600, 2_000, 2_000, 1_000),
    SHIFT(2, 300, 1_000, 500, 0),
    MEND(0, 400, 1_500, 4_000, 0);

    /** Every operation is cooled with this much stillwater in each 100 ticks. */
    public static final int STILLWATER = 250;

    public final String id = name().toLowerCase(Locale.ROOT);
    /** Chance in 100 that it goes wrong, for a small node that is not troubled. */
    public final int risk;
    public final int time;
    /** Aether in each tick. */
    public final int energy;
    public final int liquidAether, radiance;

    Operation(int risk, int time, int energy, int liquidAether, int radiance) {
        this.risk = risk;
        this.time = time;
        this.energy = energy;
        this.liquidAether = liquidAether;
        this.radiance = radiance;
    }

    public int stillwater() {
        return STILLWATER * time / 100;
    }

    public Component text() {
        return Component.translatable("gui.aetherworks.chamber.operation." + id);
    }

    public Component hint() {
        return Component.translatable("gui.aetherworks.chamber.operation." + id + ".hint");
    }
}
