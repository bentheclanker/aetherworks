package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.block.ConnectorBlockEntity.Status;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.network.SideSettings.Control;
import com.aetherworks.registry.ModItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/** Settings of an Intake, Dispatcher or Annex. */
public class ConnectorMenu extends FilterMenu {
    /** The redstone switch. An Annex has none, and uses this number for its priority. */
    public static final int CONTROL = OWN;
    public static final int FILTER_Y = 18, UPGRADE_X = 152, UPGRADE_Y = 88, INVENTORY_Y = 122;

    public final ConnectorBlockEntity connector;
    private final DataSlot status;

    public ConnectorMenu(int id, Inventory inventory, ConnectorBlockEntity connector) {
        this(id, inventory, connector, connector.upgrades(), new DataSlot() {
            @Override public int get() { return connector.status().ordinal(); }
            @Override public void set(int value) {}
        });
    }

    private ConnectorMenu(int id, Inventory inventory, ConnectorBlockEntity connector, ItemStackHandler upgrades, DataSlot status) {
        super(ArchiveContent.CONNECTOR_MENU.get(), id, connector);
        this.connector = connector;
        this.status = status;
        if (connector.hasUpgrades()) addSlot(new SlotItemHandler(upgrades, 0, UPGRADE_X, UPGRADE_Y));
        addInventory(inventory, INVENTORY_Y);
        addDataSlot(status);
    }

    public static ConnectorMenu fromNetwork(int id, Inventory inventory, RegistryFriendlyByteBuf buf) {
        var pos = buf.readBlockPos();
        if (!(inventory.player.level().getBlockEntity(pos) instanceof ConnectorBlockEntity connector)) throw new IllegalStateException("Nothing of an archive at " + pos);
        return new ConnectorMenu(id, inventory, connector, new ItemStackHandler(1) {
            @Override public boolean isItemValid(int slot, ItemStack stack) { return stack.is(ModItems.SPEED_UPGRADE.get()); }
            @Override public int getSlotLimit(int slot) { return Upgrades.PER_SLOT; }
        }, DataSlot.standalone());
    }

    public Status status() {
        return Status.values()[Math.floorMod(status.get(), Status.values().length)];
    }

    @Override
    void sampleChanged(int slot) {
        connector.sampleChanged(slot);
    }

    @Override
    boolean hasButton(int id) {
        return id == CONTROL && connector.hasUpgrades() || connector.hasButton(id);
    }

    @Override
    void press(int id) {
        if (connector.hasUpgrades() && id == CONTROL) connector.control = Control.values()[(connector.control.ordinal() + 1) % Control.values().length];
        else connector.press(id);
    }
}
