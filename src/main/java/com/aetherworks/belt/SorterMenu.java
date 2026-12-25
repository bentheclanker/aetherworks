package com.aetherworks.belt;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Which items leave a sorter where. One row of samples for each exit. */
public class SorterMenu extends GhostMenu {
    /** One button for each exit, then the one for exact samples. */
    public static final int REST = 0, EXACT = DeviceBlockEntity.EXITS;
    public static final int ROW_X = 44, ROW_Y = 18, ROW_STEP = 20, INVENTORY_Y = 114;

    public final DeviceBlockEntity sorter;

    public SorterMenu(int id, Inventory inventory, DeviceBlockEntity sorter) {
        super(BeltContent.SORTER_MENU.get(), id, sorter);
        this.sorter = sorter;
        for (int exit = 0; exit < DeviceBlockEntity.EXITS; exit++)
            for (int i = 0; i < DeviceBlockEntity.SAMPLES; i++) addSample(ROW_X + i * 18, ROW_Y + exit * ROW_STEP);
        addInventory(inventory, INVENTORY_Y);
    }

    static SorterMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof DeviceBlockEntity sorter) return new SorterMenu(id, inventory, sorter);
        throw new IllegalStateException("No sorter at " + pos);
    }

    @Override
    boolean press(int id) {
        if (id < REST || id > EXACT) return false;
        if (!isServer()) return true;
        if (id == EXACT) samples().exact = !samples().exact;
        else sorter.rest[id] = !sorter.rest[id];
        return true;
    }
}
