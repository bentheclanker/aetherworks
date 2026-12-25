package com.aetherworks.belt;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sample slots above the player's inventory. The client reads settings from its own block entity, which the server keeps up to date. */
public abstract class GhostMenu extends AbstractContainerMenu {
    private final GhostHolder holder;

    GhostMenu(MenuType<?> type, int id, GhostHolder holder) {
        super(type, id);
        this.holder = holder;
    }

    /** Called first, so that a slot's number is that of its sample. */
    void addSample(int x, int y) {
        addSlot(new GhostSlot(slots.size(), x, y));
    }

    void addInventory(Inventory inventory, int y) {
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, y + 58));
    }

    public GhostSlots samples() {
        return holder.samples();
    }

    /** Shows a sample. Nothing is ever really in it, so items can be neither lost nor copied. */
    private class GhostSlot extends Slot {
        GhostSlot(int index, int x, int y) {
            super(new SimpleContainer(index + 1), index, x, y);
        }

        @Override public ItemStack getItem() { return samples().get(getContainerSlot()); }
        @Override public void set(ItemStack stack) {}
        @Override public void setByPlayer(ItemStack stack, ItemStack old) {}
        @Override public ItemStack remove(int amount) { return ItemStack.EMPTY; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
        @Override public boolean isFake() { return true; }
    }

    void setSample(int slot, ItemStack stack) {
        if (holder.getLevel().isClientSide || slot < 0 || slot >= samples().size()) return;
        samples().set(slot, stack, holder.getLevel().registryAccess());
        holder.settingsChanged();
    }

    /** From JEI, which can also show items that the player does not have. */
    static void handle(GhostSlotPayload payload, IPayloadContext context) {
        Player player = context.player();
        if (player.containerMenu instanceof GhostMenu menu && menu.containerId == payload.menu() && menu.stillValid(player)) menu.setSample(payload.slot(), payload.stack());
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot < 0 || slot >= samples().size()) super.clicked(slot, button, type, player);
        else if (type == ClickType.PICKUP) setSample(slot, getCarried());
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof GhostSlot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof GhostSlot);
    }

    /** Shift-click adds a sample of an item. The item itself stays. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < samples().size()) return ItemStack.EMPTY;
        ItemStack stack = slots.get(index).getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        int free = -1;
        for (int i = samples().size() - 1; i >= 0; i--) {
            if (samples().get(i).isEmpty()) free = i;
            else if (ItemStack.isSameItemSameComponents(samples().get(i), stack)) return ItemStack.EMPTY;
        }
        if (free >= 0) setSample(free, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!press(id)) return false;
        // The client only follows what the server sends back.
        if (!holder.getLevel().isClientSide) holder.settingsChanged();
        return true;
    }

    /** Changes a setting, on the server only. Returns false for a button that does not exist. */
    abstract boolean press(int id);

    boolean isServer() {
        return !holder.getLevel().isClientSide;
    }

    @Override
    public boolean stillValid(Player player) {
        return !holder.isRemoved() && player.canInteractWithBlock(holder.getBlockPos(), 4);
    }
}
