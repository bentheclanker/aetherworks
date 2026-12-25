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

        job(MachineType.AETHER_FORGE, 1800, 200).corruption(3).fluid(ModFluids.LIQUID_AETHER.stack(250)).input(metal(STEEL), 2).input(metal(TUNGSTEN), 1)
                .input(shard(Essence.UMBRA), 1).output(MaterialItems.item(HUSHSTEEL, INGOT), 3).save(out, "hushsteel");
        // Both give twice as much steel from the same heat.
        job(MachineType.AETHER_FORGE, 1200, 160).corruption(2).fluid(ModFluids.of(PHLOGISTON).stack(250)).input(metal(IRON), 4).input(Ingredient.of(ItemTags.COALS), 2)
                .output(MaterialItems.item(STEEL, INGOT), 4).save(out, "steel_phlogiston");
        job(MachineType.AETHER_FORGE, 1200, 160).corruption(2).fluid(ModFluids.of(OXYGEN).stack(500)).input(metal(IRON), 4)
                .input(Ingredient.of(PartItems.COKE), 2).output(MaterialItems.item(STEEL, INGOT), 4).save(out, "steel_coke");
    }
}
