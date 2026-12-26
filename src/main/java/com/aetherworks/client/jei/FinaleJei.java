package com.aetherworks.client.jei;

import com.aetherworks.finale.AscendRitual;
import com.aetherworks.finale.FinaleContent;
import com.aetherworks.material.PartItems;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeManager;

/** What JEI shows of the Crucible and the Unfinished. */
final class FinaleJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addIngredientInfo(FinaleContent.CRUCIBLE_KEY, Component.translatable("jei.aetherworks.crucible_key", AscendRitual.REACTOR_RANGE));
        registration.addIngredientInfo(PartItems.UNFINISHED_PLATE, Component.translatable("jei.aetherworks.unfinished_plate"));
        registration.addIngredientInfo(PartItems.GODSPARK, Component.translatable("jei.aetherworks.godspark"));
        registration.addIngredientInfo(FinaleContent.UNFINISHED_TROPHY, Component.translatable("jei.aetherworks.unfinished_trophy"));
    }
}
