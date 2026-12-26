package com.aetherworks.reactor;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.oil.OilTank;
import com.aetherworks.oil.PortFluids;
import com.aetherworks.reactor.ReactorModel.Stage;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PortBlockEntity;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The controller of an Aether Reactor. What happens in it is worked out by {@link ReactorModel}; this class feeds it, wears
 * out the fuel cells, warns everyone around, and hands over to {@link Meltdowns} when it is too late.
 */
public class ReactorBlockEntity extends PlantBlockEntity implements ReactorAccess {
    public static final int ENERGY = 10_000_000, WATER = 32_000, WINTERBREATH = 16_000, DEUTERIUM = 4_000, PLASMA = 16_000, MAX_PORTS = 8;
    public static final int CELLS = ReactorModel.CELLS, SPENT = CELLS, OWN_SLOTS = SPENT + CELLS, SPENT_PER_CELL = 2;
    /** The comparator and redstone signal that stand for 1. */
    public static final int ROD_STEP = 10;
    /** What the alarm port gives at each stage. */
    private static final int[] SIGNAL = {0, 0, 8, 15, 15};
    /** Steam at the critical stage: how far from the shell, and what it does in each second. */
    public static final int STEAM_RANGE = 3;
    public static final float STEAM_DAMAGE = 2, CRITICAL_CORRUPTION = 5;

    private static final int SECOND = 20, PORT_TICKS = 10;
    /** Clients hear of the heat again when it has changed by this much. */
    private static final int LOOK_STEP = 200;

    public static final PortMode ITEMS = new PortMode("reactor_items", true, false, false), FLUIDS = new PortMode("reactor_fluids", false, true, false),
            AETHER = new PortMode("reactor_aether", false, false, true), RODS = new PortMode("reactor_rods", false, false, false), ALARM = new PortMode("reactor_alarm", false, false, false);
    private static final List<PortMode> MODES = List.of(PortMode.ALL, ITEMS, FLUIDS, AETHER, RODS, ALARM);

    /** 7 x 7 x 7. The inner part of each side may be windows or casing, and any casing may be a port. */
    public static final FixedPattern PATTERN = FixedPattern.builder('K')
            .layer("CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC")
            .layer("CWWWWWC", "W.....W", "W.....W", "W..M..W", "W.....W", "W.....W", "CWWWWWC")
            .layer("CWWWWWC", "W.....W", "W.....W", "W..M..W", "W.....W", "W.....W", "CWWKWWC")
            .layer("CWWWWWC", "W.....W", "W.....W", "W..O..W", "W.....W", "W.....W", "CWWWWWC")
            .layer("CWWWWWC", "W.....W", "W.....W", "W..M..W", "W.....W", "W.....W", "CWWWWWC")
            .layer("CWWWWWC", "W.....W", "W.....W", "W..M..W", "W.....W", "W.....W", "CWWWWWC")
            .layer("CCCCCCC", "CCCCCCC", "CCCCCCC", "CCCVCCC", "CCCCCCC", "CCCCCCC", "CCCCCCC")
            .key('C', ReactorBlockEntity::isWall, ReactorContent.CASING)
            .key('W', s -> isWall(s) || s.is(ReactorContent.WINDOW.get()), ReactorContent.WINDOW)
            .key('M', ReactorContent.COIL)
            .key('O', ReactorContent.CORE)
            .key('V', ReactorContent.VENT)
            .limit(s -> s.is(ReactorContent.PORT.get()), n -> MAX_PORTS)
            .build();

    private static boolean isWall(BlockState state) {
        return state.is(ReactorContent.CASING.get()) || state.is(ReactorContent.PORT.get());
    }

    /** On clients: the reactors that are loaded, for shaking and steam. Client thread only. */
    public static final Set<ReactorBlockEntity> SHOWN = Collections.newSetFromMap(new WeakHashMap<>());

