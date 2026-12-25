package com.aetherworks.fluid;

import com.aetherworks.config.Knob;
import com.aetherworks.machine.MachineEnergy;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Lifts the source blocks of the pool below and pushes the fluid into neighbouring tanks and pipes. */
public class PumpBlockEntity extends BlockEntity {
    public static final int ENERGY_PER_BUCKET = 200;
    private static final int REACH = 12, MAX_SEARCH = 600;
    private static final int PUSH_PER_TICK = 500;
    public final MachineEnergy energy = new MachineEnergy(10_000, this::setChanged);
    public final OutputTank tank = new OutputTank();

    /** Only the pump itself can fill this. Otherwise two pumps on one pipe would pass fluid back and forth. */
    public final class OutputTank extends FluidTank {
        private OutputTank() {
            super(4000);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        private void store(FluidStack lifted) {
            super.fill(lifted, FluidAction.EXECUTE);
        }

        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    }

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.PUMP_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PumpBlockEntity be) {
        int interval = Math.max(1, (int) Math.round(20 / Knob.PUMP_RATE.get()));
        int cost = Knob.ENERGY_USE.scale(ENERGY_PER_BUCKET);
        // Offset by position, so that many pumps do not all search on the same tick.
        if ((level.getGameTime() + pos.asLong()) % interval == 0 && be.energy.stored() >= cost && be.tank.getSpace() >= FluidType.BUCKET_VOLUME && be.lift())
            be.energy.take(cost, false);
        for (Direction side : Direction.values()) {
            if (be.tank.isEmpty()) return;
            BlockPos next = pos.relative(side);
            if (side == Direction.DOWN || !PipeNetworks.isReady(level, next)) continue;
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, next, side.getOpposite());
            if (target != null) {
                int moved = target.fill(be.tank.getFluid().copyWithAmount(Math.min(PUSH_PER_TICK, be.tank.getFluidAmount())), IFluidHandler.FluidAction.EXECUTE);
                // Cauldrons only accept whole buckets.
                if (moved == 0 && be.tank.getFluidAmount() >= FluidType.BUCKET_VOLUME)
                    moved = target.fill(be.tank.getFluid().copyWithAmount(FluidType.BUCKET_VOLUME), IFluidHandler.FluidAction.EXECUTE);
                be.tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private boolean lift() {
        BlockPos below = worldPosition.below();
        Fluid fluid = level.getFluidState(below).getType();
        if (fluid instanceof FlowingFluid flowing) fluid = flowing.getSource();
        if (fluid == Fluids.EMPTY || !tank.isEmpty() && !tank.getFluid().is(fluid)) return false;
        // Take the furthest connected source, so the pool drains from its edges.
        BlockPos furthest = null;
        boolean endless = false;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(below);
        seen.add(below);
        while (!queue.isEmpty() && !endless) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().isSource() && state.getBlock() instanceof LiquidBlock) {
                furthest = pos;
                endless = refills(pos, fluid);
            }
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (seen.size() < MAX_SEARCH && next.distManhattan(below) <= REACH && PipeNetworks.isReady(level, next)
                        && level.getFluidState(next).getType().isSame(fluid) && seen.add(next)) queue.add(next);
            }
        }
        if (furthest == null) return false;
        // A pool that would refill itself is left as it is, which also saves the block updates.
        if (!endless) level.setBlock(furthest, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        tank.store(new FluidStack(fluid, FluidType.BUCKET_VOLUME));
        return true;
    }

    /** The same rule vanilla uses to make a new source block, so game rules for water and lava apply here too. */
    private boolean refills(BlockPos pos, Fluid fluid) {
        if (!level.getFluidState(pos).canConvertToSource(level, pos)) return false;
        int beside = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos next = pos.relative(d);
            if (PipeNetworks.isReady(level, next) && level.getFluidState(next).isSourceOfType(fluid)) beside++;
        }
        BlockPos under = pos.below();
        return beside >= 2 && (level.getBlockState(under).isSolid() || level.getFluidState(under).isSourceOfType(fluid));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tank.writeToNBT(registries, tag);
        tag.putInt("Energy", energy.stored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag);
        energy.set(tag.getInt("Energy"));
    }
}
