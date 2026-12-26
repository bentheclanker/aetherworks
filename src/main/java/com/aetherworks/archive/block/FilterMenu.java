package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.KeyFilter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

/**
 * Settings of a device with nine samples. The samples are not slots: they are buttons that the screen draws, so nothing real
 * is ever in them. The client reads them from its own block entity, which the server keeps up to date.
 */
public abstract class FilterMenu extends AbstractContainerMenu {
    /** What the settings belong to. */
    public interface Owner {
        KeyFilter filter();
        /** Saves the settings and sends them to clients. */
        void settingsChanged();
        Level getLevel();
        BlockPos getBlockPos();
        boolean isRemoved();
    }

    /** Buttons. The first ones are the samples: with the left mouse button, then with the right one. */
    public static final int ITEM = 0, FLUID = KeyFilter.SIZE, DENY = 2 * KeyFilter.SIZE, EXACT = DENY + 1, OWN = EXACT + 1;

    private final Owner owner;
    /** Real slots of the device, which come first. */
    private int deviceSlots;

    FilterMenu(MenuType<?> type, int id, Owner owner) {
        super(type, id);
        this.owner = owner;
    }

    /** Call after the slots of the device were added. */
    void addInventory(Inventory inventory, int y) {
        deviceSlots = slots.size();
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, y + 58));
    }

    public KeyFilter filter() {
        return owner.filter();
    }

    public BlockPos pos() {
        return owner.getBlockPos();
    }

    /** Called on the server after a sample was set or cleared. */
    void sampleChanged(int slot) {}

    void setSample(int slot, @Nullable ArchiveKey key) {
        if (slot < 0 || slot >= KeyFilter.SIZE) return;
        filter().set(slot, key, owner.getLevel().registryAccess());
        sampleChanged(slot);
        owner.settingsChanged();
    }

    /** From JEI, which can also show things that the player does not have. */
    public static void handle(FilterPayload payload, IPayloadContext context) {
        Player player = context.player();
        if (player.containerMenu instanceof FilterMenu menu && menu.containerId == payload.menu() && menu.stillValid(player)) menu.setSample(payload.slot(), payload.key());
    }

    /** The fluid in a held bucket or tank, or null. */
    @Nullable
    private static ArchiveKey fluidIn(ItemStack stack) {
        return stack.isEmpty() ? null : ArchiveKey.of(FluidUtil.getFluidContained(stack.copyWithCount(1)).orElse(FluidStack.EMPTY));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= OWN && !hasButton(id)) return false;
        // The client only follows what the server sends back.
        if (owner.getLevel().isClientSide) return true;
        if (id < DENY) {
            ArchiveKey fluid = id >= FLUID ? fluidIn(getCarried()) : null;
            setSample(id % KeyFilter.SIZE, fluid != null ? fluid : ArchiveKey.of(getCarried()));
            return true;
        }
        if (id == DENY) filter().deny = !filter().deny;
        else if (id == EXACT) filter().exact = !filter().exact;
        else press(id);
        owner.settingsChanged();
        return true;
    }

    /** Whether there is a button of its own with that number. */
    abstract boolean hasButton(int id);

    /** On the server only. */
    abstract void press(int id);

    /** Shift-click moves an item into a slot that takes it. For any other it adds a sample, and the item stays. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (index < deviceSlots ? moveItemStackTo(stack, deviceSlots, slots.size(), true) : moveItemStackTo(stack, 0, deviceSlots, false)) {
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            slot.onTake(player, stack);
            return before;
        }
        if (index >= deviceSlots && !owner.getLevel().isClientSide && !fitsDevice(stack)) addSample(ArchiveKey.of(stack));
        return ItemStack.EMPTY;
    }

    private boolean fitsDevice(ItemStack stack) {
        for (int i = 0; i < deviceSlots; i++) if (slots.get(i).mayPlace(stack)) return true;
        return false;
    }

    private void addSample(ArchiveKey key) {
        int free = -1;
        for (int i = KeyFilter.SIZE - 1; i >= 0; i--) {
            if (filter().get(i) == null) free = i;
            else if (key.equals(filter().get(i))) return;
        }
        if (free >= 0) setSample(free, key);
    }

    @Override
    public boolean stillValid(Player player) {
        return !owner.isRemoved() && player.canInteractWithBlock(owner.getBlockPos(), 4);
    }
}
