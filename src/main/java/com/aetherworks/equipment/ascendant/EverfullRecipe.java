package com.aetherworks.equipment.ascendant;

import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A charged piece and an axiomite crystal give the same piece, with all that is on it, but always full. */
public final class EverfullRecipe extends CustomRecipe {
    public EverfullRecipe(CraftingBookCategory category) {
        super(category);
    }

    /** The piece, or an empty stack if anything else is wrong. */
    private static ItemStack piece(CraftingInput input) {
        ItemStack piece = ItemStack.EMPTY;
        boolean crystal = false;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (piece.isEmpty() && stack.getItem() instanceof Charge.Holder && !Charge.isEverfull(stack)) piece = stack;
            else if (!crystal && stack.is(Form.CRYSTAL.itemTag(AetherMaterial.AXIOMITE))) crystal = true;
            else return ItemStack.EMPTY;
        }
        return crystal ? piece : ItemStack.EMPTY;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !piece(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = piece(input).copyWithCount(1);
        if (!result.isEmpty()) result.set(AscendantContent.EVERFULL.get(), true);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return AscendantContent.EVERFULL_RECIPE.get();
    }
}
