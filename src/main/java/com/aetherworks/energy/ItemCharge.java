package com.aetherworks.energy;

import com.aetherworks.equipment.EquipmentContent;
import com.coreenergy.EnergyPort;
import net.minecraft.world.item.ItemStack;

/** The aether in an item, kept in the component "stored_aether". Only charging has a limit for each transfer. */
public class ItemCharge implements EnergyPort {
    protected final ItemStack stack;
    protected final int capacity, rate;

    public ItemCharge(ItemStack stack, int capacity, int rate) {
        this.stack = stack;
        this.capacity = capacity;
        this.rate = rate;
    }

    @Override
    public long insert(long amount, boolean simulate) {
        if (!canInsert() || amount <= 0) return 0;
        long stored = stored(), moved = Math.min(capacity - stored, Math.min(rate, amount));
        if (moved > 0 && !simulate) set(stored + moved);
        return moved;
    }

    @Override
    public long extract(long amount, boolean simulate) {
        if (!canExtract() || amount <= 0) return 0;
        long stored = stored(), moved = Math.min(stored, amount);
        if (moved > 0 && !simulate) set(stored - moved);
        return moved;
    }

    /** Never more than the capacity, so it fits an int. */
    private void set(long amount) {
        stack.set(EquipmentContent.STORED_AETHER.get(), (int) amount);
    }

    @Override public long stored() { return Math.clamp(stack.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0), 0, capacity); }
    @Override public long capacity() { return capacity; }
    @Override public boolean canInsert() { return rate > 0; }
    @Override public boolean canExtract() { return capacity > 0; }
}
