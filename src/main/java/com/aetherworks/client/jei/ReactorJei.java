package com.aetherworks.client.jei;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.registry.MaterialItems;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

/** Where the things come from that only an Aether Reactor makes. */
final class ReactorJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        var plasma = ModFluids.of(AetherMaterial.AETHER_PLASMA);
        registration.addIngredientInfo(plasma.stack(1000), NeoForgeTypes.FLUID_STACK, text("plasma"));
        registration.addItemStackInfo(new ItemStack(plasma.bucket().get()), text("plasma"));
        registration.addIngredientInfo(MaterialItems.item(AetherMaterial.SPENT_AETHERIUM, Form.INGOT), text("spent", ReactorBlockEntity.SPENT_PER_CELL));
        registration.addIngredientInfo(PartItems.FUEL_CELL, text("fuel_cell", ReactorBlockEntity.SPENT_PER_CELL));
        registration.addIngredientInfo(ReactorContent.RUINED_CORE, text("ruined_core"));
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("jei.aetherworks.reactor." + key, args);
    }
}
