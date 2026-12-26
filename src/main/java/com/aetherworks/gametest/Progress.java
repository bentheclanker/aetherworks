package com.aetherworks.gametest;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.node.Essence;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.RitualContent;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Everything that can be had in a survival world, worked out one step at a time. */
final class Progress {
    final Set<Item> items = new HashSet<>();
    final Set<Fluid> fluids = new HashSet<>();
    private final List<ProgressRule> rules;
    /** Which recipes and rituals may be used. Those that wait for research can be left out. */
    final Predicate<ResourceLocation> allowed;

    Progress(List<ProgressRule> rules) {
        this(rules, id -> true);
    }

    Progress(List<ProgressRule> rules, Predicate<ResourceLocation> allowed) {
        this.rules = rules;
        this.allowed = allowed;
    }

    /** Returns whether anything new was reached. */
    boolean step(Iterable<RecipeHolder<?>> recipes, HolderLookup.Provider registries) {
        int before = items.size() + fluids.size();
        for (RecipeHolder<?> holder : recipes) {
            Recipe<?> recipe = holder.value();
            if (!allowed.test(holder.id())) continue;
            if (recipe instanceof MachineRecipe job) machine(job);
            else if (recipe instanceof RitualRecipe ritual) ritual(ritual);
            else if (!recipe.isSpecial() && !recipe.getIngredients().isEmpty() && recipe.getIngredients().stream().allMatch(this::has)) add(recipe.getResultItem(registries));
        }
        if (has(ModBlocks.MACHINES.get(MachineType.NODE_TAP))) {
            fluids.add(ModFluids.LIQUID_AETHER.source().get());
            for (Essence essence : Essence.values()) items.add(ModItems.essenceShard(essence));
        }
        for (ProgressRule rule : rules) rule.apply(this);
        for (var fluid : ModFluids.all()) {
            if (fluids.contains(fluid.source().get())) items.add(fluid.bucket().get());
        }
        return items.size() + fluids.size() > before;
    }

    private void machine(MachineRecipe job) {
        boolean ready = ModBlocks.MACHINES.entrySet().stream().anyMatch(e -> e.getKey().id.equals(job.machine()) && has(e.getValue()))
                && job.inputs().stream().allMatch(i -> Stream.of(i.getItems()).anyMatch(this::has))
                && job.catalyst().map(this::has).orElse(true)
                && job.fluidInputs().stream().allMatch(f -> Stream.of(f.getFluids()).anyMatch(s -> fluids.contains(s.getFluid())));
        if (!ready) return;
        job.outputs().forEach(this::add);
        job.fluidOutputs().forEach(f -> fluids.add(f.getFluid()));
    }

    private void ritual(RitualRecipe ritual) {
        if (!has(RitualContent.ALTAR) || !has(RitualContent.PEDESTAL) || !has(ModItems.WRENCH)
                || !has(ritual.center()) || !ritual.pedestals().stream().allMatch(this::has)) return;
        add(ritual.result());
        if (ritual.effect() == RitualRecipe.Effect.SUMMON) items.add(ModItems.HOLLOW_CORE.get());
    }

    void add(ItemStack stack) {
        if (!stack.isEmpty()) items.add(stack.getItem());
    }

    boolean has(Ingredient ingredient) {
        return ingredient.isEmpty() || Stream.of(ingredient.getItems()).anyMatch(this::has);
    }

    boolean has(ItemLike item) {
        return has(new ItemStack(item));
    }

    /** A barrier stands in for an empty tag. */
    boolean has(ItemStack stack) {
        return items.contains(stack.getItem()) || !stack.is(Items.AIR) && !stack.is(Items.BARRIER) && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("minecraft");
    }
}
