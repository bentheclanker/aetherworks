package com.aetherworks.network;

import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.network.SideSettings.Mode;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.ICapabilityInvalidationListener;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** All conduits in one block, at most one of each kind, and the facade that hides them. */
public class PipeBlockEntity extends BlockEntity {
    /** Replaced as a whole and never changed, because chunks are drawn on other threads. */
    private volatile Map<PipeKind, Conduit> conduits;
    @Nullable private volatile BlockState facade;
    /** One bit for each side where a block that is not air is next to this one. */
    private int solid = -1;
    /** Whether any conduit takes things from a neighbour. */
    private boolean working;
    /** Set while the block changes into that of another conduit, which must not lose its contents. */
    boolean swapping;
    @Nullable private volatile Outline shape;

    /** A shape, and the conduits it was made for. */
    private record Outline(Map<PipeKind, Conduit> conduits, VoxelShape shape) {}

    /** Hears about neighbours that start or stop accepting things. Kept in a field because the level only holds it weakly. */
    private final ICapabilityInvalidationListener neighbourListener = this::neighbourChanged;

    /** The far ends of links that the listener was added to. */
    private final Place[] heard = new Place[6];

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.PIPE_BE.get(), pos, state);
        PipeBlock block = (PipeBlock) state.getBlock();
        Map<PipeKind, Conduit> only = new EnumMap<>(PipeKind.class);
        only.put(block.kind, new Conduit(this, block.kind, block.tier));
        conduits = only;
    }

    // ---- Contents ----

    @Nullable
    public Conduit conduit(PipeKind kind) {
        return conduits.get(kind);
    }

    /** In the order of {@link PipeKind}. Never empty. */
    public Collection<Conduit> conduits() {
        return conduits.values();
    }

    public Conduit first() {
        return conduits.values().iterator().next();
    }

    @Nullable
    public BlockState facade() {
        return facade;
    }

    public void setFacade(@Nullable BlockState look) {
        boolean different = (facade == null) != (look == null);
        facade = look;
        changed();
        if (!different || !(level instanceof ServerLevel)) return;
        // It is a full block now, or no longer one, so torches fall off and fences let go.
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        getBlockState().updateNeighbourShapes(level, worldPosition, Block.UPDATE_ALL);
    }

    /** Adds a conduit. One of the same kind is replaced, but its settings stay. */
    public void add(PipeKind kind, ConduitTier tier) {
        Conduit added = new Conduit(this, kind, tier);
        Map<PipeKind, Conduit> next = new EnumMap<>(conduits);
        Conduit old = next.put(kind, added);
        conduits = next;
        if (old != null) {
            added.copySettings(old, level.registryAccess());
            System.arraycopy(old.emitted, 0, added.emitted, 0, 6);
        }
        matchBlock();
        changed();
    }

    /** Takes out one conduit of several. The last one leaves with the block. */
    public void remove(PipeKind kind) {
        if (conduits.size() < 2) return;
        Map<PipeKind, Conduit> next = new EnumMap<>(conduits);
        Conduit old = next.remove(kind);
        if (old == null) return;
        conduits = next;
        matchBlock();
        changed();
        releaseSignals(old);
    }

    /** The block is always that of a conduit it holds, so its name and drops make sense to other mods. */
    private void matchBlock() {
        PipeBlock block = (PipeBlock) getBlockState().getBlock();
        Conduit same = conduits.get(block.kind);
        if (level == null || level.isClientSide || same != null && same.tier == block.tier) return;
        Conduit next = same != null ? same : first();
        swapping = true;
        try {
            level.setBlock(worldPosition, ModBlocks.conduit(next.kind, next.tier).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } finally {
            swapping = false;
        }
    }

    public List<ItemStack> drops() {
        List<ItemStack> drops = new ArrayList<>();
        for (Conduit conduit : conduits.values()) drops.add(conduit.asItem());
        if (facade != null) drops.add(new ItemStack(ModItems.FACADE.get()));
        return drops;
    }

    // ---- Keeping up with changes ----

    void settingsChanged(Conduit conduit) {
        if (conduit(conduit.kind) == conduit) changed();
    }

    void changed() {
        shape = null;
        findWork();
        setChanged();
        if (!(level instanceof ServerLevel)) return;
        PipeNetworks.invalidate(level, worldPosition);
        level.invalidateCapabilities(worldPosition);
        refresh();
        scheduleUpdate();
        for (Direction side : Direction.values()) {
            Place next = PipeNetworks.neighbour(level, worldPosition, side);
            if (next == null || !PipeNetworks.isReady(next) || !(next.level().getBlockEntity(next.pos()) instanceof PipeBlockEntity other)) continue;
            other.refresh();
            other.scheduleUpdate();
        }
        sync();
    }

    private void findWork() {
        working = false;
        for (Conduit conduit : conduits.values()) working |= conduit.extracts();
    }

    private void sync() {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void scheduleUpdate() {
        level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    /** Looks at every neighbour again. */
    void refresh() {
        if (!(level instanceof ServerLevel server)) return;
        int now = 0;
        boolean changed = false;
        for (Direction side : Direction.values()) {
            Place next = PipeNetworks.neighbour(level, worldPosition, side);
            boolean far = PipeNetworks.isFar(level, worldPosition, side, next);
            if (far && next != null) hear(side, next);
            else heard[side.ordinal()] = null;
            int bit = 1 << side.ordinal();
            // Keep everything as it was until the chunk on that side has loaded.
            if (next == null || !PipeNetworks.isReady(next)) {
                if (solid != -1) now |= solid & bit;
                if (far) for (Conduit conduit : conduits.values()) changed |= showLink(conduit, side);
                continue;
            }
            boolean air = next.level().getBlockState(next.pos()).isAir();
            if (!air) now |= bit;
            PipeBlockEntity other = next.level().getBlockEntity(next.pos()) instanceof PipeBlockEntity be ? be : null;
            // The same for half a chest while the other half is not loaded.
            boolean whole = PipeNetworks.isWhole(next);
            if (!whole) PipeNetworks.waitForOtherHalf(next, level, worldPosition);
            for (Conduit conduit : conduits.values()) {
                boolean link = other != null && PipeNetworks.joined(conduit, side, next);
                // A linked block next to it always shows its arm, whatever is at the far end.
                boolean end = far ? !link && conduit.joins(side) : other == null && !air && conduit.joins(side) && (whole ? conduit.kind.canServe(server, next.pos(), next.face()) : conduit.connected(side));
                boolean plate = link && conduit.kind != PipeKind.POWER && conduits.size() == 1 && other.conduits.size() > 1;
                int links = link ? conduit.links | bit : conduit.links & ~bit;
                int ends = end ? conduit.ends | bit : conduit.ends & ~bit;
                int plates = plate ? conduit.plates | bit : conduit.plates & ~bit;
                changed |= links != conduit.links || ends != conduit.ends || plates != conduit.plates;
                conduit.links = links;
                conduit.ends = ends;
                conduit.plates = plates;
            }
        }
        if (now != solid) {
            // The first look after loading finds nothing new. Resetting the network each time would build it once for every conduit in it.
            if (solid != -1) PipeNetworks.invalidate(level, worldPosition);
            solid = now;
        }
        if (changed) {
            shape = null;
            setChanged();
            sync();
        }
    }

    /** Shows an arm to a link whose far end cannot be seen now, and keeps one that is already there. Returns whether anything changed. */
    private static boolean showLink(Conduit conduit, Direction side) {
        int bit = 1 << side.ordinal();
        if (conduit.joins(side) == conduit.connected(side)) return false;
        if (conduit.joins(side)) conduit.ends |= bit;
        else {
            conduit.links &= ~bit;
            conduit.ends &= ~bit;
            conduit.plates &= ~bit;
        }
        return true;
    }

    /** Listens to the far end of a link, and asks to be woken if its chunk still has to load. */
    private void hear(Direction side, Place far) {
        if (!far.equals(heard[side.ordinal()])) far.level().registerCapabilityListener(far.pos(), neighbourListener);
        heard[side.ordinal()] = far;
        if (!PipeNetworks.isReady(far)) PipeNetworks.waitFor(far, level, worldPosition);
    }

    /** Runs one tick after something nearby changed. */
    void update() {
        refresh();
        Conduit redstone = conduit(PipeKind.REDSTONE);
        if (redstone != null) PipeNetworks.updateRedstone(redstone);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, PipeBlockEntity bundle) {
        if (!bundle.working) return;
        for (Conduit conduit : List.copyOf(bundle.conduits.values())) if (conduit.extracts()) conduit.tick();
    }

    private boolean neighbourChanged() {
        if (isRemoved()) return false;
        if (PipeNetworks.isReady(level, worldPosition)) scheduleUpdate();
        return true;
    }

    // ---- Redstone ----

    /** Whether sides that depend on redstone are switched on: by that colour of a redstone conduit in this block, or without one, by any signal. */
    boolean hasSignal(int channel) {
        Conduit redstone = conduit(PipeKind.REDSTONE);
        return redstone != null ? PipeNetworks.signal(redstone, channel) > 0 : level.hasChunksAt(worldPosition.offset(-2, 0, -2), worldPosition.offset(2, 0, 2)) && level.hasNeighborSignal(worldPosition);
    }

    int emitted(Direction side) {
        Conduit redstone = conduit(PipeKind.REDSTONE);
        return redstone == null || level instanceof ServerLevel && PipeNetworks.isMuted(redstone) ? 0 : redstone.emitted[side.ordinal()];
    }

    /** Tells neighbours that the signals of a conduit that is gone have ended. */
    void releaseSignals(Conduit conduit) {
        for (Direction side : Direction.values()) {
            if (conduit.emitted[side.ordinal()] == 0) continue;
            Place target = PipeNetworks.neighbour(level, worldPosition, side);
            if (target == null || !PipeNetworks.isReady(target)) continue;
            target.level().neighborChanged(target.pos(), getBlockState().getBlock(), target.pos().relative(target.face()));
            target.level().updateNeighborsAt(target.pos(), getBlockState().getBlock());
        }
    }

    // ---- Shape ----

    VoxelShape shape() {
        if (facade != null) return Shapes.block();
        Map<PipeKind, Conduit> conduits = this.conduits;
        Outline known = shape;
        VoxelShape result = known == null || known.conduits != conduits ? null : known.shape;
        if (result == null) {
            result = Shapes.empty();
            boolean alone = conduits.size() == 1;
            for (Conduit conduit : conduits.values()) {
                result = Shapes.or(result, box(ConduitShape.core(conduit.kind, alone)));
                for (Direction side : Direction.values()) {
                    if (conduit.connected(side)) result = Shapes.or(result, box(ConduitShape.arm(conduit.kind, alone, side)));
                    if (BundleLook.has(conduit.plates, side)) result = Shapes.or(result, box(ConduitShape.plate(conduit.kind, side)));
                }
            }
            shape = new Outline(conduits, result);
        }
        return result;
    }

    private static VoxelShape box(AABB pixels) {
        return Block.box(pixels.minX, pixels.minY, pixels.minZ, pixels.maxX, pixels.maxY, pixels.maxZ);
    }

    public record Target(Conduit conduit, Direction side) {}

    /** The conduit and side at a point in the level: the arm that was hit, or for a core the face that was hit. */
    public Target target(Vec3 hit, Direction face) {
        if (facade != null) return new Target(first(), face);
        Vec3 point = hit.subtract(Vec3.atLowerCornerOf(worldPosition)).scale(16);
        boolean alone = conduits.size() == 1;
        Target best = null;
        double nearest = Double.MAX_VALUE;
        for (Conduit conduit : conduits.values()) {
            double distance = ConduitShape.core(conduit.kind, alone).distanceToSqr(point);
            if (distance < nearest) {
                nearest = distance;
                best = new Target(conduit, face);
            }
            for (Direction side : Direction.values()) {
                if (!conduit.connected(side)) continue;
                distance = ConduitShape.arm(conduit.kind, alone, side).distanceToSqr(point);
                if (BundleLook.has(conduit.plates, side)) distance = Math.min(distance, ConduitShape.plate(conduit.kind, side).distanceToSqr(point));
                if (distance < nearest) {
                    nearest = distance;
                    best = new Target(conduit, side);
                }
            }
        }
        return best;
    }

    @Override
    public ModelData getModelData() {
        List<BundleLook.Part> parts = new ArrayList<>();
        for (Conduit c : conduits.values()) {
            Mode[] modes = new Mode[6];
            for (Direction side : Direction.values()) modes[side.ordinal()] = c.mode(side);
            parts.add(new BundleLook.Part(c.kind, c.tier, c.links, c.ends, c.plates, List.of(modes)));
        }
        return ModelData.builder().with(BundleLook.PROPERTY, new BundleLook(List.copyOf(parts), facade)).build();
    }

    // ---- Capabilities ----

    @Nullable
    public IEnergyStorage energyView(@Nullable Direction side) {
        Conduit conduit = conduit(PipeKind.POWER);
        return conduit == null ? null : conduit.energyView(side);
    }

    @Nullable
    public IItemHandler itemView(@Nullable Direction side) {
        Conduit conduit = conduit(PipeKind.ITEM);
        return conduit == null ? null : conduit.itemView(side);
    }

    /** Liquid Aether goes into its own conduit first, and into the fluid pipe if that has no room. */
    @Nullable
    public IFluidHandler fluidView(@Nullable Direction side) {
        Conduit aether = conduit(PipeKind.AETHER), other = conduit(PipeKind.FLUID);
        IFluidHandler first = aether == null ? null : aether.fluidView(side), second = other == null ? null : other.fluidView(side);
        if (first == null || second == null) return first == null ? second : first;
        return new IFluidHandler() {
            @Override public int getTanks() { return 2; }
            @Override public FluidStack getFluidInTank(int tank) { return FluidStack.EMPTY; }
            @Override public int getTankCapacity(int tank) { return Conduit.FLUID_PER_MOVE; }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return (tank == 0 ? first : second).isFluidValid(0, stack); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int max, FluidAction action) { return FluidStack.EMPTY; }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                int filled = first.fill(resource, action);
                // Both may lead to the same tank, so a simulation must not add up what each of them promises.
                if (action.simulate()) return Math.max(filled, second.fill(resource, action));
                return filled >= resource.getAmount() ? filled : filled + second.fill(resource.copyWithAmount(resource.getAmount() - filled), action);
            }
        };
    }

    // ---- Lifecycle and saving ----

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel server)) return;
        findWork();
        PipeNetworks.invalidate(level, worldPosition);
        for (Direction side : Direction.values()) server.registerCapabilityListener(worldPosition.relative(side), neighbourListener);
        // Neighbours in other chunks may have changed while this one was unloaded.
        scheduleUpdate();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) PipeNetworks.invalidate(level, worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (Conduit conduit : conduits.values()) list.add(conduit.save(registries));
        tag.put("Conduits", list);
        if (facade != null) tag.put("Facade", NbtUtils.writeBlockState(facade));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Modes", Tag.TAG_INT_ARRAY)) {
            // Saved when every block held a single conduit, that of the block itself.
            first().loadOld(tag, registries);
        } else {
            Map<PipeKind, Conduit> loaded = new EnumMap<>(PipeKind.class);
            for (Tag entry : tag.getList("Conduits", Tag.TAG_COMPOUND)) {
                Conduit conduit = Conduit.load(this, (CompoundTag) entry, registries);
                if (conduit != null) loaded.put(conduit.kind, conduit);
            }
            if (!loaded.isEmpty()) conduits = loaded;
        }
        BlockState look = tag.contains("Facade", Tag.TAG_COMPOUND) ? NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound("Facade")) : null;
        // The block it copied may belong to a mod that was removed.
        facade = look != null && look.isAir() ? net.minecraft.world.level.block.Blocks.STONE.defaultBlockState() : look;
        shape = null;
        if (level instanceof ServerLevel) changed();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    /** Comes with the chunk, which may be drawn before the next tick. */
    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        requestModelDataUpdate();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        super.onDataPacket(connection, packet, registries);
        requestModelDataUpdate();
        // Draw the chunk again: the block itself has not changed.
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
    }
}
