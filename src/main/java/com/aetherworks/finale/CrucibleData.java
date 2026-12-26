package com.aetherworks.finale;

import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The fights in the Crucible, where each traveller came from, and everything that somebody is still to be given. Saved with the overworld. Server thread only. */
public final class CrucibleData extends SavedData {
    private static final String NAME = "aetherworks_crucible";

    final Map<Integer, Fight> fights = new LinkedHashMap<>();
    /** The altar by which each player in there came. */
    final Map<UUID, GlobalPos> returns = new HashMap<>();
    /** For players: what they had when they died there, or a share of the spoils. Given when they are alive and elsewhere. */
    final Map<UUID, List<ItemStack>> owed = new LinkedHashMap<>();
    final Map<UUID, Integer> experience = new HashMap<>();
    /** For altars: keys and loose items. Put down when the altar is loaded. */
    final Map<GlobalPos, List<ItemStack>> parcels = new LinkedHashMap<>();
    private int next;

    public static CrucibleData of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(CrucibleData::new, CrucibleData::load), NAME);
    }

    /** Takes the first place that is free. */
    Fight create(GlobalPos altar, ItemStack key) {
        int slot = 0;
        while (inSlot(slot) != null) slot++;
        Fight fight = new Fight(next++, slot, altar, key);
        fights.put(fight.id, fight);
        setDirty();
        return fight;
    }

    @Nullable
    public Fight get(int id) {
        return fights.get(id);
    }

    @Nullable
    public Fight inSlot(int slot) {
        for (Fight fight : fights.values()) if (fight.slot == slot) return fight;
        return null;
    }

    /** The fight that an altar is still asking for, or null. */
    @Nullable
    public Fight askedAt(GlobalPos altar) {
        for (Fight fight : fights.values()) if (fight.open > 0 && fight.altar.equals(altar)) return fight;
        return null;
    }

    public Iterable<Fight> all() {
        return List.copyOf(fights.values());
    }

    boolean hasNothingToGive() {
        return owed.isEmpty() && experience.isEmpty() && parcels.isEmpty();
    }

    void owe(UUID player, List<ItemStack> stacks) {
        List<ItemStack> copy = Fight.copy(stacks);
        if (copy.isEmpty()) return;
        owed.computeIfAbsent(player, id -> new ArrayList<>()).addAll(copy);
        setDirty();
    }

    void send(GlobalPos altar, List<ItemStack> stacks) {
        List<ItemStack> copy = Fight.copy(stacks);
        if (copy.isEmpty()) return;
        parcels.computeIfAbsent(altar, at -> new ArrayList<>()).addAll(copy);
        setDirty();
    }

    /** What waits for a player. For tests. */
    public List<ItemStack> owedTo(UUID player) {
        return List.copyOf(owed.getOrDefault(player, List.of()));
    }

    // ---- Saving ----

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Next", next);
        ListTag list = new ListTag();
        for (Fight fight : fights.values()) list.add(fight.save(registries));
        tag.put("Fights", list);
        ListTag travellers = new ListTag();
        returns.forEach((id, altar) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.put("Altar", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, altar).getOrThrow());
            travellers.add(entry);
        });
        tag.put("Returns", travellers);
        tag.put("Owed", writeItems(owed, registries));
        ListTag points = new ListTag();
        experience.forEach((id, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.putInt("Amount", amount);
            points.add(entry);
        });
        tag.put("Experience", points);
        ListTag sent = new ListTag();
        parcels.forEach((altar, stacks) -> {
            CompoundTag entry = new CompoundTag();
            entry.put("Altar", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, altar).getOrThrow());
            entry.put("Items", write(stacks, registries));
            sent.add(entry);
        });
        tag.put("Parcels", sent);
        return tag;
    }

    public static CrucibleData load(CompoundTag tag, HolderLookup.Provider registries) {
        CrucibleData data = new CrucibleData();
        data.next = tag.getInt("Next");
        for (Tag t : tag.getList("Fights", Tag.TAG_COMPOUND)) {
            Fight fight = Fight.load((CompoundTag) t, registries);
            if (fight != null) data.fights.put(fight.id, fight);
        }
        for (Tag t : tag.getList("Returns", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            GlobalPos.CODEC.parse(NbtOps.INSTANCE, entry.get("Altar")).ifSuccess(altar -> data.returns.put(entry.getUUID("Player"), altar));
        }
        readItems(tag.getList("Owed", Tag.TAG_COMPOUND), data.owed, registries);
        for (Tag t : tag.getList("Experience", Tag.TAG_COMPOUND)) data.experience.put(((CompoundTag) t).getUUID("Player"), ((CompoundTag) t).getInt("Amount"));
        for (Tag t : tag.getList("Parcels", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) t;
            GlobalPos.CODEC.parse(NbtOps.INSTANCE, entry.get("Altar")).ifSuccess(altar -> data.parcels.put(altar, read(entry.getList("Items", Tag.TAG_COMPOUND), registries)));
        }
        return data;
    }

    static ListTag writeItems(Map<UUID, List<ItemStack>> items, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        items.forEach((id, stacks) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Player", id);
            entry.put("Items", write(stacks, registries));
            list.add(entry);
        });
        return list;
    }

    static void readItems(ListTag list, Map<UUID, List<ItemStack>> items, HolderLookup.Provider registries) {
        for (Tag t : list) items.put(((CompoundTag) t).getUUID("Player"), read(((CompoundTag) t).getList("Items", Tag.TAG_COMPOUND), registries));
    }

    private static ListTag write(List<ItemStack> stacks, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ItemStack stack : stacks) if (!stack.isEmpty()) list.add(stack.save(registries));
        return list;
    }

    private static List<ItemStack> read(ListTag list, HolderLookup.Provider registries) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Tag t : list) ItemStack.parse(registries, t).ifPresent(stacks::add);
        return stacks;
    }
}
