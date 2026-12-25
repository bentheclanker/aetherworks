package com.aetherworks.plant;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Comparator;
import java.util.List;

/**
 * What an ore plant makes of one kind of ore in one stage. All amounts are for a single ore, except the byproducts.
 *
 * @param ingredient the ore
 * @param stage      how far it is worked up
 * @param result     what one ore gives
 * @param byproducts what two ores give besides
 * @param water      mB of water
 * @param acid       acid and its amount, or empty
 * @param lubricant  mB of lubricant
 * @param sludge     mB of Aether Sludge left behind
 * @param energy     aether
 * @param time       ticks for a batch, however many ores are in it
 * @param corruption corruption released once the batch is done
 */
public record PlantRecipe(Ingredient ingredient, Stage stage, ItemStack result, List<ItemStack> byproducts, int water, FluidStack acid,
                          int lubricant, int sludge, int energy, int time, float corruption) implements Recipe<RecipeInput> {
    private static final Codec<Integer> AMOUNT = Codec.intRange(0, 100_000);

    public static final MapCodec<PlantRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(PlantRecipe::ingredient),
            Stage.CODEC.fieldOf("stage").forGetter(PlantRecipe::stage),
            ItemStack.CODEC.fieldOf("result").forGetter(PlantRecipe::result),
            ItemStack.CODEC.listOf().optionalFieldOf("byproducts_of_two", List.of()).forGetter(PlantRecipe::byproducts),
            AMOUNT.optionalFieldOf("water", 0).forGetter(PlantRecipe::water),
            FluidStack.OPTIONAL_CODEC.optionalFieldOf("acid", FluidStack.EMPTY).forGetter(PlantRecipe::acid),
            AMOUNT.optionalFieldOf("lubricant", 0).forGetter(PlantRecipe::lubricant),
            AMOUNT.optionalFieldOf("sludge", 0).forGetter(PlantRecipe::sludge),
            AMOUNT.fieldOf("energy").forGetter(PlantRecipe::energy),
            Codec.intRange(1, 72000).fieldOf("time").forGetter(PlantRecipe::time),
            Codec.floatRange(0, 100).optionalFieldOf("corruption", 0f).forGetter(PlantRecipe::corruption)
    ).apply(i, PlantRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlantRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.ingredient);
                buf.writeEnum(r.stage);
                ItemStack.STREAM_CODEC.encode(buf, r.result);
                ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, r.byproducts);
                buf.writeVarInt(r.water);
                FluidStack.OPTIONAL_STREAM_CODEC.encode(buf, r.acid);
                buf.writeVarInt(r.lubricant);
                buf.writeVarInt(r.sludge);
                buf.writeVarInt(r.energy);
                buf.writeVarInt(r.time);
                buf.writeFloat(r.corruption);
            },
            buf -> new PlantRecipe(Ingredient.CONTENTS_STREAM_CODEC.decode(buf), buf.readEnum(Stage.class), ItemStack.STREAM_CODEC.decode(buf),
                    ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf), buf.readVarInt(), FluidStack.OPTIONAL_STREAM_CODEC.decode(buf),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readFloat()));

    /** All of them, one stage after the other. */
    public static List<RecipeHolder<PlantRecipe>> all(RecipeManager recipes) {
        return recipes.getAllRecipesFor(PlantContent.ORE_PLANT_RECIPE.get()).stream()
                .sorted(Comparator.comparing((RecipeHolder<PlantRecipe> h) -> h.value().stage()).thenComparing(RecipeHolder::id)).toList();
    }

    /** The plant matches recipes itself. */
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
        return PlantContent.ORE_PLANT_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return PlantContent.ORE_PLANT_RECIPE.get();
    }

    public static final class Serializer implements RecipeSerializer<PlantRecipe> {
        @Override
        public MapCodec<PlantRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, PlantRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
