package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Builds one machine recipe. Its static methods are shorthand that every class with recipes imports. */
final class Job {
    private final MachineType machine;
    private final int time, energy;
    private final List<SizedIngredient> inputs = new ArrayList<>();
    private final List<SizedFluidIngredient> fluidInputs = new ArrayList<>();
    private final List<ItemStack> outputs = new ArrayList<>();
    private final List<FluidStack> fluidOutputs = new ArrayList<>();
    private Optional<Ingredient> catalyst = Optional.empty();
    private float corruption;

    Job(MachineType machine, int time, int energy) {
        this.machine = machine;
        this.time = time;
        this.energy = energy;
    }

    Job input(Ingredient ingredient, int count) {
        inputs.add(new SizedIngredient(ingredient, count));
        return this;
    }

    Job catalyst(ItemLike item) {
        catalyst = Optional.of(Ingredient.of(item));
        return this;
    }

    Job fluid(FluidStack fluid) {
        fluidInputs.add(SizedFluidIngredient.of(fluid));
        return this;
    }

    Job output(ItemLike item, int count) {
        outputs.add(new ItemStack(item, count));
        return this;
    }

    Job output(FluidStack fluid) {
        fluidOutputs.add(fluid);
        return this;
    }

    Job corruption(float amount) {
        corruption = amount;
        return this;
    }

    void save(RecipeOutput out, String name) {
        out.accept(Aetherworks.id(machine.id + "/" + name),
                new MachineRecipe(machine.id, inputs, catalyst, fluidInputs, outputs, fluidOutputs, time, energy, corruption), null);
    }

    // ---- Shorthand ----

    static Job job(MachineType machine, int time, int energy) {
        return new Job(machine, time, energy);
    }

    /** Ingredient for one form of a material, from any mod where that is safe. An ore always stands for every kind of its ore block. */
    static Ingredient in(AetherMaterial m, Form form) {
        // Steel and voidsteel, for example, may only be made in the Aether Forge, so another mod's version must not turn into ours.
        return m.exactOnly() && !form.isOreBlock() ? Ingredient.of(MaterialItems.item(m, form)) : Ingredient.of(form.itemTag(m));
    }

    static Block machine(MachineType type) {
        return ModBlocks.MACHINES.get(type).get();
    }

    static ShapedRecipeBuilder shaped(ItemLike result, int count, String... rows) {
        var builder = ShapedRecipeBuilder.shaped(RecipeCategory.MISC, result, count);
        for (String row : rows) builder.pattern(row);
        return builder;
    }

    /** Saved under the name of what it makes. */
    static void save(RecipeOutput out, ShapedRecipeBuilder builder, ItemLike unlock) {
        builder.unlockedBy("has_" + DataGen.name(unlock), DataGen.has(unlock)).save(out, Aetherworks.id(DataGen.name(builder.getResult())));
    }

    /** F is the Machine Frame. */
    static ShapedRecipeBuilder machineShape(MachineType type, String... rows) {
        return shaped(machine(type), 1, rows).define('F', ModBlocks.MACHINE_FRAME);
    }

    static Ingredient shard(Essence e) {
        return Ingredient.of(ModItems.essenceShard(e));
    }

    /** The usual infusion, with that much Liquid Aether. */
    static Job infusion(int liquidAether) {
        return job(MachineType.INFUSER, 200, 50).corruption(0.5f).fluid(ModFluids.LIQUID_AETHER.stack(liquidAether));
    }
}
