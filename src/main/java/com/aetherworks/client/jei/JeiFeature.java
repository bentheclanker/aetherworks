package com.aetherworks.client.jei;

import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.world.item.crafting.RecipeManager;

/** One feature's part of the JEI plugin. Implementations are listed in {@link AetherJeiPlugin#FEATURES}. */
interface JeiFeature {
    default void categories(IRecipeCategoryRegistration registration) {}
    default void recipes(IRecipeRegistration registration, RecipeManager recipes) {}
    default void catalysts(IRecipeCatalystRegistration registration) {}
    default void gui(IGuiHandlerRegistration registration) {}
    /** Lets the "+" button fill a grid. */
    default void transfers(IRecipeTransferRegistration registration) {}
}
