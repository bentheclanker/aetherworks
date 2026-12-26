package com.aetherworks.machine;

import com.aetherworks.config.Knob;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** What the items in upgrade slots do, for machines and plants alike. */
public final class Upgrades {
    /** Most upgrades in one slot. */
    public static final int PER_SLOT = 2;
    /** What a Chronal Upgrade adds to the speed, and as much to the use of aether. */
    public static final double CHRONAL = 1.5;

    /** How many of that upgrade are in the upgrade slots, the first of which is given. */
    public static int count(IItemHandler items, int first, Item upgrade) {
        int count = 0;
        for (int i = 0; i < MachineType.UPGRADES; i++) {
            ItemStack stack = items.getStackInSlot(first + i);
            if (stack.is(upgrade)) count += stack.getCount();
        }
        return count;
    }

    /** Whether a Chronal Upgrade may go into that slot. Only one works in each machine, so a second does not fit. */
    public static boolean chronalFits(IItemHandler items, int first, int slot) {
        for (int i = first; i < first + MachineType.UPGRADES; i++) if (i != slot && isChronal(items.getStackInSlot(i))) return false;
        return true;
    }

    public static boolean isChronal(ItemStack stack) {
        return stack.is(PartItems.CHRONAL_UPGRADE.get());
    }

    /** Divide the time of a job by this. Counts the upgrades in the slots from first on, and includes the world's settings. */
    public static double speedFactor(IItemHandler items, int first, boolean fast) {
        return speedFactor(count(items, first, ModItems.SPEED_UPGRADE.get()), count(items, first, PartItems.CHRONAL_UPGRADE.get()) > 0, fast);
    }

    /** Multiply the aether used in each tick by this. Counts the upgrades in the slots from first on, and includes the world's settings. */
    public static double energyFactor(IItemHandler items, int first, boolean thrifty) {
        return energyFactor(count(items, first, ModItems.SPEED_UPGRADE.get()), count(items, first, PartItems.CHRONAL_UPGRADE.get()) > 0,
                count(items, first, ModItems.EFFICIENCY_UPGRADE.get()), thrifty);
    }

    /** Divide the time of a job by this. Includes the world's settings. */
    public static double speedFactor(int speedCount, boolean chronal, boolean fast) {
        return Knob.MACHINE_SPEED.get() * (1 + 0.5 * speedCount + (chronal ? CHRONAL : 0)) * (fast ? 1.5 : 1);
    }

    /** Multiply the aether used in each tick by this. Includes the world's settings. */
    public static double energyFactor(int speedCount, boolean chronal, int efficiencyCount, boolean thrifty) {
        return Knob.ENERGY_USE.get() * (1 + 0.7 * speedCount + (chronal ? CHRONAL : 0)) * Math.pow(0.8, efficiencyCount) * (thrifty ? 0.7 : 1);
    }

    /** Multiply corruption by this. The world's settings are applied by {@link com.aetherworks.corruption.Corruption#add}. */
    public static float corruptionFactor(int wardCount) {
        return (float) Math.pow(0.6, wardCount);
    }

    private Upgrades() {}
}
