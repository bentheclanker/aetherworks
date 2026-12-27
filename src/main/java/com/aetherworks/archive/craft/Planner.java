package com.aetherworks.archive.craft;

import com.aetherworks.archive.Amount;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.JobBoard.PlanState;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.aetherworks.archive.craft.Blueprints.Work;
import net.minecraft.world.level.Level;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.ToLongFunction;

/**
 * Works out how to make something, a few steps at a time. It only counts: nothing is taken until a job starts. It goes
 * from the wanted thing down to what is in storage. What it does not find on one way it looks for on the next, so everything
 * it writes down can be undone.
 */
final class Planner {
    /** Steps for one plan. Beyond this it gives up. */
    static final int MAX_STEPS = 200_000;
    /** Ways to make one thing that are tried. */
    private static final int MAX_WAYS = 4;
    /** Mixtures of substitutes for one blueprint. */
    private static final int MAX_MIXTURES = 32;
    /** How often one way is tried with more, to pay back what it borrows of the ordered thing. */
    private static final int MAX_LOANS = 8;
    private static final long TOO_MUCH = 1_000_000_000_000L;

    /**
     * Something that a job has to do.
     *
     * @param source the blueprint in the machine
     * @param actual the same with the substitutes that are used
     */
    record Task(BlueprintData source, BlueprintData actual) {}

    /** Something on the stack. It is asked again and again until it is done, each time after whatever it put on top of itself. */
    private interface Frame {
        /** Returns whether it is done. */
        boolean step();
    }

    private final Level level;
    private final ArchiveKey wanted;
    private final long amount;
    private final Function<ArchiveKey, List<BlueprintData>> ways;
    private final ToLongFunction<ArchiveKey> storage;

    private final Deque<Frame> stack = new ArrayDeque<>();
    /** What is being made at the moment. Needing one of them again would lead in a circle. */
    private final Set<ArchiveKey> path = new HashSet<>();
    private final Deque<Runnable> undo = new ArrayDeque<>();
    private final Map<ArchiveKey, Long> stock = new HashMap<>(), spare = new HashMap<>(), stored = new LinkedHashMap<>(), missing = new LinkedHashMap<>();
    /** How often each task has to run. What another one needs comes before it. */
    private final Map<Task, Long> tasks = new LinkedHashMap<>();
    private long missingSum;
    private int steps;
    private boolean tooComplicated;

    /**
     * @param ways    the blueprints that make a thing, best first
     * @param storage how much of a thing there is
     */
    Planner(Level level, ArchiveKey wanted, long amount, Function<ArchiveKey, List<BlueprintData>> ways, ToLongFunction<ArchiveKey> storage) {
        this.level = level;
        this.wanted = wanted;
        this.amount = amount;
        this.ways = ways;
        this.storage = storage;
        stack.push(new Need(wanted, amount, true));
    }

    /** Goes on for that many steps. Returns how many it used. */
    int run(int budget) {
        int before = steps;
        while (!stack.isEmpty() && steps - before < budget) {
            steps++;
            Frame top = stack.peek();
            if (top.step()) stack.pop();
            if (steps > MAX_STEPS) tooComplicated = true;
            if (tooComplicated) stack.clear();
        }
        return steps - before;
    }

    PlanState state() {
        return tooComplicated ? PlanState.TOO_COMPLICATED : !stack.isEmpty() ? PlanState.WORKING : missing.isEmpty() ? PlanState.READY : PlanState.MISSING;
    }

    Map<ArchiveKey, Long> stored() {
        return stored;
    }

    Map<ArchiveKey, Long> missing() {
        return missing;
    }

    Map<Task, Long> tasks() {
        return tasks;
    }

    /** The main thing that each task makes. */
    Map<ArchiveKey, Long> made() {
        Map<ArchiveKey, Long> made = new LinkedHashMap<>();
        tasks.forEach((task, runs) -> {
            Work work = Blueprints.work(level, task.actual);
            if (work != null) made.merge(work.main().key(), work.main().amount() * runs, Long::sum);
        });
        made.putIfAbsent(wanted, amount);
        return made;
    }

    long aether() {
        long sum = 0;
        for (var entry : tasks.entrySet()) {
            Work work = Blueprints.work(level, entry.getKey().actual);
            if (work != null) sum += work.aether() * entry.getValue();
        }
        return sum;
    }

    // ---- Counting, so that it can be undone ----

