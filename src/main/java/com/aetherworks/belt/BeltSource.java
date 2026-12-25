package com.aetherworks.belt;

import org.jetbrains.annotations.Nullable;

/** Something that hands piles to a belt and may have to wait for a gap. */
interface BeltSource {
    /** Woken when there may be a gap. */
    @Nullable Task task();

    /** The pile that is ready to go, or null. */
    @Nullable Pile waiting();
}
