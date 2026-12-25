package com.aetherworks.fluid;

import com.aetherworks.config.Knob;
import com.aetherworks.machine.MachineEnergy;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Lifts source blocks from directly below and pushes the fluid into neighbouring tanks and pipes. */
public class PumpBlockEntity extends BlockEntity {
    public static final int ENERGY_PER_BUCKET = 200;
    private static final int REACH = 12;
    public final MachineEnergy energy = new MachineEnergy(10_000, this::setChanged);
    public final FluidTank tank = new FluidTank(4000) {
        @Override protected void onContentsChanged() { setChanged(); }
    };

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.PUMP_BE.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PumpBlockEntity be) {
        int interval = Math.max(1, (int) Math.round(20 / Knob.PUMP_RATE.get()));
        int cost = Knob.ENERGY_USE.scale(ENERGY_PER_BUCKET);
        if (level.getGameTime() % interval == 0 && be.energy.stored() >= cost && be.tank.getSpace() >= 1000 && be.lift())
            be.energy.take(cost, false);
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN || be.tank.isEmpty()) continue;
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(side), side.getOpposite());
            if (target != null) {
                int moved = target.fill(be.tank.getFluid().copyWithAmount(Math.min(500, be.tank.getFluidAmount())), IFluidHandler.FluidAction.EXECUTE);
                be.tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private boolean lift() {
        BlockPos below = worldPosition.below();
        FluidState first = level.getFluidState(below);
        if (first.isEmpty()) return false;
        Fluid fluid = first.getType() instanceof net.minecraft.world.level.material.FlowingFluid flowing ? flowing.getSource() : first.getType();
        FluidStack bucket = new FluidStack(fluid, 1000);
        if (tank.fill(bucket, IFluidHandler.FluidAction.SIMULATE) < 1000) return false;
        // Look for the furthest connected source so the pool drains from its edges.
        BlockPos furthest = null;
        int sources = 0;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(below);
        seen.add(below);
        while (!queue.isEmpty() && seen.size() < 600) {
            BlockPos pos = queue.poll();
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().isSource() && state.getBlock() instanceof LiquidBlock) {
                furthest = pos;
                // Two touching water sources refill themselves, so leave the pool as it is.
                if (++sources >= 2 && fluid == Fluids.WATER) {
                    tank.fill(bucket, IFluidHandler.FluidAction.EXECUTE);
                    return true;
                }
            }
            for (Direction d : Direction.values()) {
                BlockPos next = pos.relative(d);
                if (next.distManhattan(below) <= REACH && level.isLoaded(next) && level.getFluidState(next).getType().isSame(fluid) && seen.add(next)) queue.add(next);
            }
        }
        if (furthest == null) return false;
        level.setBlock(furthest, Blocks.AIR.defaultBlockState(), 3);
        tank.fill(bucket, IFluidHandler.FluidAction.EXECUTE);
        return true;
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
