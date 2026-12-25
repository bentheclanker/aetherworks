package com.aetherworks.fluid;

import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Portable tank. Its contents travel with the item when it is broken. */
public class TankBlockEntity extends BlockEntity {
    public static final int CAPACITY = 32_000;

    public final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            setChanged();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
                if (signal() != lastSignal) {
                    lastSignal = signal();
                    level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
                }
            }
        }
    };

    private int lastSignal = -1;

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.TANK_BE.get(), pos, state);
    }

    /** Comparator output: 0 only when empty, 15 only when full. */
    public int signal() {
        return tank.isEmpty() ? 0 : 1 + 14 * tank.getFluidAmount() / CAPACITY;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        tank.setFluid(input.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).copy());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (!tank.isEmpty()) builder.set(ModContent.FLUID.get(), SimpleFluidContent.copyOf(tank.getFluid()));
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Fluid");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tank.writeToNBT(registries, tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveWithoutMetadata(registries);
        // The client ignores an empty tag, and would keep showing the last fluid after the tank is drained.
        tag.putBoolean("Sync", true);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
