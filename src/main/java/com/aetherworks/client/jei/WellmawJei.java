package com.aetherworks.client.jei;

import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeManager;

/** What the Wellmaw and the creatures of the Tarnish drop. */
final class WellmawJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addIngredientInfo(TarnishMobContent.WELLBONE, text("wellbone"));
        registration.addIngredientInfo(TarnishMobContent.WELLMAW_TROPHY, text("wellmaw_trophy"));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.MURKITE, Form.NUGGET), text("rustling_drops"));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.PYRELITH, Form.CRYSTAL), text("slagwalker_drops"));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), text("weeper_drops"));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.AETHER_SALT, Form.DUST), text("hushling_drops"));
    }

    private static Component text(String key) {
        return Component.translatable("jei.aetherworks." + key);
    }
}
