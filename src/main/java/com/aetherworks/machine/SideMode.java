package com.aetherworks.machine;

import net.minecraft.network.chat.Component;

/** What automation may do through one side of a machine. */
public enum SideMode {
    BOTH(true, true), INPUT(true, false), OUTPUT(false, true), OFF(false, false);

    public final boolean input, output;

    SideMode(boolean input, boolean output) {
        this.input = input;
        this.output = output;
    }

    public SideMode next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public Component text() {
        return Component.translatable("message.aetherworks.side_mode." + name().toLowerCase(java.util.Locale.ROOT));
    }
}
