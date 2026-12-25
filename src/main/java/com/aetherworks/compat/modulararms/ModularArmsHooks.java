package com.aetherworks.compat.modulararms;

import net.neoforged.bus.api.IEventBus;

/** Registers this feature's content. Called from the mod constructor, before the shared registers are attached. */
public final class ModularArmsHooks {
    public static void register(IEventBus modBus) {}

    private ModularArmsHooks() {}
}
