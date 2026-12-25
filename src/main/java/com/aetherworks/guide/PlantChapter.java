package com.aetherworks.guide;

import com.aetherworks.config.Knob;
import com.aetherworks.plant.OrePlantBlockEntity;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import com.aetherworks.plant.Stage;
import com.aetherworks.structure.Plant;
import com.aetherworks.structure.StructureContent;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import org.jetbrains.annotations.Nullable;

import static com.aetherworks.guide.GuideBook.number;

/** The ore plant. The refinery is in the chapter about oil. */
final class PlantChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("plants", recipes);
        w.text("intro").heading("build").text("build_text", OrePlantBlockEntity.MAX_PORTS)
                .layers(GuideBook.Layers.of(OrePlantBlockEntity.PATTERN, 0, PlantContent.ORE_PLANT, n -> w.say("layer", n)))
                .craft(PlantContent.ORE_PLANT, StructureContent.PLANT_CASING, StructureContent.PLANT_PORT, StructureContent.AETHERGLASS);

        w.heading("lanes").text("lanes_text");
        PlantRecipe crush = iron(recipes, Stage.CRUSH), wash = iron(recipes, Stage.WASH), leach = iron(recipes, Stage.LEACH);
        if (crush != null) w.entry(PlantContent.ORE_DRUM, "ore_drum", crush.result().getCount(), energy(crush));
        if (wash != null) w.entry(PlantContent.SLURRY_DRUM, "slurry_drum", dust(wash), energy(wash), number(wash.water()));
        if (leach != null) w.entry(PlantContent.LEACHING_RACK, "leaching_rack", dust(leach), energy(leach), number(leach.acid().getAmount()));
        w.text("order").craft(PlantContent.ORE_DRUM, PlantContent.SLURRY_DRUM, PlantContent.LEACHING_RACK);

        w.heading("batches").text("batches_text").text("fluids").text("broken");
        w.heading("ports").text("ports_text");
        w.heading("essences").text("essences_text", 10, Plant.ORE_PLANT.uses());
        return w.bind(PlantContent.ORE_PLANT);
    }

    /** Iron stands for all ores. Null if a data pack took the recipe away. */
    @Nullable
    private static PlantRecipe iron(RecipeManager recipes, Stage stage) {
        ItemStack ore = new ItemStack(Items.RAW_IRON);
        return PlantRecipe.all(recipes).stream().map(h -> h.value()).filter(r -> r.stage() == stage && r.ingredient().test(ore)).findFirst().orElse(null);
    }

    private static String energy(PlantRecipe recipe) {
        return number((int) Math.round(recipe.energy() * Knob.ENERGY_USE.get() / Knob.MACHINE_SPEED.get()));
    }

    private static String dust(PlantRecipe recipe) {
        return MachineFigures.decimal(recipe.result().getCount() * Knob.SLURRY_YIELD.get());
    }

    private PlantChapter() {}
}
