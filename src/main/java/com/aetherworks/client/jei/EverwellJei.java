package com.aetherworks.client.jei;

import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.reactor.ReactorAccess;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeManager;

/** The ritual shows by itself with all others. This adds what its picture cannot say. */
final class EverwellJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addIngredientInfo(EverwellContent.EVERWELL, Component.translatable("jei.aetherworks.everwell", EverwellContent.REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20,
                "%,d".formatted(EverwellContent.NODE_CAPACITY)));
    }
}