    private <K> void change(Map<K, Long> map, K key, long by) {
        Long before = map.get(key);
        long now = (before == null ? 0 : before) + by;
        if (now > TOO_MUCH) tooComplicated = true;
        if (now == 0 && map != stock) map.remove(key);
        else map.put(key, now);
        undo.push(() -> {
            if (before == null) map.remove(key);
            else map.put(key, before);
        });
    }

    private void miss(ArchiveKey key, long n) {
        change(missing, key, n);
        long before = missingSum;
        missingSum += n;
        undo.push(() -> missingSum = before);
    }

    private void rollBack(int mark) {
        while (undo.size() > mark) undo.pop().run();
    }

    private long inStock(ArchiveKey key) {
        // Read once, so that a plan that takes several ticks does not contradict itself.
        return stock.computeIfAbsent(key, storage::applyAsLong);
    }

    private long free(ArchiveKey key) {
        return inStock(key) + spare.getOrDefault(key, 0L);
    }

    // ---- Steps ----

    /** Gets so much of a thing from storage, from what is left over, or by making it. */
    private final class Need implements Frame {
        final ArchiveKey key;
        long n;
        final boolean fresh;
        List<BlueprintData> options = List.of();
        /** The way that is tried now, or the best one so far. -1 before the first. */
        int trying = -1, best = -1;
        long bestMissing = Long.MAX_VALUE, missingBefore;
        int mark;
        boolean last;
        /** How much more is made, to pay back what was borrowed of the ordered thing itself, like the seeds for more seeds. */
        long extra;
        int loans;
        /** Nothing is borrowed any more. */
        boolean alone;

        /** @param fresh do not take it from storage, because it was ordered */
        Need(ArchiveKey key, long n, boolean fresh) {
            this.key = key;
            this.n = n;
            this.fresh = fresh;
        }

        @Override
        public boolean step() {
            if (trying < 0) return begin();
            if (fresh && !alone && payBack()) return false;
            if (last) return done();
            long lack = missingSum - missingBefore;
            if (lack == 0) return done();
            if (lack < bestMissing) {
                bestMissing = lack;
                best = trying;
            }
            rollBack(mark);
            if (++trying == options.size()) {
                // None of them has everything. The one that lacks least is shown.
                trying = best;
                last = true;
            }
            extra = loans = 0;
            alone = false;
            stack.push(new Make(options.get(trying), key, n));
            return false;
        }

        /** Tries the same way again if it took more of the ordered thing from storage than it gives back. Returns whether it does. */
        private boolean payBack() {
            long lent = stored.getOrDefault(key, 0L), all = n + extra;
            if (lent <= extra) return false;
            rollBack(mark);
            // First exactly that much more. If that borrows even more, a guess of where it will end.
            extra = loans == 0 ? lent : lent >= all ? 2 * lent : lent <= Integer.MAX_VALUE && n <= Integer.MAX_VALUE ? Math.max(lent, Math.ceilDiv(lent * n, all - lent)) : lent;
            if (++loans > MAX_LOANS || n + extra > TOO_MUCH) {
                // It only goes round and round, like an ingot out of nuggets out of an ingot.
                alone = true;
                extra = 0;
                change(stock, key, -inStock(key));
            }
            stack.push(new Make(options.get(trying), key, n + extra));
            return true;
        }

        private boolean done() {
            path.remove(key);
            return true;
        }

        private boolean begin() {
            if (!fresh) {
                long taken = Math.min(n, inStock(key));
                if (taken > 0) {
                    change(stock, key, -taken);
                    change(stored, key, taken);
                    n -= taken;
                }
                long left = Math.min(n, spare.getOrDefault(key, 0L));
                if (left > 0) {
                    change(spare, key, -left);
                    n -= left;
                }
            }
            if (n <= 0) return true;
            if (!path.contains(key)) {
                options = ways.apply(key);
                if (options.size() > MAX_WAYS) options = options.subList(0, MAX_WAYS);
            }
            if (options.isEmpty()) {
                miss(key, n);
                return true;
            }
            path.add(key);
            trying = 0;
            last = options.size() == 1;
            mark = undo.size();
            missingBefore = missingSum;
            stack.push(new Make(options.getFirst(), key, n));
            return false;
        }
    }

    /** Runs one blueprint often enough, after everything that it needs. */
    private final class Make implements Frame {
        final BlueprintData source;
        final ArchiveKey key;
        final long n;
        /** Null until it is worked out. */
        private Deque<Map.Entry<Work, Long>> batches;
        private int input;

        Make(BlueprintData source, ArchiveKey key, long n) {
            this.source = source;
            this.key = key;
            this.n = n;
        }

