package com.aetherworks.structure;

import com.aetherworks.fluid.Hazards;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.machine.MachineEnergy;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;
import java.util.Map;

/**
 * The controller of a plant with a {@link FixedPattern}. It looks after the shape, slots, upgrades, essence, aether, saving
 * and dropping, so that a plant only adds its tanks and what it does each tick.
 * <p>
 * Slots: first the plant's own, then {@link MachineType#UPGRADES} for upgrades, then the essence.
 */
public abstract class PlantBlockEntity extends BlockEntity implements StructureController, MenuProvider, Clearable {
    public final Plant plant;
    /** Number of slots before the upgrades. */
    public final int ownSlots;
    private final int[] upgradeSlots;
    public final MachineEnergy energy;
    public final ItemStackHandler items;
    public final EssenceCharge essence;

    private boolean formed;
    private int repeats;
    /** Whether the blocks were looked at since this was loaded. What was counted then is not saved. */
    private boolean checked;
    private int stalled;
    private int lastSignal = -1;

    protected PlantBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, Plant plant, int aether, int ownSlots) {
        super(type, pos, state);
        this.plant = plant;
        this.ownSlots = ownSlots;
        upgradeSlots = Upgrades.slotsFrom(ownSlots);
        energy = new MachineEnergy(aether, this::setChanged);
        items = new ItemStackHandler(ownSlots + MachineType.UPGRADES + 1) {
            @Override protected void onContentsChanged(int slot) { contentsChanged(); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return acceptsItem(slot, stack); }
            // Here rather than in each plant's menu, so that none can forget it.
            @Override public int getSlotLimit(int slot) { return slot >= firstUpgrade() && slot < essenceSlot() ? Upgrades.PER_SLOT : slot < ownSlots ? ownLimit(slot) : super.getSlotLimit(slot); }
        };
        essence = new EssenceCharge(plant, items, essenceSlot(), this::setChanged);
    }

    // ---- What a plant has to say about itself ----

    protected abstract FixedPattern pattern();

    /** Work of one tick. Only called while the structure is whole and loaded. Returns whether it did something, which lights the front. */
    protected abstract boolean work(ServerLevel level);

    /** Called each tick instead of {@link #work} while the shape is loaded but not whole. */
    protected void workBroken(ServerLevel level) {}

    /** Whether an item may go into one of the plant's own slots. */
    protected abstract boolean acceptsOwn(int slot, ItemStack stack);

    /** How many items fit in one of the plant's own slots, if they stack that far. */
    protected int ownLimit(int slot) {
        return Item.ABSOLUTE_MAX_STACK_SIZE;
    }

    /** All tanks, always in the same order. They are saved, and spilled when the controller is broken. */
    protected List<FluidTank> tanks() {
        return List.of();
    }

    /** Called after the blocks were looked at and the structure is whole, to count parts. Before is true if it already was. */
    protected void shapeChecked(ServerLevel level, boolean before) {}

    /** Called when the structure stops being whole. */
    protected void broken() {}

    /** Drops anything besides slots and tanks. */
    protected void dropMore() {}

    /** Makes whatever {@link #dropMore} would drop vanish instead. */
    protected void clearMore() {}

    public int comparatorLevel() {
        return 0;
    }

    /** A slot or tank changed. */
    protected void contentsChanged() {
        setChanged();
    }

    // ---- Shape ----

    public Direction facing() {
        return getBlockState().getValue(PlantControllerBlock.FACING);
    }

    @Override
    public boolean formed() {
        return formed;
    }

    /** How often the repeated layer is there while formed. */
    public int repeats() {
        return repeats;
    }

    @Override
    public boolean contains(BlockPos pos) {
        return pattern().letter(worldPosition, facing(), repeats, pos) != ' ';
    }

    @Override
    public BoundingBox area() {
        return pattern().area(worldPosition, facing(), formed ? repeats : pattern().maxRepeats());
    }

    @Override
    public Map<BlockPos, BlockState> missing() {
        return pattern().missing(FixedPattern.blocks(level), worldPosition, facing());
    }

    @Override
    public void check() {
        if (!(level instanceof ServerLevel server)) return;
        checked = true;
        BoundingBox before = area();
        boolean was = formed;
        int had = repeats;
        var blocks = FixedPattern.blocks(level);
        repeats = pattern().repeats(blocks, worldPosition, facing());
        formed = pattern().matches(blocks, worldPosition, facing(), repeats);
        if (formed) shapeChecked(server, was);
        else if (was) broken();
        if (was == formed && (!formed || had == repeats)) return;
        setChanged();
        StructureIndex.changed(this, before);
        sync();
    }

    /** Something may turn the controller in place, which moves the whole shape and leaves the ports of the old one behind. */
    @Override
    public void setBlockState(BlockState state) {
        boolean turned = state.getValue(PlantControllerBlock.FACING) != facing();
        BoundingBox before = area();
        super.setBlockState(state);
        if (!turned || !(level instanceof ServerLevel)) return;
        if (formed) {
            formed = false;
            broken();
            setChanged();
            StructureIndex.changed(this, before);
            sync();
        }
        StructureIndex.changed(level, worldPosition);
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

    // ---- Ticking ----

    static void serverTick(Level level, BlockPos pos, BlockState state, PlantBlockEntity plant) {
        // The parts are counted before the first work after loading, however long the index takes to come round.
        if (plant.formed && !plant.checked && StructureIndex.isReady(level, plant.area())) plant.check();
        boolean ready = StructureIndex.isReady(level, plant.area()), active = plant.formed && ready && plant.work((ServerLevel) level);
        if (!plant.formed && ready) plant.workBroken((ServerLevel) level);
        // Its own work, such as an explosion, may have taken the controller away. Lighting the front would put it back.
        if (plant.isRemoved()) return;
        // Short pauses, such as waiting one tick for power, should not make the front flicker.
        plant.stalled = active ? 0 : Math.min(plant.stalled + 1, 20);
        boolean lit = active || plant.formed && state.getValue(PlantControllerBlock.LIT) && plant.stalled < 20;
        if (state.getValue(PlantControllerBlock.LIT) != lit) level.setBlock(pos, state.setValue(PlantControllerBlock.LIT, lit), Block.UPDATE_CLIENTS);
        int signal = plant.comparatorLevel();
        if (signal != plant.lastSignal) {
            plant.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    /** Working plants change every tick, so comparators are told separately and only when their signal changes. */
    @Override
    public void setChanged() {
        if (level != null) level.blockEntityChanged(worldPosition);
    }

    // ---- Slots and upgrades ----

    public int firstUpgrade() {
        return ownSlots;
    }

    public int essenceSlot() {
        return ownSlots + MachineType.UPGRADES;
    }

    public boolean acceptsItem(int slot, ItemStack stack) {
        if (slot < ownSlots) return acceptsOwn(slot, stack);
        if (slot == essenceSlot()) return essence.accepts(stack);
        return acceptsUpgrade(stack) && (!Upgrades.isChronal(stack) || Upgrades.chronalFits(items, upgradeSlots, slot));
    }

    /** Whether an upgrade is of any use here. */
    protected boolean acceptsUpgrade(ItemStack stack) {
        Upgrades.Module module = Upgrades.module(stack);
        return module == null ? Upgrades.isChronal(stack) : module.kind() != Upgrades.Kind.SIPHON;
    }

    public int upgrades(Item upgrade) {
        return Upgrades.count(items, upgradeSlots, upgrade);
    }

    /** Time and aether use from the world's settings, upgrades and essence. */
    public com.corecrafting.Upgrades rates() {
        return Upgrades.rates(items, upgradeSlots, essence.has(Effect.FAST), essence.has(Effect.THRIFTY));
    }

    public double speedFactor() {
        return Upgrades.speed(rates());
    }

    public double energyFactor() {
        return Upgrades.use(rates());
    }

    /** What is left of that much corruption after essence and Ward Upgrades. */
    public float cleaned(float corruption) {
        return (essence.has(Effect.CLEAN) ? corruption / 4 : corruption) * Upgrades.corruptionFactor(items, upgradeSlots);
    }

    // ---- Everything else ----

    /** Throws away a tank's fluid. Some fluids harm the land. */
    public void emptyTank(FluidTank tank) {
        FluidStack lost = tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
        if (level instanceof ServerLevel server) Hazards.spill(server, worldPosition, lost);
    }

    void dropContents() {
        for (int i = 0; i < items.getSlots(); i++)
            Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), items.getStackInSlot(i));
        tanks().forEach(this::emptyTank);
        dropMore();
    }

    /** Commands that move or replace blocks call this first, so that nothing drops or spills as well. */
    @Override
    public void clearContent() {
        for (int i = 0; i < items.getSlots(); i++) items.setStackInSlot(i, ItemStack.EMPTY);
        tanks().forEach(tank -> tank.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE));
        clearMore();
        setChanged();
    }

    void open(Player player) {
        if (player instanceof ServerPlayer sp) sp.openMenu(this);
    }

    /** Menus read the position first. */
    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    /** Sends {@link #getUpdateTag} to everyone who can see the plant. */
    protected void sync() {
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Clients only learn the shape. A plant that draws more adds it here and reads it in loadAdditional. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveShape(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void saveShape(CompoundTag tag) {
        tag.putBoolean("Formed", formed);
        tag.putInt("Repeats", repeats);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveShape(tag);
        tag.put("Items", items.serializeNBT(registries));
        ListTag list = new ListTag();
        for (FluidTank tank : tanks()) list.add(tank.writeToNBT(registries, new CompoundTag()));
        tag.put("Tanks", list);
        tag.putInt("Energy", energy.stored());
        tag.put("Essence", essence.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean("Formed");
        repeats = tag.getInt("Repeats");
        // An update for clients has no more than this.
        if (!tag.contains("Items")) return;
        CompoundTag saved = tag.getCompound("Items").copy();
        saved.putInt("Size", items.getSlots());
        items.deserializeNBT(registries, saved);
        ListTag list = tag.getList("Tanks", Tag.TAG_COMPOUND);
        List<FluidTank> tanks = tanks();
        for (int i = 0; i < Math.min(tanks.size(), list.size()); i++) tanks.get(i).readFromNBT(registries, list.getCompound(i));
        energy.set(tag.getInt("Energy"));
        essence.load(tag.getCompound("Essence"));
    }
}
