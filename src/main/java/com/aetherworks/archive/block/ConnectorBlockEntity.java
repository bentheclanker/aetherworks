package com.aetherworks.archive.block;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.Archive;
import com.aetherworks.archive.ArchiveDevice;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.KeyFilter;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What Intake, Dispatcher and Annex share: the block in front, samples, a redstone switch and a slot for upgrades. */
public abstract class ConnectorBlockEntity extends ArchiveBlockEntity implements FilterMenu.Owner, Clearable {
    /** What it is doing. Sent to clients by position. */
    public enum Status { IDLE, WORKING, OFFLINE, NO_TARGET, SHARED, SWITCHED_OFF, FULL, NO_COUNT }

    /** Ticks between two moves, and between two tries after so many had nothing to do. */
    public static final int INTERVAL = 10, SLOW_INTERVAL = 40;
    private static final int TRIES = 5;
    /** Moved at once, without upgrades. */
    public static final int ITEMS = 64, FLUID = 4000;
    public static final int UPKEEP = 1;

    private final KeyFilter filter = new KeyFilter();
    public Control control = Control.ALWAYS;
    private final ItemStackHandler upgrades = new ItemStackHandler(1) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return hasUpgrades() && stack.is(ModItems.SPEED_UPGRADE.get()); }
        @Override public int getSlotLimit(int slot) { return Upgrades.PER_SLOT; }
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    /** Taken from one side, and then refused by both, which only happens with inventories that do not keep their word. */
    private final Map<ArchiveKey, Long> rest = new LinkedHashMap<>();
    Status status = Status.IDLE;
    private int wait, tries;

    protected ConnectorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Status status() {
        return status;
    }

    public ItemStackHandler upgrades() {
        return upgrades;
    }

    /** Whether it moves things by itself, and so has a redstone switch and a slot for upgrades. */
    public boolean hasUpgrades() {
        return true;
    }

    private int speed() {
        return 1 << Math.min(Upgrades.PER_SLOT, upgrades.getStackInSlot(0).getCount());
    }

    /** Most items or mB for one move. */
    public int batch(boolean fluid) {
        return (fluid ? FLUID : ITEMS) * speed();
    }

    // ---- The block in front ----

    Place target() {
        Direction facing = getBlockState().getValue(ConnectorBlock.FACING);
        return new Place((ServerLevel) level, worldPosition.relative(facing), facing.getOpposite());
    }

    /** Whether there is a block in front that may be used. Parts of an archive may not, or it would work with itself. */
    boolean isUsable(Place target) {
        return PipeNetworks.isWhole(target) && !target.level().getBlockState(target.pos()).isAir() && !(target.level().getBlockEntity(target.pos()) instanceof ArchiveDevice);
    }

    /** Pipes hold nothing themselves, and what goes into one is gone. */
    static boolean isPipe(Place target) {
        return target.level().getBlockEntity(target.pos()) instanceof PipeBlockEntity;
    }

    @Nullable
    static IItemHandler items(Place target) {
        return target.level().getCapability(Capabilities.ItemHandler.BLOCK, target.pos(), target.face());
    }

    @Nullable
    static IFluidHandler fluids(Place target) {
        return target.level().getCapability(Capabilities.FluidHandler.BLOCK, target.pos(), target.face());
    }

    // ---- Work ----

    void serverTick() {
        if (--wait > 0) return;
        boolean moved = work();
        tries = moved ? 0 : Math.min(TRIES, tries + 1);
        wait = tries < TRIES ? INTERVAL : SLOW_INTERVAL;
    }

    private boolean work() {
        Archive archive = archive();
        status = !isSwitchedOn() ? Status.SWITCHED_OFF : archive == null ? Status.OFFLINE : Status.IDLE;
        if (status != Status.IDLE) return false;
        if (!rest.isEmpty() && !returnRest(archive)) {
            status = Status.FULL;
            return false;
        }
        Place target = target();
        IItemHandler items = null;
        IFluidHandler fluids = null;
        if (isUsable(target)) {
            if (ArchiveNet.isAnnexed(PipeNetworks.owner(target))) {
                status = Status.SHARED;
                return false;
            }
            items = items(target);
            fluids = fluids(target);
        }
        if (items == null && fluids == null) {
            status = Status.NO_TARGET;
            return false;
        }
        boolean moved = move(archive, items, fluids);
        if (moved) status = Status.WORKING;
        return moved;
    }

    /** Moves up to one batch. Returns whether anything moved, and may set the status if nothing did. */
    abstract boolean move(Archive archive, @Nullable IItemHandler items, @Nullable IFluidHandler fluids);

    /** Something changed, so it is worth trying again soon. */
    void wake() {
        tries = 0;
        wait = Math.min(wait, INTERVAL);
    }

    /** Its front may have turned to another block. The game does not tell it about that in any other way. */
    @SuppressWarnings("deprecation")
    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        wake();
    }

    /** A signal can come through a block beside it, so from two blocks away. Asking for it must not load a chunk. */
    private boolean isSwitchedOn() {
        return control == Control.ALWAYS || StructureIndex.isReady(level, new BoundingBox(worldPosition).inflatedBy(2))
                && level.hasNeighborSignal(worldPosition) == (control == Control.WITH_SIGNAL);
    }

    void keepRest(ArchiveKey key, long amount) {
        if (amount <= 0) return;
        rest.merge(key, amount, Long::sum);
        setChanged();
    }

    /** What it could neither move nor give back. */
    public Map<ArchiveKey, Long> rest() {
        return Map.copyOf(rest);
    }

    /** Whether everything found a place. */
    boolean returnRest(Archive archive) {
        for (var entry : List.copyOf(rest.entrySet())) {
            long left = entry.getValue() - archive.insert(entry.getKey(), entry.getValue(), false);
            if (left == entry.getValue()) continue;
            if (left > 0) rest.put(entry.getKey(), left);
            else rest.remove(entry.getKey());
            setChanged();
        }
        return rest.isEmpty();
    }

    @Override
    public int upkeep() {
        return UPKEEP;
    }

    // ---- Settings, lifecycle and saving ----

    @Override
    public KeyFilter filter() {
        return filter;
    }

    /** Called after a sample was replaced, on the server. */
    void sampleChanged(int slot) {}

    /** Buttons that only one of them has. */
    boolean hasButton(int id) {
        return false;
    }

    void press(int id) {}

    @Override
    public void settingsChanged() {
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        wake();
    }

    void dropContents() {
        drop(upgrades.extractItem(0, Upgrades.PER_SLOT, false));
        rest.forEach((key, amount) -> {
            if (key instanceof ItemKey item) for (long left = amount; left > 0; left -= item.maxStackSize()) drop(item.stack((int) Math.min(left, item.maxStackSize())));
        });
        rest.clear();
    }

    private void drop(ItemStack stack) {
        if (!stack.isEmpty()) Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
    }

    @Override
    public void clearContent() {
        upgrades.setStackInSlot(0, ItemStack.EMPTY);
        rest.clear();
        setChanged();
    }

    /** What clients need too. */
    void saveSettings(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag samples = new CompoundTag();
        filter.save(samples, registries);
        tag.put("Filter", samples);
        tag.putByte("Control", (byte) control.ordinal());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveSettings(tag, registries);
        tag.put("Upgrades", upgrades.serializeNBT(registries));
        ListTag list = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        rest.forEach((key, amount) -> Amount.CODEC.encodeStart(ops, new Amount(key, amount)).ifSuccess(list::add));
        if (!list.isEmpty()) tag.put("Rest", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        filter.load(tag.getCompound("Filter"), registries);
        control = Control.values()[Math.floorMod(tag.getByte("Control"), Control.values().length)];
        if (tag.contains("Upgrades")) {
            CompoundTag saved = tag.getCompound("Upgrades").copy();
            saved.putInt("Size", 1);
            upgrades.setStackInSlot(0, ItemStack.EMPTY);
            upgrades.deserializeNBT(registries, saved);
        }
        rest.clear();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Tag each : tag.getList("Rest", Tag.TAG_COMPOUND)) Amount.CODEC.parse(ops, each).ifSuccess(a -> rest.merge(a.key(), a.amount(), Long::sum));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveSettings(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
