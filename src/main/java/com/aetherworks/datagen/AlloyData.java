package com.aetherworks.datagen;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/** Alloys that came after the first four, and the quicker ways to make steel. No recipe gives more metal than it takes. */
final class AlloyData implements FeatureData {
    /** Any form that melts as it is. The hot metals only work as ingots, or an alloy could skip their chemistry. */
    static Ingredient metal(AetherMaterial m) {
        return m.has(DUST) && m.furnaceSmelts() ? CompoundIngredient.of(in(m, INGOT), in(m, DUST)) : in(m, INGOT);
    }

    /** The usual kiln job, which takes as long as the number of ingots it makes. */
    private static Job kiln(AetherMaterial result, int count) {
        return job(MachineType.ALLOY_KILN, 40 * count, 20).output(MaterialItems.item(result, INGOT), count);
    }

    /** The same for the alloys of 0.3, which take twice as much aether. */
    private static Job rare(AetherMaterial result, int count) {
        return job(MachineType.ALLOY_KILN, 40 * count, 40).output(MaterialItems.item(result, INGOT), count);
    }

    /** The alloys of 1.0. */
    private static Job far(AetherMaterial result, int count) {
        return job(MachineType.ALLOY_KILN, 40 * count, 60).output(MaterialItems.item(result, INGOT), count);
    }

