package com.aetherworks.material;

import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.aetherworks.material.Form.*;

/**
 * Every metal in the mod. Adding an entry here registers its items, blocks, fluids, tags, models, names,
 * loot and processing recipes. Alloy recipes, ore veins and machine recipes that use it are added separately.
 */
public enum AetherMaterial {
    COPPER("Copper", 0xE07A4C, 1, BlockTags.NEEDS_STONE_TOOL, 700, vanilla(COPPER_ITEMS()), CRUSHED, NUGGET, DUST, PLATE, GEAR, WIRE),
    IRON("Iron", 0xD8D8D8, 1, BlockTags.NEEDS_STONE_TOOL, 1000, vanilla(IRON_ITEMS()), CRUSHED, DUST, PLATE, GEAR, ROD),
    GOLD("Gold", 0xFFD83D, 1, BlockTags.NEEDS_IRON_TOOL, 800, vanilla(GOLD_ITEMS()), CRUSHED, DUST, PLATE, WIRE),
    TIN("Tin", 0xBFD3DC, 1, BlockTags.NEEDS_STONE_TOOL, 400, ore(), PLATE),
    LEAD("Lead", 0x5F6484, 1, BlockTags.NEEDS_STONE_TOOL, 450, ore(), PLATE),
    ZINC("Zinc", 0xA9BBA4, 1, BlockTags.NEEDS_STONE_TOOL, 500, ore()),
    SILVER("Silver", 0xDCE9F5, 1, BlockTags.NEEDS_IRON_TOOL, 800, ore(), WIRE),
    NICKEL("Nickel", 0xCFC79A, 1, BlockTags.NEEDS_IRON_TOOL, 1050, ore()),
    AETHERIUM("Aetherium", 0x4FE3D0, 2, BlockTags.NEEDS_IRON_TOOL, 1200, ore(), PLATE, WIRE),
    BRONZE("Bronze", 0xC98A3B, 1, BlockTags.NEEDS_STONE_TOOL, 750, alloy(), PLATE, GEAR),
    BRASS("Brass", 0xE3B94F, 1, BlockTags.NEEDS_STONE_TOOL, 750, alloy(), PLATE, GEAR),
    INVAR("Invar", 0x9FA88F, 1, BlockTags.NEEDS_IRON_TOOL, 1050, alloy(), PLATE, GEAR),
    ELECTRUM("Electrum", 0xF2E28A, 1, BlockTags.NEEDS_IRON_TOOL, 850, alloy(), PLATE, WIRE),
    STEEL("Steel", 0x77808C, 2, BlockTags.NEEDS_IRON_TOOL, 1250, alloy(), PLATE, GEAR, ROD),
    VOIDSTEEL("Voidsteel", 0x5B3A8C, 3, BlockTags.NEEDS_DIAMOND_TOOL, 1290, alloy(), PLATE, ROD);

    public final String id;
    public final String displayName;
    public final int color;
    public final int tier;
    public final TagKey<Block> miningTag;
    public final int meltingPoint;
    /** Forms this mod registers. */
    public final Set<Form> forms;
    /** Forms that already exist in vanilla. */
    public final Map<Form, Item> vanillaForms;

    AetherMaterial(String displayName, int color, int tier, TagKey<Block> miningTag, int meltingPoint, Base base, Form... extra) {
        this.id = name().toLowerCase(java.util.Locale.ROOT);
        this.displayName = displayName;
        this.color = color;
        this.tier = tier;
        this.miningTag = miningTag;
        this.meltingPoint = meltingPoint;
        this.vanillaForms = base.vanilla;
        this.forms = EnumSet.noneOf(Form.class);
        this.forms.addAll(base.forms);
        this.forms.addAll(List.of(extra));
    }

    public boolean has(Form form) {
        return forms.contains(form) || vanillaForms.containsKey(form);
    }

    /** Metals found as ore, which can go through the slurry chain. */
    public boolean isOre() {
        return has(CRUSHED);
    }

    /** Modular Arms already provides molten copper, iron and gold. */
    public boolean hasOwnMoltenFluid() {
        return vanillaForms.isEmpty();
    }

    public static Stream<AetherMaterial> ores() {
        return Stream.of(values()).filter(AetherMaterial::isOre);
    }

    private record Base(Set<Form> forms, Map<Form, Item> vanilla) {}

    private static Base ore() {
        return new Base(EnumSet.of(ORE, DEEPSLATE_ORE, BLOCK, RAW, CRUSHED, INGOT, NUGGET, DUST), Map.of());
    }

    private static Base alloy() {
        return new Base(EnumSet.of(BLOCK, INGOT, NUGGET, DUST), Map.of());
    }

    private static Base vanilla(Map<Form, Item> items) {
        return new Base(EnumSet.noneOf(Form.class), items);
    }

    private static Map<Form, Item> COPPER_ITEMS() {
        return new EnumMap<>(Map.of(ORE, Items.COPPER_ORE, DEEPSLATE_ORE, Items.DEEPSLATE_COPPER_ORE, BLOCK, Items.COPPER_BLOCK,
                RAW, Items.RAW_COPPER, INGOT, Items.COPPER_INGOT));
    }

    private static Map<Form, Item> IRON_ITEMS() {
        return new EnumMap<>(Map.of(ORE, Items.IRON_ORE, DEEPSLATE_ORE, Items.DEEPSLATE_IRON_ORE, BLOCK, Items.IRON_BLOCK,
                RAW, Items.RAW_IRON, INGOT, Items.IRON_INGOT, NUGGET, Items.IRON_NUGGET));
    }

    private static Map<Form, Item> GOLD_ITEMS() {
        return new EnumMap<>(Map.of(ORE, Items.GOLD_ORE, DEEPSLATE_ORE, Items.DEEPSLATE_GOLD_ORE, BLOCK, Items.GOLD_BLOCK,
                RAW, Items.RAW_GOLD, INGOT, Items.GOLD_INGOT, NUGGET, Items.GOLD_NUGGET));
    }
}
