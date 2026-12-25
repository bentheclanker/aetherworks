package com.aetherworks.guide;

import com.aetherworks.structure.StructureContent;
import net.minecraft.world.item.crafting.RecipeManager;

/** The refinery and the ore plant. The book leaves the chapter out while it is empty. */
final class PlantChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        return new GuideBook.Writer("plants", recipes).bind(StructureContent.PLANT_CASING);
    }

    private PlantChapter() {}
}
