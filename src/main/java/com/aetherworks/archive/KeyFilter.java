package com.aetherworks.archive;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** Nine samples of items and fluids to compare things with. They are never real items. */
public final class KeyFilter {
    public static final int SIZE = 9;
    /** Samples are sent to everyone nearby. Of anything bigger only the kind of item is remembered. */
    private static final int MAX_SAMPLE_SIZE = 2048;

    private final ArchiveKey[] samples = new ArchiveKey[SIZE];
    /** The samples are what may not pass, instead of what may. */
    public boolean deny;
    /** Also compares names, enchantments and other details. */
    public boolean exact;

    @Nullable
    public ArchiveKey get(int slot) {
        return samples[slot];
    }

    /** Null clears the slot. */
    public void set(int slot, @Nullable ArchiveKey key, HolderLookup.Provider registries) {
        if (key != null && !key.components().isEmpty()) {
            var saved = ArchiveKey.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), key).result();
            if (saved.isEmpty() || saved.get().sizeInBytes() > MAX_SAMPLE_SIZE)
                key = key instanceof ArchiveKey.ItemKey item ? ArchiveKey.of(new ItemStack(item.item())) : ArchiveKey.of(new FluidStack(((ArchiveKey.FluidKey) key).fluid(), 1));
        }
        samples[slot] = key;
    }

    public boolean isEmpty() {
        for (ArchiveKey sample : samples) if (sample != null) return false;
        return true;
    }

    /** Without samples everything may pass. */
    public boolean allows(ArchiveKey key) {
        boolean empty = true;
        for (ArchiveKey sample : samples) {
            if (sample == null) continue;
            if (exact ? sample.equals(key) : sample.isFluid() == key.isFluid() && sample.id().equals(key.id())) return !deny;
            empty = false;
        }
        return empty || deny;
    }

    public void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("Deny", deny);
        tag.putBoolean("Exact", exact);
        ListTag list = new ListTag();
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (int i = 0; i < SIZE; i++) {
            int slot = i;
            if (samples[i] != null) ArchiveKey.CODEC.encodeStart(ops, samples[i]).ifSuccess(key -> {
                CompoundTag entry = new CompoundTag();
                entry.putByte("Slot", (byte) slot);
                entry.put("Key", key);
                list.add(entry);
            });
        }
        tag.put("Samples", list);
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        deny = tag.getBoolean("Deny");
        exact = tag.getBoolean("Exact");
        Arrays.fill(samples, null);
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        for (Tag each : tag.getList("Samples", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < SIZE && entry.contains("Key")) samples[slot] = ArchiveKey.CODEC.parse(ops, entry.get("Key")).result().orElse(null);
        }
    }
}
