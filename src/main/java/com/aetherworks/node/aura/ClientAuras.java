package com.aetherworks.node.aura;

/** The node effects this client's player is under, as the server last told it. No client classes, so that the packet handler can use it. */
public final class ClientAuras {
    public static AuraState state = AuraState.EMPTY;

    private ClientAuras() {}
}
