package com.aetherworks.belt;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/** Samples to compare items with. They are never real items. */
public final class GhostSlots {
    /** Samples are sent to everyone nearby. Of anything bigger only the kind of item is remembered. */
    private static final int MAX_SAMPLE_SIZE = 2048;

    private final ItemStack[] samples;
    /** Also compares names, enchantments and other details. */
    public boolean exact;

    GhostSlots(int size) {
        samples = new ItemStack[size];
        Arrays.fill(samples, ItemStack.EMPTY);
    }

    public int size() {
        return samples.length;
    }

    public ItemStack get(int slot) {
        return samples[slot];
    }

    void set(int slot, ItemStack stack, HolderLookup.Provider registries) {
        if (stack.isEmpty()) {
            samples[slot] = ItemStack.EMPTY;
            return;
        }
        ItemStack one = stack.copyWithCount(1);
        samples[slot] = one.isComponentsPatchEmpty() || one.save(registries).sizeInBytes() <= MAX_SAMPLE_SIZE ? one : new ItemStack(one.getItem());
    }

    /** Whether there is no sample from slot first on. */
    boolean isEmpty(int first, int count) {
        for (int i = first; i < first + count; i++) if (!samples[i].isEmpty()) return false;
        return true;
    }

    boolean contains(ItemStack stack, int first, int count) {
        for (int i = first; i < first + count; i++)
            if (!samples[i].isEmpty() && (exact ? ItemStack.isSameItemSameComponents(samples[i], stack) : ItemStack.isSameItem(samples[i], stack))) return true;
        return false;
    }

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Exact", exact);
        if (isEmpty(0, samples.length)) return;
        ListTag list = new ListTag();
        for (ItemStack sample : samples) list.add(sample.saveOptional(registries));
        tag.put("Samples", list);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        exact = tag.getBoolean("Exact");
        ListTag list = tag.getList("Samples", Tag.TAG_COMPOUND);
        for (int i = 0; i < samples.length; i++) samples[i] = i < list.size() ? ItemStack.parseOptional(registries, list.getCompound(i)) : ItemStack.EMPTY;
    }
}
