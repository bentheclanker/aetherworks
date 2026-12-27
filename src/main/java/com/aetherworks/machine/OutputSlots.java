package com.aetherworks.machine;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.corecrafting.Amount;
import com.corecrafting.Outputs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/** Puts what a machine makes into its slots, with the rules of Core Crafting: all of it, or nothing. */
public final class OutputSlots {
    /** Stores the results in that many slots, beginning with first. Returns whether they fit. */
    public static boolean store(ItemStackHandler items, int first, int count, List<ItemStack> results, boolean simulate) {
        Outputs<ItemKey> slots = empty(count, results);
        for (int i = 0; i < count; i++) {
            ItemStack there = items.getStackInSlot(first + i);
            slots.set(i, ArchiveKey.of(there), there.getCount());
        }
        if (!slots.store(amounts(results), simulate)) return false;
        if (!simulate) for (int i = 0; i < count; i++)
            if (slots.count(i) != items.getStackInSlot(first + i).getCount()) items.setStackInSlot(first + i, slots.key(i).stack((int) slots.count(i)));
        return true;
    }

    /** Whether the results fit into that many empty slots. */
    public static boolean fitEmpty(int count, List<ItemStack> results) {
        return empty(count, results).store(amounts(results), true);
    }

    private static Outputs<ItemKey> empty(int count, List<ItemStack> results) {
        // A data pack may give more than a stack at once. One slot has to take that, or a machine with a single slot would never begin.
        return new Outputs<>(count, key -> {
            int most = key.maxStackSize();
            for (ItemStack result : results) if (result.getCount() > most && key.matches(result)) most = result.getCount();
            return most;
        });
    }

    private static List<Amount<ItemKey>> amounts(List<ItemStack> stacks) {
        return stacks.stream().filter(stack -> !stack.isEmpty()).map(stack -> new Amount<>(ArchiveKey.of(stack), stack.getCount())).toList();
    }

    private OutputSlots() {}
}