    public final OilTank water = new OilTank(WATER, stack -> stack.is(Fluids.WATER), this::setChanged);
    public final OilTank winterbreath = new OilTank(WINTERBREATH, ModFluids.of(AetherMaterial.WINTERBREATH), this::setChanged);
    public final OilTank deuterium = new OilTank(DEUTERIUM, ModFluids.of(AetherMaterial.DEUTERIUM), this::setChanged);
    public final OilTank plasma = new OilTank(PLASMA, ModFluids.of(AetherMaterial.AETHER_PLASMA), this::setChanged);
    private final List<FluidTank> tanks = List.of(water, winterbreath, deuterium, plasma);
    private final ReactorModel.Tanks pipes = new ReactorModel.Tanks() {
        @Override public int drainWater(int most) { return water.drain(most, FluidAction.EXECUTE).getAmount(); }
        @Override public int drainWinterbreath(int most) { return winterbreath.drain(most, FluidAction.EXECUTE).getAmount(); }
        @Override public int drainDeuterium(int most) { return deuterium.drain(most, FluidAction.EXECUTE).getAmount(); }
        @Override public int fillPlasma(int most) { return plasma.fill(ModFluids.of(AetherMaterial.AETHER_PLASMA).stack(most), FluidAction.EXECUTE); }
    };

    /** Tests may set it up directly. Players go through the menu. */
    public final ReactorModel model = new ReactorModel();
    /**
     * Wear that is not yet written on the cell in each slot, which happens once a second. It belongs to the slot: whoever
     * takes the cell out in between leaves it to the next one.
     */
    private final int[] wear = new int[CELLS];
    /** The last signal at the ports that move the rods, or -1 without any. The rods are only moved when it changes. */
    private int redstone = -1;

    /** The worst stage that players were told of since it was last below the alarm. Not saved, so they hear it again after a restart. */
    private Stage told = Stage.NORMAL;
    private int[] signals = {};
    private int sentHeat, sentRod;

