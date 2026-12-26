package com.aetherworks.vault;

import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.PortMode;
import com.aetherworks.structure.StructureContent;
import com.coreenergy.EnergyPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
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
    public EnergyPort energy(PortMode mode, @Nullable Direction side) {
        boolean takes = mode != OUT, gives = mode != IN;
        return new EnergyPort() {
            @Override
            public long insert(long amount, boolean simulate) {
                long moved = takes ? Math.clamp(amount, 0, Math.max(0, BatteryVaultBlockEntity.this.capacity() - stored)) : 0;
                if (moved > 0 && !simulate) {
                    stored += moved;
                    moved(moved);
                }
                return moved;
            }

            @Override
            public long extract(long amount, boolean simulate) {
                long moved = gives ? Math.clamp(amount, 0, stored) : 0;
                if (moved > 0 && !simulate) {
                    stored -= moved;
                    moved(-moved);
                }
                return moved;
            }

            @Override public long stored() { return stored; }
            /** A battery that lost cells may hold more than it has room for. */
            @Override public long capacity() { return Math.max(BatteryVaultBlockEntity.this.capacity(), stored); }
            @Override public boolean canInsert() { return takes; }
            @Override public boolean canExtract() { return gives; }
        };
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
