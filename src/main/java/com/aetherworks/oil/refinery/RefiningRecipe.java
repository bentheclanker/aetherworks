package com.aetherworks.oil.refinery;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.OilContent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.Comparator;
import java.util.List;

/**
 * One batch in a refinery. Of all recipes for a fluid, the one that asks for the most trays the tower has is used.
 *
 * @param input      fluid for a batch
 * @param minTrays   fraction trays needed
 * @param outputs    any of {@link #PRODUCTS}, each at most once
 * @param corruption corruption released by a batch
 */
public record RefiningRecipe(SizedFluidIngredient input, int minTrays, List<FluidStack> outputs, float corruption) implements Recipe<RecipeInput> {
    /** What a refinery has tanks for, lightest first. */
    public static final List<ModFluids.Entry> PRODUCTS = List.of(OilFluids.PETROLEUM_GAS, OilFluids.NAPHTHA, OilFluids.DIESEL, OilFluids.LUBRICANT, OilFluids.RESIDUE);

    /** Which product a fluid is, or -1. */
    public static int product(FluidStack fluid) {
        for (int i = 0; i < PRODUCTS.size(); i++) if (fluid.is(PRODUCTS.get(i).source().get())) return i;
        return -1;
    }

    private static final Codec<List<FluidStack>> OUTPUTS = FluidStack.CODEC.listOf(1, PRODUCTS.size()).validate(list -> {
        for (FluidStack fluid : list) if (product(fluid) < 0) return DataResult.error(() -> "A refinery has no tank for " + fluid.getFluid());
        return list.stream().mapToInt(RefiningRecipe::product).distinct().count() == list.size() ? DataResult.success(list) : DataResult.error(() -> "A product is listed twice");
    });

    public static final MapCodec<RefiningRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            SizedFluidIngredient.FLAT_CODEC.fieldOf("input").forGetter(RefiningRecipe::input),
            Codec.intRange(1, RefineryBlockEntity.MAX_TRAYS).fieldOf("min_trays").forGetter(RefiningRecipe::minTrays),
            OUTPUTS.fieldOf("outputs").forGetter(RefiningRecipe::outputs),
            Codec.floatRange(0, 100).optionalFieldOf("corruption", 0f).forGetter(RefiningRecipe::corruption)
    ).apply(i, RefiningRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RefiningRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedFluidIngredient.STREAM_CODEC, RefiningRecipe::input, ByteBufCodecs.VAR_INT, RefiningRecipe::minTrays,
            FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()), RefiningRecipe::outputs, ByteBufCodecs.FLOAT, RefiningRecipe::corruption, RefiningRecipe::new);

    /** All of them, fewest trays first. */
    public static List<RecipeHolder<RefiningRecipe>> all(RecipeManager recipes) {
        return recipes.getAllRecipesFor(OilContent.REFINING.get()).stream()
                .sorted(Comparator.comparingInt((RecipeHolder<RefiningRecipe> h) -> h.value().minTrays()).thenComparing(RecipeHolder::id)).toList();
    }

    /** The refinery matches recipes itself. */
    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return OilContent.REFINING_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return OilContent.REFINING.get();
    }

    public static final class Serializer implements RecipeSerializer<RefiningRecipe> {
        @Override
        public MapCodec<RefiningRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RefiningRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
