package com.aetherworks.gametest;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import com.aetherworks.plant.Stage;
import com.aetherworks.structure.StructureContent;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.stream.Stream;

/** What an ore plant makes of ore, as far as its drums can be built. */
final class PlantProgress implements ProgressRule {
    private static final List<ItemLike> PARTS = List.of(PlantContent.ORE_DRUM, PlantContent.SLURRY_DRUM, PlantContent.LEACHING_RACK);

    @Override
    public void apply(Progress progress) {
        if (!Stream.<ItemLike>of(PlantContent.ORE_PLANT, StructureContent.PLANT_CASING, StructureContent.PLANT_PORT).allMatch(progress::has)
                || !progress.fluids.contains(OilFluids.LUBRICANT.source().get())) return;
        for (var holder : PlantRecipe.all(ServerLifecycleHooks.getCurrentServer().getRecipeManager())) {
            PlantRecipe recipe = holder.value();
            Stage stage = recipe.stage();
            if (!PARTS.subList(0, stage.parts()).stream().allMatch(progress::has) || !progress.has(recipe.ingredient())
                    || !recipe.acid().isEmpty() && !progress.fluids.contains(recipe.acid().getFluid())) continue;
            progress.add(recipe.result());
            recipe.byproducts().forEach(progress::add);
            if (recipe.sludge() > 0) progress.fluids.add(ModFluids.SLUDGE.source().get());
        }
    }
}
