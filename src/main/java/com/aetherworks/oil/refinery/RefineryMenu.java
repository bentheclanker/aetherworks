package com.aetherworks.oil.refinery;

import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.OilMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class RefineryMenu extends OilMenu<RefineryBlockEntity> {
    public static final int WIDTH = 200;
    /** Caustic soda, then coke and sulphur. */
    private static final int[][] SLOTS = {{45, 17}, {45, 39}, {45, 61}};

    public static RefineryMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        return new RefineryMenu(id, inventory, plantAt(inventory, buf, RefineryBlockEntity.class));
    }

    public RefineryMenu(int id, Inventory inventory, RefineryBlockEntity refinery) {
        super(OilContent.REFINERY_MENU.get(), id, inventory, refinery, WIDTH, SLOTS);
    }

    public int trays() { return number(RefineryBlockEntity.TRAYS); }
    public int fractionTrays() { return number(RefineryBlockEntity.FRACTION); }
    /** Fluid worked up now, in mB for each tick. */
    public float rate() { return number(RefineryBlockEntity.RATE) / 100f; }
    /** The product that has no room left, or -1. */
    public int blocked() { return number(RefineryBlockEntity.BLOCKED) - 1; }
}
