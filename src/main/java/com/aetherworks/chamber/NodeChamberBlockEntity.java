package com.aetherworks.chamber;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.oil.OilTank;
import com.aetherworks.oil.PortFluids;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.PlantBlockEntity;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * Merges, enlarges and changes nodes in jars. The jars stay in their slots until the work is done and are locked there, so
 * whatever happens to the chamber, no node is lost. What was used up by then is.
 */
public class NodeChamberBlockEntity extends PlantBlockEntity {
    public static final int ENERGY = 2_000_000, LIQUID_AETHER = 16_000, STILLWATER = 8_000, RADIANCE = 8_000, MAX_PORTS = 6;
    public static final int FIRST = 0, SECOND = 1, REAGENTS = 2, REAGENT_SLOTS = 3, RESULT = REAGENTS + REAGENT_SLOTS, OWN_SLOTS = RESULT + 1;
    /** How often clients hear how far the work is. */
    private static final int LOOK_TICKS = 40;

    public static final PortMode INPUT = new PortMode("chamber_input", true, true, true), RESULTS = new PortMode("chamber_results", true, false, false);
    private static final List<PortMode> MODES = List.of(PortMode.ALL, INPUT, RESULTS);

    public static final FixedPattern PATTERN = FixedPattern.builder('K')
            .layer("CCCCC", "CCCCC", "CCFCC", "CCCCC", "CCCCC")
            .layer("CGGGC", "G...G", "G...G", "G...G", "CGKGC")
            .layer("CGGGC", "G...G", "G...G", "G...G", "CGGGC")
            .layer("CGGGC", "G...G", "G...G", "G...G", "CGGGC")
            .layer("CCCCC", "CCCCC", "CCFCC", "CCCCC", "CCCCC")
            .key('C', s -> s.is(ChamberContent.CASING.get()) || s.is(ChamberContent.PORT.get()), ChamberContent.CASING)
            .key('F', ChamberContent.FOCUS)
            .key('G', ChamberContent.WINDOW)
            .limit(s -> s.is(ChamberContent.PORT.get()), n -> MAX_PORTS)
            .build();

    /** What an order takes at the current settings, with upgrades and essence. Aether is for each tick, the rest for all of it. Risk is in 100. */
    public record Cost(int time, int energy, int liquidAether, int radiance, int stillwater, double risk) {}

    /** Work that has begun. Its figures no longer change. */
    private static final class Job {
        final Order order;
        final int time, energy, stillwater;
        final double risk;
        /** What a mishap would cause, before the world's settings. */
        final float corruption;
        @Nullable final UUID owner;
        int tick;
        Status status = Status.WORKING;

        Job(Order order, int time, int energy, int stillwater, double risk, float corruption, @Nullable UUID owner) {
            this.order = order;
            this.time = Math.max(1, time);
            this.energy = energy;
            this.stillwater = stillwater;
            this.risk = risk;
            this.corruption = corruption;
            this.owner = owner;
        }

        /** Coolant that is used up after that many ticks. */
        int cooled(int ticks) {
            return (int) ((long) stillwater * ticks / time);
        }

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.put("Order", order.save());
            tag.putInt("Time", time);
            tag.putInt("Tick", tick);
            tag.putInt("Energy", energy);
            tag.putInt("Stillwater", stillwater);
            tag.putDouble("Risk", risk);
            tag.putFloat("Corruption", corruption);
            if (owner != null) tag.putUUID("Owner", owner);
            return tag;
        }

