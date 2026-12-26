package com.aetherworks.finale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** One fight in the Crucible, from the question at the altar until its place is empty again. {@link Crucible} moves it on. */
public final class Fight {
    /** Asking also covers the time in which the arena is put together. Saved by name. */
    public enum State { ASKING, FIGHTING, WON, CLEARING }

    public final int id, slot;
    public final GlobalPos altar;
    /** Comes back unless the fight was fought to an end. */
    final ItemStack key;
    State state = State.ASKING;
    /** Ticks in which those who were asked can still go. */
    int open;
    /** How far the arena is built, or cleared. */
    int step;
    /** Ticks without anybody there, and without the boss. */
    int empty, lost;
    /** Everyone who was asked and has not said no, who said yes and is not there yet, and who went. */
    final Set<UUID> asked = new LinkedHashSet<>(), going = new LinkedHashSet<>(), party = new LinkedHashSet<>();
    /** Of those who went: who died there, and who left by choice. Neither can come back, but the dead keep their share. */
    final Set<UUID> fallen = new LinkedHashSet<>(), gone = new LinkedHashSet<>();
    @Nullable UUID boss;
    /** What lies in each chest, and for whom. */
    final Map<BlockPos, UUID> chests = new LinkedHashMap<>();
    final Map<UUID, List<ItemStack>> shares = new LinkedHashMap<>();
    /** Whether it was read from the save and nobody has been there since. Not saved. */
    boolean resumed;
    /** Whether its chunks are held. Not saved, because the hold itself is not. */
    boolean held;

    Fight(int id, int slot, GlobalPos altar, ItemStack key) {
        this.id = id;
        this.slot = slot;
        this.altar = altar;
        this.key = key;
    }

    public State state() {
        return state;
    }

    /** The block in the middle of the floor. */
    public BlockPos centre() {
        return CrucibleArena.centre(slot);
    }

    @Nullable
    public UUID boss() {
        return boss;
    }

    public boolean isLive() {
        return state == State.FIGHTING || state == State.WON;
    }

    /** Whether this player belongs in the arena now. */
    public boolean has(UUID player) {
        return isLive() && party.contains(player) && !fallen.contains(player) && !gone.contains(player);
    }

    /** Whether this player gets something when the fight is won. */
    boolean earns(UUID player) {
        return party.contains(player) && !gone.contains(player);
    }

    // ---- Saving ----

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Id", id);
        tag.putInt("Slot", slot);
        tag.put("Altar", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, altar).getOrThrow());
        tag.put("Key", key.saveOptional(registries));
        tag.putString("State", state.name());
        tag.putInt("Open", open);
        tag.putInt("Step", step);
        tag.put("Asked", write(asked));
        tag.put("Going", write(going));
        tag.put("Party", write(party));
        tag.put("Fallen", write(fallen));
        tag.put("Gone", write(gone));
        if (boss != null) tag.putUUID("Boss", boss);
        ListTag list = new ListTag();
        chests.forEach((pos, owner) -> {
            CompoundTag chest = new CompoundTag();
            chest.put("At", NbtUtils.writeBlockPos(pos));
            chest.putUUID("Owner", owner);
            list.add(chest);
        });
        tag.put("Chests", list);
        tag.put("Shares", CrucibleData.writeItems(shares, registries));
        return tag;
    }

    @Nullable
    static Fight load(CompoundTag tag, HolderLookup.Provider registries) {
        GlobalPos altar = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get("Altar")).result().orElse(null);
        if (altar == null) return null;
        Fight fight = new Fight(tag.getInt("Id"), tag.getInt("Slot"), altar, ItemStack.parseOptional(registries, tag.getCompound("Key")));
        for (State s : State.values()) if (s.name().equals(tag.getString("State"))) fight.state = s;
        fight.open = tag.getInt("Open");
        fight.step = tag.getInt("Step");
        fight.resumed = true;
        read(tag, "Asked", fight.asked);
        read(tag, "Going", fight.going);
        read(tag, "Party", fight.party);
        read(tag, "Fallen", fight.fallen);
        read(tag, "Gone", fight.gone);
        fight.boss = tag.hasUUID("Boss") ? tag.getUUID("Boss") : null;
        for (Tag t : tag.getList("Chests", Tag.TAG_COMPOUND)) {
            CompoundTag chest = (CompoundTag) t;
            NbtUtils.readBlockPos(chest, "At").ifPresent(pos -> fight.chests.put(pos, chest.getUUID("Owner")));
        }
        CrucibleData.readItems(tag.getList("Shares", Tag.TAG_COMPOUND), fight.shares, registries);
        return fight;
    }

    private static ListTag write(Set<UUID> ids) {
        ListTag list = new ListTag();
        ids.forEach(id -> list.add(NbtUtils.createUUID(id)));
        return list;
    }

    private static void read(CompoundTag tag, String key, Set<UUID> ids) {
        for (Tag id : tag.getList(key, Tag.TAG_INT_ARRAY)) ids.add(NbtUtils.loadUUID(id));
    }

    static List<ItemStack> copy(List<ItemStack> stacks) {
        List<ItemStack> copy = new ArrayList<>();
        for (ItemStack stack : stacks) if (!stack.isEmpty()) copy.add(stack.copy());
        return copy;
    }
}
