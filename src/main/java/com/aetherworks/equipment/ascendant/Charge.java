package com.aetherworks.equipment.ascendant;

import com.aetherworks.equipment.EquipmentContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;

import java.util.List;

/** The aether inside ascendant gear. A piece made everfull with axiomite is always full, and nothing can be drawn out of it. */
public final class Charge {
    /** Something that runs on aether and can be made everfull. */
    public interface Holder {
        int capacity();
    }

    public static final int COLOUR = 0x4FE3D0, EVERFULL_COLOUR = 0xFF4FA3;

    public static int capacity(ItemStack stack) {
        return stack.getItem() instanceof Holder holder ? holder.capacity() : 0;
    }

    public static boolean isEverfull(ItemStack stack) {
        return stack.getOrDefault(AscendantContent.EVERFULL.get(), false);
    }

    public static int stored(ItemStack stack) {
        int capacity = capacity(stack);
        return isEverfull(stack) ? capacity : Math.min(capacity, stack.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0));
    }

    /** From 0 to 1. */
    public static float share(ItemStack stack) {
        int capacity = capacity(stack);
        return capacity == 0 ? 0 : (float) stored(stack) / capacity;
    }

    /** Uses the whole amount, or nothing if there is less. */
    public static boolean take(ItemStack stack, int amount) {
        if (stored(stack) < amount) return false;
        drain(stack, amount);
        return true;
    }

    /** Uses as much of the amount as there is. */
    public static void drain(ItemStack stack, int amount) {
        if (amount > 0 && !isEverfull(stack)) stack.set(EquipmentContent.STORED_AETHER.get(), Math.max(0, stored(stack) - amount));
    }

    /** What chargers see. An everfull piece takes nothing and gives nothing, or it would be a source of endless aether. */
    static final class Storage extends ComponentEnergyStorage {
        private final ItemStack stack;

        Storage(ItemStack stack, int rate) {
            super(stack, EquipmentContent.STORED_AETHER.get(), Charge.capacity(stack), rate, Charge.capacity(stack));
            this.stack = stack;
        }

        @Override public int getEnergyStored() { return stored(stack); }
        @Override public boolean canReceive() { return !isEverfull(stack); }
        @Override public boolean canExtract() { return !isEverfull(stack); }
    }

    static int barWidth(ItemStack stack) {
        return Math.round(13 * share(stack));
    }

    static int barColour(ItemStack stack) {
        return isEverfull(stack) ? EVERFULL_COLOUR : COLOUR;
    }

    static void tooltip(ItemStack stack, List<Component> lines) {
        if (isEverfull(stack)) lines.add(AscendantContent.tooltip("everfull").withStyle(ChatFormatting.LIGHT_PURPLE));
        else lines.add(AscendantContent.tooltip("aether", number(stored(stack)), number(capacity(stack))).withStyle(ChatFormatting.AQUA));
    }

    static String number(int value) {
        return "%,d".formatted(value);
    }

    private Charge() {}
}
