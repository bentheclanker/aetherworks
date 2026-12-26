package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/** Crafting of the shared parts, the chemical machines and the Fuel Engine. */
final class PartData implements FeatureData {
    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        parts(out);
        improved(out);
        machines(out);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, CorruptionContent.CLEANSING_SALT, 8)
                .requires(in(AETHER_SALT, DUST)).requires(in(SILVER, DUST)).requires(Items.BONE_MEAL, 2)
                .unlockedBy("has_aether_salt", DataGen.has(MaterialItems.item(AETHER_SALT, DUST))).save(out, Aetherworks.id("cleansing_salt_aether"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, Items.GUNPOWDER, 2)
                .requires(in(SULFUR, DUST)).requires(Items.CHARCOAL).requires(Items.FLINT)
                .unlockedBy("has_sulfur", DataGen.has(MaterialItems.item(SULFUR, DUST))).save(out, Aetherworks.id("gunpowder"));
    }

    private static void parts(RecipeOutput out) {
        save(out, shaped(PartItems.RUBBER_GASKET, 4, " R ", "RNR", " R ").define('R', in(RUBBER, SHEET)).define('N', in(IRON, NUGGET)), MaterialItems.item(RUBBER, SHEET));
        save(out, shaped(PartItems.MEMBRANE, 2, "PTP", " S ").define('P', in(POLYETHYLENE, SHEET)).define('T', in(TIDEGLASS, CRYSTAL)).define('S', in(AETHER_SALT, DUST)),
                MaterialItems.item(POLYETHYLENE, SHEET));
        save(out, shaped(PartItems.AETHER_MOTOR, 1, "WGW", "PRP", "WSW").define('W', in(COPPER, WIRE)).define('G', in(STARBRASS, GEAR)).define('P', in(IRON, PLATE))
                .define('R', in(STEEL, ROD)).define('S', in(RUBBER, SHEET)), MaterialItems.item(STARBRASS, INGOT));
        save(out, shaped(PartItems.HEATING_COIL, 2, "WWW", " R ", "WWW").define('W', in(NICHROME, WIRE)).define('R', in(EMBERBRONZE, ROD)), MaterialItems.item(NICHROME, INGOT));
        save(out, shaped(PartItems.ETCHED_CIRCUIT, 1, "SWS", " B ", "W W").define('S', in(SILICON, PLATE)).define('W', in(COPPER, WIRE)).define('B', PartItems.CIRCUIT_BOARD),
                PartItems.CIRCUIT_BOARD);
        save(out, shaped(PartItems.RESONANT_CIRCUIT, 1, "RDR", "WEW", "G G").define('R', in(RESONANT_SILICON, CRYSTAL)).define('D', in(DAWNGLASS, CRYSTAL))
                .define('W', in(LEYGOLD, WIRE)).define('E', PartItems.ETCHED_CIRCUIT).define('G', in(GLOAM_RESIN, SHEET)), PartItems.ETCHED_CIRCUIT);
        save(out, shaped(PartItems.STORAGE_CELL, 2, "LWL", "SMS", "HBH").define('L', in(LEAD, PLATE)).define('W', in(LEYGOLD, WIRE)).define('S', in(AETHER_SALT, DUST))
                .define('M', in(MANGANESE, INGOT)).define('H', in(HUSHSTEEL, PLATE)).define('B', PartItems.MEMBRANE), PartItems.MEMBRANE);
        save(out, shaped(PartItems.DRILL_HEAD, 1, "SRS", "TMT").define('S', in(STAINLESS_STEEL, PLATE)).define('R', in(TITANIUM, ROD)).define('T', in(TUNGSTEN, INGOT))
                .define('M', in(MANGANESE, INGOT)), MaterialItems.item(TITANIUM, INGOT));
        save(out, shaped(PartItems.CATALYST_BED, 2, "SPS", "TFT", " P ").define('S', in(STAINLESS_STEEL, PLATE)).define('P', in(PYRELITH, CRYSTAL))
                .define('T', in(TITANIUM, PLATE)).define('F', in(FLUORITE, CRYSTAL)), MaterialItems.item(TITANIUM, INGOT));

        save(out, shaped(PartItems.LOGIC_CORE, 1, "EWE", "NBN", "GTS").define('E', PartItems.ETCHED_CIRCUIT).define('W', in(PLATINUM, WIRE)).define('N', in(GALLIUM_NITRIDE, CRYSTAL))
                .define('B', PartItems.SEALED_BOARD).define('G', in(GALLIUM, NUGGET)).define('T', in(TANTALUM, INGOT)).define('S', in(SOLDER, WIRE)), PartItems.SEALED_BOARD);
        save(out, shaped(PartItems.DISPLAY_PANEL, 1, "INI", "DED", "S W").define('I', in(INDIUM, NUGGET)).define('N', in(GALLIUM_NITRIDE, CRYSTAL)).define('D', in(DURALUMIN, PLATE))
                .define('E', PartItems.ETCHED_CIRCUIT).define('S', in(SOLDER, WIRE)).define('W', in(SILVER, WIRE)), MaterialItems.item(GALLIUM_NITRIDE, CRYSTAL));
        save(out, shaped(PartItems.FOCUS_LENS, 1, "MVM", "HGH", " N ").define('M', in(NEODYMIUM, NUGGET)).define('V', in(VEXALITE, CRYSTAL)).define('H', in(HALLOWBRASS, PLATE))
                .define('G', in(NODEGLASS, CRYSTAL)).define('N', in(GALLIUM_NITRIDE, CRYSTAL)), MaterialItems.item(NODEGLASS, CRYSTAL));

        save(out, shaped(PartItems.FUEL_CELL, 1, "RZR", "RSR").define('R', in(HEAVY_AETHERIUM, ROD)).define('Z', in(ZIRCONIUM, PLATE)).define('S', in(SILICON_CARBIDE, CRYSTAL)),
                MaterialItems.item(HEAVY_AETHERIUM, INGOT));
        save(out, shaped(PartItems.CONTROL_ROD, 2, "ZRZ", "BIB", "ERE").define('Z', in(ZIRCONIUM, PLATE)).define('R', in(DAWNSTEEL, ROD)).define('B', in(BORON, DUST))
                .define('I', in(IRIDIUM, INGOT)).define('E', in(ECLIPSITE, CRYSTAL)), MaterialItems.item(ECLIPSITE, CRYSTAL));
        save(out, shaped(PartItems.FLIGHT_CORE, 1, "SCS", "POP", "WCW").define('S', in(SOARSTONE, CRYSTAL)).define('C', PartItems.SUPERCONDUCTING_COIL).define('P', in(SUPERALLOY, PLATE))
                .define('O', in(OSMIUM, INGOT)).define('W', in(STARWEAVE, FIBER)), MaterialItems.item(SOARSTONE, CRYSTAL));
        save(out, shaped(PartItems.ASCENDANT_CORE, 1, "PHP", "WCW", "TAT").define('P', in(ASCENDIUM, PLATE)).define('H', in(HORALITE, CRYSTAL)).define('W', in(STILLGOLD, WIRE))
                .define('C', ModItems.AETHER_CORE).define('T', in(TUNGSTEN_CARBIDE, PLATE)).define('A', in(HEAVY_AETHERIUM, INGOT)), MaterialItems.item(ASCENDIUM, INGOT));
    }

    /** Better ways to make what earlier recipes make already. */
    private static void improved(RecipeOutput out) {
        saveAs(out, shaped(PartItems.AETHER_MOTOR, 4, "WGW", "MR ", "WSW").define('W', in(COPPER, WIRE)).define('G', in(STARBRASS, GEAR)).define('M', PartItems.STRONG_MAGNET)
                .define('R', in(STEEL, ROD)).define('S', in(RUBBER, SHEET)), PartItems.STRONG_MAGNET, "aether_motor_magnet");
        saveAs(out, shaped(PartItems.CATALYST_BED, 6, "SLS", "TPT").define('S', in(STAINLESS_STEEL, PLATE)).define('L', in(PLATINUM, INGOT)).define('T', in(TITANIUM, PLATE))
                .define('P', in(PYRELITH, CRYSTAL)), MaterialItems.item(PLATINUM, INGOT), "catalyst_bed_platinum");
        saveAs(out, shaped(ModItems.PIPE_FILTER, 8, "NPN", "PWP", "NPN").define('N', in(IRON, NUGGET)).define('P', Items.PAPER).define('W', in(AETHERWEAVE, FIBER)),
                MaterialItems.item(AETHERWEAVE, FIBER), "pipe_filter_weave");
        saveAs(out, shaped(ModBlocks.CONDUIT, 16, "CCC", "PRP", "CCC").define('C', in(COPPER, WIRE)).define('P', in(POLYVINYL, SHEET)).define('R', Tags.Items.DUSTS_REDSTONE),
                MaterialItems.item(POLYVINYL, SHEET), "aether_conduit_polyvinyl");
        saveAs(out, shaped(PartItems.STORAGE_CELL, 6, "SWS", "LMC", "AGA").define('S', in(AETHER_SALT, DUST)).define('W', in(LEYGOLD, WIRE)).define('L', in(LITHIUM, INGOT))
                .define('M', PartItems.MEMBRANE).define('C', in(COBALT, INGOT)).define('A', in(ALUMINUM, PLATE)).define('G', in(GRAPHITE, DUST)), MaterialItems.item(LITHIUM, INGOT), "storage_cell_lithium");
        saveAs(out, shaped(PartItems.DRILL_HEAD, 4, "SRS", "TPT").define('S', in(SILICON_CARBIDE, CRYSTAL)).define('R', in(TITANIUM, ROD)).define('T', in(TUNGSTEN_CARBIDE, INGOT))
                .define('P', in(STAINLESS_STEEL, PLATE)), MaterialItems.item(TUNGSTEN_CARBIDE, INGOT), "drill_head_carbide");
    }

    private static void saveAs(RecipeOutput out, ShapedRecipeBuilder builder, ItemLike unlock, String name) {
        builder.unlockedBy("has_" + DataGen.name(unlock), DataGen.has(unlock)).save(out, Aetherworks.id(name));
    }

    private static void machines(RecipeOutput out) {
        var core = ModItems.AETHER_CORE;
        var gasket = PartItems.RUBBER_GASKET;
        save(out, machineShape(MachineType.CHEMICAL_REACTOR, "PUP", "GFG", "PCP").define('C', core).define('P', in(LEAD, PLATE)).define('U', Items.CAULDRON).define('G', gasket), gasket);
        save(out, machineShape(MachineType.LEACHING_VAT, "PAP", "GFG", "PCP").define('C', core).define('P', in(LEAD, PLATE)).define('A', in(ALUMINUM, PLATE)).define('G', gasket), gasket);
        save(out, machineShape(MachineType.ELECTROLYSER, "WTW", "GFG", "PCP").define('C', core).define('W', in(SILVER, WIRE)).define('T', in(TIDEGLASS, CRYSTAL))
                .define('G', gasket).define('P', in(COPPER, PLATE)), gasket);
        save(out, machineShape(MachineType.AIR_SEPARATOR, "PZP", "GFG", "PCP").define('C', core).define('P', in(ALUMINUM, PLATE)).define('Z', in(ZEPHYRITE, CRYSTAL))
                .define('G', in(BRONZE, GEAR)), MaterialItems.item(ZEPHYRITE, CRYSTAL));
        save(out, machineShape(MachineType.CENTRIFUGE, "PMP", "GFG", "PCP").define('C', core).define('P', in(STAINLESS_STEEL, PLATE)).define('M', PartItems.AETHER_MOTOR)
                .define('G', in(BRONZE, GEAR)), PartItems.AETHER_MOTOR);
        save(out, machineShape(MachineType.FUEL_ENGINE, "PMP", "RFR", "PGP").define('P', in(STEEL, PLATE)).define('M', PartItems.AETHER_MOTOR).define('R', in(EMBERBRONZE, ROD))
                .define('G', gasket), PartItems.AETHER_MOTOR);
    }
}
