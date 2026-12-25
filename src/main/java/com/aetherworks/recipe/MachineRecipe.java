package com.aetherworks.recipe;

import com.aetherworks.registry.ModContent;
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
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;
import java.util.Optional;

/**
 * One recipe format shared by every processing machine.
 *
 * @param machine      id of the machine that runs it, e.g. "crusher"
 * @param inputs       consumed items, in any order
 * @param catalyst     item that must sit in the machine's last input slot and is not consumed (press dies)
 * @param fluidInputs  consumed fluids; entry N goes in input tank N
 * @param time         base duration in ticks
 * @param energy       base aether used per tick
 * @param corruption   corruption released on completion
 */
public record MachineRecipe(String machine, List<SizedIngredient> inputs, Optional<Ingredient> catalyst,
                            List<SizedFluidIngredient> fluidInputs, List<ItemStack> outputs, List<FluidStack> fluidOutputs,
                            int time, int energy, float corruption) implements Recipe<RecipeInput> {

    public static final MapCodec<MachineRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("machine").forGetter(MachineRecipe::machine),
            SizedIngredient.FLAT_CODEC.listOf().optionalFieldOf("inputs", List.of()).forGetter(MachineRecipe::inputs),
            Ingredient.CODEC_NONEMPTY.optionalFieldOf("catalyst").forGetter(MachineRecipe::catalyst),
            SizedFluidIngredient.FLAT_CODEC.listOf().optionalFieldOf("fluid_inputs", List.of()).forGetter(MachineRecipe::fluidInputs),
            ItemStack.CODEC.listOf().optionalFieldOf("outputs", List.of()).forGetter(MachineRecipe::outputs),
            FluidStack.CODEC.listOf().optionalFieldOf("fluid_outputs", List.of()).forGetter(MachineRecipe::fluidOutputs),
            Codec.intRange(1, 72000).fieldOf("time").forGetter(MachineRecipe::time),
            Codec.intRange(0, 100000).fieldOf("energy").forGetter(MachineRecipe::energy),
            Codec.FLOAT.optionalFieldOf("corruption", 0f).forGetter(MachineRecipe::corruption)
    ).apply(i, MachineRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, r) -> {
                buf.writeUtf(r.machine);
                SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, r.inputs);
                ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC).encode(buf, r.catalyst);
                SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, r.fluidInputs);
                ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, r.outputs);
                FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()).encode(buf, r.fluidOutputs);
                buf.writeVarInt(r.time);
                buf.writeVarInt(r.energy);
                buf.writeFloat(r.corruption);
            },
            buf -> new MachineRecipe(buf.readUtf(),
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC).decode(buf),
                    SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    ItemStack.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    FluidStack.STREAM_CODEC.apply(ByteBufCodecs.list()).decode(buf),
                    buf.readVarInt(), buf.readVarInt(), buf.readFloat()));

    /** Machines match recipes themselves, because slot and tank rules do not fit RecipeInput. */
    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return getResultItem(registries).copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return outputs.isEmpty() ? ItemStack.EMPTY : outputs.get(0);
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.MACHINE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModContent.MACHINE_RECIPE.get();
    }

    public static final class Serializer implements RecipeSerializer<MachineRecipe> {
        @Override
        public MapCodec<MachineRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
