package com.aetherworks.guide;

import com.aetherworks.structure.StructureContent;
import net.minecraft.world.item.crafting.RecipeManager;

/** Giant tanks and batteries. The book leaves the chapter out while it is empty. */
final class VaultChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        return new GuideBook.Writer("vaults", recipes).bind(StructureContent.AETHERGLASS);
    }

    private VaultChapter() {}
}
