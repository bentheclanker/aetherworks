package com.aetherworks.belt;

import com.aetherworks.Aetherworks;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Moves everything on the belts of one level. Server and client run the same code; the client only waits wherever the
 * server decides. Belts in chunks that are not loaded are unknown here, so nothing is ever loaded for them. Without a
 * level it works too, for tests.
 */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class BeltEngine {
    /** Distance between two piles. */
    static final int GAP = 64;
    /** Last place on a belt, where a pile waits to be handed on. */
    static final int END = BeltPath.LENGTH - 1;
    /** At most this often are the belts of a chain listed for the clients. */
    static final int REPORT = 200;
    private static final int FIRST_RETRY = 8, LAST_RETRY = 64, KEEP = 32;

    /** Hears about what clients cannot know. */
    public interface Listener {
        boolean listens();
        /** Also is the other place it concerns, if any. */
        void on(BeltEvent event, BlockPos pos, @Nullable BlockPos also);
        void flush();
    }

    /** In single player, server and client use this from two threads. */
    private static final Map<Level, BeltEngine> ENGINES = new ConcurrentHashMap<>();

    @Nullable final Level level;
    final boolean client;
    long time;
    private final Long2ObjectMap<BeltBlockEntity> belts = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<LoaderBlockEntity> loaders = new Long2ObjectOpenHashMap<>();
    /** Belts whose chain has to be worked out again. */
    private final Set<BeltBlockEntity> unlinked = new LinkedHashSet<>();
    private List<Task> awake = new ArrayList<>(), running = new ArrayList<>();
    private final Long2ObjectMap<List<Task>> timers = new Long2ObjectOpenHashMap<>();
    @Nullable private final Listener listener;
    /** Client only: every pile by its number, and the belts by chunk section for drawing. */
    private final Int2ObjectMap<Pile> known = new Int2ObjectOpenHashMap<>();
    private final Long2ObjectMap<List<BeltBlockEntity>> sections = new Long2ObjectOpenHashMap<>();

    public BeltEngine(@Nullable Level level, boolean client, @Nullable Listener listener) {
        this.level = level;
        this.client = client;
        this.listener = listener;
    }

    public static BeltEngine of(Level level) {
        return ENGINES.computeIfAbsent(level, l -> new BeltEngine(l, l.isClientSide, l instanceof ServerLevel server ? new BeltSync(server) : null));
    }

    @SubscribeEvent
    static void onTick(LevelTickEvent.Post event) {
        BeltEngine engine = ENGINES.get(event.getLevel());
        if (engine != null && event.getLevel().tickRateManager().runsNormally()) engine.tick();
    }

    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) ENGINES.remove(level);
    }

    public void tick() {
        time++;
        if (!unlinked.isEmpty()) link();
        List<Task> due = timers.isEmpty() ? null : timers.remove(time);
        // One that was given an earlier time since has another entry.
        if (due != null) for (Task task : due) if (task.due == time) wake(task);
        if (!awake.isEmpty()) {
            List<Task> now = awake;
            awake = running;
            running = now;
            for (Task task : now) {
                task.queued = false;
                if (!task.ended && task.work.getAsBoolean()) wake(task);
            }
            now.clear();
        }
        if (listener != null) listener.flush();
    }

    // ---- Waking ----

    void wake(@Nullable Task task) {
        if (task == null || task.queued || task.ended) return;
        task.queued = true;
        awake.add(task);
    }

    /** Something on this belt changed, so all of its chain may be able to move. */
    void stir(BeltBlockEntity belt) {
        if (belt.chain == null) return;
        belt.chain.still = false;
        wake(belt.chain.task);
    }

    /** Wakes it after that many ticks, unless its timer runs out earlier. */
    void after(Task task, int ticks) {
        long at = time + ticks;
        if (task.due > time && task.due <= at) return;
        task.due = at;
        timers.computeIfAbsent(at, t -> new ArrayList<>()).add(task);
    }

    /** For inventories, which cannot always say that they changed. Asks less and less often. */
    void retry(Task task) {
        task.delay = task.delay == 0 ? FIRST_RETRY : Math.min(LAST_RETRY, task.delay * 2);
        after(task, task.delay);
    }

    /** How many chains and loaders will run on the next tick. */
    public int awake() {
        return awake.size();
    }

    /** Something next to pos changed, so an inventory there may take or give items now. */
    void nudge(BlockPos pos) {
        BeltBlockEntity belt = belts.get(pos.asLong());
        if (belt != null && belt.chain != null) {
            belt.chain.task.delay = 0;
            wake(belt.chain.task);
        }
        LoaderBlockEntity loader = loaders.get(pos.asLong());
        if (loader != null) {
            loader.task().delay = 0;
            wake(loader.task());
        }
    }

    // ---- Which belts there are ----

    @Nullable
    BeltBlockEntity belt(BlockPos pos) {
        return belts.get(pos.asLong());
    }

    public void add(BeltBlockEntity belt) {
        if (belt.engine == this) return;
        belt.engine = this;
        belts.put(belt.getBlockPos().asLong(), belt);
        if (client) {
            sections.computeIfAbsent(SectionPos.asLong(belt.getBlockPos()), s -> new ArrayList<>()).add(belt);
            learn(belt);
        }
        unlinked.add(belt);
        touch(belt.getBlockPos());
    }

    public void remove(BeltBlockEntity belt) {
        if (belt.engine != this) return;
        belts.remove(belt.getBlockPos().asLong(), belt);
        if (client) {
            long key = SectionPos.asLong(belt.getBlockPos());
            List<BeltBlockEntity> section = sections.get(key);
            if (section != null && section.remove(belt) && section.isEmpty()) sections.remove(key);
            for (Pile pile : belt.piles) known.remove(pile.id, pile);
        }
        unlink(belt);
        touch(belt.getBlockPos());
        unlinked.remove(belt);
        belt.closeOutlets();
        belt.engine = null;
    }

    void add(LoaderBlockEntity loader) {
        loaders.put(loader.getBlockPos().asLong(), loader);
        touch(loader.getBlockPos());
    }

    void remove(LoaderBlockEntity loader) {
        loaders.remove(loader.getBlockPos().asLong(), loader);
        touch(loader.getBlockPos());
    }

    /** Works out again what the belts and loaders around a changed one are joined to. */
    void touch(BlockPos pos) {
        for (int y = -1; y <= 1; y++) {
            touchOne(pos.above(y));
            for (Direction side : Direction.Plane.HORIZONTAL) touchOne(pos.relative(side).above(y));
        }
    }

    private void touchOne(BlockPos pos) {
        BeltBlockEntity belt = belts.get(pos.asLong());
        if (belt != null) unlink(belt);
        LoaderBlockEntity loader = loaders.get(pos.asLong());
        if (loader == null) return;
        loader.relink();
        wake(loader.task());
    }

    private void unlink(BeltBlockEntity belt) {
        unlinked.add(belt);
        if (belt.chain == null) return;
        BeltChain chain = belt.chain;
        chain.task.ended = chain.report.ended = true;
        for (BeltBlockEntity each : chain.belts) {
            each.chain = null;
            unlinked.add(each);
        }
    }

    /** Where a pile that moves in dir comes onto a belt: 0 at its start, the middle from the side, or -1 if the belt takes nothing from there. */
    static int entry(BeltBlockEntity belt, Direction dir) {
        if (dir == BeltPath.entry(belt.shape(), belt.facing())) return 0;
        return belt.isDevice() || belt.shape().isSlope() || dir.getAxis().isVertical() || dir == belt.facing().getOpposite() ? -1 : BeltPath.MIDDLE;
    }

    /** The belt that takes what leaves pos in dir. The upper end of a slope that leads down is one block higher than the slope itself. */
    @Nullable
    BeltBlockEntity target(BlockPos pos, Direction dir, int rise) {
        BlockPos ahead = pos.relative(dir).above(rise);
        BeltBlockEntity level = belts.get(ahead.asLong());
        if (level != null && level.shape() != BeltShape.DOWN && entry(level, dir) >= 0) return level;
        BeltBlockEntity below = belts.get(ahead.below().asLong());
        return below != null && below.shape() == BeltShape.DOWN && below.facing() == dir ? below : null;
    }

    /** The one belt that leads to the start of this one. */
    @Nullable
    private BeltBlockEntity feeder(BeltBlockEntity belt) {
        Direction dir = BeltPath.entry(belt.shape(), belt.facing());
        BlockPos behind = belt.getBlockPos().relative(dir.getOpposite()).above(belt.shape() == BeltShape.DOWN ? 1 : 0);
        BeltBlockEntity level = belts.get(behind.asLong());
        if (level != null && !level.isDevice() && level.facing() == dir && level.shape() != BeltShape.UP) return level;
        BeltBlockEntity below = belts.get(behind.below().asLong());
        return below != null && below.shape() == BeltShape.UP && below.facing() == dir ? below : null;
    }

    private void link() {
        List<BeltBlockEntity> list = List.copyOf(unlinked);
        unlinked.clear();
        for (BeltBlockEntity belt : list) belt.unlink();
        for (BeltBlockEntity belt : list) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                LoaderBlockEntity loader = loaders.get(belt.getBlockPos().relative(side).asLong());
                if (loader != null && loader.takesFrom(belt)) belt.takers.add(loader);
            }
            if (belt.isDevice()) continue;
            belt.next = target(belt.getBlockPos(), belt.facing(), belt.rise());
            if (belt.next == null) continue;
            belt.entry = entry(belt.next, belt.facing());
            if (feeder(belt.next) == belt) belt.next.previous = belt;
        }
        for (BeltBlockEntity belt : list) {
            if (belt.chain != null) continue;
            BeltBlockEntity first = belt, lowest = belt;
            boolean ring = false;
            while (first.previous != null && !ring) {
                first = first.previous;
                if (first.getBlockPos().asLong() < lowest.getBlockPos().asLong()) lowest = first;
                ring = first == belt;
            }
            // Both sides have to cut a ring at the same place.
            if (ring) first = lowest;
            List<BeltBlockEntity> chain = new ArrayList<>();
            BeltBlockEntity each = first;
            do {
                chain.add(each);
                each = each.next != null && each.next.previous == each ? each.next : null;
            } while (each != null && each != first);
            BeltChain made = new BeltChain(this, chain, ring);
            for (BeltBlockEntity member : chain) member.chain = made;
            // A splitter keeps the pace of what feeds it.
            BeltBlockEntity end = chain.getLast();
            if (end.isDevice() && end.previous != null) end.speed = end.previous.speed;
            wake(made.task);
        }
    }

    // ---- Moving piles between belts and everything else, on the server ----

    void markUnsaved(long chunk) {
        if (!(level instanceof ServerLevel server)) return;
        var loaded = server.getChunkSource().getChunkNow(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
        if (loaded != null) loaded.setUnsaved(true);
    }

    boolean listens() {
        return listener != null && listener.listens();
    }

    void tell(BeltEvent event, BlockPos pos, @Nullable BlockPos also) {
        if (listens()) listener.on(event, pos, also);
    }

    private static boolean hasGap(BeltBlockEntity belt, int at) {
        for (Pile pile : belt.piles) if (Math.abs(pile.pos - at) < GAP) return false;
        // The belt behind may have one that is just about to cross.
        return at >= GAP || belt.previous == null || belt.previous.piles.isEmpty() || belt.previous.piles.getFirst().pos <= at + BeltPath.LENGTH - GAP;
    }

    /** Puts a pile onto a belt if there is a gap. Otherwise the source is woken when there may be one. The caller takes the pile away from where it was. */
    boolean enter(BeltBlockEntity belt, int at, Pile pile, BeltSource source, @Nullable Direction from) {
        BeltSource other = belt.lastSource == source ? belt.otherWaiting(source, at) : null;
        if (other != null || !hasGap(belt, at)) {
            belt.await(source, at);
            if (other != null) wake(other.task());
            return false;
        }
        place(belt, at, pile, from);
        if (at == BeltPath.MIDDLE) belt.sideTurn = false;
        belt.lastSource = source;
        return true;
    }

    private void place(BeltBlockEntity belt, int at, Pile pile, @Nullable Direction from) {
        pile.pos = at;
        pile.belt = belt;
        pile.movedAt = time;
        pile.step = 0;
        belt.insert(pile);
        markUnsaved(ChunkPos.asLong(belt.getBlockPos()));
        // From points back to where it was, which may be a chunk that a player has without this one.
        tell(BeltEvent.put(pile, from), belt.getBlockPos(), from == null ? null : belt.getBlockPos().relative(from));
        stir(belt);
        if (at >= BeltPath.MIDDLE) belt.takers.forEach(loader -> wake(loader.task()));
    }

    /** Takes items off a belt. */
    public ItemStack take(BeltBlockEntity belt, Pile pile, int count) {
        ItemStack taken = pile.stack.split(count);
        if (pile.stack.isEmpty()) {
            belt.piles.remove(pile);
            tell(BeltEvent.remove(belt.getBlockPos(), pile), belt.getBlockPos(), null);
        } else tell(BeltEvent.put(pile, null), belt.getBlockPos(), null);
        markUnsaved(ChunkPos.asLong(belt.getBlockPos()));
        stir(belt);
        belt.wakeWaiting();
        belt.releaseTargets();
        return taken;
    }

    /** Puts new items onto a belt, as if they were dropped there. Returns how many it took. */
    public int drop(BeltBlockEntity belt, ItemStack stack) {
        // The middle of a splitter is where it decides, so things have to start before it.
        int at = belt.isDevice() ? 0 : BeltPath.MIDDLE, count = Math.min(stack.getCount(), Pile.limit(stack));
        if (count == 0 || !hasGap(belt, at)) return 0;
        place(belt, at, new Pile(stack.copyWithCount(count)), null);
        return count;
    }

    /** Picks up an item that lies on a belt. */
    void pickUp(BeltBlockEntity belt, ItemEntity entity) {
        if (entity.isRemoved()) return;
        ItemStack left = entity.getItem().copy();
        int taken = drop(belt, left);
        if (taken == 0) return;
        left.shrink(taken);
        if (left.isEmpty()) entity.discard();
        else entity.setItem(left);
    }

    // ---- What the server says, on the client ----

    /** Belts for drawing, by chunk section. */
    public Long2ObjectMap<List<BeltBlockEntity>> sections() {
        return sections;
    }

    public long time() {
        return time;
    }

    /** Notes the piles of a belt whose data has just arrived. They may still be somewhere else here. */
    void learn(BeltBlockEntity belt) {
        for (Pile pile : belt.piles) {
            Pile old = known.put(pile.id, pile);
            if (old != null && old != pile) old.belt.piles.remove(old);
        }
    }

    void forget(BeltBlockEntity belt) {
        for (Pile pile : belt.piles) known.remove(pile.id, pile);
    }

    public void apply(List<BeltEvent> events) {
        List<Pile> listed = new ArrayList<>();
        for (BeltEvent event : events) {
            switch (event.kind()) {
                case REMOVE -> discard(known.get(event.id()));
                case LIST -> {
                    BeltBlockEntity belt = find(event.pos());
                    if (belt != null) for (Pile pile : belt.piles) {
                        pile.unconfirmed = true;
                        listed.add(pile);
                    }
                }
                case PUT -> put(event);
            }
        }
        for (Pile pile : listed) if (pile.unconfirmed) discard(pile);
    }

    private void discard(@Nullable Pile pile) {
        if (pile == null || !known.remove(pile.id, pile)) return;
        pile.belt.piles.remove(pile);
        stir(pile.belt);
        pile.belt.wakeWaiting();
    }

    private void put(BeltEvent event) {
        BeltBlockEntity belt = find(event.pos());
        Pile pile = known.get(event.id());
        if (belt == null) {
            // It went to a chunk that this client does not have.
            discard(pile);
            return;
        }
        if (pile == null) {
            pile = new Pile(event.id(), event.stack(), event.at());
            known.put(pile.id, pile);
        } else {
            boolean listed = pile.unconfirmed;
            pile.unconfirmed = false;
            pile.stack = event.stack();
            // Being a little ahead or behind does not matter while things move.
            if (pile.belt == belt && Math.abs(pile.pos - event.at()) < (listed ? 1 : KEEP)) return;
            pile.belt.piles.remove(pile);
            stir(pile.belt);
            pile.belt.wakeWaiting();
            pile.step = pile.belt == belt ? event.at() - pile.pos : 0;
            pile.pos = event.at();
        }
        pile.belt = belt;
        pile.before = null;
        pile.movedAt = time;
        pile.from = event.from();
        pile.since = time;
        belt.insert(pile);
        stir(belt);
    }

    /** Block entities are only announced on the tick after they were made, and an event may come first. */
    @Nullable
    private BeltBlockEntity find(BlockPos pos) {
        BeltBlockEntity belt = belts.get(pos.asLong());
        if (belt == null && level != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BeltBlockEntity fresh) add(belt = fresh);
        return belt;
    }
}
