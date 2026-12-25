package com.aetherworks.vault;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.structure.StructureController;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The controller of a giant tank or battery, and the only place where its contents are. While the walls are open they wait
 * here, and when the controller is broken they go with its item.
 * <p>
 * A box may have several controllers. The one with the lowest position leads: it takes over what the others hold, and only
 * it counts as formed. The others follow it, which means that they are empty and show its screen.
 */
public abstract class VaultBlockEntity extends BlockEntity implements StructureController {
    public static final PortMode IN = new PortMode("vault_in", false, true, true), OUT = new PortMode("vault_out", false, true, true);
    private static final List<PortMode> MODES = List.of(PortMode.ALL, IN, OUT);
    /** Ticks between two updates of the level that clients draw, and the number of steps it is drawn in. */
    private static final int SYNC_EVERY = 10, SYNC_STEPS = 128;

    public enum Status {
        /** The walls have a hole, or something is in the way. */
        SEALED,
        WORKING,
        /** Holds more than this box has room for, so it only gives. */
        OVERFULL,
        TWO_FLUIDS,
        TOO_MUCH,
        NO_CELLS;

        public boolean good() {
            return this == WORKING;
        }

        public Component text() {
            return Component.translatable("gui.aetherworks.vault.status." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Why the controllers of a whole box cannot work together. */
    protected record Refusal(Status status, Component text) {}

    /** What a whole box is made of. */
    protected static final class Parts implements Cuboid.Visitor {
        final List<BlockPos> controllers = new ArrayList<>();
        long cells;
        int ports, windows, highestWindow = Integer.MIN_VALUE;

        @Override
        public void visit(BlockPos pos, BlockState state, @Nullable Direction outward) {
            Block block = state.getBlock();
            if (block instanceof CellBlock cell) cells += cell.capacity;
            if (outward == null) return;
            if (block instanceof VaultPortBlock) ports++;
            else if (block instanceof VaultControllerBlock) controllers.add(pos.immutable());
            else if (block == StructureContent.AETHERGLASS.get()) {
                windows |= 1 << outward.ordinal();
                highestWindow = Math.max(highestWindow, pos.getY());
            }
        }
    }

    private boolean formed;
    /** The box while this controller leads or follows, walls included. */
    @Nullable private BoundingBox box;
    /** The controller that this one follows. */
    @Nullable private BlockPos leader;
    private long capacity;
    private int ports, windows, highestWindow;
    @Nullable private Refusal refusal;

    /** Moved in this second so far, and in the last whole one. */
    private long in, out, lastIn, lastOut;
    private int lastSignal, sentStep;
    private long sentAt;

    protected VaultBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // ---- What tanks and batteries do in their own way ----

    protected abstract Cuboid shape();

    protected abstract long capacity(BoundingBox inside, Parts parts);

    /** What this controller itself holds, in mB or aether. */
    public abstract long stored();

    /** Moves everything that the others hold into this one, or nothing if it does not go together. */
    @Nullable
    protected abstract Refusal takeOver(List<VaultBlockEntity> others);

    // ---- Shape ----

    @Override
    public boolean formed() {
        return formed;
    }

    /** The controller that has the contents: this one, unless it follows another. */
    public VaultBlockEntity leader() {
        return leader != null && level != null && PipeNetworks.isReady(level, leader) && level.getBlockEntity(leader) instanceof VaultBlockEntity other
                && other.formed && other.contains(worldPosition) ? other : this;
    }

    @Override
    public boolean contains(BlockPos pos) {
        return box != null && box.isInside(pos);
    }

    @Override
    public BoundingBox area() {
        return box != null ? box : new BoundingBox(worldPosition).inflatedBy(AetherConfig.MAX_VAULT_SIZE.get());
    }

    /** The direction that the wall at pos faces. Only for places in a wall while formed. */
    Direction outward(BlockPos pos) {
        return pos.getX() == box.minX() ? Direction.WEST : pos.getX() == box.maxX() ? Direction.EAST : pos.getY() == box.minY() ? Direction.DOWN
                : pos.getY() == box.maxY() ? Direction.UP : pos.getZ() == box.minZ() ? Direction.NORTH : Direction.SOUTH;
    }

    /** Stone inside does not report itself, but looking at a large box takes a moment. */
    @Override
    public int checkInterval() {
        return 600;
    }

    private Cuboid.Result look(Cuboid.Visitor visitor) {
        var blocks = FixedPattern.blocks(level);
        // Above and below the world there is no wall, and nothing that is still to be loaded.
        return shape().find(pos -> level.isOutsideBuildHeight(pos) ? Blocks.VOID_AIR.defaultBlockState() : blocks.apply(pos), worldPosition, getBlockState().getValue(VaultControllerBlock.FACING), AetherConfig.MAX_VAULT_SIZE.get(), visitor);
    }

    @Override
    public void check() {
        if (!(level instanceof ServerLevel)) return;
        Parts parts = new Parts();
        Cuboid.Result found = look(parts);
        if (!found.complete()) {
            // With part of it not loaded nobody can tell, so all stays as it was.
            if (found.wrong() == null && found.open() == null) return;
            leader().close(null);
            close(null);
            return;
        }
        List<VaultBlockEntity> all = new ArrayList<>();
        for (BlockPos pos : parts.controllers) if (level.getBlockEntity(pos) instanceof VaultBlockEntity vault) all.add(vault);
        all.sort(Comparator.comparingLong(vault -> vault.worldPosition.asLong()));
        VaultBlockEntity first = all.getFirst();
        List<VaultBlockEntity> others = all.subList(1, all.size());
        long room = capacity(found.inside(), parts);
        Refusal refused = room > 0 ? first.takeOver(others) : new Refusal(Status.NO_CELLS, Component.translatable("message.aetherworks.vault_no_cells"));
        if (refused != null) {
            all.forEach(vault -> vault.close(refused));
            return;
        }
        others.forEach(vault -> vault.follow(first, found.box()));
        first.lead(found.box(), room, parts);
    }

    private void lead(BoundingBox now, long room, Parts parts) {
        boolean same = formed && now.equals(box);
        boolean asBefore = same && capacity == room && ports == parts.ports && windows == parts.windows && highestWindow == parts.highestWindow;
        BoundingBox before = formed ? box : now;
        formed = true;
        box = now;
        leader = null;
        refusal = null;
        capacity = room;
        ports = parts.ports;
        windows = parts.windows;
        highestWindow = parts.highestWindow;
        if (asBefore) return;
        setChanged();
        if (!same) StructureIndex.changed(this, before);
        sync();
    }

    private void follow(VaultBlockEntity first, BoundingBox now) {
        if (!formed && first.worldPosition.equals(leader) && now.equals(box)) return;
        release();
        leader = first.worldPosition;
        box = now;
        refusal = null;
        setChanged();
    }

    private void close(@Nullable Refusal why) {
        refusal = why;
        if (!formed && leader == null) return;
        release();
        setChanged();
    }

    /** Lets go of the box, its ports and its picture. */
    private void release() {
        BoundingBox before = box;
        boolean was = formed;
        formed = false;
        box = null;
        leader = null;
        capacity = in = out = lastIn = lastOut = 0;
        ports = windows = 0;
        if (!was) return;
        StructureIndex.changed(this, before);
        sync();
    }

    /** Something may turn the controller in place, so that it looks at another box or none. */
    @Override
    public void setBlockState(BlockState state) {
        boolean turned = state.getValue(VaultControllerBlock.FACING) != getBlockState().getValue(VaultControllerBlock.FACING);
        super.setBlockState(state);
        if (!turned || !(level instanceof ServerLevel)) return;
        // While the box is still known, so that the leader hears of it too.
        StructureIndex.changed(level, worldPosition);
        close(null);
        StructureIndex.changed(level, worldPosition);
    }

    @Override
    public Map<BlockPos, BlockState> missing() {
        Cuboid.Result found = look((pos, state, outward) -> {});
        return found.wrong() == null ? Map.of() : Map.of(found.wrong(), found.expected());
    }

    @Nullable
    @Override
    public Component problem() {
        if (refusal != null) return refusal.text;
        Direction open = look((pos, state, outward) -> {}).open();
        return open == null ? null : Component.translatable("message.aetherworks.vault_open." + open.getName(), AetherConfig.MAX_VAULT_SIZE.get());
    }

    @Override
    public List<PortMode> portModes() {
        return MODES;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        StructureIndex.add(this);
    }

    @Override
    public void setRemoved() {
        StructureIndex.remove(this);
        super.setRemoved();
    }

    // ---- For screens, comparators and drawing ----

    public Status status() {
        return refusal != null ? refusal.status : !formed ? Status.SEALED : stored() > capacity ? Status.OVERFULL : Status.WORKING;
    }

    /** 0 while the walls are open. */
    public long capacity() {
        return capacity;
    }

    /** Null while the walls are open. */
    @Nullable
    public BoundingBox box() {
        return box;
    }

    public int ports() {
        return ports;
    }

    /** One bit for each direction, by ordinal, in which there is glass. */
    public int windows() {
        return windows;
    }

    /** The highest y with glass. */
    public int highestWindow() {
        return highestWindow;
    }

    public long lastIn() {
        return lastIn;
    }

    public long lastOut() {
        return lastOut;
    }

    /** Comparator output: 0 only when empty or open, 15 only when full. */
    public int signal() {
        return !formed || stored() == 0 ? 0 : 1 + (int) (14 * Math.min(stored(), capacity) / capacity);
    }

    void open(Player player) {
        if (player instanceof ServerPlayer server) server.openMenu(new SimpleMenuProvider((id, inventory, p) -> new VaultMenu(id, this),
                getBlockState().getBlock().getName()), buffer -> buffer.writeBoolean(this instanceof BatteryVaultBlockEntity));
    }

    /** Call it after every change through a port. */
    protected void moved(long added) {
        if (added > 0) in += added;
        else out -= added;
        setChanged();
    }

    /** Contents may change every tick, so comparators and clients are told in {@link #serverTick}, and only when they would see it. */
    @Override
    public void setChanged() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    void serverTick() {
        long now = level.getGameTime();
        BlockState state = getBlockState();
        VaultBlockEntity shown = leader();
        if (state.getValue(VaultControllerBlock.LIT) != shown.formed) level.setBlock(worldPosition, state.setValue(VaultControllerBlock.LIT, shown.formed), Block.UPDATE_CLIENTS);
        int signal = shown.signal();
        if (signal != lastSignal) {
            lastSignal = signal;
            level.updateNeighbourForOutputSignal(worldPosition, state.getBlock());
        }
        if (now % 20 == 0) {
            lastIn = in;
            lastOut = out;
            in = out = 0;
        }
        if (formed && windows != 0 && now - sentAt >= SYNC_EVERY && step() != sentStep) sync();
    }

    /** What clients draw. Changes less often than the contents. */
    protected int step() {
        return stored() == 0 ? 0 : 1 + (int) (SYNC_STEPS * Math.min(stored(), capacity) / Math.max(1, capacity));
    }

    private void sync() {
        if (level == null) return;
        sentAt = level.getGameTime();
        sentStep = step();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    // ---- Saving ----

    protected abstract void saveContents(CompoundTag tag, HolderLookup.Provider registries);

    protected abstract void loadContents(CompoundTag tag, HolderLookup.Provider registries);

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShape(tag);
        if (formed && windows != 0) saveContents(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** An item knows nothing of the box that its block stood in. */
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        for (String key : List.of("Formed", "Box", "Leader", "Capacity", "Ports", "Windows", "HighestWindow")) tag.remove(key);
    }

    private void saveShape(CompoundTag tag) {
        tag.putBoolean("Formed", formed);
        if (box != null) tag.putIntArray("Box", new int[]{box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
        if (leader != null) tag.putLong("Leader", leader.asLong());
        tag.putLong("Capacity", capacity);
        tag.putInt("Ports", ports);
        tag.putInt("Windows", windows);
        tag.putInt("HighestWindow", highestWindow);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShape(tag);
        saveContents(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        int[] sides = tag.getIntArray("Box");
        box = sides.length == 6 ? new BoundingBox(sides[0], sides[1], sides[2], sides[3], sides[4], sides[5]) : null;
        capacity = tag.getLong("Capacity");
        // A box that was moved here by something else, such as a structure block, is looked for again.
        if (box != null && !box.isInside(worldPosition)) box = null;
        formed = tag.getBoolean("Formed") && box != null && capacity > 0;
        leader = !formed && box != null && tag.contains("Leader", Tag.TAG_LONG) ? BlockPos.of(tag.getLong("Leader")) : null;
        if (!formed && leader == null) box = null;
        ports = tag.getInt("Ports");
        windows = tag.getInt("Windows");
        highestWindow = tag.getInt("HighestWindow");
        loadContents(tag, registries);
    }
}
