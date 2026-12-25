package com.aetherworks.client.belt;

import com.aetherworks.belt.LoaderMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** What a loader takes, how much of it and when. */
public class LoaderScreen extends GhostScreen<LoaderMenu> {
    public LoaderScreen(LoaderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, LoaderMenu.INVENTORY_Y);
    }

    @Override
    void buttons() {
        button(8, 38, 79, LoaderMenu.DENY, "deny", b -> b.setMessage(text(menu.loader.deny ? "deny" : "allow")));
        button(89, 38, 79, LoaderMenu.EXACT, "exact", b -> b.setMessage(text(menu.samples().exact ? "exact" : "same_item")));
        button(8, 54, 160, LoaderMenu.SIZE, "size", b -> b.setMessage(text("size", menu.loader.size)));
        button(8, 70, 160, LoaderMenu.CONTROL, "control", b -> b.setMessage(text("control." + menu.loader.control.name().toLowerCase(java.util.Locale.ROOT))));
    }
}
