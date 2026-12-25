package com.aetherworks.network;

import java.util.Locale;

/** How much a conduit moves. A network is as fast as its slowest conduit. */
public enum ConduitTier {
    BASIC(1), IMPROVED(4), ADVANCED(16);

    public final int speed;
    public final String id = name().toLowerCase(Locale.ROOT);

    ConduitTier(int speed) {
        this.speed = speed;
    }
}
