package com.aetherworks.belt;

import com.aetherworks.network.SideSettings.Control;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;

/** Settings of a loader. */
public class LoaderMenu extends GhostMenu {
    public static final int DENY = 0, EXACT = 1, SIZE = 2, CONTROL = 3;
    public static final int FILTER_Y = 18, INVENTORY_Y = 100;

    public final LoaderBlockEntity loader;

    public LoaderMenu(int id, Inventory inventory, LoaderBlockEntity loader) {
        super(BeltContent.LOADER_MENU.get(), id, loader);
        this.loader = loader;
        for (int i = 0; i < LoaderBlockEntity.SAMPLES; i++) addSample(8 + i * 18, FILTER_Y);
        addInventory(inventory, INVENTORY_Y);
    }

    static LoaderMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (inventory.player.level().getBlockEntity(pos) instanceof LoaderBlockEntity loader) return new LoaderMenu(id, inventory, loader);
        throw new IllegalStateException("No loader at " + pos);
    }

    @Override
    boolean press(int id) {
        if (id < DENY || id > CONTROL) return false;
        if (isServer()) switch (id) {
            case DENY -> loader.deny = !loader.deny;
            case EXACT -> samples().exact = !samples().exact;
            case SIZE -> loader.size = loader.size >= Pile.MAX ? 1 : loader.size == 1 ? 4 : loader.size * 2;
            case CONTROL -> loader.control = Control.values()[(loader.control.ordinal() + 1) % Control.values().length];
        }
        return true;
    }
}
