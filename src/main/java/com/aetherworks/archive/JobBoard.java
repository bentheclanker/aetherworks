package com.aetherworks.archive;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The autocrafting of one archive, as the Heart and the screens see it. Planning takes time, so it is asked for first and
 * looked at later. The Heart ticks it once a tick while it is loaded, whether the archive is online or not.
 */
public interface JobBoard {
    /** Most kinds that can be kept in stock. */
    int MAX_STOCK = 32;

    enum PlanState { WORKING, READY, MISSING, TOO_COMPLICATED }

    /**
     * What it takes to make something. The maps are empty while it is being worked out.
     *
     * @param stored  what comes from storage
     * @param made    what is made on the way, with the result
     * @param missing what is neither there nor can be made
     * @param aether  about how much all of it uses
     */
    record Plan(UUID id, ArchiveKey key, long amount, PlanState state, Map<ArchiveKey, Long> stored, Map<ArchiveKey, Long> made, Map<ArchiveKey, Long> missing, long aether) {}

    enum JobState { RUNNING, WAITING, CANCELLING, NO_ROOM }

    /**
     * One blueprint of a job.
     *
     * @param left    how often it still has to run, without those that are running
     * @param running how often it is running now
     * @param waiting why it does not go on, or null
     */
    record Step(ArchiveKey result, long left, long running, @Nullable Component waiting) {}

    /** @param owner who asked for it, or null for stock and Dispatchers */
    record Job(UUID id, @Nullable UUID owner, ArchiveKey key, long amount, long done, JobState state, List<Step> steps) {}

    /** Everything that some blueprint makes. */
    Set<ArchiveKey> craftable();

    /** Begins to work out how to make that much, and returns the id of the plan. Plans that nobody starts are dropped after a while. */
    UUID plan(@Nullable UUID owner, ArchiveKey key, long amount);

    /** Null once it was started, discarded or dropped. */
    @Nullable
    Plan plan(UUID plan);

    /** Takes what the plan needs and begins. Null if it is not ready or storage has changed since; then plan again. */
    @Nullable
    UUID start(UUID plan);

    void discard(UUID plan);

    List<Job> jobs();

    /** Sends no more work and brings back what the job holds. False if there is no such job. */
    boolean cancel(UUID job);

    /** Gives up what a cancelled job has in machines that no longer answer. Only after the player has confirmed it. */
    boolean abandon(UUID job);

    /** Amounts that are made again whenever there is less. */
    Map<ArchiveKey, Long> stock();

    /** Sets the amount to keep, or 0 to stop. False if there are {@link #MAX_STOCK} kinds already. */
    boolean keep(ArchiveKey key, long amount);

    /** Takes what a job waits for, before it goes to storage. Returns how much. */
    long claim(ArchiveKey key, long amount, boolean simulate);

    /** Whether nothing would be lost with it: no jobs and no stock. */
    boolean isEmpty();

    void tick();

    JobBoard NONE = new JobBoard() {
        @Override public Set<ArchiveKey> craftable() { return Set.of(); }
        @Override public UUID plan(@Nullable UUID owner, ArchiveKey key, long amount) { return UUID.randomUUID(); }
        @Override public Plan plan(UUID plan) { return null; }
        @Override public UUID start(UUID plan) { return null; }
        @Override public void discard(UUID plan) {}
        @Override public List<Job> jobs() { return List.of(); }
        @Override public boolean cancel(UUID job) { return false; }
        @Override public boolean abandon(UUID job) { return false; }
        @Override public Map<ArchiveKey, Long> stock() { return Map.of(); }
        @Override public boolean keep(ArchiveKey key, long amount) { return false; }
        @Override public long claim(ArchiveKey key, long amount, boolean simulate) { return 0; }
        @Override public boolean isEmpty() { return true; }
        @Override public void tick() {}
    };
}
