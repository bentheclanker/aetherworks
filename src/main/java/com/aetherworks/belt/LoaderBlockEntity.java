package com.aetherworks.belt;

import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

/** Takes a pile from what is behind it and gives it to what is in front. It sleeps while there is nothing to do. */
public class LoaderBlockEntity extends BlockEntity implements BeltSource, GhostHolder, Clearable {
    public static final int SAMPLES = 9;
    private static final int INTERVAL = 4;

    private final GhostSlots samples = new GhostSlots(SAMPLES);
    /** The samples are what may not pass, instead of what may. */
    public boolean deny;
    /** Most items it takes at once. */
    public int size = Pile.MAX;
    public Control control = Control.ALWAYS;
    /** What it is carrying. */
    @Nullable private Pile held;

    private final Task task = new Task(this::work);
    /** Set while it is loaded. */
    @Nullable private BeltEngine joined;
    private long ready;
    @Nullable private Outlet front, back;
    private final IItemHandler input = new Input(true), closed = new Input(false);

    public LoaderBlockEntity(BlockPos pos, BlockState state) {
        super(BeltContent.LOADER_BE.get(), pos, state);
    }

    Direction facing() {
        return getBlockState().getValue(LoaderBlock.FACING);
    }

    public ItemStack held() {
        return held == null ? ItemStack.EMPTY : held.stack;
    }

    private boolean allows(ItemStack stack) {
        return samples.isEmpty(0, SAMPLES) || samples.contains(stack, 0, SAMPLES) != deny;
    }

    /** A signal can come through a block beside it, so from two blocks away. Asking for it must not load a chunk. */
    private boolean signalLoaded() {
        return control == Control.ALWAYS || StructureIndex.isReady(level, new BoundingBox(worldPosition).inflatedBy(2));
    }

    private boolean switchedOn() {
        return control == Control.ALWAYS || signalLoaded() && level.hasNeighborSignal(worldPosition) == (control == Control.WITH_SIGNAL);
    }

    // ---- Work ----

    @Override
    public Task task() {
        return task;
    }

    @Nullable
    @Override
    public Pile waiting() {
        return isRemoved() || !switchedOn() ? null : held;
    }

    private BeltEngine engine() {
        return BeltEngine.of(level);
    }

    /** Whether the belt runs past its back. One that ends there hands over its piles by itself. */
    boolean takesFrom(BeltBlockEntity belt) {
        return !belt.isDevice() && !belt.shape().isSlope() && belt.facing() != facing() && belt.getBlockPos().equals(worldPosition.relative(facing().getOpposite()));
    }

    void relink() {
        if (front != null) front.close();
        if (back != null) back.close();
        front = back = null;
    }

    private boolean work() {
        if (level.isClientSide || isRemoved()) return false;
        BeltEngine engine = engine();
        if (!switchedOn()) {
            // Nothing tells it when the chunk beside it arrives.
            if (!signalLoaded()) engine.retry(task);
            return false;
        }
        if (front == null) front = new Outlet(engine, worldPosition, facing(), 0, true, this);
        if (back == null) back = new Outlet(engine, worldPosition, facing().getOpposite(), 0, false, this);
        if (engine.time < ready) {
            engine.after(task, (int) (ready - engine.time));
            return false;
        }
        boolean moved = push();
        if (held == null && pull(engine)) {
            push();
            moved = true;
        }
        if (moved) {
            setChanged();
            ready = engine.time + INTERVAL;
            task.delay = 0;
            engine.after(task, INTERVAL);
        } else if ((held == null ? back : front).worthAsking()) engine.retry(task);
        return false;
    }

    private boolean push() {
        if (held == null) return false;
        Pile pile = held;
        boolean moved = front.offer(pile, this);
        if (pile.belt != null || pile.stack.isEmpty()) held = null;
        return moved;
    }

