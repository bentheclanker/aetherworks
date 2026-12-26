package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.everwell.EverwellBlockEntity;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import net.minecraft.world.item.crafting.RecipeManager;

import static com.aetherworks.guide.GuideBook.number;

/** The Everwell, and with it the end of the way. */
final class EverwellChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("everwell", recipes).text("intro").heading("making");
        recipes.byKey(Aetherworks.id(EverwellContent.RITUAL)).ifPresent(holder -> {
            if (!(holder.value() instanceof RitualRecipe ritual)) return;
            w.text("reactor", EverwellContent.REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20, number(ritual.aether()));
            w.elements.add(new GuideBook.Ritual(holder.id(), ritual));
        });
        return w.entry(NodeFeatureContent.JAR, "node", number(EverwellContent.NODE_CAPACITY)).entry(ModFluids.of(AetherMaterial.CORONIUM).bucket(), "coronium")
                .heading("using").entry(EverwellContent.EVERWELL, "power", number(EverwellBlockEntity.fullRate()), number(EverwellBlockEntity.MAX_POWER))
                .entry(ModFluids.LIQUID_AETHER.bucket(), "fluid", number(EverwellBlockEntity.FLUID_PER_SECOND), number(EverwellBlockEntity.FLUID_CAPACITY))
                .entry(ModItems.WRENCH, "moving")
                .heading("end").text("end_text").bind(EverwellContent.EVERWELL);
    }

    private EverwellChapter() {}
}
