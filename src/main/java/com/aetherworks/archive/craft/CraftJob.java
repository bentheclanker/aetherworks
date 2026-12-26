package com.aetherworks.archive.craft;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.craft.Blueprints.Work;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * One order. Everything that belongs to it is here and nowhere else: what it took from storage and has not used is in
 * {@link #buffer}, and what is on its way is in its {@link #runs}. So it is saved in one piece.
 */
final class CraftJob {
    /** One blueprint and how often it still has to begin. */
    static final class Stage {
        final BlueprintData source, actual;
        long left;
        /** Why it does not go on. Worked out again after loading. */
        @Nullable Component waiting;
        /** Kept here, because looking it up compares whole blueprints and a stuck job asks again and again. */
        @Nullable private Work work;
        private int workEdition = -1;

        Stage(BlueprintData source, BlueprintData actual, long left) {
            this.source = source;
            this.actual = actual;
            this.left = left;
        }

        ArchiveKey result() {
            return actual.outputs().getFirst().key();
        }

        /** What one run does now, or null if its recipe is gone. */
        @Nullable
        Work work(Level level) {
            int edition = Blueprints.edition(level);
            if (edition != workEdition) {
                work = Blueprints.work(level, actual);
                workEdition = edition;
            }
            return work;
        }
    }

    /** Sets that an Assembler or a machine works on now. */
    static final class Run {
        final Stage step;
        /** The Assembler, or the machine itself. */
        final GlobalPos place;
        /** Kind of machine, so that another one in its place is noticed. Null for an Assembler. */
        @Nullable final ResourceLocation machine;
        /** How many of them are not finished. */
        int sets;
        /** What is still with the job: everything for an Assembler, or what a machine had no room for yet. */
        final Map<ArchiveKey, Long> held = new LinkedHashMap<>();
        /** What still has to come back. */
        final Map<ArchiveKey, Long> expected = new LinkedHashMap<>();
        /** Ticks that an Assembler has worked. */
        int progress;
        /** Ticks in which nothing went in, came out or moved on, while the machine was loaded. */
        int quiet;
        @Nullable Component waiting;
        /** Progress of the machine when it was last looked at. */
        int seen = -1;
        /** Jobs that were sent into a machine of this mod, and how many it had finished before. Unknown if this was not saved. */
        int jobs, finishedBefore;
        boolean counted;

        Run(Stage step, GlobalPos place, @Nullable ResourceLocation machine) {
            this.step = step;
            this.place = place;
            this.machine = machine;
        }

        /** Sets that have not given all of the main thing yet. */
        long unfinished(Level level) {
            Work work = step.work(level);
            long main = work == null ? step.actual.outputs().getFirst().amount() : work.main().amount();
            return Math.min(sets, Math.ceilDiv(expected.getOrDefault(step.result(), 0L), main));
        }
    }

    final UUID id;
    @Nullable final UUID owner;
    final ArchiveKey key;
    final long amount;
    long done;
    boolean cancelled;
    final List<Stage> steps = new ArrayList<>();
    final List<Run> runs = new ArrayList<>();
    final Map<ArchiveKey, Long> buffer = new LinkedHashMap<>();
    /** Storage had no room for what it wanted to give back. */
    boolean blocked;
    /** Ticks until it looks for work again. */
    int wait;
    /** Ticks for which it could not do anything at all, not counting the wait that goes on. */
    int stuck;
    /** Other jobs come first. */
    boolean queued;

    CraftJob(UUID id, @Nullable UUID owner, ArchiveKey key, long amount) {
        this.id = id;
        this.owner = owner;
        this.key = key;
        this.amount = amount;
    }

    static void add(Map<ArchiveKey, Long> map, ArchiveKey key, long by) {
        if (by != 0 && map.merge(key, by, Long::sum) <= 0) map.remove(key);
    }

    static void addAll(Map<ArchiveKey, Long> map, Map<ArchiveKey, Long> more) {
        more.forEach((key, amount) -> add(map, key, amount));
    }

    /** Whether nothing more has to begin and nothing is on its way. */
    boolean isWorkDone() {
        return runs.isEmpty() && (cancelled || steps.stream().allMatch(step -> step.left == 0));
    }

    /** For the screens. */
    JobBoard.Job view(@Nullable Component all) {
        List<JobBoard.Step> list = new ArrayList<>();
        boolean moving = false, stuck = false;
        for (Stage step : steps) {
            long running = 0;
            Component waiting = null;
            for (Run run : runs) if (run.step == step) {
                running += run.sets;
                if (run.waiting == null) moving = true;
                else waiting = run.waiting;
            }
            if (waiting == null && step.left > 0 && !cancelled) waiting = step.waiting;
            if (all != null && (step.left > 0 || running > 0)) waiting = all;
            stuck |= waiting != null;
            list.add(new JobBoard.Step(step.result(), cancelled ? 0 : step.left, running, waiting));
        }
        JobBoard.JobState state = blocked && isWorkDone() ? JobBoard.JobState.NO_ROOM : cancelled ? JobBoard.JobState.CANCELLING
                : all != null || stuck && !moving ? JobBoard.JobState.WAITING : JobBoard.JobState.RUNNING;
        return new JobBoard.Job(id, owner, key, amount, Math.min(done, amount), state, List.copyOf(list));
    }

    // ---- Saving ----

    static ListTag save(Map<ArchiveKey, Long> amounts, DynamicOps<Tag> ops) {
        ListTag list = new ListTag();
        amounts.forEach((key, amount) -> list.add(Amount.CODEC.encodeStart(ops, new Amount(key, amount)).getOrThrow()));
        return list;
    }

    /** Throws if something in the list is not known any more. */
    static void load(Map<ArchiveKey, Long> amounts, ListTag list, DynamicOps<Tag> ops) {
        for (Tag each : list) {
            Amount amount = Amount.CODEC.parse(ops, each).getOrThrow();
            add(amounts, amount.key(), amount.amount());
        }
    }

    private static <T> void put(CompoundTag tag, String name, Codec<T> codec, @Nullable T value, DynamicOps<Tag> ops) {
        if (value != null) tag.put(name, codec.encodeStart(ops, value).getOrThrow());
    }

    private static <T> T get(CompoundTag tag, String name, Codec<T> codec, DynamicOps<Tag> ops) {
        return codec.parse(ops, tag.get(name)).getOrThrow();
    }

    CompoundTag save(DynamicOps<Tag> ops) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        if (owner != null) tag.putUUID("Owner", owner);
        put(tag, "Wanted", Amount.CODEC, new Amount(key, amount), ops);
        tag.putLong("Done", done);
        tag.putBoolean("Cancelled", cancelled);
        tag.put("Buffer", save(buffer, ops));
        ListTag list = new ListTag();
        for (Stage step : steps) {
            CompoundTag saved = new CompoundTag();
            put(saved, "Blueprint", BlueprintData.CODEC, step.source, ops);
            if (!step.actual.equals(step.source)) put(saved, "Actual", BlueprintData.CODEC, step.actual, ops);
            saved.putLong("Left", step.left);
            list.add(saved);
        }
        tag.put("Steps", list);
        ListTag work = new ListTag();
        for (Run run : runs) {
            CompoundTag saved = new CompoundTag();
            saved.putInt("Step", steps.indexOf(run.step));
            put(saved, "Place", GlobalPos.CODEC, run.place, ops);
            if (run.machine != null) saved.putString("Machine", run.machine.toString());
            saved.putInt("Sets", run.sets);
            saved.put("Held", save(run.held, ops));
            saved.put("Expected", save(run.expected, ops));
            saved.putInt("Progress", run.progress);
            saved.putInt("Quiet", run.quiet);
            if (run.counted) {
                saved.putInt("Jobs", run.jobs);
                saved.putInt("FinishedBefore", run.finishedBefore);
            }
            work.add(saved);
        }
        tag.put("Runs", work);
        return tag;
    }

    /** Throws if anything in it is not known any more, for example because a mod is gone. */
    static CraftJob load(CompoundTag tag, DynamicOps<Tag> ops) {
        Amount wanted = get(tag, "Wanted", Amount.CODEC, ops);
        CraftJob job = new CraftJob(tag.getUUID("Id"), tag.hasUUID("Owner") ? tag.getUUID("Owner") : null, wanted.key(), wanted.amount());
        job.done = tag.getLong("Done");
        job.cancelled = tag.getBoolean("Cancelled");
        load(job.buffer, tag.getList("Buffer", Tag.TAG_COMPOUND), ops);
        for (Tag each : tag.getList("Steps", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) each;
            BlueprintData source = get(saved, "Blueprint", BlueprintData.CODEC, ops);
            job.steps.add(new Stage(source, saved.contains("Actual") ? get(saved, "Actual", BlueprintData.CODEC, ops) : source, saved.getLong("Left")));
        }
        for (Tag each : tag.getList("Runs", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) each;
            Run run = new Run(job.steps.get(saved.getInt("Step")), get(saved, "Place", GlobalPos.CODEC, ops), saved.contains("Machine") ? ResourceLocation.parse(saved.getString("Machine")) : null);
            run.sets = saved.getInt("Sets");
            load(run.held, saved.getList("Held", Tag.TAG_COMPOUND), ops);
            load(run.expected, saved.getList("Expected", Tag.TAG_COMPOUND), ops);
            run.progress = saved.getInt("Progress");
            run.quiet = saved.getInt("Quiet");
            run.counted = saved.contains("Jobs");
            run.jobs = saved.getInt("Jobs");
            run.finishedBefore = saved.getInt("FinishedBefore");
            job.runs.add(run);
        }
        return job;
    }

    /** What a job that cannot be loaded had with it, still as it was saved. */
    static List<Tag> belongings(CompoundTag tag) {
        List<Tag> all = new ArrayList<>(tag.getList("Buffer", Tag.TAG_COMPOUND));
        for (Tag run : tag.getList("Runs", Tag.TAG_COMPOUND)) all.addAll(((CompoundTag) run).getList("Held", Tag.TAG_COMPOUND));
        return all;
    }
}
