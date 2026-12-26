package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.Cell;
import com.aetherworks.archive.Store;
import com.aetherworks.archive.block.HeartBlockEntity.State;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** What a Heart is doing. It has no slots. */
public class HeartMenu extends AbstractContainerMenu {
    /** Numbers that are shown. Each is sent as four 16-bit values. */
    public enum Figure { STATE, ENERGY, COST, DEVICES, CRYSTALS, KINDS, ITEMS, ITEM_ROOM, FLUID, FLUID_ROOM, OTHER, OTHER_IS_FAR }

    private static final int SIZE = Figure.values().length * 4;
    /** Ticks between looks at every crystal. */
    private static final int REFRESH = 10;

    /** Null on clients. */
    @Nullable private final HeartBlockEntity heart;
    private final ContainerData data;

    /** Works the numbers out now and then, not for each of the values that are sent. */
    private static final class Figures implements ContainerData {
        private final HeartBlockEntity heart;
        private final long[] values = new long[Figure.values().length];
        private long next = Long.MIN_VALUE;

        Figures(HeartBlockEntity heart) {
            this.heart = heart;
        }

        private void set(Figure figure, long value) {
            values[figure.ordinal()] = value;
        }

        private void refresh() {
            long now = heart.getLevel().getGameTime();
            if (now < next) return;
            next = now + REFRESH;
            long crystals = 0, items = 0, itemRoom = 0, fluid = 0, fluidRoom = 0;
            for (Store store : heart.index().stores()) {
                if (!(store instanceof Cell cell)) continue;
                crystals++;
                if (cell.type.fluid) {
                    fluid += cell.used();
                    fluidRoom += cell.type.capacity;
                } else {
                    items += cell.used();
                    itemRoom += cell.type.capacity;
                }
            }
            HeartBlockEntity other = heart.other();
            set(Figure.STATE, heart.state().ordinal());
            set(Figure.ENERGY, heart.energy().getEnergyStored());
            set(Figure.COST, heart.cost());
            set(Figure.DEVICES, heart.deviceCount());
            set(Figure.CRYSTALS, crystals);
            set(Figure.KINDS, heart.index().kinds());
            set(Figure.ITEMS, items);
            set(Figure.ITEM_ROOM, itemRoom);
            set(Figure.FLUID, fluid);
            set(Figure.FLUID_ROOM, fluidRoom);
            set(Figure.OTHER, other == null ? 0 : other.getBlockPos().asLong());
            set(Figure.OTHER_IS_FAR, other != null && other.getLevel() != heart.getLevel() ? 1 : 0);
        }

        @Override
        public int get(int i) {
            if (i == 0) refresh();
            return (int) (values[i / 4] >>> 16 * (i % 4) & 0xFFFF);
        }

        @Override public void set(int i, int value) {}
        @Override public int getCount() { return SIZE; }
    }

    public static HeartMenu fromNetwork(int id, Inventory inventory, @Nullable FriendlyByteBuf buf) {
        return new HeartMenu(id, null, new SimpleContainerData(SIZE));
    }

    public HeartMenu(int id, HeartBlockEntity heart) {
        this(id, heart, new Figures(heart));
    }

    private HeartMenu(int id, @Nullable HeartBlockEntity heart, ContainerData data) {
        super(ArchiveContent.HEART_MENU.get(), id);
        this.heart = heart;
        this.data = data;
        addDataSlots(data);
    }

    public long get(Figure figure) {
        // Asking for the first is what brings the numbers up to date.
        data.get(0);
        long value = 0;
        for (int i = 0; i < 4; i++) value |= (data.get(figure.ordinal() * 4 + i) & 0xFFFFL) << 16 * i;
        return value;
    }

    public State state() {
        return State.values()[Math.floorMod(get(Figure.STATE), State.values().length)];
    }

    public BlockPos other() {
        return BlockPos.of(get(Figure.OTHER));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return heart == null || !heart.isRemoved() && stillValid(ContainerLevelAccess.create(heart.getLevel(), heart.getBlockPos()), player, ArchiveContent.HEART.get());
    }
}
