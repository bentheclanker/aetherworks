package com.aetherworks.network;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.config.Knob;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** One conduit inside a {@link PipeBlockEntity}, which may hold several of different kinds. */
public final class Conduit implements NetworkNode {
    /** Ticks between moves of items and fluids. */
    public static final int INTERVAL = 10;
    /** Largest sample that keeps its details, in bytes of memory. */
    private static final int MAX_SAMPLE_SIZE = 8192;
    public static final int ITEMS_PER_MOVE = 8, FLUID_PER_MOVE = 500;

    public final PipeBlockEntity bundle;
    public final PipeKind kind;
    public final ConduitTier tier;
    private final SideSettings[] sides = new SideSettings[6];
    /** One bit for each side: where it meets another conduit, and where it meets a block that it serves. For shape and looks only. */
    int links, ends;
    /** Where it leads from the middle of its own block to its place in a shared block. */
    int plates;
    /** The redstone signal given out on each side. Saved, so that nothing flickers when a world loads. */
    final byte[] emitted = new byte[6];
    /** For each side, the tank of that neighbour to try first. The turn moves on, so that one pipe empties all tanks of a machine. */
    private final int[] tankTurn = new int[6];

    Conduit(PipeBlockEntity bundle, PipeKind kind, ConduitTier tier) {
        this.bundle = bundle;
        this.kind = kind;
        this.tier = tier;
        for (int i = 0; i < 6; i++) sides[i] = new SideSettings();
    }

    // ---- Settings ----

    /** Read freely, but change only through {@link #change}. */
    public SideSettings side(Direction side) {
        return sides[side.ordinal()];
    }

    /** Changes the settings of one side and tells everyone who needs to know. */
    public void change(Direction side, java.util.function.Consumer<SideSettings> change) {
        change.accept(side(side));
        bundle.settingsChanged(this);
    }

    public Mode mode(Direction side) {
        return side(side).mode;
    }

    public void setMode(Direction side, Mode mode) {
        change(side, s -> s.mode = mode);
    }

    public Mode cycleMode(Direction side) {
        setMode(side, mode(side).next(kind));
        return mode(side);
    }

    public int cyclePriority(Direction side) {
        change(side, s -> s.priority = (s.priority + 1) % (SideSettings.MAX_PRIORITY + 1));
        return priority(side);
    }

    /** Makes this the only sample in the filter, or clears the filter if the sample is empty. */
    public void setFilter(Direction side, ItemStack sample) {
        change(side, s -> {
            java.util.Arrays.fill(s.filter, ItemStack.EMPTY);
            s.filter[0] = sample(sample);
            s.deny = false;
        });
    }

    /**
     * One of that item to keep in a filter. Samples are free and are sent to everyone nearby, so a box full of books is
     * remembered only as a box.
     */
    ItemStack sample(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack one = stack.copyWithCount(1);
        return one.isComponentsPatchEmpty() || one.save(getLevel().registryAccess()).sizeInBytes() <= MAX_SAMPLE_SIZE ? one : new ItemStack(one.getItem());
    }

    /** Whether it shows a connection on that side. */
    public boolean connected(Direction side) {
        return ((links | ends) & 1 << side.ordinal()) != 0;
    }

    public ItemStack asItem() {
        return new ItemStack(ModBlocks.conduit(kind, tier));
    }

    // ---- Being part of a network ----

    @Override
    public Level getLevel() {
        return bundle.getLevel();
    }

    @Override
    public BlockPos getBlockPos() {
        return bundle.getBlockPos();
    }

    @Override
    public boolean isRemoved() {
        return bundle.isRemoved() || bundle.conduit(kind) != this;
    }

    @Override
    public PipeKind carries() {
        return kind;
    }

    @Override
    public boolean joins(Direction side) {
        return mode(side) != Mode.OFF;
    }

    @Override
    public boolean accepts(Direction side) {
        return joins(side);
    }

    @Override
    public boolean delivers(Direction side) {
        return mode(side).inserts();
    }

    @Override
    public boolean active(Direction side) {
        SideSettings s = side(side);
        return s.control == Control.ALWAYS || bundle.hasSignal(s.signal) == (s.control == Control.WITH_SIGNAL);
    }

    @Override
    public int priority(Direction side) {
        return side(side).priority;
    }

    @Override
    public int channel(Direction side) {
        return side(side).channel;
    }

    // ---- Taking things out of neighbours ----

    boolean extracts() {
        if (kind == PipeKind.REDSTONE) return false;
        for (SideSettings s : sides) if (s.mode.extracts()) return true;
        return false;
    }

    void tick() {
        Level level = getLevel();
        if (kind != PipeKind.POWER && (level.getGameTime() + getBlockPos().asLong()) % INTERVAL != 0) return;
        for (Direction side : Direction.values()) {
            if (!mode(side).extracts() || !active(side)) continue;
            Place from = PipeNetworks.neighbour(level, getBlockPos(), side);
            if (from == null || !PipeNetworks.isReady(from)) continue;
            // Conduits pass things on by themselves; only other blocks are emptied.
            if (from.level().getBlockEntity(from.pos()) instanceof PipeBlockEntity) continue;
            switch (kind) {
                case POWER -> extractPower(side, from);
                case ITEM -> extractItems(side, from);
                case FLUID, AETHER -> extractFluid(level, side, from);
                case REDSTONE -> {}
            }
        }
    }

