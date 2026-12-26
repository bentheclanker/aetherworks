package com.aetherworks.archive.block;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveDevice;
import com.aetherworks.archive.ArchiveIndex;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.HeartData;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.Listener;
import com.aetherworks.archive.Provider;
import com.aetherworks.archive.Store;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.MachineEnergy;
import com.aetherworks.network.NetworkNode;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.PipeNetworks.Network;
import com.aetherworks.network.PipeNetworks.Spot;
import com.aetherworks.vault.VaultContent;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.ObjLongConsumer;

/** Holds an archive together: finds its devices, pays for them and counts what is in their stores. */
public class HeartBlockEntity extends ArchiveBlockEntity implements Archive {
    /** Sent to clients by position. */
    public enum State { RUNNING, STARTING, NO_POWER, TWO_HEARTS, TOO_MANY }

    public static final int CAPACITY = 100_000, UPKEEP = 20;
    /** Kinds that are counted in one tick after stores were added. */
    private static final int KINDS_PER_TICK = 20_000;
    private static final int CHECK_INTERVAL = 20;
    /** Links of other mods open and close without telling a device, so it searches again now and then. */
    private static final int SEARCH_INTERVAL = 200;
    /** After running dry it waits until it has enough for this many ticks, so that it does not flicker. */
    private static final int RESTART_TICKS = 40;
    /** Answers whether a key is small enough that are remembered. */
    private static final int REMEMBERED_SIZES = 256;

    private final MachineEnergy energy = new MachineEnergy(CAPACITY, this::setChanged);
    private final IEnergyStorage input = energy.view(true, false);
    @Nullable private UUID id;
    /** Whether it is sure that no other Heart has the same id. */
    private boolean settled;
    private JobBoard jobs = JobBoard.NONE;
    /** What the disk says about the place where a Heart with the same id was last. */
    @Nullable private Asked asked;

    private record Asked(GlobalPos place, CompletableFuture<Optional<CompoundTag>> chunk) {}

    private State state = State.STARTING;
    private boolean powered;
    /** Server tick at which it last did its work. One in a chunk that does not tick holds still. */
    private int lastTick = Integer.MIN_VALUE / 2;
    private boolean asleep;

    // What the last search found
    private boolean look = true;
    private ArchiveNet.Found found = new ArchiveNet.Found(Set.of(), Map.of(), Set.of(), null, false);
    private Set<ArchiveDevice> devices = Set.of();
    private List<Provider> providers = List.of();

    private final ArchiveIndex index = new ArchiveIndex(this::changed);
    /** Whether the stores of the devices may be others than those that are counted. */
    private boolean recount;
    /** Stores that are not counted yet. */
    private final Deque<Store> pending = new ArrayDeque<>();
    private int upkeep = UPKEEP;

