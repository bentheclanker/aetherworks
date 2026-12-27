package com.aetherworks.registry;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineKitItem;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.node.Essence;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;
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
    /** Each raises a machine by one level. */
    public static final List<DeferredItem<MachineKitItem>> MACHINE_KITS = List.of(kit("reinforced", 1), kit("aetheric", 2), kit("umbral", 3));
    private static final Map<Upgrades.Kind, List<DeferredItem<Item>>> BETTER_UPGRADES = new EnumMap<>(Upgrades.Kind.class);
    private static final Map<Essence, DeferredItem<Item>> SHARDS = new EnumMap<>(Essence.class);

    static {
        for (Upgrades.Kind kind : Upgrades.Kind.values())
            BETTER_UPGRADES.put(kind, List.of(ITEMS.registerSimpleItem(kind.id + "_2"), ITEMS.registerSimpleItem(kind.id + "_3")));
        for (Essence e : Essence.values()) SHARDS.put(e, ITEMS.registerSimpleItem(e.id + "_shard"));
    }

    private static DeferredItem<MachineKitItem> kit(String id, int level) {
        return ITEMS.registerItem(id + "_machine_kit", p -> new MachineKitItem(level, p), new Item.Properties());
    }

    /** The better versions of an upgrade are steps 1 and 2. */
    public static Item betterUpgrade(Upgrades.Kind kind, int step) {
        return BETTER_UPGRADES.get(kind).get(step - 1).get();
    }

    public static Item essenceShard(Essence essence) {
        return SHARDS.get(essence).get();
    }

    static void init() {}

    private ModItems() {}
}
