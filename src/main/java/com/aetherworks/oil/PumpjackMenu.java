package com.aetherworks.oil;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

public class PumpjackMenu extends OilMenu<PumpjackBlockEntity> {
    public static final int WIDTH = 176;
    private static final int[][] SLOTS = {{45, 61}};

    public static PumpjackMenu fromNetwork(int id, Inventory inventory, FriendlyByteBuf buf) {
        return new PumpjackMenu(id, inventory, plantAt(inventory, buf, PumpjackBlockEntity.class));
    }

    public PumpjackMenu(int id, Inventory inventory, PumpjackBlockEntity pumpjack) {
        super(OilContent.PUMPJACK_MENU.get(), id, inventory, pumpjack, WIDTH, SLOTS);
    }

    public int depth() { return number(PumpjackBlockEntity.DEPTH); }
    /** 0 if there is no oil here. */
    public int target() { return number(PumpjackBlockEntity.TARGET); }
    public float pressure() { return number(PumpjackBlockEntity.PRESSURE) / 1000f; }
    /** In buckets. */
    public int left() { return number(PumpjackBlockEntity.LEFT_LOW) | number(PumpjackBlockEntity.LEFT_HIGH) << 16; }
    public int reserve() { return number(PumpjackBlockEntity.RESERVE_LOW) | number(PumpjackBlockEntity.RESERVE_HIGH) << 16; }
    /** Liquid coming up now, in mB for each tick. */
    public float rate() { return number(PumpjackBlockEntity.RATE) / 100f; }
    public int wells() { return number(PumpjackBlockEntity.WELLS); }
}