        @Nullable
        static Job load(CompoundTag tag) {
            Order order = Order.load(tag.getCompound("Order"));
            if (order == null) return null;
            Job job = new Job(order, tag.getInt("Time"), tag.getInt("Energy"), tag.getInt("Stillwater"), tag.getDouble("Risk"),
                    tag.contains("Corruption") ? tag.getFloat("Corruption") : Mishap.CORRUPTION, tag.hasUUID("Owner") ? tag.getUUID("Owner") : null);
            job.tick = Math.clamp(tag.getInt("Tick"), 0, job.time - 1);
            return job;
        }
    }

    /** What clients see inside. Null operation while nothing is done. */
    public record Look(@Nullable NodeContents first, @Nullable NodeContents second, @Nullable Operation operation) {
        static final Look EMPTY = new Look(null, null, null);
    }

    public final OilTank liquidAether = new OilTank(LIQUID_AETHER, ModFluids.LIQUID_AETHER, this::setChanged);
    public final OilTank stillwater = new OilTank(STILLWATER, ModFluids.of(AetherMaterial.STILLWATER), this::setChanged);
    public final OilTank radiance = new OilTank(RADIANCE, ModFluids.of(AetherMaterial.RADIANCE), this::setChanged);
    private final List<FluidTank> tanks = List.of(liquidAether, stillwater, radiance);

    private Order order = Order.DEFAULT;
    @Nullable private Job job;
    private Look look = Look.EMPTY;

    /** For the drawing on clients: how far the work was when that was last heard, and at what time. */
    private int shownTick, shownTime = 1;
    private long shownAt;

    public NodeChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ChamberContent.CHAMBER_BE.get(), pos, state, Plant.NODE_CHAMBER, ENERGY, OWN_SLOTS);
    }

    @Override
    protected FixedPattern pattern() {
        return PATTERN;
    }

    @Override
    public List<FluidTank> tanks() {
        return tanks;
    }

    /** Where the nodes float: the middle of the empty space. */
    public Vec3 middle() {
        return Vec3.atCenterOf(worldPosition.relative(facing().getOpposite(), 2).above());
    }

    // ---- Slots ----

    /** The node in a jar slot. Null without one, and for stacks that only commands can make. */
    @Nullable
    public NodeContents node(int slot) {
        ItemStack stack = items.getStackInSlot(slot);
        return stack.getCount() == 1 ? NodeJarItem.contents(stack) : null;
    }

    /** One slot for each kind of reagent, so that pipes cannot fill all of them with the same. */
    @Override
    protected boolean acceptsOwn(int slot, ItemStack stack) {
        if (slot < REAGENTS) return NodeJarItem.contents(stack) != null;
        if (slot >= RESULT || !Order.isReagent(stack)) return false;
        for (int i = REAGENTS; i < RESULT; i++) if (i != slot && items.getStackInSlot(i).is(stack.getItem())) return false;
        return true;
    }

    /** Whether the jar in that slot is being worked on and has to stay. */
    public boolean isLocked(int slot) {
        return job != null && (slot == FIRST || slot == SECOND && job.order.operation() == Operation.MERGE);
    }

    @Override
    protected void contentsChanged() {
        super.contentsChanged();
        updateLook();
    }

    // ---- Orders ----

    /** What is chosen, or what is being done. */
    public Order order() {
        return job != null ? job.order : order;
    }

    /** Does nothing while the chamber works. */
    public void setOrder(Order next) {
        if (job != null) return;
        order = next;
        setChanged();
    }

    public boolean running() {
        return job != null;
    }

    public int tick() {
        return job == null ? 0 : job.tick;
    }

    public Status status() {
        if (!formed()) return Status.NOT_FORMED;
        if (job != null) return job.status;
        NodeContents a = node(FIRST), b = node(SECOND);
        Status problem = order.problem(a, b);
        if (problem != null) return problem;
        Cost cost = cost();
        if (!items.getStackInSlot(RESULT).isEmpty()) return Status.RESULT_FULL;
        for (ItemStack reagent : order.reagents(b)) if (held(reagent) < reagent.getCount()) return Status.NO_REAGENTS;
        if (liquidAether.getFluidAmount() < cost.liquidAether) return Status.NO_LIQUID_AETHER;
        if (radiance.getFluidAmount() < cost.radiance) return Status.NO_RADIANCE;
        if (stillwater.getFluidAmount() < cost.stillwater) return Status.NO_STILLWATER;
        return energy.stored() < cost.energy ? Status.NO_AETHER : Status.READY;
    }

    private int held(ItemStack reagent) {
        int count = 0;
        for (int i = REAGENTS; i < RESULT; i++) if (items.getStackInSlot(i).is(reagent.getItem())) count += items.getStackInSlot(i).getCount();
        return count;
    }

    /** What the essence would do for work with that risk. It is not used up where it would do nothing. */
    @Nullable
    private Effect effect(double risk) {
        Effect effect = essence.next();
        return effect == Effect.SAFER && risk <= 0 ? null : effect;
    }

    /** What the chosen order would take now, or what the work at hand still says. The risk is 0 as long as the nodes do not fit. */
    public Cost cost() {
        if (job != null) return new Cost(job.time, job.energy, 0, 0, job.stillwater, job.risk);
        NodeContents a = node(FIRST), b = node(SECOND);
        Operation operation = order.operation();
        double risk = order.problem(a, b) != null ? 0 : order.risk(a, b);
        Effect effect = effect(risk);
        if (effect == Effect.SAFER) risk = Math.max(0, risk - Order.RISK_ESSENCE);
        double share = 1;
        if (effect == Effect.CHEAP_RISK) {
            risk = Math.min(Order.MAX_RISK, risk + Order.RISK_ESSENCE);
            share = 0.75;
        }
        return new Cost(Math.max(1, (int) Math.round(operation.time / speedFactor())), (int) Math.round(operation.energy * energyFactor() * share),
                (int) (operation.liquidAether * share), (int) (operation.radiance * share), (int) (operation.stillwater() * share), risk);
    }

    /** What a mishap would add to the land here, with the world's settings: in the work at hand, or if it began now. */
    public double corruption() {
        return Corruption.enabled() ? (job != null ? job.corruption : cleaned(Mishap.CORRUPTION)) * Knob.CORRUPTION_GAIN.get() : 0;
    }

    /** Uses up the reagents and fluids and begins. Returns false, and uses nothing, unless everything is ready. */
    public boolean start(@Nullable Player player) {
        if (job != null || status() != Status.READY) return false;
        Cost cost = cost();
        double risk = order.risk(node(FIRST), node(SECOND));
        for (ItemStack reagent : order.reagents(node(SECOND))) {
            int left = reagent.getCount();
            for (int i = REAGENTS; i < RESULT && left > 0; i++) if (items.getStackInSlot(i).is(reagent.getItem())) left -= items.extractItem(i, left, false).getCount();
        }
        liquidAether.drain(cost.liquidAether, FluidAction.EXECUTE);
        radiance.drain(cost.radiance, FluidAction.EXECUTE);
        if (effect(risk) != null) essence.use();
        // Its figures are already in the cost.
        essence.endJob();
        job = new Job(order, cost.time, cost.energy, cost.stillwater, cost.risk, cleaned(Mishap.CORRUPTION), player == null ? null : player.getUUID());
        setChanged();
        updateLook();
        if (level != null) level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 1.2f);
        return true;
    }

    /** Gives up. The nodes are as they were, but what was used up stays used up. */
    public void stop() {
        if (job == null) return;
        job = null;
        setChanged();
        updateLook();
        if (level != null) level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8f, 1.2f);
    }

    // ---- Work ----

    @Override
    public boolean work(ServerLevel level) {
        return work(level, level.random);
    }

    /** As work, with a chosen source of luck. */
    public boolean work(ServerLevel level, RandomSource random) {
        if (job == null) return false;
        // Only commands can change jars that are locked.
        if (job.order.problem(node(FIRST), node(SECOND)) != null) {
            stop();
            return false;
        }
        int coolant = job.cooled(job.tick + 1) - job.cooled(job.tick);
        job.status = stillwater.getFluidAmount() < coolant ? Status.NO_STILLWATER : energy.stored() < job.energy ? Status.NO_AETHER
                : job.tick + 1 >= job.time && !items.getStackInSlot(RESULT).isEmpty() ? Status.RESULT_FULL : Status.WORKING;
        if (job.status != Status.WORKING) return false;
        stillwater.drain(coolant, FluidAction.EXECUTE);
        energy.take(job.energy, false);
        job.tick++;
        setChanged();
        if (job.tick >= job.time) finish(level, random);
        else if (job.tick % LOOK_TICKS == 1) {
            sync();
            level.playSound(null, worldPosition, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.5f, 1.4f);
        }
        return true;
    }

    private void finish(ServerLevel level, RandomSource random) {
        Job done = job;
        boolean merged = done.order.operation() == Operation.MERGE;
        NodeContents made = done.order.result(node(FIRST), node(SECOND));
        Mishap mishap = random.nextDouble() * 100 < done.risk ? Mishap.pick(random) : null;
        if (mishap != null) made = mishap.apply(made);
        // Unlocks the jars. Nothing can come between this and the last slot.
        job = null;
        items.setStackInSlot(FIRST, ItemStack.EMPTY);
        if (merged) items.setStackInSlot(SECOND, new ItemStack(NodeFeatureContent.JAR.get()));
        items.setStackInSlot(RESULT, NodeJarItem.filled(made));

        Vec3 at = middle();
        if (mishap != null) {
            Corruption.add(level, worldPosition, done.corruption);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 60, 0.6, 0.6, 0.6, 0.02);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.2f, 0.6f);
        } else {
            level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 60, 0.3, 0.3, 0.3, 0.1);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1f, 1.4f);
            if (merged) award(level, done.owner);
        }
    }

    private static void award(ServerLevel level, @Nullable UUID owner) {
        var player = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        var advancement = level.getServer().getAdvancements().get(Aetherworks.id("progress/" + ChamberContent.SAFE_HANDS));
        if (player != null && advancement != null) player.getAdvancements().award(advancement, ChamberContent.SAFE_HANDS);
    }

    @Override
    protected void clearMore() {
        job = null;
    }

    /** Rises with the work, and is full while a node waits to be taken out. */
    @Override
    public int comparatorLevel() {
        if (job != null) return 1 + (int) (13L * job.tick / job.time);
        return items.getStackInSlot(RESULT).isEmpty() ? 0 : 15;
    }

    // ---- Ports ----

    @Override
    public List<PortMode> portModes() {
        return MODES;
    }

    /** Pipes put jars and reagents in, and take out the result and the empty jar of a merged node. They never get a jar with a node that they put in. */
    @Override
    public IItemHandler items(PortMode mode, @Nullable Direction side) {
        boolean in = mode != RESULTS, out = mode != INPUT;
        return new IItemHandler() {
            private boolean mayTake(int slot) {
                return out && (slot == RESULT || slot == SECOND && !items.getStackInSlot(slot).isEmpty() && NodeJarItem.contents(items.getStackInSlot(slot)) == null);
            }
            @Override public int getSlots() { return OWN_SLOTS; }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return in ? items.insertItem(slot, stack, simulate) : stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return mayTake(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return in && items.isItemValid(slot, stack); }
        };
    }

    @Override
    public IFluidHandler fluids(PortMode mode, @Nullable Direction side) {
        return new PortFluids(tanks, List.of());
    }

    @Override
    public IEnergyStorage energy(PortMode mode, @Nullable Direction side) {
        return energy.view(true, false);
    }

    // ---- What clients see ----

    private void updateLook() {
        if (!(level instanceof ServerLevel)) return;
        Look now = currentLook();
        if (now.equals(look)) return;
        look = now;
        sync();
    }

    private Look currentLook() {
        return new Look(node(FIRST), node(SECOND), job == null ? null : job.order.operation());
    }

    /** On clients: the nodes inside and what is done with them. */
    public Look look() {
        return look;
    }

    /** On clients: how far the work is, from 0 to 1. It stands still while the front is dark. */
    public float progress(float partialTick) {
        if (look.operation == null || level == null) return 0;
        float since = getBlockState().getValue(PlantControllerBlock.LIT) ? Math.min(level.getGameTime() - shownAt + partialTick, LOOK_TICKS) : 0;
        return Math.min(1, (shownTick + Math.max(0, since)) / shownTime);
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new NodeChamberMenu(id, inventory, this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries), sent = new CompoundTag();
        Look now = currentLook();
        save(sent, "First", now.first);
        save(sent, "Second", now.second);
        if (job != null) {
            sent.put("Order", job.order.save());
            sent.putInt("Tick", job.tick);
            sent.putInt("Time", job.time);
        }
        tag.put("Look", sent);
        return tag;
    }

    private static void save(CompoundTag tag, String key, @Nullable NodeContents node) {
        if (node != null) NodeContents.CODEC.encodeStart(NbtOps.INSTANCE, node).ifSuccess(saved -> tag.put(key, saved));
    }

    @Nullable
    private static NodeContents load(CompoundTag tag, String key) {
        return tag.contains(key) ? NodeContents.CODEC.parse(NbtOps.INSTANCE, tag.get(key)).result().orElse(null) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Order", order.save());
        if (job != null) tag.put("Job", job.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Look")) {
            CompoundTag sent = tag.getCompound("Look");
            Order doing = Order.load(sent.getCompound("Order"));
            look = new Look(load(sent, "First"), load(sent, "Second"), doing == null ? null : doing.operation());
            shownTick = sent.getInt("Tick");
            shownTime = Math.max(1, sent.getInt("Time"));
            shownAt = level == null ? 0 : level.getGameTime();
        }
        if (!tag.contains("Items")) return;
        order = Objects.requireNonNullElse(Order.load(tag.getCompound("Order")), Order.DEFAULT);
        job = tag.contains("Job") ? Job.load(tag.getCompound("Job")) : null;
        look = currentLook();
    }
}
