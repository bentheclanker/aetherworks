package com.aetherworks.archive;

import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;
import java.util.function.ObjLongConsumer;

/**
 * Everything that one Heart holds together, as devices, jobs and screens see it. Amounts are items or mB. Server thread only.
 * While it is not online nothing goes in or out, and every amount is 0.
 */
public interface Archive {
    /** Stays the same for the life of the Heart, also when it is moved. */
    UUID id();

    /** Where the Heart is. */
    ServerLevel level();

    /** Whether there is one Heart with power, and everything is counted. */
    boolean online();

    /** Puts in as much as fits and returns how much that was. Outputs that a job waits for go to the job, and count as put in. */
    long insert(ArchiveKey key, long amount, boolean simulate);

    /** Takes out as much as there is, up to amount, and returns how much that was. */
    long extract(ArchiveKey key, long amount, boolean simulate);

    long amount(ArchiveKey key);

    /** Visits every kind it holds with its amount, in no order. Nothing may be put in or taken out meanwhile. */
    void forEach(ObjLongConsumer<ArchiveKey> visitor);

    /** Adding the same listener twice changes nothing. */
    void listen(Listener listener);

    void forget(Listener listener);

    /** Never null. Without autocrafting it is {@link JobBoard#NONE}. */
    JobBoard jobs();

    /** Highest priority first. */
    List<Provider> providers();

    /** Takes that much aether, or nothing at all if there is less. */
    boolean usePower(int amount);
}
