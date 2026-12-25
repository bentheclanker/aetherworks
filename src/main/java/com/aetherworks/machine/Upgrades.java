package com.aetherworks.machine;

import com.aetherworks.config.Knob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** What the items in upgrade slots do, for machines and plants alike. */
public final class Upgrades {
    /** Most upgrades in one slot. */
    public static final int PER_SLOT = 2;

    /** How many of that upgrade are in the upgrade slots, the first of which is given. */
    public static int count(IItemHandler items, int first, Item upgrade) {
        int count = 0;
        for (int i = 0; i < MachineType.UPGRADES; i++) {
            ItemStack stack = items.getStackInSlot(first + i);
            if (stack.is(upgrade)) count += stack.getCount();
        }
        return count;
    }

    /** Divide the time of a job by this. Includes the world's settings. */
    public static double speedFactor(int speedCount, boolean fast) {
        return Knob.MACHINE_SPEED.get() * (1 + 0.5 * speedCount) * (fast ? 1.5 : 1);
    }

    /** Multiply the aether used in each tick by this. Includes the world's settings. */
    public static double energyFactor(int speedCount, int efficiencyCount, boolean thrifty) {
        return Knob.ENERGY_USE.get() * (1 + 0.7 * speedCount) * Math.pow(0.8, efficiencyCount) * (thrifty ? 0.7 : 1);
    }

    /** Multiply corruption by this. The world's settings are applied by {@link com.aetherworks.corruption.Corruption#add}. */
    public static float corruptionFactor(int wardCount) {
        return (float) Math.pow(0.6, wardCount);
    }

    private Upgrades() {}
}
