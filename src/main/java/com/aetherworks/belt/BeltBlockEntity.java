package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The piles on one belt. {@link BeltEngine} moves them; the belt itself never ticks. */
public class BeltBlockEntity extends BlockEntity implements BeltSource, Clearable {
    private record Waiting(BeltSource source, Pile pile, int entry) {}

    /** Front first. */
    final List<Pile> piles = new ArrayList<>(4);
    @Nullable BeltEngine engine;

    // Worked out by the engine.
    @Nullable BeltChain chain;
    @Nullable BeltBlockEntity next, previous;
    int entry, speed = BeltBlock.SPEED, end = BeltEngine.END;
    List<LoaderBlockEntity> takers = List.of();
    /** Whether what waits at the side goes before what comes from behind. */
    boolean sideTurn = true;
    @Nullable BeltSource lastSource;
    private List<Waiting> waiting = List.of();
    @Nullable private Outlet front;

    public BeltBlockEntity(BlockPos pos, BlockState state) {
        this(BeltContent.BELT_BE.get(), pos, state);
    }

    protected BeltBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Direction facing() {
        return getBlockState().getValue(BeltBase.FACING);
    }

    public BeltShape shape() {
        return getBlockState().getOptionalValue(BeltBlock.SHAPE).orElse(BeltShape.STRAIGHT);
    }

    int rise() {
        return shape() == BeltShape.UP ? 1 : 0;
    }

    /** Splitters and sorters decide in their middle where a pile goes. */
    boolean isDevice() {
        return false;
    }

    /** Front first. Not to be changed. */
    public List<Pile> piles() {
        return Collections.unmodifiableList(piles);
    }

    public int speed() {
        return speed;
    }

    public int count() {
        return piles.stream().mapToInt(p -> p.stack.getCount()).sum();
    }

    void insert(Pile pile) {
        int i = 0;
        while (i < piles.size() && piles.get(i).pos >= pile.pos) i++;
        piles.add(i, pile);
    }

    // ---- For the engine ----

    /** Forgets everything about its neighbours. Whoever waits here has to look for a new way. */
    void unlink() {
        speed = getBlockState().getBlock() instanceof BeltBlock block ? block.speed : BeltBlock.SPEED;
        end = isDevice() ? BeltPath.MIDDLE : BeltEngine.END;
        next = previous = null;
        lastSource = null;
        takers = new ArrayList<>(0);
        closeOutlets();
        wakeWaiting();
        waiting = List.of();
        // A turned or changed block may leave piles where there is no place for them.
        for (int i = 0, most = end; i < piles.size(); i++, most -= BeltEngine.GAP) piles.get(i).pos = Math.max(0, Math.min(piles.get(i).pos, most));
    }

    void closeOutlets() {
        if (front != null) front.close();
        front = null;
    }

    private Outlet front() {
        if (front == null) front = new Outlet(engine, worldPosition, facing(), rise(), false, this);
        return front;
    }

    /** Tries to get rid of the pile at the end, on the server. */
    boolean handOn(Pile pile) {
        return front().offer(pile, this);
    }

    /** Belts that kept a gap for a pile of this one may move on. */
    void releaseTargets() {
        if (next != null) engine.stir(next);
    }

    /** Whether an inventory has just refused something or cannot be reached yet, so that it is worth asking again. */
    boolean facesInventory() {
        return front().worthAsking();
    }

    @Nullable
    @Override
    public Task task() {
        return chain == null ? null : chain.task;
    }

    @Nullable
    @Override
    public Pile waiting() {
        return !piles.isEmpty() && piles.getFirst().pos >= end ? piles.getFirst() : null;
    }

    /** Notes that the source has a pile for this belt. */
    void await(BeltSource source, int at) {
        Pile pile = source.waiting();
        if (pile == null) return;
        for (Waiting w : waiting) if (w.source == source && w.pile == pile) return;
        if (waiting.isEmpty()) waiting = new ArrayList<>(2);
        waiting.add(new Waiting(source, pile, at));
    }

    /** Whether piles from behind have to stop before the middle, for one that waits at the side. */
    boolean holds() {
        return sideTurn && !waiting.isEmpty() && otherWaiting(null, BeltPath.MIDDLE) != null;
    }

    /** Another source that waits for the same place. */
    @Nullable
    BeltSource otherWaiting(@Nullable BeltSource source, int at) {
        if (waiting.isEmpty()) return null;
        // Those that have found another way since are not waiting any more.
        waiting.removeIf(w -> w.source.waiting() != w.pile);
        for (Waiting w : waiting) if (w.source != source && w.entry == at) return w.source;
        return null;
    }

    /** The source may want another way now. If it still wants this one, it will say so again. */
    void forget(BeltSource source) {
        if (!waiting.isEmpty()) waiting.removeIf(w -> w.source == source);
        wakeWaiting();
    }

    void wakeWaiting() {
        if (engine != null) for (Waiting w : waiting) engine.wake(w.source.task());
    }

    // ---- Lifecycle and saving ----

    @Override
    public void onLoad() {
        super.onLoad();
        BeltEngine.of(level).add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (engine != null) engine.remove(this);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (engine != null) engine.touch(worldPosition);
    }

    void dropContents() {
        for (Pile pile : piles) Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, pile.stack);
        clearContent();
    }

    /** Commands that move or replace blocks call this first, so that nothing drops as well. */
    @Override
    public void clearContent() {
        if (engine != null) for (Pile pile : piles) engine.tell(BeltEvent.remove(worldPosition, pile), worldPosition, null);
        piles.clear();
        if (level != null) level.blockEntityChanged(worldPosition);
        if (engine == null) return;
        engine.stir(this);
        wakeWaiting();
        releaseTargets();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Pile pile : piles) {
            CompoundTag entry = new CompoundTag();
            entry.put("Item", pile.stack.save(registries));
            entry.putShort("Pos", (short) pile.pos);
            list.add(entry);
        }
        if (!list.isEmpty()) tag.put("Piles", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        boolean known = engine != null && engine.client;
        if (known) engine.forget(this);
        piles.clear();
        // Only what is sent to clients has the numbers.
        int[] ids = tag.getIntArray("Ids");
        ListTag list = tag.getList("Piles", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ItemStack stack = ItemStack.parseOptional(registries, entry.getCompound("Item"));
            if (stack.isEmpty()) continue;
            Pile pile = i < ids.length ? new Pile(ids[i], stack, 0) : new Pile(stack);
            pile.pos = Math.max(0, Math.min(BeltEngine.END, entry.getShort("Pos")));
            pile.belt = this;
            insert(pile);
        }
        if (known) engine.learn(this);
        if (engine != null) engine.stir(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        if (!piles.isEmpty()) tag.putIntArray("Ids", piles.stream().mapToInt(p -> p.id).toArray());
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
