package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.Items;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/** Crafting of the shared parts, the chemical machines and the Fuel Engine. */
final class PartData implements FeatureData {
    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        parts(out);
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
