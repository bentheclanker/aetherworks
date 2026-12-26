package com.aetherworks.client.jei;

import com.aetherworks.equipment.ascendant.AetherRingItem;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeManager;

/** What JEI shows of the ascendant gear besides the recipes: how it becomes everfull, which has no fixed recipe, and the ring. */
final class AscendantJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        Component everfull = Component.translatable("jei.aetherworks.everfull");
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.AXIOMITE, Form.CRYSTAL), everfull);
        AscendantContent.armour().forEach(piece -> registration.addIngredientInfo(piece, everfull));
        registration.addIngredientInfo(AscendantContent.STAFF, everfull);
        registration.addIngredientInfo(AscendantContent.TOOL, everfull);
        registration.addIngredientInfo(AscendantContent.RING, Component.translatable("jei.aetherworks.aether_ring", Math.round(AetherRingItem.RANGE)));
    }
}