    /** Listeners by kind. Those under null hear everything. */
    private final Map<ArchiveKey, List<Listener>> listeners = new HashMap<>();
    /** Every listener with the kinds it asked for. */
    private final Map<Listener, Set<ArchiveKey>> listening = new IdentityHashMap<>();
    private final Map<ArchiveKey, Boolean> storable = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ArchiveKey, Boolean> eldest) {
            return size() > REMEMBERED_SIZES;
        }
    };

    public HeartBlockEntity(BlockPos pos, BlockState state) {
        super(ArchiveContent.HEART_BE.get(), pos, state);
    }

    public IEnergyStorage energy() {
        return input;
    }

    public State state() {
        return state;
    }

    /** The second Heart that stops this one, or null. */
    @Nullable
    public HeartBlockEntity other() {
        return found.other() != null && !found.other().isRemoved() ? found.other() : null;
    }

    /** Aether in each tick, with the difficulty setting. */
    public int cost() {
        return Knob.ARCHIVE_POWER.scale(upkeep);
    }

    /** Without the Heart. */
    public int deviceCount() {
        return Math.max(0, devices.size() - 1);
    }

    public ArchiveIndex index() {
        return index;
    }

    // ---- Work ----

    void serverTick() {
        ServerLevel level = (ServerLevel) this.level;
        int now = level.getServer().getTickCount();
        asleep = !isAwake(now) && lastTick > 0;
        lastTick = now;
        if (!settled) settle(level);
        jobs.tick();
        boolean check = Math.floorMod(now + worldPosition.hashCode(), CHECK_INTERVAL) == 0;
        if (look || check && networksChanged() || Math.floorMod(now + worldPosition.hashCode(), SEARCH_INTERVAL) == 0) search();
        if (recount) recount();
        if (!pending.isEmpty()) count();
        if (check) upkeep = devices.stream().mapToInt(ArchiveDevice::upkeep).sum();
        update();
    }

    private boolean isAwake(int now) {
        return now - lastTick <= CHECK_INTERVAL;
    }

    /** Jobs belong to an id. A copy of a Heart, made in creative mode or with a command, becomes a Heart of its own. */
    private void settle(ServerLevel level) {
        HeartData data = HeartData.of(level.getServer());
        GlobalPos here = GlobalPos.of(level.dimension(), worldPosition), other = id == null ? null : data.place(id);
        Boolean stands = other != null && !other.equals(here) ? stands(level.getServer(), other) : Boolean.FALSE;
        if (stands == null) return;
        settled = true;
        asked = null;
        if (stands) {
            Aetherworks.LOGGER.info("The Archive Heart at {} is a copy of the one at {}, and starts without its jobs", here, other);
            id = null;
        }
        if (id == null) id = UUID.randomUUID();
        data.put(id, here);
        jobs = CraftContent.board(this);
        setChanged();
    }

    /**
     * Whether there is a Heart with this id at that place, or null while that is not known yet. What was noted about places
     * can be older than the land itself, after a crash or when a part of the world was replaced. A chunk that is not loaded
     * stays so: only its file is read.
     */
    @Nullable
    private Boolean stands(MinecraftServer server, GlobalPos place) {
        ServerLevel there = server.getLevel(place.dimension());
        BlockPos pos = place.pos();
        if (there == null) return false;
        // Hearts leave this list when their chunk has been saved, so until then the file may be older.
        for (HeartBlockEntity heart : ArchiveNet.hearts()) if (heart.level == there && heart.worldPosition.equals(pos) && id.equals(heart.id)) return true;
        if (PipeNetworks.isReady(there, pos)) return there.getBlockEntity(pos) instanceof HeartBlockEntity heart && id.equals(heart.id);
        if (asked == null || !asked.place.equals(place)) asked = new Asked(place, there.getChunkSource().chunkMap.read(new ChunkPos(pos)));
        if (!asked.chunk.isDone()) return null;
        if (asked.chunk.isCompletedExceptionally()) {
            // The game has written the reason to the log. Perhaps the file can be read later.
            if (Math.floorMod(lastTick, SEARCH_INTERVAL) == 0) asked = null;
            return null;
        }
        CompoundTag chunk = asked.chunk.join().orElse(null);
        if (chunk != null) for (Tag each : chunk.getList("block_entities", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) each;
            if (BlockEntity.getPosFromTag(saved).equals(pos) && saved.hasUUID("Id") && id.equals(saved.getUUID("Id"))) return true;
        }
        return false;
    }

    /** Makes it search again in the next tick. */
    public void look() {
        look = true;
    }

    /** Whether one of these blocks or networks is part of what it found. */
    public boolean reaches(Set<Spot> spots, Set<Network> networks) {
        if (spots.contains(new Spot(level, worldPosition))) return true;
        for (Spot spot : spots) if (found.places().contains(spot)) return true;
        for (Network network : networks) if (found.networks().containsKey(network)) return true;
        return false;
    }

    private boolean networksChanged() {
        for (var entry : found.networks().entrySet()) {
            NetworkNode node = entry.getValue();
            if (node.isRemoved() || node.carries() == null || PipeNetworks.get(node) != entry.getKey()) return true;
        }
        return false;
    }

    private void search() {
        look = false;
        found = ArchiveNet.search(this);
        Set<ArchiveDevice> before = devices;
        // Two Hearts would both count the same stores, so neither works.
        devices = found.other() != null || found.tooMany() ? Set.of() : found.devices();
        for (ArchiveDevice device : before) if (!devices.contains(device)) ArchiveNet.disconnect(device, this);
        List<Provider> makers = new ArrayList<>();
        for (ArchiveDevice device : devices) {
            ArchiveNet.connect(device, this);
            Provider provider = device.provider();
            if (provider != null) makers.add(provider);
        }
        providers = makers;
        upkeep = devices.stream().mapToInt(ArchiveDevice::upkeep).sum();
        recount = true;
    }

    /** Called by a device whose stores came or went. */
    void storesChanged() {
        recount = true;
    }

    /** Compares the stores that are counted with those that are there. Only the difference is counted. */
    private void recount() {
        recount = false;
        Set<Store> wanted = new ReferenceLinkedOpenHashSet<>();
        for (ArchiveDevice device : devices) if (device instanceof Store.Holder holder && ArchiveNet.belongs(device, this)) wanted.addAll(holder.stores());
        for (Store store : index.stores()) if (!wanted.contains(store)) index.remove(store);
        pending.clear();
        for (Store store : wanted) if (!index.contains(store)) pending.add(store);
    }

    private void count() {
        List<Store> next = new ArrayList<>();
        for (int kinds = 0; kinds < KINDS_PER_TICK && !pending.isEmpty(); ) {
            Store store = pending.poll();
            kinds += store.kinds() + 1;
            next.add(store);
        }
        index.add(next);
    }

    /** At once, because what leaves an archive may be used elsewhere in the same tick. */
    void detach(Store store) {
        index.remove(store);
        pending.remove(store);
    }

    /** Pays for this tick and works out whether it runs. */
    private void update() {
        State next;
        if (found.tooMany()) next = State.TOO_MANY;
        else if (found.other() != null) next = State.TWO_HEARTS;
        else {
            int cost = cost();
            boolean before = powered;
            powered = powered ? energy.stored() >= cost : energy.stored() >= Math.min(CAPACITY, (long) cost * RESTART_TICKS);
            if (powered) energy.take(cost, false);
            if (before != powered) setChanged();
            // Once it runs, a shelf that joins does not stop it.
            next = !powered ? State.NO_POWER : state != State.RUNNING && (isSettling() || !pending.isEmpty() || isLoading()) ? State.STARTING : State.RUNNING;
        }
        boolean switched = (next == State.RUNNING) != (state == State.RUNNING);
        state = next;
        if (switched || asleep) reset();
        BlockState block = getBlockState();
        if (block.getValue(HeartBlock.LIT) != (state == State.RUNNING)) level.setBlock(worldPosition, block.setValue(HeartBlock.LIT, state == State.RUNNING), Block.UPDATE_CLIENTS);
    }

    /** If the file cannot be read, only the jobs wait for it. */
    private boolean isSettling() {
        return !settled && (asked == null || !asked.chunk.isCompletedExceptionally());
    }

    private boolean isLoading() {
        for (ArchiveDevice device : devices) if (device instanceof Store.Holder holder && holder.loading()) return true;
        return false;
    }

    // ---- Archive ----

    @Override
    public UUID id() {
        return id;
    }

    @Override
    public ServerLevel level() {
        return (ServerLevel) level;
    }

    @Override
    public boolean online() {
        return state == State.RUNNING && !isRemoved() && level instanceof ServerLevel server && isAwake(server.getServer().getTickCount());
    }

    /** Saving something to count its bytes takes time, and the same thing may be offered again and again. */
    private boolean isStorable(ArchiveKey key) {
        return key.components().isEmpty() || index.amount(key) > 0 || storable.computeIfAbsent(key, k -> k.isStorable(level.registryAccess()));
    }

    @Override
    public long insert(ArchiveKey key, long amount, boolean simulate) {
        if (amount <= 0 || !online() || !isStorable(key)) return 0;
        long claimed = Math.clamp(jobs.claim(key, amount, simulate), 0, amount);
        return claimed == amount ? amount : claimed + index.insert(key, amount - claimed, simulate);
    }

    @Override
    public long extract(ArchiveKey key, long amount, boolean simulate) {
        return amount <= 0 || !online() ? 0 : index.extract(key, amount, simulate);
    }

    @Override
    public long amount(ArchiveKey key) {
        return online() ? index.amount(key) : 0;
    }

    @Override
    public void forEach(ObjLongConsumer<ArchiveKey> visitor) {
        if (online()) index.forEach(visitor);
    }

    @Override
    public void listen(Listener listener) {
        if (listening.containsKey(listener)) return;
        Set<ArchiveKey> keys = listener.keys();
        keys = keys == null ? null : Set.copyOf(keys);
        listening.put(listener, keys);
        if (keys == null) listeners.computeIfAbsent(null, k -> new CopyOnWriteArrayList<>()).add(listener);
        else for (ArchiveKey key : keys) listeners.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    @Override
    public void forget(Listener listener) {
        if (!listening.containsKey(listener)) return;
        Set<ArchiveKey> keys = listening.remove(listener);
        for (ArchiveKey key : keys == null ? Collections.<ArchiveKey>singleton(null) : keys) {
            List<Listener> list = listeners.get(key);
            list.removeIf(l -> l == listener);
            if (list.isEmpty()) listeners.remove(key);
        }
    }

    private void changed(ArchiveKey key, long total) {
        if (listeners.isEmpty() || !online()) return;
        for (Listener listener : listeners.getOrDefault(null, List.of())) listener.changed(key, total);
        for (Listener listener : listeners.getOrDefault(key, List.of())) listener.changed(key, total);
    }

    private void reset() {
        for (Listener listener : List.copyOf(listening.keySet())) listener.reset();
    }

    @Override
    public JobBoard jobs() {
        return jobs;
    }

    @Override
    public List<Provider> providers() {
        return providers.stream().sorted(Comparator.comparingInt(Provider::priority).reversed()).toList();
    }

    @Override
    public boolean usePower(int amount) {
        if (amount < 0 || energy.stored() < amount || !online()) return false;
        energy.take(amount, false);
        return true;
    }

    // ---- Lifecycle and saving ----

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) ArchiveNet.add(this);
    }

    @Override
    public void setRemoved() {
        boolean ran = state == State.RUNNING;
        state = State.STARTING;
        if (level instanceof ServerLevel) {
            ArchiveNet.remove(this);
            for (ArchiveDevice device : devices) ArchiveNet.disconnect(device, this);
            devices = Set.of();
            providers = List.of();
            pending.clear();
            for (Store store : index.stores()) index.remove(store);
            look = true;
        }
        super.setRemoved();
        if (ran) reset();
    }

    /** The block is taken away for good. Its item may stand elsewhere next. */
    void forgetPlace() {
        if (id != null && level instanceof ServerLevel server) HeartData.of(server.getServer()).remove(id, GlobalPos.of(server.dimension(), worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (id != null) tag.putUUID("Id", id);
        tag.putInt("Energy", energy.stored());
        tag.putBoolean("Powered", powered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        setId(tag.hasUUID("Id") ? tag.getUUID("Id") : id);
        energy.set(tag.getInt("Energy"));
        powered = tag.getBoolean("Powered");
    }

    private void setId(@Nullable UUID next) {
        if (next == null || next.equals(id)) return;
        // Until it is sure of the new id, it must not go on with the jobs of the old one.
        id = next;
        settled = false;
        jobs = JobBoard.NONE;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        setId(input.get(ArchiveContent.HEART_ID.get()));
        energy.set((int) Math.min(CAPACITY, input.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L)));
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (id != null) builder.set(ArchiveContent.HEART_ID.get(), id);
        if (energy.stored() > 0) builder.set(VaultContent.STORED_ENERGY.get(), (long) energy.stored());
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Id");
        tag.remove("Energy");
    }
}
