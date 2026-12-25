package com.aetherworks.structure;

import net.minecraft.network.chat.Component;

/**
 * What a port of a structure lets through. Each {@link StructureController} lists its own; the first is always {@link #ALL}.
 *
 * @param id saved with the port, and the last part of its text key port_mode.aetherworks.(id)
 */
public record PortMode(String id, boolean items, boolean fluids, boolean energy) {
    public static final PortMode ALL = new PortMode("all", true, true, true);

    public Component text() {
        return Component.translatable("port_mode.aetherworks." + id);
    }
}