        @Override
        public boolean step() {
            if (batches == null) {
                batches = new ArrayDeque<>();
                Work work = Blueprints.work(level, source);
                // A thing that only comes back, like a mould, is not made.
                long out = work == null ? 0 : work.out(key), back = work == null ? 0 : Math.min(out, work.in(key));
                if (out <= back) {
                    miss(key, n);
                    return true;
                }
                long runs = Math.max(1, Math.ceilDiv(n - back, out - back));
                if (source instanceof Crafting crafting && crafting.substitutes()) mix(crafting, runs);
                else batches.add(Map.entry(work, runs));
                return false;
            }
            var batch = batches.peek();
            if (batch == null) {
                long taken = Math.min(n, spare.getOrDefault(key, 0L));
                change(spare, key, -taken);
                if (taken < n) miss(key, n - taken);
                return true;
            }
            Work work = batch.getKey();
            long runs = batch.getValue();
            if (input < work.inputs().size()) {
                ArchiveKey next = work.inputs().get(input++).key();
                long wanted = work.need(next, runs);
                if (wanted > TOO_MUCH) tooComplicated = true;
                stack.push(new Need(next, wanted, false));
                return false;
            }
            change(tasks, new Task(source, work.data()), runs);
            // What was used again and again inside is not left over.
            for (Amount out : work.outputs()) change(spare, out.key(), out.amount() * runs - Math.min(out.amount(), work.in(out.key())) * (runs - 1));
            batches.poll();
            input = 0;
            return false;
        }

        /** Splits the runs so that each uses what there is: first what the blueprint shows, then other things that the recipe takes. */
        private void mix(Crafting data, long runs) {
            Map<ItemKey, List<ItemKey>> others = new HashMap<>();
            Map<ItemKey, Long> left = new HashMap<>();
            Map<Crafting, Long> mixed = new LinkedHashMap<>();
            while (runs > 0) {
                steps += 9;
                Map<ItemKey, Long> used = new HashMap<>();
                Set<ItemKey> made = new HashSet<>();
                List<Optional<ItemKey>> grid = new ArrayList<>();
                for (Optional<ItemKey> place : data.grid()) {
                    if (place.isEmpty()) {
                        grid.add(place);
                        continue;
                    }
                    ItemKey own = place.get();
                    ItemKey chosen = null;
                    if (mixed.size() < MAX_MIXTURES) {
                        if (left.computeIfAbsent(own, Planner.this::free) > used.getOrDefault(own, 0L)) chosen = own;
                        else for (ItemKey other : others.computeIfAbsent(own, k -> Blueprints.substitutes(level, data, k)))
                            if (left.computeIfAbsent(other, Planner.this::free) > used.getOrDefault(other, 0L)) {
                                chosen = other;
                                break;
                            }
                    }
                    if (chosen == null) {
                        chosen = own;
                        if (isMissing(own)) for (ItemKey other : others.getOrDefault(own, List.of())) if (!isMissing(other)) {
                            chosen = other;
                            break;
                        }
                        made.add(chosen);
                    }
                    used.merge(chosen, 1L, Long::sum);
                    grid.add(Optional.of(chosen));
                }
                Crafting actual = new Crafting(data.recipe(), grid, data.result(), true);
                // What comes back, like a tool, is there again for the next run.
                Work work = Blueprints.work(level, actual);
                Map<ItemKey, Long> back = new HashMap<>();
                if (work != null) used.forEach((key, n) -> back.put(key, Math.min(n, work.out(key))));
                long times = runs;
                for (var entry : used.entrySet()) {
                    long kept = back.getOrDefault(entry.getKey(), 0L), gone = entry.getValue() - kept;
                    if (gone > 0 && !made.contains(entry.getKey())) times = Math.min(times, (left.get(entry.getKey()) - kept) / gone);
                }
                times = Math.max(1, times);
                for (var entry : used.entrySet()) left.merge(entry.getKey(), (back.getOrDefault(entry.getKey(), 0L) - entry.getValue()) * times, Long::sum);
                mixed.merge(actual, times, Long::sum);
                runs -= times;
            }
            mixed.forEach((crafting, times) -> {
                Work work = Blueprints.work(level, crafting);
                // Each substitute works alone, but perhaps not together with another one.
                batches.add(Map.entry(work == null ? Blueprints.work(level, data) : work, times));
            });
        }

        private boolean isMissing(ItemKey key) {
            return path.contains(key) || ways.apply(key).isEmpty();
        }
    }
}
