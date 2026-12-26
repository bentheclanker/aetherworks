package com.aetherworks.archive.craft;

import com.aetherworks.machine.Upgrades;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Blueprints and settings of a Foreman or an Assembler. */
public class MakerMenu extends AbstractContainerMenu {
    /** Buttons. */
    public static final int LOWER = 0, HIGHER = 1, CONTROL = 2, OWN = 3;
    public static final int BLUEPRINTS_Y = 20, UPGRADE_X = 152, UPGRADE_Y = 62, INVENTORY_Y = 114;
    /** Numbers that are sent. COUNT is the machines of a Foreman, or the ticks for one craft of an Assembler. */
    private static final int PRIORITY = 0, SETS = 1, MODE = 2, BROKEN = 3, COUNT = 4, ONLINE = 5, NUMBERS = 6;
    /** Ticks between looks at the machines. */
    private static final int REFRESH = 10;

    public final boolean foreman;
    /** Null on clients. */
    @Nullable private final MakerBlockEntity maker;
    private final ContainerData data;
    /** Slots that are not the player's. */
    private final int own;

    private static final class Numbers implements ContainerData {
        private final MakerBlockEntity maker;
        private int broken, count;
        private long next = Long.MIN_VALUE;

        Numbers(MakerBlockEntity maker) {
            this.maker = maker;
        }

        @Override
        public int get(int i) {
            long now = maker.getLevel().getGameTime();
            if (now >= next) {
                next = now + REFRESH;
                broken = maker.broken();
                count = maker instanceof ForemanBlockEntity foreman ? foreman.machines() : maker instanceof AssemblerBlockEntity assembler ? assembler.time() : 0;
            }
            return switch (i) {
                case PRIORITY -> maker.priority();
                case SETS -> maker instanceof ForemanBlockEntity foreman ? foreman.sets() : 0;
                case MODE -> maker.control().ordinal();
                case BROKEN -> broken;
                case COUNT -> Math.min(Short.MAX_VALUE, count);
                default -> maker.archive() != null ? 1 : 0;
            };
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return NUMBERS; }
    }

    public MakerMenu(int id, Inventory inventory, MakerBlockEntity maker) {
        this(id, inventory, maker, maker instanceof ForemanBlockEntity, maker.items(), maker.upgrades(), new Numbers(maker));
    }

    public static MakerMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        boolean foreman = buffer.readBoolean();
        return new MakerMenu(id, inventory, null, foreman, new ItemStackHandler(MakerBlockEntity.SLOTS) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return foreman ? Blueprints.data(stack) instanceof BlueprintData.Processing : Blueprints.data(stack) instanceof BlueprintData.Crafting; }
            @Override public int getSlotLimit(int slot) { return 1; }
        }, new ItemStackHandler(1) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(ModItems.SPEED_UPGRADE.get()); }
            @Override public int getSlotLimit(int slot) { return Upgrades.PER_SLOT; }
        }, new SimpleContainerData(NUMBERS));
    }

    private MakerMenu(int id, Inventory inventory, @Nullable MakerBlockEntity maker, boolean foreman, ItemStackHandler blueprints, ItemStackHandler upgrades, ContainerData data) {
        super(CraftContent.MAKER_MENU.get(), id);
        this.maker = maker;
        this.foreman = foreman;
        this.data = data;
        for (int i = 0; i < MakerBlockEntity.SLOTS; i++) addSlot(new SlotItemHandler(blueprints, i, 8 + i * 18, BLUEPRINTS_Y));
        if (!foreman) addSlot(new SlotItemHandler(upgrades, 0, UPGRADE_X, UPGRADE_Y));
        own = slots.size();
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
        addDataSlots(data);
    }

    public int priority() {
        return data.get(PRIORITY);
    }

    public int sets() {
        return data.get(SETS);
    }

    public Control control() {
        return Control.values()[Math.floorMod(data.get(MODE), Control.values().length)];
    }

    /** Whether the recipe of the blueprint in that slot is gone. */
    public boolean isBroken(int slot) {
        return (data.get(BROKEN) & 1 << slot) != 0;
    }

    /** Machines that a Foreman reaches, or ticks that an Assembler needs. */
    public int count() {
        return data.get(COUNT);
    }

    public boolean isOnline() {
        return data.get(ONLINE) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= OWN + (foreman ? 2 : 0)) return false;
        // The client only follows what the server sends back.
        if (maker == null) return true;
        switch (id) {
            case LOWER -> maker.setPriority(maker.priority() - 1);
            case HIGHER -> maker.setPriority(maker.priority() + 1);
            case CONTROL -> maker.nextControl();
            default -> maker.press(id);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before = stack.copy();
        if (!(index < own ? moveItemStackTo(stack, own, slots.size(), true) : moveItemStackTo(stack, 0, own, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        return maker == null || !maker.isRemoved() && player.canInteractWithBlock(maker.getBlockPos(), 4);
    }
}
