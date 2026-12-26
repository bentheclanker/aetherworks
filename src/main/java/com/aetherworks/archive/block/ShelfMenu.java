package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.Cell;
import com.aetherworks.archive.CellItem;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Crystals, samples and priority of a shelf. */
public class ShelfMenu extends FilterMenu {
    public static final int LOWER = OWN, HIGHER = OWN + 1;
    public static final int CRYSTALS_X = 17, CRYSTALS_Y = 18, FILTER_Y = 44, INVENTORY_Y = 114;

    public final ShelfBlockEntity shelf;
    private final ContainerData states;

    public ShelfMenu(int id, Inventory inventory, ShelfBlockEntity shelf) {
        this(id, inventory, shelf, shelf.crystals(), new ContainerData() {
            @Override public int get(int i) { return shelf.state(i).ordinal(); }
            @Override public void set(int i, int value) {}
            @Override public int getCount() { return ShelfBlockEntity.SLOTS; }
        });
    }

    private ShelfMenu(int id, Inventory inventory, ShelfBlockEntity shelf, ItemStackHandler crystals, ContainerData states) {
        super(ArchiveContent.SHELF_MENU.get(), id, shelf);
        this.shelf = shelf;
        this.states = states;
        for (int i = 0; i < ShelfBlockEntity.SLOTS; i++) addSlot(new SlotItemHandler(crystals, i, CRYSTALS_X + i * 18, CRYSTALS_Y));
        addInventory(inventory, INVENTORY_Y);
        addDataSlots(states);
    }

    public static ShelfMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (!(inventory.player.level().getBlockEntity(pos) instanceof ShelfBlockEntity shelf)) throw new IllegalStateException("No shelf at " + pos);
        // The client's own block entity has no crystals.
        return new ShelfMenu(id, inventory, shelf, new ItemStackHandler(ShelfBlockEntity.SLOTS) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.getItem() instanceof CellItem; }
            @Override public int getSlotLimit(int slot) { return 1; }
        }, new SimpleContainerData(ShelfBlockEntity.SLOTS));
    }

    public Cell.State state(int slot) {
        return Cell.State.values()[Math.floorMod(states.get(slot), Cell.State.values().length)];
    }

    @Override
    boolean hasButton(int id) {
        return id == LOWER || id == HIGHER;
    }

    @Override
    void press(int id) {
        shelf.setPriority(shelf.priority() + (id == HIGHER ? 1 : -1));
    }
}
