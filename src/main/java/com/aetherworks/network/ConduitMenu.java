package com.aetherworks.network;

import com.aetherworks.network.PipeBlockEntity.Target;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidUtil;

import java.util.function.Consumer;

/** Settings of one side of one conduit. The screen can switch to other sides and to other conduits in the same block. */
public class ConduitMenu extends AbstractContainerMenu {
    /** Buttons. The first two are followed by one for each kind, and one for each side. */
    public static final int KIND = 0, SIDE = 5, MODE = 11, PRIORITY_UP = 12, PRIORITY_DOWN = 13, CHANNEL_UP = 14, CHANNEL_DOWN = 15,
            CONTROL = 16, SIGNAL_UP = 17, SIGNAL_DOWN = 18, DENY = 19, EXACT = 20;
    public static final int FILTER_Y = 84, INVENTORY_Y = 128;

    private final PipeBlockEntity opened;
    private PipeKind kind;
    private Direction side;

    static void open(Player player, Target target) {
        PipeBlockEntity bundle = target.conduit().bundle;
        PipeKind kind = target.conduit().kind;
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new ConduitMenu(id, inventory, bundle, kind, target.side()), Component.empty()),
                buf -> buf.writeBlockPos(bundle.getBlockPos()).writeEnum(kind).writeEnum(target.side()));
    }

    public static ConduitMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof PipeBlockEntity be)
            return new ConduitMenu(id, inventory, be, buf.readEnum(PipeKind.class), buf.readEnum(Direction.class));
        throw new IllegalStateException("No conduit at " + pos);
    }

    public ConduitMenu(int id, Inventory inventory, PipeBlockEntity bundle, PipeKind kind, Direction side) {
        super(ModContent.CONDUIT_MENU.get(), id);
        this.opened = bundle;
        this.kind = kind;
        this.side = side;
        for (int i = 0; i < SideSettings.FILTER_SLOTS; i++) addSlot(new FilterSlot(i, 8 + i * 18, FILTER_Y));
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, INVENTORY_Y + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, 8 + col * 18, INVENTORY_Y + 58));
    }

    /** The client replaces its block entity when the block changes into that of another conduit. */
    public PipeBlockEntity bundle() {
        return opened.isRemoved() && opened.getLevel().getBlockEntity(opened.getBlockPos()) instanceof PipeBlockEntity now ? now : opened;
    }

    /** The conduit on show. Another one takes its place if it is removed meanwhile. */
    public Conduit conduit() {
        PipeBlockEntity bundle = bundle();
        Conduit conduit = bundle.conduit(kind);
        return conduit != null ? conduit : bundle.first();
    }

    public Direction side() {
        return side;
    }

    public SideSettings settings() {
        return conduit().side(side);
    }

    /** Shows a sample. Nothing is ever really in it, so items can be neither lost nor copied. */
    private class FilterSlot extends Slot {
        FilterSlot(int index, int x, int y) {
            super(new SimpleContainer(SideSettings.FILTER_SLOTS), index, x, y);
        }

        @Override public ItemStack getItem() { return settings().filter[getContainerSlot()]; }
        // The client reads the conduit itself, which is kept up to date separately.
        @Override public void set(ItemStack stack) {}
        @Override public void setByPlayer(ItemStack stack, ItemStack old) {}
        @Override public ItemStack remove(int amount) { return ItemStack.EMPTY; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
        @Override public boolean isActive() { return conduit().kind.hasFilter(); }
        @Override public boolean isFake() { return true; }
    }

    private void setSample(int slot, ItemStack stack) {
        if (opened.getLevel().isClientSide || !conduit().kind.hasFilter()) return;
        if (conduit().kind == PipeKind.FLUID && !stack.isEmpty() && FluidUtil.getFluidContained(stack).isEmpty()) return;
        conduit().change(side, s -> s.filter[slot] = stack.copyWithCount(stack.isEmpty() ? 0 : 1));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot < 0 || slot >= SideSettings.FILTER_SLOTS) super.clicked(slot, button, type, player);
        else if (type == ClickType.PICKUP) setSample(slot, getCarried());
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof FilterSlot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof FilterSlot);
    }

    /** Shift-click adds a sample of an item to the filter. The item itself stays. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < SideSettings.FILTER_SLOTS) return ItemStack.EMPTY;
        ItemStack stack = slots.get(index).getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack[] filter = settings().filter;
        int free = -1;
        for (int i = filter.length - 1; i >= 0; i--) {
            if (filter[i].isEmpty()) free = i;
            else if (ItemStack.isSameItemSameComponents(filter[i], stack)) return ItemStack.EMPTY;
        }
        if (free >= 0) setSample(free, stack);
        return ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id >= KIND && id < KIND + PipeKind.values().length) {
            PipeKind chosen = PipeKind.values()[id - KIND];
            if (bundle().conduit(chosen) == null) return false;
            kind = chosen;
            return true;
        }
        if (id >= SIDE && id < SIDE + 6) {
            side = Direction.values()[id - SIDE];
            return true;
        }
        PipeKind shown = conduit().kind;
        Consumer<SideSettings> change = switch (id) {
            case MODE -> s -> s.mode = s.mode.next(shown);
            case PRIORITY_UP -> s -> s.priority = Math.min(SideSettings.MAX_PRIORITY, s.priority + 1);
            case PRIORITY_DOWN -> s -> s.priority = Math.max(0, s.priority - 1);
            case CHANNEL_UP -> s -> s.channel = turn(s.channel, 1);
            case CHANNEL_DOWN -> s -> s.channel = turn(s.channel, -1);
            case CONTROL -> s -> s.control = shown == PipeKind.REDSTONE ? Control.ALWAYS : Control.values()[(s.control.ordinal() + 1) % Control.values().length];
            case SIGNAL_UP -> s -> s.signal = turn(s.signal, 1);
            case SIGNAL_DOWN -> s -> s.signal = turn(s.signal, -1);
            case DENY -> s -> s.deny = !s.deny;
            case EXACT -> s -> s.exact = !s.exact;
            default -> null;
        };
        if (change == null) return false;
        // The client only follows what the server sends back.
        if (!opened.getLevel().isClientSide) conduit().change(side, change);
        return true;
    }

    private static int turn(int colour, int by) {
        return Math.floorMod(colour + by, SideSettings.COLOURS);
    }

    @Override
    public boolean stillValid(Player player) {
        return !bundle().isRemoved() && ContainerLevelAccess.create(opened.getLevel(), opened.getBlockPos())
                .evaluate((level, pos) -> player.canInteractWithBlock(pos, 4), true);
    }
}