    private void extractPower(Direction side, Place from) {
        IEnergyStorage source = from.level().getCapability(Capabilities.EnergyStorage.BLOCK, from.pos(), from.face());
        if (source == null || !source.canExtract()) return;
        int offered = source.extractEnergy(PipeNetworks.powerLimit(this), true);
        // Insert first, then remove exactly what was accepted, so nothing is lost or copied.
        int moved = PipeNetworks.insertEnergy(this, offered, from, channel(side), false);
        if (moved > 0) source.extractEnergy(moved, false);
    }

    private void extractItems(Direction side, Place from) {
        IItemHandler source = from.level().getCapability(Capabilities.ItemHandler.BLOCK, from.pos(), from.face());
        var network = PipeNetworks.idle(this);
        if (source == null || network == null) return;
        SideSettings settings = side(side);
        int budget = Knob.PIPE_RATE.scale(ITEMS_PER_MOVE * network.tier.speed);
        for (int slot = 0; slot < source.getSlots() && budget > 0; slot++) {
            // Fast conduits may take several stacks' worth from one large slot, but only a stack at a time.
            while (budget > 0) {
                ItemStack offered = source.extractItem(slot, budget, true);
                if (offered.isEmpty() || !settings.allows(offered)) break;
                int room = offered.getCount() - insertItem(offered.copy(), from, settings.channel, true).getCount();
                if (room <= 0) break;
                // Ask again for exactly that much, because some inventories only give all or nothing.
                offered = source.extractItem(slot, room, true);
                if (offered.isEmpty()) break;
                int moved = offered.getCount() - insertItem(offered.copy(), from, settings.channel, false).getCount();
                if (moved <= 0) break;
                source.extractItem(slot, moved, false);
                budget -= moved;
            }
        }
    }

    private void extractFluid(Level level, Direction side, Place from) {
        IFluidHandler source = from.level().getCapability(Capabilities.FluidHandler.BLOCK, from.pos(), from.face());
        var network = PipeNetworks.idle(this);
        if (source == null || network == null) return;
        int budget = Knob.PIPE_RATE.scale(FLUID_PER_MOVE * network.tier.speed);
        if (moveFluid(side, from, source, budget) || budget >= FluidType.BUCKET_VOLUME) return;
        // Cauldrons only move whole buckets, so try one as often as the normal rate would add up to it.
        int every = Math.ceilDiv(FluidType.BUCKET_VOLUME, budget);
        if ((level.getGameTime() + getBlockPos().asLong()) / INTERVAL % every == 0) moveFluid(side, from, source, FluidType.BUCKET_VOLUME);
    }

    /** Moves up to budget from one of the source's tanks. Returns whether anything moved. */
    private boolean moveFluid(Direction side, Place from, IFluidHandler source, int budget) {
        SideSettings settings = side(side);
        int tanks = source.getTanks(), first = tankTurn[side.ordinal()];
        for (int n = 0; n < tanks; n++) {
            int tank = (first + n) % tanks;
            FluidStack held = source.getFluidInTank(tank);
            if (held.isEmpty() || !kind.carries(held) || !settings.allows(held)) continue;
            FluidStack offered = source.drain(held.copyWithAmount(budget), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int room = insertFluid(offered, from, settings.channel, IFluidHandler.FluidAction.SIMULATE);
            if (room <= 0) continue;
            // As with items: a cauldron, for example, refuses to give part of its contents.
            offered = source.drain(offered.copyWithAmount(room), IFluidHandler.FluidAction.SIMULATE);
            if (offered.isEmpty()) continue;
            int moved = insertFluid(offered, from, settings.channel, IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                source.drain(offered.copyWithAmount(moved), IFluidHandler.FluidAction.EXECUTE);
                tankTurn[side.ordinal()] = tank + 1;
                return true;
            }
        }
        return false;
    }

    // ---- Delivering to the network ----

    private ItemStack insertItem(ItemStack stack, @Nullable Place except, int channel, boolean simulate) {
        var network = PipeNetworks.idle(this);
        if (network == null) return stack;
        network.busy = true;
        var from = PipeNetworks.owner(except);
        // A block touched by two conduits must not have its space counted twice in a simulation.
        Set<PipeNetworks.Spot> counted = new HashSet<>();
        try {
            for (var end : network.endpoints) {
                if (stack.isEmpty()) break;
                var owner = PipeNetworks.owner(end.target());
                if (!end.serves(channel) || !end.settings().allows(stack) || counted.contains(owner)) continue;
                IItemHandler target = PipeNetworks.handler(end, Capabilities.ItemHandler.BLOCK, from);
                if (target == null) continue;
                int before = stack.getCount();
                stack = ItemHandlerHelper.insertItemStacked(target, stack, simulate);
                if (simulate && stack.getCount() < before) counted.add(owner);
            }
            return stack;
        } finally {
            network.busy = false;
        }
    }

    private int insertFluid(FluidStack stack, @Nullable Place except, int channel, IFluidHandler.FluidAction action) {
        var network = PipeNetworks.idle(this);
        if (network == null || !kind.carries(stack)) return 0;
        network.busy = true;
        var from = PipeNetworks.owner(except);
        Set<PipeNetworks.Spot> counted = new HashSet<>();
        int left = stack.getAmount();
        try {
            for (var end : network.endpoints) {
                if (left <= 0) break;
                var owner = PipeNetworks.owner(end.target());
                if (!end.serves(channel) || !end.settings().allows(stack) || counted.contains(owner)) continue;
                IFluidHandler target = PipeNetworks.handler(end, Capabilities.FluidHandler.BLOCK, from);
                if (target == null) continue;
                int filled = target.fill(stack.copyWithAmount(left), action);
                left -= filled;
                if (action.simulate() && filled > 0) counted.add(owner);
            }
            return stack.getAmount() - left;
        } finally {
            network.busy = false;
        }
    }

    // ---- What neighbours see. A null side is open and reaches every colour. ----

    private int colour(@Nullable Direction side) {
        return side == null ? PipeNetworks.ANY_CHANNEL : channel(side);
    }

    private boolean open(@Nullable Direction side) {
        return side == null || active(side);
    }

    @Nullable
    public IEnergyStorage energyView(@Nullable Direction side) {
        if (kind != PipeKind.POWER || side != null && !joins(side)) return null;
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return open(side) ? PipeNetworks.insertEnergy(Conduit.this, max, PipeNetworks.neighbour(Conduit.this, side), colour(side), simulate) : 0; }
            @Override public int extractEnergy(int max, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return 0; }
            @Override public int getMaxEnergyStored() { return PipeNetworks.CONDUIT_LIMIT * tier.speed; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
    }

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        if (kind != PipeKind.ITEM || side != null && !joins(side)) return null;
        return new IItemHandler() {
            @Override public int getSlots() { return 1; }
            @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return open(side) ? Conduit.this.insertItem(stack.copy(), PipeNetworks.neighbour(Conduit.this, side), colour(side), simulate) : stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return 64; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
        };
    }

