package com.aetherworks.chamber;

import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;

import java.util.Locale;

/** What becomes of a node when the work goes wrong. It is never lost and never gets smaller. */
public enum Mishap {
    DEGRADED(60), VOLATILE(30), TAINTED(10);

    /** Corruption at the chamber, whatever else happens. Ward Upgrades and the world's settings change it. */
    public static final int CORRUPTION = 40;

    /** Out of 100 mishaps, how many are of this kind. */
    public final int share;

    Mishap(int share) {
        this.share = share;
    }

    public static Mishap pick(RandomSource random) {
        int roll = random.nextInt(100);
        for (Mishap mishap : values()) if ((roll -= mishap.share) < 0) return mishap;
        return DEGRADED;
    }

    public NodeContents apply(NodeContents node) {
        return switch (this) {
            case DEGRADED -> node.asDegraded();
            case VOLATILE -> node.withType(NodeType.VOLATILE);
            case TAINTED -> node.withType(NodeType.TAINTED);
        };
    }

    public Component text() {
        return Component.translatable("gui.aetherworks.chamber.mishap." + name().toLowerCase(Locale.ROOT), share);
    }
}
