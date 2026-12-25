package com.aetherworks.belt;

import net.minecraft.world.level.ChunkPos;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Belts that feed each other, first to last. All of them move together, from the end to the start, so that full lines leave no gaps. */
final class BeltChain {
    final BeltBlockEntity[] belts;
    /** The last feeds the first. */
    final boolean ring;
    final Task task = new Task(this::step), report = new Task(this::report);
    private final BeltEngine engine;
    private final long[] chunks;
    private long reported;
    private boolean changed = true;
    /** Nothing could move last time and no belt has changed since. Only what lies ahead of the end may have. */
    boolean still;

    BeltChain(BeltEngine engine, List<BeltBlockEntity> list, boolean ring) {
        this.engine = engine;
        this.ring = ring;
        belts = list.toArray(BeltBlockEntity[]::new);
        chunks = list.stream().mapToLong(b -> ChunkPos.asLong(b.getBlockPos())).distinct().toArray();
        reported = engine.time;
        // Clients had to put these belts together again as well, and may have done it with other piles on them.
        if (!engine.client && list.stream().anyMatch(b -> !b.piles.isEmpty())) engine.after(report, 2);
    }

    /** One tick. Returns false if nothing moved, and then it sleeps. */
    private boolean step() {
        int last = belts.length - 1;
        boolean moved = !ring && exit(belts[last]);
        if (still && !moved) return false;
        for (int i = last; i >= 0; i--) moved |= move(belts[i], i < last ? belts[i + 1] : ring ? belts[0] : null);
        still = !moved;
        if (moved) {
            changed = true;
            task.delay = 0;
            for (long chunk : chunks) engine.markUnsaved(chunk);
        } else if (changed && !engine.client) {
            // At rest now: a good time to put right whatever clients got wrong.
            engine.after(report, Math.max(1, (int) (reported + BeltEngine.REPORT - engine.time)));
        }
        return moved;
    }

    private boolean move(BeltBlockEntity belt, @Nullable BeltBlockEntity next) {
        List<Pile> piles = belt.piles;
        if (piles.isEmpty()) return false;
        boolean moved = false, passed = false;
        int hold = belt.holds() ? BeltPath.MIDDLE - BeltEngine.GAP : Integer.MAX_VALUE;
        Pile ahead = null;
        for (int i = 0; i < piles.size(); ) {
            Pile pile = piles.get(i);
            int limit = ahead != null ? ahead.pos - BeltEngine.GAP : next == null ? belt.end
                    : next.piles.isEmpty() ? 2 * BeltPath.LENGTH : next.piles.getLast().pos + BeltPath.LENGTH - BeltEngine.GAP;
            if (pile.pos <= hold) limit = Math.min(limit, hold);
            int to = Math.min(pile.pos + belt.speed, limit);
            // A pile that came onto this belt during this tick has had its step, but goes on in the next one.
            if (to <= pile.pos || pile.movedAt == engine.time) {
                moved |= to > pile.pos;
                ahead = pile;
                i++;
                continue;
            }
            moved = true;
            if (pile.pos < BeltPath.MIDDLE && to >= BeltPath.MIDDLE) {
                passed = true;
                belt.sideTurn = true;
            }
            pile.step = to - pile.pos;
            pile.movedAt = engine.time;
            pile.before = null;
            if (to < BeltPath.LENGTH) {
                pile.pos = to;
                ahead = pile;
                i++;
            } else {
                piles.remove(i);
                pile.pos = to - BeltPath.LENGTH;
                pile.before = belt;
                next.piles.add(pile);
                pile.belt = next;
                if (!engine.client && ChunkPos.asLong(belt.getBlockPos()) != ChunkPos.asLong(next.getBlockPos())) engine.tell(BeltEvent.put(pile, null), next.getBlockPos(), belt.getBlockPos());
            }
        }
        if (moved) belt.wakeWaiting();
        if (passed) belt.takers.forEach(loader -> engine.wake(loader.task()));
        return moved;
    }

    /** Hands on the pile at the very end. Clients wait there until the server says what became of it. */
    private boolean exit(BeltBlockEntity belt) {
        Pile pile = belt.waiting();
        if (pile == null) return false;
        if (engine.client) {
            // It counts as waiting here as well, so that the other belt leaves it a gap.
            if (belt.next != null) belt.next.await(belt, belt.entry);
            return false;
        }
        int before = pile.stack.getCount();
        boolean moved = belt.handOn(pile);
        if (pile.belt != belt) belt.piles.remove(pile);
        else if (pile.stack.isEmpty()) {
            belt.piles.remove(pile);
            engine.tell(BeltEvent.remove(belt.getBlockPos(), pile), belt.getBlockPos(), null);
        } else if (pile.stack.getCount() != before) engine.tell(BeltEvent.put(pile, null), belt.getBlockPos(), null);
        if (moved) {
            belt.wakeWaiting();
            belt.releaseTargets();
        } else if (belt.facesInventory()) engine.retry(task);
        return moved;
    }

    /** Lists everything on these belts for the clients. */
    private boolean report() {
        if (!changed) return false;
        changed = task.queued;
        reported = engine.time;
        if (engine.listens()) for (BeltBlockEntity belt : belts) {
            engine.tell(BeltEvent.list(belt.getBlockPos()), belt.getBlockPos(), null);
            for (Pile pile : belt.piles) engine.tell(BeltEvent.put(pile, null), belt.getBlockPos(), null);
        }
        return false;
    }
}
