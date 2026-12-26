package com.aetherworks.archive.menu;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** The crafting grid of a desk. It belongs to the block, so several players may look at it at once. */
public final class DeskGrid implements CraftingContainer {
    static final int SIDE = 3, SIZE = SIDE * SIDE;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private final Runnable changed;
    private int changes;

    DeskGrid(Runnable changed) {
        this.changed = changed;
    }

    /** Another number after each change, so that every open window notices it. */
    int changes() {
        return changes;
    }

    @Override public int getWidth() { return SIDE; }
    @Override public int getHeight() { return SIDE; }
    @Override public List<ItemStack> getItems() { return List.copyOf(items); }
    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty()) setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack taken = ContainerHelper.takeItem(items, slot);
        if (!taken.isEmpty()) setChanged();
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        setChanged();
    }

    @Override
    public void setChanged() {
        changes++;
        changed.run();
    }

    /** The window asks its desk instead. */
    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public void fillStackedContents(StackedContents contents) {
        items.forEach(contents::accountSimpleStack);
    }

    CompoundTag save(HolderLookup.Provider registries) {
        return ContainerHelper.saveAllItems(new CompoundTag(), items, registries);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        changes++;
    }
}
