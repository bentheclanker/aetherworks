package com.aetherworks.entity;

import net.neoforged.bus.api.IEventBus;

/** Registers this feature's content. Called from the mod constructor, before the shared registers are attached. */
public final class EntityContent {
    public static void register(IEventBus modBus) {}

    private EntityContent() {}
}
