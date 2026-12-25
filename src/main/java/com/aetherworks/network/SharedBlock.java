package com.aetherworks.network;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * A block entity that gives access to what another block holds, such as the port of a structure. Conduits treat all
 * blocks with the same owner as one, so they never count its space twice or pump from it into itself.
 */
public interface SharedBlock {
    /** The block that really holds everything, in the same level. Null if there is none now. */
    @Nullable
    BlockPos owner();
}
