package com.aetherworks.reactor;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** What the screen of a reactor says. */
public enum ReactorStatus {
    NOT_FORMED(true), RUINED(true), MELTDOWN(true), COOLING(true), CRITICAL(true), ALARM(true), TRIPPED(true), NO_CELLS(false), SPENT_FULL(true),
    THROTTLED(false), OFF(false), WARM(true), RUNNING(false);

    private final boolean trouble;

    ReactorStatus(boolean trouble) {
        this.trouble = trouble;
    }

    public boolean isTrouble() {
        return trouble;
    }

    public Component text() {
        return Component.translatable("gui.aetherworks.reactor.status." + name().toLowerCase(Locale.ROOT));
    }
}
