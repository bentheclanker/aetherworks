package com.aetherworks.equipment.ascendant;

import com.aetherworks.equipment.AetherStaffItem;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** A shaped recipe that keeps the aether, name and enchantments of the Aether Staff that goes into it. */
public final class StaffRecipe extends ShapedRecipe {
    public StaffRecipe(ShapedRecipe like) {
        super(like.getGroup(), like.category(), like.pattern, like.getResultItem(RegistryAccess.EMPTY), like.showNotification());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (ItemStack stack : input.items()) if (stack.getItem() instanceof AetherStaffItem) result.applyComponents(stack.getComponentsPatch());
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return AscendantContent.STAFF_RECIPE.get();
    }

    public static final class Serializer implements RecipeSerializer<StaffRecipe> {
        private static final MapCodec<StaffRecipe> CODEC = ShapedRecipe.Serializer.CODEC.xmap(StaffRecipe::new, r -> r);
        private static final StreamCodec<RegistryFriendlyByteBuf, StaffRecipe> STREAM_CODEC = ShapedRecipe.Serializer.STREAM_CODEC.map(StaffRecipe::new, r -> r);

        @Override
        public MapCodec<StaffRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, StaffRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
