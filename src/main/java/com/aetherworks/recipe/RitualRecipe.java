package com.aetherworks.recipe;

import com.aetherworks.registry.ModContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** An altar ritual: one item on the altar, others on pedestals, and aether drawn from nearby nodes. */
public record RitualRecipe(Ingredient center, List<Ingredient> pedestals, int aether, Effect effect, ItemStack result) implements Recipe<RecipeInput> {

    public enum Effect implements StringRepresentable {
        // The network sends the position, so only add to the end.
        CRAFT, STABILISE, CLEANSE, SUMMON, OPEN_RIFT, ASCEND, EVERWELL;
        public static final Codec<Effect> CODEC = StringRepresentable.fromEnum(Effect::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final MapCodec<RitualRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("center").forGetter(RitualRecipe::center),
            Ingredient.CODEC_NONEMPTY.listOf(1, 8).fieldOf("pedestals").forGetter(RitualRecipe::pedestals),
            Codec.intRange(0, 100000).fieldOf("aether").forGetter(RitualRecipe::aether),
            Effect.CODEC.fieldOf("effect").forGetter(RitualRecipe::effect),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(RitualRecipe::result)
    ).apply(i, RitualRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RitualRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, RitualRecipe::center,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), RitualRecipe::pedestals,
            ByteBufCodecs.VAR_INT, RitualRecipe::aether,
            ByteBufCodecs.VAR_INT.map(n -> Effect.values()[n], Effect::ordinal), RitualRecipe::effect,
            ItemStack.OPTIONAL_STREAM_CODEC, RitualRecipe::result,
            RitualRecipe::new);

    public boolean matches(ItemStack altar, List<ItemStack> offered) {
        if (!center.test(altar) || offered.size() != pedestals.size()) return false;
        List<ItemStack> left = new ArrayList<>(offered);
        for (Ingredient wanted : pedestals) {
            boolean found = false;
            for (int i = 0; i < left.size() && !found; i++) {
                if (wanted.test(left.get(i))) {
                    left.remove(i);
                    found = true;
                }
            }
            if (!found) return false;
        }
        return true;
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.RITUAL_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModContent.RITUAL_RECIPE.get();
    }

    public static final class Serializer implements RecipeSerializer<RitualRecipe> {
        @Override
        public MapCodec<RitualRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RitualRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
