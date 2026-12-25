package com.aetherworks.corruption;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** How bad a chunk is, named after the worst effect active there. */
public enum CorruptionStage {
    CLEAR(0), HAZE(Corruption.HAZE), CROPS(Corruption.CROPS), MUTATION(Corruption.MUTATION), DAMAGE(Corruption.DAMAGE);

    /** A stage is only left once the value is this far below it, so hovering on the edge does not repeat warnings. */
    private static final float MARGIN = 15f;

    public final float from;

    CorruptionStage(float from) {
        this.from = from;
    }

    public static CorruptionStage of(float value) {
        CorruptionStage result = CLEAR;
        for (CorruptionStage stage : values()) if (value >= stage.from) result = stage;
        return result;
    }

    public static CorruptionStage of(float value, CorruptionStage previous) {
        CorruptionStage now = of(value);
        return now.compareTo(previous) < 0 && value > previous.from - MARGIN ? previous : now;
    }

    public String nameKey() {
        return "corruption.aetherworks." + name().toLowerCase(Locale.ROOT);
    }

    public Component displayName() {
        return Component.translatable(nameKey());
    }

    /** Shown when a player enters this stage from a milder one, or for CLEAR, from any other. */
    public String warningKey() {
        return nameKey() + ".warning";
    }
}