    @Nullable
    public IFluidHandler fluidView(@Nullable Direction side) {
        if (!kind.isFluid() || side != null && !joins(side)) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
            // Conduits hold nothing: the only limit is what the far ends accept.
            @Override public int getTankCapacity(int tank) { return FLUID_PER_MOVE * tier.speed; }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return kind.carries(stack); }
            @Override public int fill(FluidStack resource, FluidAction action) { return resource.isEmpty() || !open(side) ? 0 : insertFluid(resource, PipeNetworks.neighbour(Conduit.this, side), colour(side), action); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int max, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    // ---- Saving ----

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", kind.id);
        tag.putString("Tier", tier.id);
        ListTag list = new ListTag();
        for (SideSettings s : sides) list.add(s.save(registries));
        tag.put("Sides", list);
        tag.putByte("Links", (byte) links);
        tag.putByte("Ends", (byte) ends);
        tag.putByte("Plates", (byte) plates);
        if (kind == PipeKind.REDSTONE) tag.putByteArray("Emitted", emitted.clone());
        return tag;
    }

    /** Null if the data is not from this version of the mod. */
    @Nullable
    static Conduit load(PipeBlockEntity bundle, CompoundTag tag, HolderLookup.Provider registries) {
        PipeKind kind = PipeKind.byId(tag.getString("Kind"));
        if (kind == null) return null;
        ConduitTier tier = ConduitTier.BASIC;
        for (ConduitTier t : ConduitTier.values()) if (kind.hasTiers() && t.id.equals(tag.getString("Tier"))) tier = t;
        Conduit conduit = new Conduit(bundle, kind, tier);
        ListTag list = tag.getList("Sides", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(6, list.size()); i++) conduit.sides[i].load(list.getCompound(i), registries);
        conduit.links = tag.getByte("Links");
        conduit.ends = tag.getByte("Ends");
        conduit.plates = tag.getByte("Plates");
        byte[] signals = tag.getByteArray("Emitted");
        System.arraycopy(signals, 0, conduit.emitted, 0, Math.min(6, signals.length));
        return conduit;
    }

    /** Settings as saved before several conduits could share a block. */
    void loadOld(CompoundTag tag, HolderLookup.Provider registries) {
        int[] modes = tag.getIntArray("Modes"), priorities = tag.getIntArray("Priorities");
        ListTag filters = tag.getList("Filters", Tag.TAG_COMPOUND);
        for (int i = 0; i < 6; i++) {
            if (i < modes.length) sides[i].mode = Mode.values()[Math.floorMod(modes[i], 3)];
            if (i < priorities.length) sides[i].priority = Math.clamp(priorities[i], 0, SideSettings.MAX_PRIORITY);
            if (i < filters.size()) sides[i].filter[0] = ItemStack.parseOptional(registries, filters.getCompound(i));
        }
    }

    void copySettings(Conduit from, HolderLookup.Provider registries) {
        for (int i = 0; i < 6; i++) sides[i].load(from.sides[i].save(registries), registries);
    }
}
