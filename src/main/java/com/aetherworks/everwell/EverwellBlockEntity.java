package com.aetherworks.everwell;

import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * Gives aether on every side for ever. It stores none: each side has an allowance for each tick, whether the aether is
 * handed out by the well or taken by others. Liquid Aether gathers in a tank of its own.
 */
public class EverwellBlockEntity extends BlockEntity implements MenuProvider {
    /** Aether in a tick on each side, before settings. */
    public static final int POWER = 100_000;
    /** As much as the fastest conduit moves. A custom setting cannot go beyond it. */
    public static final int MAX_POWER = PipeNetworks.CONDUIT_LIMIT * ConduitTier.ADVANCED.speed;
    /** Liquid Aether in a second. Neither the settings nor the slider change it. */
    public static final int FLUID_PER_SECOND = 1000;
    public static final int FLUID_CAPACITY = 16_000;
    private static final int FLUID_INTERVAL = 10;
    /** A side whose neighbour took nothing is left alone for this many ticks, since asking a large network is work. */
    static final int PAUSE = 5;
    /** Levels of light that clients are told about. */
    static final int GLOW = 4;

    private int output = 100;
    private int stored;
    private final int[] used = new int[6];
    private final long[] pausedUntil = new long[6];
    private long usedAt = -1;
    /** Aether given in this second and the one before. */
    private long giving, given;
    private int glow;
    /** For clients: follows the glow slowly, from 0 to 1. */
    private float shine, lastShine;

    /** Gives Liquid Aether and takes nothing. */
    public final IFluidHandler fluid = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return held(); }
        @Override public int getTankCapacity(int tank) { return FLUID_CAPACITY; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.isSameFluidSameComponents(resource, held()) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int max, FluidAction action) {
            int amount = Math.clamp(max, 0, stored);
            if (amount == 0) return FluidStack.EMPTY;
            if (action.execute()) {
                stored -= amount;
                setChanged();
            }
            return ModFluids.LIQUID_AETHER.stack(amount);
        }
    };

    public EverwellBlockEntity(BlockPos pos, BlockState state) {
        super(EverwellContent.EVERWELL_BE.get(), pos, state);
    }

    /** What one side gives in a tick with the slider at 100, at the current settings. */
    public static int fullRate() {
        return Math.min(MAX_POWER, Knob.EVERWELL_POWER.scale(POWER));
    }

    /** What one side gives in a tick now. */
    public int rate() {
        return (int) ((long) fullRate() * output / 100);
    }

    public int output() {
        return output;
    }

    public void setOutput(int percent) {
        output = Math.clamp(percent, 0, 100);
        setChanged();
    }

    /** Aether given in a tick on all sides together, on average over the last second. */
    public int given() {
        return (int) (given / 20);
    }

    public int fluidAmount() {
        return stored;
    }

    private FluidStack held() {
        return stored == 0 ? FluidStack.EMPTY : ModFluids.LIQUID_AETHER.stack(stored);
    }

    // ---- Giving ----

    void serverTick() {
        long time = level.getGameTime();
        int rate = rate();
        if (rate > 0) for (Direction side : Direction.values()) if (time >= pausedUntil[side.ordinal()]) push(side, time);
        if (time % FLUID_INTERVAL == 0 && stored < FLUID_CAPACITY) {
            stored = Math.min(FLUID_CAPACITY, stored + FLUID_PER_SECOND * FLUID_INTERVAL / 20);
            setChanged();
        }
        if (time % 20 != 0) return;
        given = giving;
        giving = 0;
        int now = given == 0 || rate == 0 ? 0 : 1 + (int) Math.min(GLOW - 1, (GLOW - 1) * given / (20L * rate));
        if (now == glow) return;
        glow = now;
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void push(Direction side, long time) {
        int offered = left(side);
        // Someone has taken all of it already.
        if (offered <= 0) return;
        BlockPos next = worldPosition.relative(side);
        IEnergyStorage target = PipeNetworks.isReady(level, next) ? level.getCapability(Capabilities.EnergyStorage.BLOCK, next, side.getOpposite()) : null;
        int moved = target == null || !target.canReceive() ? 0 : target.receiveEnergy(offered, false);
        if (moved > 0) use(side, moved);
        else pausedUntil[side.ordinal()] = time + PAUSE;
    }

    private int left(Direction side) {
        long time = level.getGameTime();
        if (usedAt != time) {
            usedAt = time;
            Arrays.fill(used, 0);
        }
        return Math.max(0, rate() - used[side.ordinal()]);
    }

    private void use(Direction side, int amount) {
        used[side.ordinal()] += amount;
        giving += amount;
    }

    /** What a neighbour sees. Whoever asks without a side shares the allowance of the lower one. */
    public IEnergyStorage energy(@Nullable Direction from) {
        Direction side = from == null ? Direction.DOWN : from;
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return 0; }

            @Override
            public int extractEnergy(int max, boolean simulate) {
                if (isRemoved() || max <= 0) return 0;
                int moved = Math.min(max, left(side));
                if (!simulate) use(side, moved);
                return moved;
            }

            @Override public int getEnergyStored() { return left(side); }
            @Override public int getMaxEnergyStored() { return rate(); }
            @Override public boolean canExtract() { return true; }
            @Override public boolean canReceive() { return false; }
        };
    }

    // ---- Look ----

    void clientTick() {
        lastShine = shine;
        shine += Math.clamp((float) glow / GLOW - shine, -0.02f, 0.02f);
    }

    public float shine(float partialTick) {
        return Mth.lerp(partialTick, lastShine, shine);
    }

    // ---- Screen ----

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new EverwellMenu(id, this);
    }

    // ---- Saving ----

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Output", output);
        tag.putInt("LiquidAether", stored);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        output = tag.contains("Output") ? Math.clamp(tag.getInt("Output"), 0, 100) : 100;
        stored = Math.clamp(tag.getInt("LiquidAether"), 0, FLUID_CAPACITY);
        if (tag.contains("Glow")) glow = Math.clamp(tag.getInt("Glow"), 0, GLOW);
    }

    /** Clients only need to know how bright it is. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Glow", glow);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    /** Picked up and put down again, it is as it was. */
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        output = Math.clamp(input.getOrDefault(EverwellContent.OUTPUT.get(), 100), 0, 100);
        FluidStack fluid = input.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy();
        stored = fluid.is(ModFluids.LIQUID_AETHER.source().get()) ? Math.min(FLUID_CAPACITY, fluid.getAmount()) : 0;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (output != 100) builder.set(EverwellContent.OUTPUT.get(), output);
        if (stored > 0) builder.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(held()));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Output");
        tag.remove("LiquidAether");
    }
}
