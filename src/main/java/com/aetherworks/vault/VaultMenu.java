package com.aetherworks.vault;

import com.aetherworks.vault.VaultBlockEntity.Status;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

/** Numbers of a giant tank or battery. It has no slots. A controller that follows another shows the other's. */
public class VaultMenu extends AbstractContainerMenu {
    // Menu data is sent as 16-bit values, so each long takes four.
    private static final int STATUS = 0, FLUID = 1, WIDTH = 2, HEIGHT = 3, DEPTH = 4, PORTS = 5, STORED = 6, CAPACITY = 10, IN = 14, OUT = 18, SIZE = 22;

    /** The one that was opened. Null on clients, which may not have it loaded. */
    @Nullable private final VaultBlockEntity opened;
    public final boolean battery;
    private final ContainerData data;

    public static VaultMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        return new VaultMenu(id, null, buf.readBoolean(), new SimpleContainerData(SIZE));
    }

    public VaultMenu(int id, VaultBlockEntity opened) {
        this(id, opened, opened instanceof BatteryVaultBlockEntity, new ContainerData() {
            @Override
            public int get(int i) {
                VaultBlockEntity vault = opened.leader();
                var box = vault.box();
                return switch (i) {
                    case STATUS -> vault.status().ordinal();
                    case FLUID -> vault instanceof TankVaultBlockEntity tank && !tank.fluid().isEmpty() ? BuiltInRegistries.FLUID.getId(tank.fluid().getFluid()) : 0;
                    case WIDTH -> box == null ? 0 : box.getXSpan();
                    case HEIGHT -> box == null ? 0 : box.getYSpan();
                    case DEPTH -> box == null ? 0 : box.getZSpan();
                    case PORTS -> vault.ports();
                    default -> {
                        long value = i < CAPACITY ? vault.stored() : i < IN ? vault.capacity() : i < OUT ? vault.lastIn() : vault.lastOut();
                        yield (int) (value >>> 16 * ((i - STORED) % 4) & 0xFFFF);
                    }
                };
            }

            @Override public void set(int i, int value) {}
            @Override public int getCount() { return SIZE; }
        });
    }

    private VaultMenu(int id, @Nullable VaultBlockEntity opened, boolean battery, ContainerData data) {
        super(VaultContent.MENU.get(), id);
        this.opened = opened;
        this.battery = battery;
        this.data = data;
        addDataSlots(data);
    }

    private long number(int from) {
        long value = 0;
        for (int i = 3; i >= 0; i--) value = value << 16 | data.get(from + i) & 0xFFFF;
        return value;
    }

    public Status status() {
        return Status.values()[Math.floorMod(data.get(STATUS), Status.values().length)];
    }

    public long stored() { return number(STORED); }
    /** 0 while the walls are open. */
    public long capacity() { return number(CAPACITY); }
    /** Through all ports, in the last second. */
    public long in() { return number(IN); }
    public long out() { return number(OUT); }
    public int width() { return data.get(WIDTH); }
    public int height() { return data.get(HEIGHT); }
    public int depth() { return data.get(DEPTH); }
    public int ports() { return data.get(PORTS) & 0xFFFF; }

    public FluidStack fluid() {
        return battery || stored() <= 0 ? FluidStack.EMPTY : new FluidStack(BuiltInRegistries.FLUID.byId(data.get(FLUID) & 0xFFFF), (int) stored());
    }

    /** The only button throws a tank's fluid away. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != 0 || opened == null || !(opened.leader() instanceof TankVaultBlockEntity tank)) return false;
        tank.empty();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return opened == null || !opened.isRemoved() && stillValid(ContainerLevelAccess.create(opened.getLevel(), opened.getBlockPos()), player, opened.getBlockState().getBlock());
    }
}
