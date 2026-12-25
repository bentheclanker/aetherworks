package com.aetherworks.vault;

import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Controller of a giant battery, with room for as much as the cells inside can take. */
public class BatteryVaultBlockEntity extends VaultBlockEntity {
    private static final Cuboid SHAPE = new Cuboid(s -> s.is(VaultContent.VAULT_CASING), (s, outward) -> s.is(VaultContent.VAULT_CASING) || s.is(StructureContent.AETHERGLASS)
            || s.is(VaultContent.BATTERY_TERMINAL) || s.is(VaultContent.BATTERY_CONTROLLER) && s.getValue(VaultControllerBlock.FACING) == outward,
            s -> s.isAir() || s.getBlock() instanceof CellBlock, VaultContent.VAULT_CASING);

    private long stored;

    public BatteryVaultBlockEntity(BlockPos pos, BlockState state) {
        super(VaultContent.BATTERY_BE.get(), pos, state);
    }

    @Override
    protected Cuboid shape() {
        return SHAPE;
    }

    @Override
    protected long capacity(BoundingBox inside, Parts parts) {
        return parts.cells;
    }

    @Override
    public long stored() {
        return stored;
    }

    @Nullable
    @Override
    protected Refusal takeOver(List<VaultBlockEntity> others) {
        long sum = stored;
        for (VaultBlockEntity vault : others) {
            long more = vault.stored();
            if (more > Long.MAX_VALUE - sum) return new Refusal(Status.TOO_MUCH, Component.translatable("message.aetherworks.vault_too_much"));
            sum += more;
        }
        if (sum == stored) return null;
        stored = sum;
        setChanged();
        for (VaultBlockEntity vault : others) {
            ((BatteryVaultBlockEntity) vault).stored = 0;
            vault.setChanged();
        }
        return null;
    }

    /** There is nothing to draw, so clients need not know. */
    @Override
    protected int step() {
        return 0;
    }

    @Nullable
    @Override
    public IEnergyStorage energy(PortMode mode, @Nullable Direction side) {
        boolean takes = mode != OUT, gives = mode != IN;
        return new IEnergyStorage() {
            @Override
            public int receiveEnergy(int max, boolean simulate) {
                int moved = takes ? (int) Math.min(Math.max(0, max), Math.max(0, capacity() - stored)) : 0;
                if (moved > 0 && !simulate) {
                    stored += moved;
                    moved(moved);
                }
                return moved;
            }

            @Override
            public int extractEnergy(int max, boolean simulate) {
                int moved = gives ? (int) Math.min(Math.max(0, max), stored) : 0;
                if (moved > 0 && !simulate) {
                    stored -= moved;
                    moved(-moved);
                }
                return moved;
            }

            @Override public int getEnergyStored() { return shown(stored, capacity()); }
            @Override public int getMaxEnergyStored() { return (int) Math.min(Integer.MAX_VALUE, Math.max(capacity(), stored)); }
            @Override public boolean canExtract() { return gives; }
            @Override public boolean canReceive() { return takes; }
        };
    }

    /**
     * What to tell others, who can only count to the largest int and look at the difference to see how much room there is.
     * Small amounts of aether and of room are exact, and anything in between is half.
     */
    public static int shown(long stored, long capacity) {
        int max = Integer.MAX_VALUE, half = max / 2;
        if (capacity <= max || stored <= half) return (int) Math.min(max, stored);
        long room = Math.max(0, capacity - stored);
        return room <= half ? (int) (max - room) : half;
    }

    // ---- Saving ----

    @Override
    protected void saveContents(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("Stored", stored);
    }

    @Override
    protected void loadContents(CompoundTag tag, HolderLookup.Provider registries) {
        stored = Math.max(0, tag.getLong("Stored"));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        stored = input.getOrDefault(VaultContent.STORED_ENERGY.get(), 0L);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        if (stored > 0) builder.set(VaultContent.STORED_ENERGY.get(), stored);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove("Stored");
    }
}