    public ReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ReactorContent.REACTOR_BE.get(), pos, state, Plant.AETHER_REACTOR, ENERGY, OWN_SLOTS);
    }

    @Override
    protected FixedPattern pattern() {
        return PATTERN;
    }

    @Override
    public List<FluidTank> tanks() {
        return tanks;
    }

    /** Where the core belongs: the very middle. */
    public BlockPos core() {
        return worldPosition.relative(facing().getOpposite(), 3).above();
    }

    /** Whether a meltdown left the core in ruins. False while it is not loaded. */
    public boolean coreRuined() {
        return level != null && PipeNetworks.isReady(level, core()) && level.getBlockState(core()).is(ReactorContent.RUINED_CORE);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) ReactorIndex.add(server, this);
        else SHOWN.add(this);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel server) ReactorIndex.remove(server, this);
        else if (level != null) SHOWN.remove(this);
        super.setRemoved();
    }

    // ---- What others may ask ----

    @Override
    public BlockPos position() {
        return worldPosition;
    }

    @Override
    public int steadyTicks() {
        return formed() ? model.steadyTicks() : 0;
    }

    @Override
    public int storedEnergy() {
        return energy.stored();
    }

    @Override
    public boolean takeEnergy(int amount) {
        return amount >= 0 && energy.stored() >= amount && energy.take(amount, false) == amount;
    }

    // ---- Slots ----

    public static ItemStack spent(int count) {
        return new ItemStack(MaterialItems.item(AetherMaterial.SPENT_AETHERIUM, Form.INGOT), count);
    }

    /** The slots for spent aetherium are only filled by the reactor. */
    @Override
    protected boolean acceptsOwn(int slot, ItemStack stack) {
        return slot < SPENT && FuelCells.isCell(stack);
    }

    @Override
    protected int ownLimit(int slot) {
        return slot < SPENT ? 1 : super.ownLimit(slot);
    }

    /** Nothing makes a reactor faster but its rods. */
    @Override
    protected boolean acceptsUpgrade(ItemStack stack) {
        return false;
    }

    /** How many ingots still fit in the slots for spent aetherium. */
    private int spentRoom() {
        int room = 0;
        for (int i = SPENT; i < OWN_SLOTS; i++) room += Math.max(0, spent(1).getMaxStackSize() - items.getStackInSlot(i).getCount());
        return room;
    }

    public int cells() {
        int count = 0;
        for (int i = 0; i < CELLS; i++) if (FuelCells.isCell(items.getStackInSlot(i))) count++;
        return count;
    }

    /** Cells that may work: only as many as there is room for what will be left of them. */
    public int workingCells() {
        return Math.min(cells(), spentRoom() / SPENT_PER_CELL);
    }

    /** Puts spent aetherium in its slots and drops what does not fit. */
    private void addSpent(int count) {
        for (int i = SPENT; i < OWN_SLOTS && count > 0; i++) {
            int had = items.getStackInSlot(i).getCount(), more = Math.min(count, spent(1).getMaxStackSize() - had);
            if (more <= 0) continue;
            items.setStackInSlot(i, spent(had + more));
            count -= more;
        }
        if (count > 0 && level != null) Block.popResourceFromFace(level, worldPosition, facing(), spent(count));
    }

    private void wearOut(int working, int amount) {
        if (amount <= 0) return;
        for (int i = 0; i < CELLS && working > 0; i++) {
            ItemStack cell = items.getStackInSlot(i);
            if (!FuelCells.isCell(cell)) continue;
            working--;
            wear[i] += amount;
            int used = FuelCells.used(cell) + wear[i];
            if (used < ReactorModel.CELL_LIFE) continue;
            wear[i] = Math.min(used - ReactorModel.CELL_LIFE, ReactorModel.CELL_LIFE);
            items.setStackInSlot(i, ItemStack.EMPTY);
            addSpent(SPENT_PER_CELL);
        }
    }

    /** Writes the wear on the cells. */
    private void markCells() {
        for (int i = 0; i < CELLS; i++) {
            ItemStack cell = items.getStackInSlot(i);
            if (wear[i] <= 0 || !FuelCells.isCell(cell)) continue;
            // Only commands can stack them here. The wear is that of one.
            int used = FuelCells.used(cell) + wear[i];
            if (used >= ReactorModel.CELL_LIFE) continue;
            FuelCells.setUsed(cell, used);
            wear[i] = 0;
        }
    }

    /** All fuel is lost, but not the metal. */
    private void spendCells() {
        addSpent(takeCells() * SPENT_PER_CELL);
    }

    private int takeCells() {
        int count = 0;
        for (int i = 0; i < CELLS; i++) {
            if (FuelCells.isCell(items.getStackInSlot(i))) count += items.getStackInSlot(i).getCount();
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
        Arrays.fill(wear, 0);
        return count;
    }

    // ---- Work ----

    @Override
    public boolean work(ServerLevel level) {
        if (level.getGameTime() % PORT_TICKS == 0) updatePorts(level);
        int working = workingCells(), before = model.countdown(), steady = model.steadyTicks();
        ReactorModel.Result made = model.tick(working, energy.stored(), ENERGY, Knob.REACTOR_OUTPUT.get(), Knob.REACTOR_HEAT.get(), pipes);
        energy.add(made.energy(), false);
        wearOut(working, made.wear());
        if (level.getGameTime() % SECOND == 0) markCells();
        // Again every second, for whoever comes later.
        if (model.steadyTicks() >= STEADY_TICKS && (steady < STEADY_TICKS || level.getGameTime() % SECOND == 0)) ReactorAlarm.award(level, worldPosition, ReactorAlarm.SIREN, ReactorContent.CONTROLLED_BURN);
        after(level, before, made.meltdown());
        if (!model.isCold()) setChanged();
        return made.energy() > 0;
    }

    /** With a hole in the shell the rods drop in and nothing cools, but what was hot stays hot. */
    @Override
    public void workBroken(ServerLevel level) {
        if (model.isCold()) {
            if (told != Stage.NORMAL || getBlockState().getValue(ReactorBlock.ALERT) != 0) after(level, 0, false);
            return;
        }
        int before = model.countdown();
        after(level, before, model.tickBroken().meltdown());
        setChanged();
    }

    /** What follows from the new heat. Before is what was left of the countdown a tick ago. */
    private void after(ServerLevel level, int before, boolean meltdown) {
        if (meltdown) {
            meltDown(level);
            return;
        }
        if (before > 0 && model.countdown() == 0) saved(level, worldPosition);
        warn(level);
        long time = level.getGameTime();
        Stage stage = model.stage();
        if (stage.compareTo(Stage.ALARM) >= 0 && time % ReactorAlarm.SIREN_TICKS == 0) ReactorAlarm.siren(level, worldPosition);
        if (stage.compareTo(Stage.CRITICAL) >= 0 && time % SECOND == 0) steam(level);
        if (stage.compareTo(Stage.CRITICAL) < 0 && model.lastEnergy() > 0 && time % (4 * SECOND) == 0)
            level.playSound(null, core(), SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 1f, 0.6f + model.rod() / 200f);

        int alert = Math.min(stage.ordinal(), 3);
        BlockState state = getBlockState();
        if (state.getValue(ReactorBlock.ALERT) != alert) level.setBlock(worldPosition, state.setValue(ReactorBlock.ALERT, alert), Block.UPDATE_CLIENTS);
        if (time % SECOND == 0 && (Math.abs(model.heat() - sentHeat) >= LOOK_STEP || Math.abs(model.rod() - sentRod) >= ROD_STEP || (model.rod() == 0) != (sentRod == 0))) sync();
    }

    /** One message for each stage that is reached, until the reactor has cooled down again. */
    private void warn(ServerLevel level) {
        Stage stage = model.stage();
        if (stage.compareTo(Stage.WARM) < 0) told = Stage.NORMAL;
        if (stage.compareTo(Stage.ALARM) < 0 || stage.compareTo(told) <= 0) return;
        told = stage;
        switch (stage) {
            case ALARM -> ReactorAlarm.tell(level, worldPosition, ReactorAlarm.MESSAGE, message("alarm", worldPosition));
            case CRITICAL -> ReactorAlarm.tell(level, worldPosition, ReactorAlarm.MESSAGE, message(model.autoShutdown() ? "tripped" : "critical", worldPosition));
            default -> ReactorAlarm.tell(level, worldPosition, ReactorAlarm.COUNTDOWN, message("countdown", worldPosition, (model.countdown() + 19) / 20));
        }
    }

    static Component message(String key, BlockPos pos, Object... more) {
        Object[] args = new Object[3 + more.length];
        args[0] = pos.getX();
        args[1] = pos.getY();
        args[2] = pos.getZ();
        System.arraycopy(more, 0, args, 3, more.length);
        return Component.translatable("message.aetherworks.reactor." + key, args).withStyle(ChatFormatting.RED);
    }

    /** A countdown was stopped. */
    static void saved(ServerLevel level, BlockPos pos) {
        ReactorAlarm.tell(level, pos, ReactorAlarm.COUNTDOWN, Component.translatable("message.aetherworks.reactor.saved"));
        ReactorAlarm.award(level, pos, ReactorAlarm.SIREN, ReactorContent.CLOSE_CALL);
    }

    private void steam(ServerLevel level) {
        AABB shell = AABB.of(area());
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, shell.inflate(STEAM_RANGE)))
            if (!(victim instanceof ArmorStand)) victim.hurt(Meltdowns.source(level, ReactorContent.STEAM_DAMAGE), STEAM_DAMAGE);
        Corruption.add(level, worldPosition, CRITICAL_CORRUPTION / 60);
        BlockPos vent = core().above(4);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, vent.getX() + 0.5, vent.getY(), vent.getZ() + 0.5, 12, 0.4, 0.2, 0.4, 0.06);
        level.sendParticles(ParticleTypes.CLOUD, shell.getCenter().x, shell.getCenter().y, shell.getCenter().z, 40, 2.6, 2, 2.6, 0.1);
        level.playSound(null, vent, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1f, 0.5f);
    }

    // ---- Too late, or just in time ----

    /** Takes away heat at once and turns all fuel into spent aetherium. Returns false, and does nothing, while it is not even warm. */
    public boolean quench(ServerLevel level) {
        if (model.heat() < ReactorModel.WARM) return false;
        boolean counting = model.countdown() > 0;
        model.quench();
        spendCells();
        if (counting && model.countdown() == 0) saved(level, worldPosition);
        setChanged();
        sync();
        return true;
    }

    /** The countdown is over. Whatever the settings: the fuel is spent and the core is ruined. The rest depends on them. */
    private void meltDown(ServerLevel level) {
        BlockPos core = core();
        spendCells();
        model.reset();
        told = Stage.NORMAL;
        setChanged();
        ruinCore(level, core);
        level.setBlock(worldPosition, getBlockState().setValue(ReactorBlock.ALERT, 0), Block.UPDATE_CLIENTS);
        sync();
        if (AetherConfig.REACTOR_MELTDOWN.get()) {
            ReactorAlarm.award(level, core, ReactorAlarm.COUNTDOWN, ReactorContent.LOAD_BEARING);
            Meltdowns.of(level).begin(core);
        } else {
            ReactorAlarm.tell(level, core, ReactorAlarm.COUNTDOWN, Component.translatable("message.aetherworks.reactor.ruined"));
            level.playSound(null, core, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 2f, 0.5f);
        }
    }

    /** Does nothing if there is no core. */
    static void ruinCore(ServerLevel level, BlockPos core) {
        if (PipeNetworks.isReady(level, core) && level.getBlockState(core).is(ReactorContent.CORE)) level.setBlockAndUpdate(core, ReactorContent.RUINED_CORE.get().defaultBlockState());
    }

    /** Called before the controller drops its contents. Without it nothing holds the heat back, but there is time to use a Quench Charge. */
    void controllerLost(ServerLevel level) {
        markCells();
        if (model.heat() < ReactorModel.ALARM) return;
        model.reset();
        if (AetherConfig.REACTOR_MELTDOWN.get()) {
            Meltdowns.of(level).lose(core(), takeCells());
            ReactorAlarm.tell(level, worldPosition, ReactorAlarm.COUNTDOWN, message("lost", worldPosition, ReactorModel.COUNTDOWN / 20));
        } else {
            spendCells();
            ruinCore(level, core());
        }
    }

    @Override
    protected void clearMore() {
        model.reset();
        Arrays.fill(wear, 0);
    }

    // ---- Redstone ----

    /** What the alarm port gives at that stage. */
    public static int signal(Stage stage) {
        return SIGNAL[stage.ordinal()];
    }

    int alarmSignal() {
        return signal(model.stage());
    }

    /** What a comparator reads at a port with that mode. */
    int comparator(PortMode mode) {
        if (mode == ITEMS) return cells();
        if (mode == FLUIDS) return Math.max(share(water.getFluidAmount(), WATER), share(winterbreath.getFluidAmount(), WINTERBREATH));
        if (mode == AETHER) return share(energy.stored(), ENERGY);
        if (mode == ALARM) return share(model.heat(), ReactorModel.MAX_HEAT);
        return comparatorLevel();
    }

    /** 0 only for nothing at all, 15 only when full. */
    private static int share(double amount, double most) {
        return amount <= 0 ? 0 : 1 + (int) (14 * Math.min(1, amount / most));
    }

    /** Where the rods are, in the same steps as a signal sets them. */
    @Override
    public int comparatorLevel() {
        return model.rod() / ROD_STEP;
    }

    /** Whether a port moves the rods. */
    public boolean isRemote() {
        return redstone >= 0;
    }

    /** Reads the ports that move the rods, and tells the blocks at all ports when there is something new to read. */
    private void updatePorts(ServerLevel level) {
        int[] now = {comparator(PortMode.ALL), comparator(ITEMS), comparator(FLUIDS), comparator(AETHER), comparator(ALARM), alarmSignal()};
        boolean changed = !Arrays.equals(now, signals);
        signals = now;
        int signal = -1;
        for (PortBlockEntity port : StructureIndex.ports(level, area())) {
            if (port.controller() != this) continue;
            if (port.mode() == RODS) signal = Math.max(signal, signalAt(level, port.getBlockPos()));
            if (changed) tellNeighbours(level, port.getBlockPos());
        }
        // Not while it stays the same, or a signal would start a reactor again that was shut down automatically. The first one that
        // is read is no change either: a wrench passes this mode on its way to the alarm.
        if (redstone >= 0 && signal >= 0 && signal != redstone) model.setSetting(signal * ROD_STEP);
        redstone = signal;
    }

    /** The strongest signal from outside. Blocks at the edge of the loaded world are left alone. */
    private int signalAt(ServerLevel level, BlockPos port) {
        int signal = 0;
        for (Direction side : Direction.values()) {
            BlockPos next = port.relative(side);
            if (!contains(next) && StructureIndex.isReady(level, new BoundingBox(next).inflatedBy(1))) signal = Math.max(signal, level.getSignal(next, side));
        }
        return signal;
    }

    private void tellNeighbours(ServerLevel level, BlockPos port) {
        Block block = ReactorContent.PORT.get();
        for (Direction side : Direction.values()) {
            BlockPos next = port.relative(side);
            if (!contains(next) && StructureIndex.isReady(level, new BoundingBox(next).inflatedBy(1))) level.neighborChanged(next, block, port);
        }
        if (StructureIndex.isReady(level, new BoundingBox(port).inflatedBy(2))) level.updateNeighbourForOutputSignal(port, block);
    }

    // ---- Ports ----

    @Override
    public List<PortMode> portModes() {
        return MODES;
    }

    /** Pipes bring cells and take spent aetherium. They never take a cell out again. */
    @Override
    public IItemHandler items(PortMode mode, @Nullable Direction side) {
        return new IItemHandler() {
            @Override public int getSlots() { return OWN_SLOTS; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return slot < SPENT ? items.insertItem(slot, stack, simulate) : stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return slot >= SPENT ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return slot < SPENT && items.isItemValid(slot, stack); }
        };
    }

    @Override
    public IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        return new PortFluids(List.of(water, winterbreath, deuterium), List.of(plasma));
    }

    @Override
    public IEnergyStorage energy(PortMode mode, @Nullable Direction side) {
        return energy.view(false, true);
    }

    // ---- What players see ----

    public ReactorStatus status() {
        Stage stage = model.stage();
        if (stage == Stage.MELTDOWN) return formed() && model.rod() == 0 ? ReactorStatus.COOLING : ReactorStatus.MELTDOWN;
        if (!formed()) return coreRuined() ? ReactorStatus.RUINED : ReactorStatus.NOT_FORMED;
        if (stage == Stage.CRITICAL) return ReactorStatus.CRITICAL;
        if (stage == Stage.ALARM) return ReactorStatus.ALARM;
        if (model.tripped()) return ReactorStatus.TRIPPED;
        if (cells() == 0) return ReactorStatus.NO_CELLS;
        if (workingCells() == 0) return ReactorStatus.SPENT_FULL;
        if (model.setting() == 0) return ReactorStatus.OFF;
        if (model.throttled()) return ReactorStatus.THROTTLED;
        return stage == Stage.WARM ? ReactorStatus.WARM : ReactorStatus.RUNNING;
    }

    /** On clients: the heat and the rods when they were last heard of. */
    public int shownHeat() {
        return sentHeat;
    }

    public int shownRod() {
        return sentRod;
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ReactorMenu(id, inventory, this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        sentHeat = (int) model.heat();
        sentRod = model.rod();
        tag.putInt("ShownHeat", sentHeat);
        tag.putInt("ShownRod", sentRod);
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        for (double value : model.save()) list.add(DoubleTag.valueOf(value));
        tag.put("Model", list);
        // A copy, because the tag may be written later.
        tag.putIntArray("Wear", wear.clone());
        tag.putInt("Redstone", redstone);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("ShownHeat")) {
            sentHeat = tag.getInt("ShownHeat");
            sentRod = tag.getInt("ShownRod");
        }
        if (!tag.contains("Items")) return;
        ListTag list = tag.getList("Model", Tag.TAG_DOUBLE);
        double[] saved = new double[list.size()];
        for (int i = 0; i < saved.length; i++) saved[i] = list.getDouble(i);
        model.load(saved);
        int[] worn = tag.getIntArray("Wear");
        for (int i = 0; i < CELLS; i++) wear[i] = i < worn.length ? Math.clamp(worn[i], 0, ReactorModel.CELL_LIFE) : 0;
        redstone = tag.contains("Redstone") ? tag.getInt("Redstone") : -1;
    }
}
