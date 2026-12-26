package com.aetherworks.reactor;

import com.aetherworks.material.PartItems;
import net.minecraft.world.item.ItemStack;

/** How far a fuel cell is used up. The number travels with the item. */
public final class FuelCells {
    public static boolean isCell(ItemStack stack) {
        return stack.is(PartItems.FUEL_CELL.get());
    }

    /** Out of {@link ReactorModel#CELL_LIFE}. */
    public static int used(ItemStack stack) {
        return stack.getOrDefault(ReactorContent.FUEL_USED.get(), 0);
    }

    /** An untouched cell carries no number, so that it stacks with new ones. */
    public static void setUsed(ItemStack stack, int used) {
        if (used > 0) stack.set(ReactorContent.FUEL_USED.get(), used);
        else stack.remove(ReactorContent.FUEL_USED.get());
    }

    /** From 1 for a new cell down to 0. */
    public static float left(ItemStack stack) {
        return Math.clamp(1 - (float) used(stack) / ReactorModel.CELL_LIFE, 0, 1);
    }

    private FuelCells() {}
}
