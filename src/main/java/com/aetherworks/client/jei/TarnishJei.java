package com.aetherworks.client.jei;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.tarnish.TarnishContent;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.List;

/** Things from the Tarnish that no recipe shows. */
final class TarnishJei implements JeiFeature {
    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        var ichor = ModFluids.of(AetherMaterial.ICHOR);
        registration.addIngredientInfo(ichor.stack(1000), NeoForgeTypes.FLUID_STACK, text("ichor"));
        registration.addItemStackInfo(new ItemStack(ichor.bucket().get()), text("ichor"));
        for (DeferredBlock<?> block : List.of(TarnishContent.TARNSTONE, TarnishContent.DEEP_TARNSTONE, TarnishContent.RUST_PLATE, TarnishContent.ASH_SOIL, TarnishContent.SLUDGE_ICE,
                TarnishContent.HUSHWOOD_LOG, TarnishContent.HUSHWOOD_LEAVES, TarnishContent.HUSHWOOD_SAPLING, TarnishContent.VEXALITE_CLUSTER, TarnishContent.DEAD_CONDUIT))
            registration.addIngredientInfo(block, text(block.getId().getPath()));
        registration.addIngredientInfo(TarnishContent.HOMEWARD_BELL, text("homeward_bell"));
    }

    private static Component text(String key) {
        return Component.translatable("jei.aetherworks." + key);
    }
}
