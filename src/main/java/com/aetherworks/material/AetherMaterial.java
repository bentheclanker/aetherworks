package com.aetherworks.material;

import com.aetherworks.node.Essence;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static com.aetherworks.material.Form.*;

/**
 * Every material in the mod. Adding an entry here registers its items, blocks, fluids, tags, models, names,
 * loot and processing recipes. Alloy recipes, ore veins and machine recipes that use it are added separately.
 * Only add to the end. The scripts in tools read these rows, so each one stays on one line.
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
    VOIDSTEEL("Voidsteel", 0x5B3A8C, 3, BlockTags.NEEDS_DIAMOND_TOOL, 1290, alloy(), PLATE, ROD),
    // ---- 0.2, real ----
    ALUMINUM("Aluminium", 0xB4C2EE, 2, BlockTags.NEEDS_STONE_TOOL, 660, ore(), PLATE),
    TITANIUM("Titanium", 0x8F86A8, 2, BlockTags.NEEDS_IRON_TOOL, 1668, ore(), PLATE, ROD),
    TUNGSTEN("Tungsten", 0x3F4C45, 2, BlockTags.NEEDS_IRON_TOOL, 3422, ore()),
    CHROMIUM("Chromium", 0xB9E3E6, 2, null, 1907, metal()),
    MANGANESE("Manganese", 0xA88693, 2, null, 1246, metal()),
    MAGNESIUM("Magnesium", 0xE3DAC4, 2, null, 650, metal()),
    SILICON("Silicon", 0x4C5670, 2, null, 1414, crystal(), PLATE),
    SULFUR("Sulphur", 0xF0E04A, 1, BlockTags.NEEDS_STONE_TOOL, 115, mineral(), ORE, DEEPSLATE_ORE, NETHER_ORE, BLOCK),
    SALT("Rock Salt", 0xF3D9D2, 1, BlockTags.NEEDS_STONE_TOOL, 801, mineral(), ORE, DEEPSLATE_ORE, BLOCK),
    FLUORITE("Fluorite", 0x8FD0A0, 2, BlockTags.NEEDS_IRON_TOOL, 1418, crystal(), ORE, DEEPSLATE_ORE, BLOCK),
    STAINLESS_STEEL("Stainless Steel", 0x93A5B0, 2, null, 1510, blend(), PLATE),
    NICHROME("Nichrome", 0xB59E7C, 2, null, 1400, blend(), WIRE),
    DURALUMIN("Duralumin", 0x7FA6CC, 2, null, 640, blend(), PLATE),
    SULFURIC_ACID("Sulphuric Acid", 0xD9D36A, 2, null, 10, liquid()),
    CAUSTIC_SODA("Caustic Soda", 0xEDF2EC, 2, null, 318, mineral()),
    CHLORINE("Chlorine", 0xC5E05A, 2, null, -101, gas()),
    OXYGEN("Oxygen", 0x9CCBFF, 2, null, -218, gas()),
    HYDROGEN("Hydrogen", 0xFFD9E3, 2, null, -259, gas()),
    NITROGEN("Nitrogen", 0x7F95D6, 2, null, -210, gas()),
    ETHYLENE("Ethylene", 0xBFA98A, 2, null, -169, gas()),
    POLYETHYLENE("Polyethylene", 0xEAF0F2, 2, null, 120, polymer(), SHEET),
    RUBBER("Rubber", 0x35302E, 2, null, 180, polymer(), SHEET),
    // ---- 0.2, magical ----
    PYRELITH("Pyrelith", 0xFF6A1F, 2, BlockTags.NEEDS_IRON_TOOL, 1900, crystal(), NETHER_ORE, BLOCK),
    TIDEGLASS("Tideglass", 0x2F9BE0, 2, BlockTags.NEEDS_IRON_TOOL, 900, crystal(), ORE, DEEPSLATE_ORE, BLOCK),
    ZEPHYRITE("Zephyrite", 0xD6F3B8, 2, BlockTags.NEEDS_IRON_TOOL, 700, crystal(), ORE, BLOCK),
    HUSHSTEEL("Hushsteel", 0x3B4258, 3, null, 1600, blend(), PLATE),
    DAWNGLASS("Dawnglass", 0xFFC9A0, 2, null, 1450, crystal()),
    RESONANT_SILICON("Resonant Silicon", 0x3FA7B8, 2, null, 1450, crystal()),
    STARBRASS("Starbrass", 0xF7D774, 2, null, 980, blend(), GEAR),
    EMBERBRONZE("Emberbronze", 0xD2502A, 2, null, 1020, blend(), ROD),
    AETHER_SALT("Aether Salt", 0xA8F0E0, 2, null, 850, mineral()),
    PHLOGISTON("Phlogiston", 0xFF9540, 2, null, -40, gas()),
    AQUA_AETHERIS("Aqua Aetheris", 0x38E08C, 3, null, -60, liquid()),
    GLOAM_RESIN("Gloam Resin", 0x6B3F7E, 2, null, 210, polymer(), SHEET),
    LEYGOLD("Leygold", 0xFFE36B, 3, null, 1090, blend(), WIRE),
    // ---- 0.3, real ----
    COBALT("Cobalt", 0x2F55C8, 3, null, 1495, metal()),
    GALLIUM("Gallium", 0x9FB6C9, 3, null, 30, metal()),
    INDIUM("Indium", 0xCDBCE0, 3, null, 157, metal()),
    PLATINUM("Platinum", 0xEDEAE0, 3, null, 1768, metal(), PLATE, WIRE),
    MONAZITE("Monazite", 0xB5622F, 3, BlockTags.NEEDS_IRON_TOOL, 2050, mineral(), ORE, DEEPSLATE_ORE),
    NEODYMIUM("Neodymium", 0xC79BC4, 3, null, 1024, metal()),
    BISMUTH("Bismuth", 0xE59AB0, 3, null, 271, metal()),
    TANTALUM("Tantalum", 0x6A5F9E, 3, null, 3017, metal()),
    GRAPHITE("Graphite", 0x2B2D33, 3, null, 3600, mineral(), ROD),
    GALLIUM_NITRIDE("Gallium Nitride", 0xCFFF7A, 3, null, 2500, crystal()),
    HYDROCHLORIC_ACID("Hydrochloric Acid", 0xB8E8A0, 3, null, -30, liquid()),
    POLYVINYL("Polyvinyl", 0xD98B4F, 3, null, 160, polymer(), SHEET),
    EPOXY("Epoxy", 0xE0A93B, 3, null, 60, liquid()),
    ARGON("Argon", 0xB79BFF, 3, null, -189, gas()),
    SOLDER("Solder", 0xC6CBB0, 3, null, 138, blend(), WIRE),
    // ---- 0.3, magical ----
    EMBER("Ember", 0xFF6A2B, 3, null, 2000, mote()),
    TIDE("Tide", 0x3C8CFF, 3, null, 0, mote()),
    TERRA("Terra", 0x6FBF3A, 3, null, 1100, mote()),
    GALE("Gale", 0xF4F1A6, 3, null, -100, mote()),
    LUMEN("Lumen", 0xFFFFFF, 3, null, 3000, mote()),
    UMBRA("Umbra", 0x7A3FB5, 3, null, -200, mote()),
    MURKITE("Murkite", 0x5A6B4A, 4, BlockTags.NEEDS_DIAMOND_TOOL, 1350, farOre(), TARN_ORE, PLATE),
    VEXALITE("Vexalite", 0xD936C8, 4, BlockTags.NEEDS_DIAMOND_TOOL, 1200, crystal(), TARN_ORE, BLOCK),
    HOLLOWITE("Hollowite", 0x8E1F3C, 4, BlockTags.NEEDS_DIAMOND_TOOL, 2200, crystal(), TARN_ORE, BLOCK),
    DUSKSILVER("Dusksilver", 0x7C7FC4, 4, BlockTags.NEEDS_DIAMOND_TOOL, 940, farOre(), TARN_ORE, WIRE),
    ICHOR("Ichor", 0xB01E45, 4, null, -5, liquid()),
    MIASMA("Miasma", 0x83A03A, 4, null, -80, gas()),
    MURKSTEEL("Murksteel", 0x2F3B22, 4, null, 1700, blend(), PLATE, ROD),
    CHIMESILVER("Chimesilver", 0xA9D6F5, 4, null, 890, blend(), WIRE),
    NODEGLASS("Nodeglass", 0x8CFFF0, 4, null, 1900, crystal()),
    MNEMOSITE("Mnemosite", 0x6F5BFF, 4, null, 1300, crystal()),
    HALLOWBRASS("Hallowbrass", 0xFFF0B0, 4, null, 1150, blend(), PLATE),
    AETHERWEAVE("Aetherweave", 0x5FD9C4, 4, null, 400, polymer(), FIBER),
    STILLWATER("Stillwater", 0x9BE8F0, 4, null, -120, liquid()),
    RADIANCE("Radiance", 0xFFF6CC, 4, null, -250, gas()),
    // ---- 1.0, real ----
    IRIDIUM("Iridium", 0xC2E8C8, 4, BlockTags.NEEDS_DIAMOND_TOOL, 2446, farOre(), END_ORE),
    OSMIUM("Osmium", 0x6E93B5, 4, null, 3033, metal()),
    THORIUM("Thorium", 0x3E7A52, 4, null, 1750, metal()),
    ZIRCONIUM("Zirconium", 0xC9B7A4, 4, null, 1855, metal(), PLATE),
    BORON("Boron", 0x6A4B3A, 4, null, 2076, mineral()),
    LITHIUM("Lithium", 0xF0D3D3, 4, null, 180, metal()),
    NIOBIUM("Niobium", 0x86A6A0, 4, null, 2477, metal()),
    HELIUM("Helium", 0xFFE9A8, 4, null, -272, gas()),
    DEUTERIUM("Deuterium", 0xFF9FC0, 4, null, -254, gas()),
    NITRIC_ACID("Nitric Acid", 0xF0B45A, 4, null, -42, liquid()),
    POLYIMIDE("Polyimide", 0xC77A1E, 4, null, 520, polymer(), SHEET),
    SILICON_CARBIDE("Silicon Carbide", 0x355E5A, 4, null, 2730, crystal()),
    SUPERALLOY("Superalloy", 0xA39A86, 4, null, 1380, blend(), PLATE),
    NIOBIUM_TIN("Niobium-Tin", 0x9FC2BC, 4, null, 2130, blend(), WIRE),
    TUNGSTEN_CARBIDE("Tungsten Carbide", 0x4B5468, 4, null, 2870, blend(), PLATE),
    // ---- 1.0, magical ----
    EMPYRIUM("Empyrium", 0xFFB6E6, 5, BlockTags.NEEDS_DIAMOND_TOOL, 2600, farOre(), END_ORE),
    NULLITE("Nullite", 0x241A3D, 5, BlockTags.NEEDS_DIAMOND_TOOL, 3200, crystal(), END_ORE, BLOCK),
    HEAVY_AETHERIUM("Heavy Aetherium", 0x1F9E94, 5, null, 1500, blend(), ROD),
    SPENT_AETHERIUM("Spent Aetherium", 0x5B6E6B, 5, null, 1100, blend()),
    AETHER_PLASMA("Aether Plasma", 0xB0FFFA, 5, null, -270, gas()),
    /** All six essences at once. It is no {@link Essence} and fits no essence slot. */
    QUINTESSENCE("Quintessence", 0xF2C8FF, 5, null, 4000, mote()),
    ASCENDIUM("Ascendium", 0xFFF3D6, 5, null, 3000, blend(), PLATE, ROD),
    DAWNSTEEL("Dawnsteel", 0xE8A15C, 5, null, 2100, blend(), PLATE, ROD),
    STARWEAVE("Starweave", 0x4E5FD9, 5, null, 900, polymer(), FIBER),
    ECLIPSITE("Eclipsite", 0x7A2A12, 5, null, 3100, crystal()),
    HORALITE("Horalite", 0xC9A2FF, 5, null, 1600, crystal()),
    ALKAHEST("Alkahest", 0x14C46A, 5, null, -150, liquid()),
    PANACEA("Panacea", 0xFFD35C, 5, null, -10, liquid()),
    STILLGOLD("Stillgold", 0xD9A800, 5, null, 1800, blend(), WIRE),
    SOARSTONE("Soarstone", 0xBFE9FF, 5, null, 1000, crystal()),
    AXIOMITE("Axiomite", 0xFF4FA3, 5, null, 5000, crystal()),
    BLACKFIRE("Blackfire", 0x2E0F2B, 5, null, -90, gas()),
    MIRRORSTEEL("Mirrorsteel", 0xFFE6F0, 5, null, 1750, blend(), PLATE),
    CORONIUM("Coronium", 0xFFFBE8, 5, null, -268, gas()),
    WINTERBREATH("Winterbreath", 0xCFF7FF, 5, null, -240, liquid());

    public final String id;
    public final String displayName;
    public final MaterialKind kind;
    public final int color;
    public final int tier;
    /** Null for a material without blocks. */
    public final TagKey<Block> miningTag;
    public final int meltingPoint;
    /** Forms this mod registers. */
    public final Set<Form> forms;
    /** Forms that already exist in vanilla. */
    public final Map<Form, Item> vanillaForms;

    AetherMaterial(String displayName, int color, int tier, TagKey<Block> miningTag, int meltingPoint, Base base, Form... extra) {
        this.id = name().toLowerCase(java.util.Locale.ROOT);
        this.displayName = displayName;
        this.kind = base.kind;
        this.color = color;
        this.tier = tier;
        this.miningTag = miningTag;
        this.meltingPoint = meltingPoint;
        this.vanillaForms = base.vanilla;
        this.forms = EnumSet.noneOf(Form.class);
        this.forms.addAll(base.forms);
        this.forms.addAll(List.of(extra));
        if (miningTag == null && forms.stream().anyMatch(f -> f.block)) throw new IllegalArgumentException(id + " has blocks but no mining tag");
    }

    public boolean has(Form form) {
        return forms.contains(form) || vanillaForms.containsKey(form);
    }

    /** Metals found as ore, which can go through the slurry chain. */
    public boolean isOre() {
        return has(CRUSHED);
    }

    /** Whether it is mined, as a metal, a crystal or a mineral. */
    public boolean hasOreBlock() {
        return Stream.of(Form.values()).anyMatch(f -> f.isOreBlock() && has(f));
    }

    /** What its ore gives without Silk Touch. */
    public Form oreDrop() {
        return has(RAW) ? RAW : has(CRYSTAL) ? CRYSTAL : DUST;
    }

    /** The form that is pressed into other shapes. Null for fluids, polymers and motes. */
    @Nullable
    public Form mainForm() {
        return has(INGOT) ? INGOT : has(CRYSTAL) ? CRYSTAL : has(DUST) ? DUST : null;
    }

    /** Dust and ore of hotter metals only become ingots in a machine, so nothing can skip their chemistry. */
    public boolean furnaceSmelts() {
        return has(INGOT) && (isFirstVersion() || meltingPoint <= 1300);
    }

    /** Modular Arms already provides molten copper, iron and gold. Of the later metals, only those that make its parts have one. */
    public boolean hasOwnMoltenFluid() {
        return has(INGOT) && vanillaForms.isEmpty() && (isFirstVersion() || Groups.CAST.contains(this));
    }

    /** Recipes must ask for our own item and not for the tag, or another mod's version could skip how it is made. */
    public boolean exactOnly() {
        return Groups.EXACT.contains(this);
    }

    /** One of the 15 metals of 0.1. */
    public boolean isFirstVersion() {
        return ordinal() <= VOIDSTEEL.ordinal();
    }

    /** Whether it came with 0.3 or later. */
    public boolean isNetworkAge() {
        return ordinal() > LEYGOLD.ordinal();
    }

    /** Whether it came with 1.0. */
    public boolean isAscendanceAge() {
        return ordinal() > RADIANCE.ordinal();
    }

    /** The material whose motes hold that essence. */
    public static AetherMaterial of(Essence essence) {
        return switch (essence) {
            case EMBER -> EMBER;
            case TIDE -> TIDE;
            case TERRA -> TERRA;
            case GALE -> GALE;
            case LUMEN -> LUMEN;
            case UMBRA -> UMBRA;
        };
    }

    public static Stream<AetherMaterial> ores() {
        return Stream.of(values()).filter(AetherMaterial::isOre);
    }

    /** Kept apart because an enum cannot use a static set of its own values while they are being made. */
    private static final class Groups {
        /** Metals added after 0.1 that make Modular Arms parts. */
        static final Set<AetherMaterial> CAST = EnumSet.of(TITANIUM, TUNGSTEN, STAINLESS_STEEL, HUSHSTEEL, STARBRASS, EMBERBRONZE, COBALT, MURKITE, DUSKSILVER, MURKSTEEL, HALLOWBRASS,
                IRIDIUM, SUPERALLOY, EMPYRIUM, ASCENDIUM, DAWNSTEEL);
        /** The metals of the Aether Forge and every magical material added after 0.1. */
        static final Set<AetherMaterial> EXACT = EnumSet.of(STEEL, VOIDSTEEL);

        static {
            EXACT.addAll(EnumSet.range(PYRELITH, LEYGOLD));
            EXACT.addAll(EnumSet.range(EMBER, RADIANCE));
            EXACT.addAll(EnumSet.range(EMPYRIUM, WINTERBREATH));
        }
    }

    private record Base(MaterialKind kind, Set<Form> forms, Map<Form, Item> vanilla) {}

    private static Base ore() {
        return new Base(MaterialKind.METAL, EnumSet.of(ORE, DEEPSLATE_ORE, BLOCK, RAW, CRUSHED, INGOT, NUGGET, DUST), Map.of());
    }

    /** A metal of the Tarnish or the End. The row names the rock it lies in. */
    private static Base farOre() {
        return new Base(MaterialKind.METAL, EnumSet.of(BLOCK, RAW, CRUSHED, INGOT, NUGGET, DUST), Map.of());
    }

    private static Base alloy() {
        return new Base(MaterialKind.ALLOY, EnumSet.of(BLOCK, INGOT, NUGGET, DUST), Map.of());
    }

    /** A metal that is only a byproduct. */
    private static Base metal() {
        return new Base(MaterialKind.METAL, EnumSet.of(INGOT, NUGGET), Map.of());
    }

    /** An alloy without the forms that nothing would use. */
    private static Base blend() {
        return new Base(MaterialKind.ALLOY, EnumSet.of(INGOT), Map.of());
    }

    private static Base crystal() {
        return new Base(MaterialKind.CRYSTAL, EnumSet.of(CRYSTAL), Map.of());
    }

    private static Base mineral() {
        return new Base(MaterialKind.MINERAL, EnumSet.of(DUST), Map.of());
    }

    /** The row says whether it is a sheet or a fibre. */
    private static Base polymer() {
        return new Base(MaterialKind.POLYMER, EnumSet.noneOf(Form.class), Map.of());
    }

    private static Base liquid() {
        return new Base(MaterialKind.LIQUID, EnumSet.noneOf(Form.class), Map.of());
    }

    private static Base gas() {
        return new Base(MaterialKind.GAS, EnumSet.noneOf(Form.class), Map.of());
    }

    /** An essence, held in a mote. */
    private static Base mote() {
        return new Base(MaterialKind.ESSENCE, EnumSet.of(MOTE), Map.of());
    }

    private static Base vanilla(Map<Form, Item> items) {
        return new Base(MaterialKind.METAL, EnumSet.noneOf(Form.class), items);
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
