package com.aetherworks.machine;

import com.aetherworks.config.Knob;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.ToDoubleFunction;

/** What the items in upgrade slots do, for machines and plants alike. */
public final class Upgrades {
    /** Most upgrades in one slot. */
    public static final int PER_SLOT = 2;
    /** What a Chronal Upgrade adds to the speed, and as much to the use of aether. */
    public static final double CHRONAL = 1.5;
    /** Efficiency upgrades never bring the use of aether below this share. It is what four plain ones reach, and keeps fuel from paying for its own making. */
    public static final double LEAST_USE = 0.4096;
    /** Plain upgrades and their two better versions. In a machine each step needs one more level. */
    public static final int STEPS = 3;

    /** The upgrades that come in better versions, with what one of each step does. */
    public enum Kind {
        /** Added to the speed. */
        SPEED(0.5, 0.75, 1),
        /** The use of aether is multiplied by this. */
        EFFICIENCY(0.8, 0.7, 0.6),
        /** How many Node Taps it is as fast as. */
        SIPHON(1, 2, 3),
        /** Corruption is multiplied by this. */
        WARD(0.6, 0.5, 0.4);

        /** What speed upgrades add to the use of aether. */
        private static final double[] SPEED_USE = {0.7, 1, 1.3};

        public final String id = name().toLowerCase(Locale.ROOT) + "_upgrade";
        private final double[] effect;

        Kind(double... effect) {
            this.effect = effect;
        }

        public Item item(int step) {
            if (step > 0) return ModItems.betterUpgrade(this, step);
            return switch (this) {
                case SPEED -> ModItems.SPEED_UPGRADE.get();
                case EFFICIENCY -> ModItems.EFFICIENCY_UPGRADE.get();
                case SIPHON -> ModItems.SIPHON_UPGRADE.get();
                case WARD -> PartItems.WARD_UPGRADE.get();
            };
        }

        public double effect(int step) {
            return effect[step];
        }
    }

    /** An upgrade that comes in several steps. The first step is 0. */
    public record Module(Kind kind, int step) {
        double effect() {
            return kind.effect[step];
        }
    }

    /** What that upgrade is, or null for all others. */
    @Nullable
    public static Module module(ItemStack stack) {
        if (stack.isEmpty()) return null;
        for (Kind kind : Kind.values()) for (int step = 0; step < STEPS; step++) if (stack.is(kind.item(step))) return new Module(kind, step);
        return null;
    }

    /** The upgrade slots of a plant, which are next to each other. */
    public static int[] slotsFrom(int first) {
        int[] slots = new int[MachineType.UPGRADES];
        for (int i = 0; i < slots.length; i++) slots[i] = first + i;
        return slots;
    }

    /** How many of that upgrade are in those slots. */
    public static int count(IItemHandler items, int[] slots, Item upgrade) {
        int count = 0;
        for (int slot : slots) {
            ItemStack stack = items.getStackInSlot(slot);
            if (stack.is(upgrade)) count += stack.getCount();
        }
        return count;
    }

    private static double sum(IItemHandler items, int[] slots, Kind kind, ToDoubleFunction<Module> each) {
        double sum = 0;
        for (int slot : slots) {
            ItemStack stack = items.getStackInSlot(slot);
            Module module = module(stack);
            if (module != null && module.kind == kind) sum += stack.getCount() * each.applyAsDouble(module);
        }
        return sum;
    }

    /** All effects of that kind multiplied. */
    private static double product(IItemHandler items, int[] slots, Kind kind) {
        double product = 1;
        for (int slot : slots) {
            ItemStack stack = items.getStackInSlot(slot);
            Module module = module(stack);
            if (module != null && module.kind == kind) product *= Math.pow(module.effect(), stack.getCount());
        }
        return product;
    }

    /** Whether a Chronal Upgrade may go into that slot. Only one works in each machine, so a second does not fit. */
    public static boolean chronalFits(IItemHandler items, int[] slots, int slot) {
        for (int i : slots) if (i != slot && isChronal(items.getStackInSlot(i))) return false;
        return true;
    }

    public static boolean isChronal(ItemStack stack) {
        return stack.is(PartItems.CHRONAL_UPGRADE.get());
    }

    private static boolean chronal(IItemHandler items, int[] slots) {
        return count(items, slots, PartItems.CHRONAL_UPGRADE.get()) > 0;
    }

    /** Divide the time of a job by this. Includes the world's settings. */
    public static double speedFactor(IItemHandler items, int[] slots, boolean fast) {
        return speed(sum(items, slots, Kind.SPEED, Module::effect), chronal(items, slots), fast);
    }

    /** Multiply the aether used in each tick by this. Includes the world's settings. */
    public static double energyFactor(IItemHandler items, int[] slots, boolean thrifty) {
        return energy(sum(items, slots, Kind.SPEED, m -> Kind.SPEED_USE[m.step]), chronal(items, slots), product(items, slots, Kind.EFFICIENCY), thrifty);
    }

    /** Multiply corruption by this. The world's settings are applied by {@link com.aetherworks.corruption.Corruption#add}. */
    public static float corruptionFactor(IItemHandler items, int[] slots) {
        return (float) product(items, slots, Kind.WARD);
    }

    /** As many Node Taps the machine draws from a node like. */
    public static int siphons(IItemHandler items, int[] slots) {
        return (int) sum(items, slots, Kind.SIPHON, Module::effect);
    }

    /** With plain upgrades only. */
    public static double speedFactor(int speedCount, boolean chronal, boolean fast) {
        return speed(0.5 * speedCount, chronal, fast);
    }

    /** With plain upgrades only. */
    public static double energyFactor(int speedCount, boolean chronal, int efficiencyCount, boolean thrifty) {
        return energy(0.7 * speedCount, chronal, Math.pow(0.8, efficiencyCount), thrifty);
    }

    private static double speed(double added, boolean chronal, boolean fast) {
        return Knob.MACHINE_SPEED.get() * (1 + added + (chronal ? CHRONAL : 0)) * (fast ? 1.5 : 1);
    }

    private static double energy(double added, boolean chronal, double efficiency, boolean thrifty) {
        return Knob.ENERGY_USE.get() * (1 + added + (chronal ? CHRONAL : 0)) * Math.max(LEAST_USE, efficiency) * (thrifty ? 0.7 : 1);
    }

    private Upgrades() {}
}
