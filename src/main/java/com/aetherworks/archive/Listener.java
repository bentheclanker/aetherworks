package com.aetherworks.archive;

import org.jetbrains.annotations.Nullable;

import java.util.Set;

/** Hears what changes in an archive. Called on the server thread, in the middle of the change, so it must only take a note. */
@FunctionalInterface
public interface Listener {
    /** The total amount of a kind is now this. */
    void changed(ArchiveKey key, long total);

    /** Everything may have changed: the archive came online, went offline or was counted anew. */
    default void reset() {}

    /** The kinds it wants to hear about, or null for all. Asked once by {@link Archive#listen}; to change it, forget and listen again. */
    @Nullable
    default Set<ArchiveKey> keys() {
        return null;
    }
}
