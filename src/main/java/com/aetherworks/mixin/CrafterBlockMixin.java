package com.aetherworks.mixin;

import com.aetherworks.research.ResearchLocks;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CrafterBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Refuses recipes in the Crafter that nobody in this world has researched. */
@Mixin(CrafterBlock.class)
public abstract class CrafterBlockMixin {
    /** Only the answer is changed. The game remembers what a grid makes, and would remember a refusal after the research too. */
    @ModifyReturnValue(method = "getPotentialResults", at = @At("RETURN"))
    private static Optional<RecipeHolder<CraftingRecipe>> aetherworks$onlyResearched(Optional<RecipeHolder<CraftingRecipe>> found, Level level, CraftingInput input) {
        MinecraftServer server = level.getServer();
        return server == null ? found : found.filter(recipe -> ResearchLocks.anyoneKnows(server, recipe.id()));
    }
}
