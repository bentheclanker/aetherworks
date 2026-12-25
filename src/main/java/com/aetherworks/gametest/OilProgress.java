package com.aetherworks.gametest;

import com.aetherworks.fluid.OilFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.refinery.RefiningRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.StructureContent;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.stream.Stream;

/** What a pumpjack brings up and a refinery makes of it. */
final class OilProgress implements ProgressRule {
    @Override
    public void apply(Progress progress) {
        // Dug up on seeps.
        progress.items.add(OilContent.TAR_SAND.asItem());
        if (Stream.<ItemLike>of(OilContent.PUMPJACK, OilContent.WELL_PIPE, StructureContent.PLANT_CASING, StructureContent.PLANT_PORT).allMatch(progress::has))
            for (var fluid : List.of(OilFluids.CRUDE_OIL, OilFluids.PETROLEUM_GAS, OilFluids.BRINE, OilFluids.BLIGHT_OIL)) progress.fluids.add(fluid.source().get());
        if (!Stream.<ItemLike>of(OilContent.REFINERY, OilContent.EMBER_COIL, OilContent.FRACTION_TRAY, StructureContent.PLANT_CASING, StructureContent.PLANT_PORT).allMatch(progress::has)) return;
        boolean residue = false, running = false;
        for (var holder : RefiningRecipe.all(ServerLifecycleHooks.getCurrentServer().getRecipeManager())) {
            RefiningRecipe recipe = holder.value();
            if (Stream.of(recipe.input().getFluids()).noneMatch(f -> progress.fluids.contains(f.getFluid()))) continue;
            running = true;
            recipe.outputs().forEach(f -> progress.fluids.add(f.getFluid()));
            residue |= recipe.outputs().stream().anyMatch(f -> f.is(OilFluids.RESIDUE.source().get()));
        }
        if (residue && progress.has(OilContent.CRACKING_TRAY)) progress.items.add(PartItems.COKE.get());
        if (running && progress.has(OilContent.WASHING_TRAY) && progress.has(MaterialItems.item(AetherMaterial.CAUSTIC_SODA, Form.DUST)))
            progress.items.add(MaterialItems.item(AetherMaterial.SULFUR, Form.DUST));
    }
}
