package com.aetherworks.archive;

import com.aetherworks.archive.craft.BlueprintData;
import net.minecraft.core.GlobalPos;

import java.util.List;

/** A device that can make things: a Foreman with its machines, or an Assembler. */
public interface Provider {
    /** Blueprints that work now. Broken ones are left out. */
    List<BlueprintData> blueprints();

    /** Of several ways to make a thing, those with the highest are tried first. */
    default int priority() {
        return 0;
    }

    GlobalPos position();

    /** Whether it is loaded, on the archive and allowed to work. */
    boolean available();
}
