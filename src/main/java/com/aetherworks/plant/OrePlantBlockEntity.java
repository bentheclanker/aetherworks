package com.aetherworks.plant;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.OilTank;
import com.aetherworks.oil.PortFluids;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** A hall with three lanes of drums. Each works up a whole stack of ore at a time, for half the aether that single machines take. */
public class OrePlantBlockEntity extends PlantBlockEntity {
    public static final int ENERGY = 1_000_000, WATER = 128_000, ACID = 16_000, LUBRICANT = 8_000, SLUDGE = 64_000, MAX_PORTS = 8;
    /** Slots: the ore of each lane, then the results of all of them. */
    public static final int LANES = 3, OUTPUTS = 18, OWN_SLOTS = LANES + OUTPUTS;

    public static final PortMode INPUT = new PortMode("ore_input", true, true, true), RESULTS = new PortMode("ore_results", true, false, false),
            SLUDGE_ONLY = new PortMode("ore_sludge", false, true, false);
    private static final List<PortMode> MODES = List.of(PortMode.ALL, INPUT, RESULTS, SLUDGE_ONLY);

    /** The lanes run from the front to the back. The one behind the controller must have an Ore Drum, everything else in them is optional. */
    public static final FixedPattern PATTERN = FixedPattern.builder('O')
            .layer("CCCCC", "CCCCC", "CCCCC", "CCCCC", "CCCCC")
            .layer("CWWWC", "WLLLW", "WSSSW", "WdDdW", "CWOWC")
            .layer("CWWWC", "W...W", "W...W", "W...W", "CWWWC")
            .layer("GGGGG", "GGGGG", "GGGGG", "GGGGG", "GGGGG")
            .key('C', StructureContent.PLANT_CASING)
            .key('G', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.AETHERGLASS.get()), StructureContent.PLANT_CASING)
            .key('W', s -> s.is(StructureContent.PLANT_CASING.get()) || s.is(StructureContent.AETHERGLASS.get()) || s.is(StructureContent.PLANT_PORT.get()), StructureContent.PLANT_CASING)
            .key('D', PlantContent.ORE_DRUM)
            .key('d', orNothing(PlantContent.ORE_DRUM::get), PlantContent.ORE_DRUM)
            .key('S', orNothing(PlantContent.SLURRY_DRUM::get), PlantContent.SLURRY_DRUM)
            .key('L', orNothing(PlantContent.LEACHING_RACK::get), PlantContent.LEACHING_RACK)
            .limit(s -> s.is(StructureContent.PLANT_PORT.get()), n -> MAX_PORTS)
            .build();

    private static Predicate<BlockState> orNothing(java.util.function.Supplier<? extends Block> part) {
        return state -> state.isAir() || state.is(part.get());
    }

    public final OilTank water = new OilTank(WATER, stack -> stack.is(Fluids.WATER), this::setChanged);
    /** Two, so that ores which need different acids can share a plant. They never hold the same one. */
    public final List<OilTank> acids = List.of(new OilTank(ACID, stack -> takesAcid(0, stack), this::setChanged), new OilTank(ACID, stack -> takesAcid(1, stack), this::setChanged));
    public final OilTank lubricant = new OilTank(LUBRICANT, OilFluids.LUBRICANT, this::setChanged);
    public final OilTank sludge = new OilTank(SLUDGE, ModFluids.SLUDGE, this::setChanged);
    private final List<FluidTank> tanks = List.of(water, acids.get(0), acids.get(1), lubricant, sludge);

    private final List<Lane> lanes = List.of(new Lane(this, 0), new Lane(this, 1), new Lane(this, 2));
    /** Null leaves it to each lane to do as much as it can. */
    @Nullable private Stage chosen;
    private boolean waitForFull;
    /** Whether anyone can see in. */
    private boolean windows;
    /** What clients were told last: parts and moving parts of each lane, and the windows. */
    private byte[] look = new byte[LANES * 2 + 1];

    /** For the drawing on clients: how far the drums of each lane have turned, and when that was last worked out. */
    public final float[] turns = new float[LANES];
    public float turnedAt;

    public OrePlantBlockEntity(BlockPos pos, BlockState state) {
        super(PlantContent.ORE_PLANT_BE.get(), pos, state, Plant.ORE_PLANT, ENERGY, OWN_SLOTS);
    }

    @Override
    protected FixedPattern pattern() {
        return PATTERN;
    }

    @Override
    public List<FluidTank> tanks() {
        return tanks;
    }

    public Lane lane(int index) {
        return lanes.get(index);
    }

    // ---- Settings ----

    @Nullable
    public Stage chosenStage() {
        return chosen;
    }

    public void chooseStage(@Nullable Stage stage) {
        chosen = stage;
        setChanged();
    }

    public boolean waitsForFull() {
        return waitForFull;
    }

    public void setWaitForFull(boolean wait) {
        waitForFull = wait;
        setChanged();
    }

    // ---- Shape ----

    @Override
    protected void shapeChecked(ServerLevel level, boolean before) {
        List<BlockPos> drums = PATTERN.positions(worldPosition, facing(), 0, 'd'), slurry = PATTERN.positions(worldPosition, facing(), 0, 'S'),
                racks = PATTERN.positions(worldPosition, facing(), 0, 'L');
        drums = List.of(drums.get(0), PATTERN.positions(worldPosition, facing(), 0, 'D').getFirst(), drums.get(1));
        for (int i = 0; i < LANES; i++) {
            align(level, drums.get(i));
            align(level, slurry.get(i));
            boolean drum = level.getBlockState(drums.get(i)).is(PlantContent.ORE_DRUM.get()), second = level.getBlockState(slurry.get(i)).is(PlantContent.SLURRY_DRUM.get()),
                    rack = level.getBlockState(racks.get(i)).is(PlantContent.LEACHING_RACK.get());
            lanes.get(i).setParts(!drum ? 0 : !second ? 1 : !rack ? 2 : 3);
        }
        windows = false;
        for (char wall : new char[]{'W', 'G'}) for (BlockPos pos : PATTERN.positions(worldPosition, facing(), 0, wall))
            windows |= level.getBlockState(pos).is(StructureContent.AETHERGLASS.get());
        updateLook();
    }

    /** Turns a drum in line with its lane. */
    private void align(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DrumBlock && state.getValue(DrumBlock.AXIS) != facing().getAxis())
            level.setBlock(pos, state.setValue(DrumBlock.AXIS, facing().getAxis()), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void broken() {
        lanes.forEach(Lane::giveBack);
    }

    @Override
    protected void dropMore() {
        lanes.forEach(Lane::drop);
    }

    @Override
    protected void clearMore() {
        lanes.forEach(Lane::clear);
    }

    // ---- Work ----

    @Override
    public boolean work(ServerLevel level) {
        boolean worked = false;
        // They take turns at going first, so that all get some aether if there is too little for three.
        int first = (int) Math.floorMod(level.getGameTime(), (long) LANES);
        for (int i = 0; i < LANES; i++) worked |= lanes.get((first + i) % LANES).work(level);
        updateLook();
        if (worked && level.getGameTime() % 60 == 0) level.playSound(null, worldPosition, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.3f, 0.5f);
        return worked;
    }

    private void updateLook() {
        byte[] now = new byte[look.length];
        for (int i = 0; i < LANES; i++) {
            now[i] = (byte) lanes.get(i).parts();
            now[LANES + i] = (byte) lanes.get(i).moving();
        }
        now[LANES * 2] = (byte) (windows ? 1 : 0);
        if (Arrays.equals(now, look)) return;
        look = now;
        sync();
    }

    /** On clients: how many parts of a lane move. */
    public int moving(int lane) {
        return look[LANES + lane];
    }

    public boolean hasWindows() {
        return windows;
    }

    @Override
    protected boolean acceptsOwn(int slot, ItemStack stack) {
        // A lane without a drum would never use it.
        return slot < LANES && level != null && (!formed() || lanes.get(slot).parts() > 0) && PlantRecipes.of(level).uses(stack);
    }

    private boolean takesAcid(int tank, FluidStack stack) {
        FluidStack here = acids.get(tank).getFluid(), other = acids.get(1 - tank).getFluid();
        return level != null && PlantRecipes.of(level).isAcid(stack.getFluid()) && (here.isEmpty() || FluidStack.isSameFluidSameComponents(here, stack)) && !FluidStack.isSameFluidSameComponents(other, stack);
    }

    /** The tank with that acid, or null. */
    @Nullable
    FluidTank acidTank(FluidStack acid) {
        for (FluidTank tank : acids) if (FluidStack.isSameFluidSameComponents(tank.getFluid(), acid)) return tank;
        return null;
    }

    void addSludge(int amount) {
        sludge.fill(ModFluids.SLUDGE.stack(amount), FluidAction.EXECUTE);
    }

    // ---- Results ----

    /** Whether these results would fit beside those of all batches at work, which have their room kept free. */
    boolean hasRoom(List<ItemStack> made) {
        List<ItemStack> all = new ArrayList<>(made);
        lanes.forEach(lane -> all.addAll(lane.results()));
        return store(all, true);
    }

    /** Whether they fit into empty slots. */
    boolean couldEverHold(List<ItemStack> made) {
        return merge(emptySlots(), made);
    }

    /** Puts stacks in the output slots: all of them, or none. */
    boolean store(List<ItemStack> stacks, boolean simulate) {
        ItemStack[] slots = emptySlots();
        for (int i = 0; i < OUTPUTS; i++) slots[i] = items.getStackInSlot(LANES + i).copy();
        if (!merge(slots, stacks)) return false;
        if (!simulate) for (int i = 0; i < OUTPUTS; i++) if (!ItemStack.matches(slots[i], items.getStackInSlot(LANES + i))) items.setStackInSlot(LANES + i, slots[i]);
        return true;
    }

    private static ItemStack[] emptySlots() {
        ItemStack[] slots = new ItemStack[OUTPUTS];
        Arrays.fill(slots, ItemStack.EMPTY);
        return slots;
    }

    /** Tops up matching stacks first, then uses empty slots. */
    private static boolean merge(ItemStack[] slots, List<ItemStack> stacks) {
        for (ItemStack stack : stacks) {
            ItemStack left = stack.copy();
            for (ItemStack slot : slots) {
                if (left.isEmpty()) break;
                if (slot.isEmpty() || !ItemStack.isSameItemSameComponents(slot, left)) continue;
                int moved = Math.clamp(slot.getMaxStackSize() - slot.getCount(), 0, left.getCount());
                slot.grow(moved);
                left.shrink(moved);
            }
            for (int i = 0; i < slots.length && !left.isEmpty(); i++) if (slots[i].isEmpty()) slots[i] = left.copyAndClear();
            if (!left.isEmpty()) return false;
        }
        return true;
    }

    /** How full the output slots are, because full ones stop the plant. */
    @Override
    public int comparatorLevel() {
        double fill = 0;
        for (int i = LANES; i < OWN_SLOTS; i++) {
            ItemStack stack = items.getStackInSlot(i);
            if (!stack.isEmpty()) fill += (double) stack.getCount() / stack.getMaxStackSize();
        }
        return fill <= 0 ? 0 : 1 + (int) (14 * Math.min(1, fill / OUTPUTS));
    }

    // ---- Ports ----

    @Override
    public List<PortMode> portModes() {
        return MODES;
    }

    @Override
    public IItemHandler items(PortMode mode, @Nullable Direction side) {
        boolean in = mode != RESULTS, out = mode != INPUT;
        // Only the slots that the port is for, so that pipes have fewer to look through.
        int first = in ? 0 : LANES, count = in && out ? OWN_SLOTS : in ? LANES : OUTPUTS;
        return new IItemHandler() {
            private boolean isOutput(int slot) { return first + slot >= LANES; }
            @Override public int getSlots() { return count; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(first + slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return isOutput(slot) ? stack : items.insertItem(first + slot, stack, simulate); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return isOutput(slot) ? items.extractItem(first + slot, amount, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(first + slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return !isOutput(slot) && items.isItemValid(first + slot, stack); }
        };
    }

    @Override
    public IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        return new PortFluids(mode == SLUDGE_ONLY ? List.of() : List.of(water, acids.get(0), acids.get(1), lubricant), mode == INPUT ? List.of() : List.of(sludge));
    }

    @Override
    public IEnergyStorage energy(PortMode mode, @Nullable Direction side) {
        return energy.view(true, false);
    }

    // ---- Screen and saving ----

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new OrePlantMenu(id, inventory, this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putByteArray("Look", look);
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        lanes.forEach(lane -> list.add(lane.save(registries)));
        tag.put("Lanes", list);
        tag.putBoolean("Windows", windows);
        tag.putBoolean("WaitForFull", waitForFull);
        if (chosen != null) tag.putString("Stage", chosen.id);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        byte[] sent = tag.getByteArray("Look");
        if (sent.length == look.length) {
            look = sent;
            for (int i = 0; i < LANES; i++) lanes.get(i).show(sent[i]);
            windows = sent[LANES * 2] != 0;
        }
        if (!tag.contains("Items")) return;
        ListTag list = tag.getList("Lanes", Tag.TAG_COMPOUND);
        for (int i = 0; i < LANES; i++) lanes.get(i).load(registries, list.getCompound(i));
        windows = tag.getBoolean("Windows");
        waitForFull = tag.getBoolean("WaitForFull");
        chosen = null;
        for (Stage stage : Stage.values()) if (stage.id.equals(tag.getString("Stage"))) chosen = stage;
    }
}
