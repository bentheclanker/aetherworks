package com.aetherworks.everwell;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Numbers of an Everwell and its slider. It has no slots. */
public class EverwellMenu extends AbstractContainerMenu {
    // Menu data is sent as 16-bit values, so large numbers are split in two.
    private static final int OUTPUT = 0, FLUID = 1, FULL = 2, GIVEN = 4, SIZE = 6;

    /** Null on clients. */
    @Nullable private final EverwellBlockEntity well;
    private final ContainerData data;

    public static EverwellMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        return new EverwellMenu(id, null, new SimpleContainerData(SIZE));
    }

    public EverwellMenu(int id, EverwellBlockEntity well) {
        this(id, well, new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case OUTPUT -> well.output();
                    case FLUID -> well.fluidAmount();
                    case FULL -> EverwellBlockEntity.fullRate() & 0xFFFF;
                    case FULL + 1 -> EverwellBlockEntity.fullRate() >>> 16;
                    case GIVEN -> well.given() & 0xFFFF;
                    default -> well.given() >>> 16;
                };
            }

            @Override public void set(int i, int value) {}
            @Override public int getCount() { return SIZE; }
        });
    }

    private EverwellMenu(int id, @Nullable EverwellBlockEntity well, ContainerData data) {
        super(EverwellContent.MENU.get(), id);
        this.well = well;
        this.data = data;
        addDataSlots(data);
    }

    private int large(int index) {
        return data.get(index) & 0xFFFF | (data.get(index + 1) & 0xFFFF) << 16;
    }

    /** What the slider is set to, in percent. */
    public int output() { return data.get(OUTPUT); }
    /** In mB. */
    public int fluid() { return data.get(FLUID) & 0xFFFF; }
    /** Aether in a tick on each side with the slider at 100. */
    public int full() { return large(FULL); }
    /** Aether in a tick on all sides together, in the last second. */
    public int given() { return large(GIVEN); }

    /** The number of the button is the percentage. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (well == null || id < 0 || id > 100) return false;
        well.setOutput(id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return well == null || !well.isRemoved() && stillValid(ContainerLevelAccess.create(well.getLevel(), well.getBlockPos()), player, EverwellContent.EVERWELL.get());
    }
}
