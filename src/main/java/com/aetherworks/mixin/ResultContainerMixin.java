package com.aetherworks.mixin;

import com.aetherworks.research.Entry;
import com.aetherworks.research.ResearchLocks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.RecipeCraftingHolder;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;

/** Refuses locked recipes in crafting tables and in every other grid that asks its result slot. */
@Mixin(ResultContainer.class)
public abstract class ResultContainerMixin implements RecipeCraftingHolder {
    /** The class itself has no such method, only the interface. */
    @Override
    public boolean setRecipeUsed(Level level, ServerPlayer player, RecipeHolder<?> recipe) {
        Entry missing = ResearchLocks.missing(player, recipe.id());
        if (missing == null) return RecipeCraftingHolder.super.setRecipeUsed(level, player, recipe);
        ResultContainer self = (ResultContainer) (Object) this;
        self.setRecipeUsed(null);
        self.clearContent();
        ResearchLocks.refuse(player, recipe, missing);
        return false;
    }
}
