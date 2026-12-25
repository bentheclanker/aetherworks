package com.aetherworks.registry;

import com.aetherworks.Aetherworks;
import com.aetherworks.node.Essence;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;

/** Shared item register, plus general crafting parts. Other features register their own items into ITEMS. */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Aetherworks.MODID);

    public static final DeferredItem<Item> WRENCH = ITEMS.registerSimpleItem("aether_wrench", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> PIPE_FILTER = ITEMS.registerSimpleItem("pipe_filter");
    /** Makes conduits look like another block. */
    public static final DeferredItem<Item> FACADE = ITEMS.registerSimpleItem("conduit_facade");
    public static final DeferredItem<Item> SPEED_UPGRADE = ITEMS.registerSimpleItem("speed_upgrade");
    public static final DeferredItem<Item> EFFICIENCY_UPGRADE = ITEMS.registerSimpleItem("efficiency_upgrade");
    public static final DeferredItem<Item> CONDUIT_UPGRADE = ITEMS.registerSimpleItem("conduit_upgrade");
    /** Keeps a Node Tap from ever degrading its node. */
    public static final DeferredItem<Item> PRESERVATION_UPGRADE = ITEMS.registerSimpleItem("preservation_upgrade");
    /** Lets a machine power itself from a node, as a Node Tap does. */
    public static final DeferredItem<Item> SIPHON_UPGRADE = ITEMS.registerSimpleItem("siphon_upgrade");
    public static final DeferredItem<Item> PLATE_DIE = ITEMS.registerSimpleItem("plate_die", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> GEAR_DIE = ITEMS.registerSimpleItem("gear_die", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> ROD_DIE = ITEMS.registerSimpleItem("rod_die", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> WIRE_DIE = ITEMS.registerSimpleItem("wire_die", new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> AETHER_CORE = ITEMS.registerSimpleItem("aether_core");
    /** Dropped by the Hollow Engineer; makes the Node Catalyst. */
    public static final DeferredItem<Item> HOLLOW_CORE = ITEMS.registerSimpleItem("hollow_core", new Item.Properties().fireResistant());
    private static final Map<Essence, DeferredItem<Item>> SHARDS = new EnumMap<>(Essence.class);

    static {
        for (Essence e : Essence.values()) SHARDS.put(e, ITEMS.registerSimpleItem(e.id + "_shard"));
    }

    public static Item essenceShard(Essence essence) {
        return SHARDS.get(essence).get();
    }

    static void init() {}

    private ModItems() {}
}
