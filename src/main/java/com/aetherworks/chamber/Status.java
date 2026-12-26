package com.aetherworks.chamber;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What the chamber is doing, or what it needs first. */
public enum Status {
    NOT_FORMED, WORKING, READY,
    NO_NODE, NO_SECOND, RAVENOUS, LARGEST, SAME_TYPE, ONE_ESSENCE, NOT_DEGRADED,
    RESULT_FULL, NO_REAGENTS, NO_LIQUID_AETHER, NO_RADIANCE, NO_STILLWATER, NO_AETHER;

    public boolean isTrouble() {
        return this != WORKING && this != READY && this != NO_NODE;
    }

    public Component text() {
        return Component.translatable("gui.aetherworks.chamber.status." + name().toLowerCase(Locale.ROOT));
    }
}