    /** The only way to melt dust that is too hot for a furnace and needs no other chemistry. */
    private static void sinter(RecipeOutput out, AetherMaterial m) {
        job(MachineType.ALLOY_KILN, 200, 80).input(in(m, DUST), 1).output(MaterialItems.item(m, INGOT), 1).save(out, m.id + "_sintered");
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        kiln(STAINLESS_STEEL, 8).input(metal(STEEL), 6).input(metal(CHROMIUM), 1).input(metal(NICKEL), 1).save(out, "stainless_steel");
        kiln(NICHROME, 5).input(metal(NICKEL), 4).input(metal(CHROMIUM), 1).save(out, "nichrome");
        kiln(DURALUMIN, 8).input(metal(ALUMINUM), 6).input(metal(COPPER), 1).input(metal(MAGNESIUM), 1).save(out, "duralumin");
        kiln(STARBRASS, 4).input(metal(BRASS), 3).input(metal(AETHERIUM), 1).save(out, "starbrass");
        kiln(EMBERBRONZE, 3).input(metal(BRONZE), 3).input(in(PYRELITH, CRYSTAL), 1).save(out, "emberbronze");
        kiln(LEYGOLD, 3).input(metal(ELECTRUM), 2).input(metal(AETHERIUM), 1).save(out, "leygold");
        // Magnesium pulls the last of the chlorine out of the dust.
        job(MachineType.ALLOY_KILN, 240, 60).input(in(TITANIUM, DUST), 3).input(in(MAGNESIUM, NUGGET), 1).output(MaterialItems.item(TITANIUM, INGOT), 3).save(out, "titanium");

        rare(SOLDER, 6).input(metal(TIN), 4).input(metal(BISMUTH), 1).input(metal(INDIUM), 1).save(out, "solder");
        rare(CHIMESILVER, 4).corruption(0.2f).input(metal(DUSKSILVER), 3).input(metal(BISMUTH), 1).input(in(GALE, MOTE), 1).save(out, "chimesilver");
        rare(HALLOWBRASS, 4).input(metal(STARBRASS), 4).input(in(LUMEN, MOTE), 1).save(out, "hallowbrass");
        for (AetherMaterial m : new AetherMaterial[]{MURKITE, IRIDIUM, EMPYRIUM}) sinter(out, m);
        job(MachineType.ALLOY_KILN, 300, 60).input(metal(NEODYMIUM), 1).input(metal(IRON), 3).input(metal(COBALT), 1).output(PartItems.STRONG_MAGNET, 2).save(out, "strong_magnet");

        far(SUPERALLOY, 8).input(metal(NICHROME), 6).input(metal(NIOBIUM), 1).input(metal(THORIUM), 1).save(out, "superalloy");
        far(NIOBIUM_TIN, 4).input(metal(NIOBIUM), 3).input(metal(TIN), 1).save(out, "niobium_tin");
        far(TUNGSTEN_CARBIDE, 2).input(metal(TUNGSTEN), 2).input(in(GRAPHITE, DUST), 1).save(out, "tungsten_carbide");
        far(MIRRORSTEEL, 4).input(metal(CHIMESILVER), 3).input(metal(OSMIUM), 1).save(out, "mirrorsteel");
        far(DURALUMIN, 10).input(metal(ALUMINUM), 8).input(metal(COPPER), 1).input(metal(LITHIUM), 1).save(out, "duralumin_lithium");
        job(MachineType.ALLOY_KILN, 300, 60).input(metal(NEODYMIUM), 1).input(metal(IRON), 3).input(in(BORON, DUST), 1).output(PartItems.STRONG_MAGNET, 3).save(out, "strong_magnet_boron");

        job(MachineType.AETHER_FORGE, 1800, 200).corruption(3).fluid(ModFluids.LIQUID_AETHER.stack(250)).input(metal(STEEL), 2).input(metal(TUNGSTEN), 1)
                .input(shard(Essence.UMBRA), 1).output(MaterialItems.item(HUSHSTEEL, INGOT), 3).save(out, "hushsteel");
        job(MachineType.AETHER_FORGE, 2400, 240).corruption(5).fluid(ModFluids.of(MIASMA).stack(500)).input(metal(MURKITE), 2).input(metal(STEEL), 2)
                .input(in(EMBER, MOTE), 1).output(MaterialItems.item(MURKSTEEL, INGOT), 2).save(out, "murksteel");
        job(MachineType.AETHER_FORGE, 2400, 240).corruption(6).fluid(ModFluids.LIQUID_AETHER.stack(500)).input(in(STEEL, INGOT), 2).input(metal(MURKITE), 2)
                .input(in(UMBRA, MOTE), 1).output(MaterialItems.item(VOIDSTEEL, INGOT), 4).save(out, "voidsteel_murkite");
        job(MachineType.AETHER_FORGE, 2400, 240).corruption(3).fluid(ModFluids.LIQUID_AETHER.stack(1000)).input(in(GRAPHITE, DUST), 8).output(Items.DIAMOND, 1).save(out, "diamond");
        job(MachineType.AETHER_FORGE, 2400, 300).corruption(2).fluid(ModFluids.LIQUID_AETHER.stack(500)).input(metal(STAINLESS_STEEL), 4).input(metal(HALLOWBRASS), 1)
                .input(metal(ZIRCONIUM), 1).output(MaterialItems.item(DAWNSTEEL, INGOT), 6).save(out, "dawnsteel");
        job(MachineType.AETHER_FORGE, 3000, 300).corruption(4).fluid(ModFluids.of(DEUTERIUM).stack(500)).input(metal(AETHERIUM), 4).input(metal(THORIUM), 1)
                .output(MaterialItems.item(HEAVY_AETHERIUM, INGOT), 4).save(out, "heavy_aetherium");
        job(MachineType.AETHER_FORGE, 3000, 300).corruption(2).fluid(ModFluids.of(WINTERBREATH).stack(250)).input(metal(LEYGOLD), 2).input(metal(EMPYRIUM), 1)
                .input(in(NULLITE, CRYSTAL), 1).output(MaterialItems.item(STILLGOLD, INGOT), 3).save(out, "stillgold");
        job(MachineType.AETHER_FORGE, 4800, 400).corruption(8).fluid(ModFluids.of(AETHER_PLASMA).stack(1000)).input(in(VOIDSTEEL, INGOT), 2).input(metal(EMPYRIUM), 1)
                .input(metal(IRIDIUM), 1).output(MaterialItems.item(ASCENDIUM, INGOT), 4).save(out, "ascendium");
        job(MachineType.AETHER_FORGE, 4800, 400).corruption(10).fluid(ModFluids.of(CORONIUM).stack(1000)).input(in(QUINTESSENCE, MOTE), 1).input(Ingredient.of(PartItems.GODSPARK), 1)
                .input(in(NULLITE, CRYSTAL), 4).output(MaterialItems.item(AXIOMITE, CRYSTAL), 1).save(out, "axiomite");
        // Both give twice as much steel from the same heat.
        job(MachineType.AETHER_FORGE, 1200, 160).corruption(2).fluid(ModFluids.of(PHLOGISTON).stack(250)).input(metal(IRON), 4).input(Ingredient.of(ItemTags.COALS), 2)
                .output(MaterialItems.item(STEEL, INGOT), 4).save(out, "steel_phlogiston");
        job(MachineType.AETHER_FORGE, 1200, 160).corruption(2).fluid(ModFluids.of(OXYGEN).stack(500)).input(metal(IRON), 4)
                .input(Ingredient.of(PartItems.COKE), 2).output(MaterialItems.item(STEEL, INGOT), 4).save(out, "steel_coke");
    }
}
