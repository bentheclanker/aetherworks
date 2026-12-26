package com.aetherworks.node.aura;

import com.aetherworks.node.NodeType;

/** What a node does to those near it. The order is part of the network format, see {@link AuraState}. */
public enum AuraLevel {
    NONE, HELP, WEAK, HARM;

    public final String id = name().toLowerCase(java.util.Locale.ROOT);

    /** Not the same as {@link NodeType#troubled}, because a fading node still helps a little. */
    public static AuraLevel of(NodeType type) {
        return switch (type) {
            case STABLE, BRIGHT -> HELP;
            case FADING -> WEAK;
            case VOLATILE, TAINTED, RAVENOUS -> HARM;
        };
    }
}
