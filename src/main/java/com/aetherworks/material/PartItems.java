package com.aetherworks.material;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.ArrayList;
import java.util.List;

/** Crafting parts that many recipes share, so that a new machine needs no new forms, and the plain items that are no material. */
public final class PartItems {
    /** Holds all of {@link #parts()}. */
    public static final TagKey<Item> PART_TAG = TagKey.create(Registries.ITEM, Aetherworks.id("parts"));
    /** Everything that goes in an upgrade slot. */
    public static final TagKey<Item> UPGRADE_TAG = TagKey.create(Registries.ITEM, Aetherworks.id("upgrades"));

    private static final List<DeferredItem<Item>> PARTS = new ArrayList<>();

    public static final DeferredItem<Item> RUBBER_GASKET = part("rubber_gasket");
    public static final DeferredItem<Item> MEMBRANE = part("membrane");
    public static final DeferredItem<Item> AETHER_MOTOR = part("aether_motor");
    public static final DeferredItem<Item> HEATING_COIL = part("heating_coil");
    public static final DeferredItem<Item> CIRCUIT_BOARD = part("circuit_board");
    public static final DeferredItem<Item> ETCHED_CIRCUIT = part("etched_circuit");
    public static final DeferredItem<Item> RESONANT_CIRCUIT = part("resonant_circuit");
    public static final DeferredItem<Item> STORAGE_CELL = part("storage_cell");
    public static final DeferredItem<Item> DRILL_HEAD = part("drill_head");
    /** Speeds up a reaction without being used up. */
    public static final DeferredItem<Item> CATALYST_BED = part("catalyst_bed");
    // ---- 0.3 ----
    public static final DeferredItem<Item> SEALED_BOARD = part("sealed_board");
    public static final DeferredItem<Item> LOGIC_CORE = part("logic_core");
    public static final DeferredItem<Item> DATA_MATRIX = part("data_matrix");
    public static final DeferredItem<Item> DISPLAY_PANEL = part("display_panel");
    public static final DeferredItem<Item> STRONG_MAGNET = part("strong_magnet");
    public static final DeferredItem<Item> FOCUS_LENS = part("focus_lens");
    // ---- 1.0 ----
    public static final DeferredItem<Item> SUPERCONDUCTING_COIL = part("superconducting_coil");
    /** Fuel of the Aether Reactor. */
    public static final DeferredItem<Item> FUEL_CELL = part("fuel_cell");
    public static final DeferredItem<Item> CONTROL_ROD = part("control_rod");
    public static final DeferredItem<Item> FLIGHT_CORE = part("flight_core");
    public static final DeferredItem<Item> ASCENDANT_CORE = part("ascendant_core");

    /** Fuel. Its burning times are in data/neoforge/data_maps/item/furnace_fuels.json. */
    public static final DeferredItem<Item> COKE = ModItems.ITEMS.registerSimpleItem("coke");
    public static final DeferredBlock<Block> COKE_BLOCK = ModBlocks.withItem("coke_block", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    /** Makes a machine corrupt the land less. */
    public static final DeferredItem<Item> WARD_UPGRADE = ModItems.ITEMS.registerSimpleItem("ward_upgrade");
    /** Makes a machine much faster. One fits each machine, so they do not stack either. */
    public static final DeferredItem<Item> CHRONAL_UPGRADE = ModItems.ITEMS.registerSimpleItem("chronal_upgrade", new Item.Properties().stacksTo(1));
    /** Dropped by the Unfinished; makes the ascendant gear. */
    public static final DeferredItem<Item> UNFINISHED_PLATE = ModItems.ITEMS.registerSimpleItem("unfinished_plate", new Item.Properties().fireResistant());
    /** Dropped by the Unfinished; makes axiomite. */
    public static final DeferredItem<Item> GODSPARK = ModItems.ITEMS.registerSimpleItem("godspark", new Item.Properties().fireResistant());

    private static DeferredItem<Item> part(String id) {
        DeferredItem<Item> item = ModItems.ITEMS.registerSimpleItem(id);
        PARTS.add(item);
        return item;
    }

    /** The crafting parts, without fuel and upgrades. */
    public static List<DeferredItem<Item>> parts() {
        return List.copyOf(PARTS);
    }

    public static void init() {}

    private PartItems() {}
}
