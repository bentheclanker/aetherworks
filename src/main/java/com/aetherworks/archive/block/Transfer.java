package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveKey.FluidKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.IntConsumer;

/** Puts large amounts into the inventories of blocks. */
final class Transfer {
    /** Slots of an inventory beyond this number are ignored, so that a huge one cannot slow down the game. */
    static final int MAX_SLOTS = 4096, MAX_TANKS = 64;

    static int slots(IItemHandler items) {
        return Math.min(MAX_SLOTS, items.getSlots());
    }

    static int tanks(IFluidHandler fluids) {
        return Math.min(MAX_TANKS, fluids.getTanks());
    }

    /** Fills started stacks first. Touched is given each slot that took something. Returns how many were taken. */
    static long insert(IItemHandler items, ItemKey key, long amount, boolean simulate, @Nullable IntConsumer touched) {
        long left = amount;
        int most = key.maxStackSize(), slots = slots(items);
        for (int pass = 0; pass < 2 && left > 0; pass++) for (int slot = 0; slot < slots && left > 0; slot++) {
            if (key.matches(items.getStackInSlot(slot)) != (pass == 0)) continue;
            long before = left;
            while (left > 0) {
                int given = (int) Math.min(left, most), taken = given - items.insertItem(slot, key.stack(given), simulate).getCount();
                left -= taken;
                // Asked again, a simulation would promise the same space twice.
                if (simulate || taken < given) break;
            }
            if (touched != null && left < before) touched.accept(slot);
        }
        return amount - left;
    }

    static long insert(IFluidHandler fluids, FluidKey key, long amount, boolean simulate) {
        int given = (int) Math.min(Integer.MAX_VALUE, amount);
        return Math.clamp(fluids.fill(key.stack(given), simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE), 0, given);
    }

    static long count(IItemHandler items, ItemKey key) {
        long sum = 0;
        for (int slot = slots(items) - 1; slot >= 0; slot--) {
            ItemStack stack = items.getStackInSlot(slot);
            if (key.matches(stack)) sum += stack.getCount();
        }
        return sum;
    }

    static long count(IFluidHandler fluids, FluidKey key) {
        long sum = 0;
        for (int tank = tanks(fluids) - 1; tank >= 0; tank--) {
            FluidStack stack = fluids.getFluidInTank(tank);
            if (key.matches(stack)) sum += stack.getAmount();
        }
        return sum;
    }

    private Transfer() {}
}
