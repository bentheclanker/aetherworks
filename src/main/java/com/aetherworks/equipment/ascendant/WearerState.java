package com.aetherworks.equipment.ascendant;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** What has to be remembered about somebody who wears ascendant armour, or wore it a moment ago. */
public final class WearerState {
    static final Codec<WearerState> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("landing", false).forGetter(s -> s.landing),
            Codec.LONG.optionalFieldOf("heart_ready", 0L).forGetter(s -> s.heartReady)).apply(i, WearerState::new));

    /** Flight ended in the air, and the player has not come down yet. Saved, so leaving the game is no way to fall to one's death. */
    boolean landing;
    /** Game time from which the heart may heal again. */
    long heartReady;
    /** Aether that each piece still has to pay for flying. Paid once a second, so that the armour does not change every tick. */
    double owed;
    /** Ticks during which the client is told again that it cannot fly. */
    int settling;

    /** Ticks since the player began to float down. */
    int falling;

    WearerState() {}

    private WearerState(boolean landing, long heartReady) {
        this.landing = landing;
        this.heartReady = heartReady;
    }

    /** Whether there is nothing to remember. */
    boolean isIdle(long time) {
        return !landing && heartReady <= time && owed <= 0 && settling <= 0;
    }
}