    private boolean pull(BeltEngine engine) {
        BeltBlockEntity belt = engine.belt(worldPosition.relative(facing().getOpposite()));
        if (belt != null) {
            if (takesFrom(belt)) for (Pile pile : belt.piles) {
                if (pile.pos < BeltPath.MIDDLE || !allows(pile.stack)) continue;
                held = new Pile(engine.take(belt, pile, Math.min(size, pile.stack.getCount())));
                return true;
            }
            return false;
        }
        IItemHandler source = back.inventory();
        if (source == null) return false;
        ItemStack taken = ItemStack.EMPTY;
        for (int slot = 0; slot < source.getSlots() && (taken.isEmpty() || taken.getCount() < Math.min(size, Pile.limit(taken))); slot++) {
            // Looked at first, because something taken out cannot always be put back.
            ItemStack offered = source.extractItem(slot, size - taken.getCount(), true);
            if (offered.isEmpty() || (taken.isEmpty() ? !allows(offered) : !ItemStack.isSameItemSameComponents(taken, offered) || taken.getCount() + offered.getCount() > Pile.limit(taken))) continue;
            ItemStack got = source.extractItem(slot, size - taken.getCount(), false);
            if (taken.isEmpty()) taken = got;
            else if (ItemStack.isSameItemSameComponents(taken, got)) taken.grow(got.getCount());
            else {
                // An inventory that does not keep its word. Rather a belated item than a lost one.
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, got);
            }
        }
        if (taken.isEmpty()) return false;
        held = new Pile(taken);
        return true;
    }

    /** Something next to it changed: contents, blocks or redstone. */
    void nudge() {
        if (level.isClientSide) return;
        engine().nudge(worldPosition);
        // Switched off, it does not ask the belt for a gap any more.
        if (held != null && front != null && front.belt != null) engine().stir(front.belt);
    }

    // ---- Items from pipes, hoppers and belts ----

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        return side == facing() ? closed : input;
    }

    /** One slot that only takes. The front takes nothing, but pipes should still join it. */
    private final class Input implements IItemHandler {
        private final boolean open;

        Input(boolean open) {
            this.open = open;
        }

        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return held(); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return Pile.MAX; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return open && allows(stack); }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack) || held != null && !ItemStack.isSameItemSameComponents(held.stack, stack)) return stack;
            int fits = Math.min(stack.getCount(), Pile.limit(stack) - held().getCount());
            if (fits <= 0) return stack;
            if (!simulate) {
                if (held == null) held = new Pile(stack.copyWithCount(fits));
                else held.stack.grow(fits);
                setChanged();
                engine().wake(task);
            }
            return stack.copyWithCount(stack.getCount() - fits);
        }
    }

    // ---- Settings, lifecycle and saving ----

    @Override
    public GhostSlots samples() {
        return samples;
    }

    @Override
    public void settingsChanged() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        nudge();
    }

    @Override
    public void onLoad() {
        super.onLoad();
        task.ended = false;
        joined = engine();
        joined.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        task.ended = true;
        relink();
        if (joined != null) joined.remove(this);
        joined = null;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (joined != null) joined.touch(worldPosition);
    }

    void dropContents() {
        if (held != null) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), held.stack);
        clearContent();
    }

    /** Commands that move or replace blocks call this first, so that nothing drops as well. */
    @Override
    public void clearContent() {
        held = null;
        setChanged();
        if (joined != null && front != null && front.belt != null) joined.stir(front.belt);
    }

    private void saveSettings(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Deny", deny);
        tag.putByte("Size", (byte) size);
        tag.putByte("Control", (byte) control.ordinal());
        samples.save(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveSettings(tag, registries);
        if (held != null) tag.put("Held", held.stack.save(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        deny = tag.getBoolean("Deny");
        size = tag.contains("Size") ? Math.clamp(tag.getByte("Size"), 1, Pile.MAX) : Pile.MAX;
        control = Control.values()[Math.floorMod(tag.getByte("Control"), Control.values().length)];
        samples.load(tag, registries);
        ItemStack stack = ItemStack.parseOptional(registries, tag.getCompound("Held"));
        held = stack.isEmpty() ? null : new Pile(stack);
    }

    /** What it holds changes too often to be sent, and nobody sees it. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveSettings(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
