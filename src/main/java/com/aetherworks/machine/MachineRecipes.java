package com.aetherworks.machine;

import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModContent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Machine recipes grouped by machine, and what each machine can use. Pipes ask about these every few ticks, so the
 * server keeps them until a data reload.
 */
final class MachineRecipes {
    private static final MachineRecipes NONE = new MachineRecipes(List.of());

    // Only touched by the server thread. A data reload always makes a new RecipeManager.
    private static RecipeManager cachedFrom;
    private static Map<String, MachineRecipes> cached = Map.of();

    final List<RecipeHolder<MachineRecipe>> recipes;
    /** Items that are used up, and items for the catalyst slot. No recipe looks at an item's components. */
    private final Set<Item> ingredients = new HashSet<>(), catalysts = new HashSet<>();
    /** Fluids for each input tank. */
    private final List<Set<Fluid>> fluids = new ArrayList<>();

    private MachineRecipes(List<RecipeHolder<MachineRecipe>> recipes) {
        this.recipes = recipes;
        for (var holder : recipes) {
            MachineRecipe recipe = holder.value();
            for (var input : recipe.inputs()) add(ingredients, input.ingredient());
            recipe.catalyst().ifPresent(catalyst -> add(catalysts, catalyst));
            for (int tank = 0; tank < recipe.fluidInputs().size(); tank++) {
                if (fluids.size() <= tank) fluids.add(new HashSet<>());
                for (FluidStack fluid : recipe.fluidInputs().get(tank).getFluids()) fluids.get(tank).add(fluid.getFluid());
            }
        }
    }

    /** A barrier stands in for an empty tag. */
    private static void add(Set<Item> items, Ingredient ingredient) {
        for (ItemStack stack : ingredient.getItems()) if (!stack.is(Items.BARRIER)) items.add(stack.getItem());
    }

    boolean uses(ItemStack stack, boolean asCatalyst) {
        return (asCatalyst ? catalysts : ingredients).contains(stack.getItem());
    }

    boolean uses(FluidStack fluid, int tank) {
        return tank < fluids.size() && fluids.get(tank).contains(fluid.getFluid());
    }

    static MachineRecipes of(Level level, MachineType type) {
        RecipeManager manager = level.getRecipeManager();
        // A client keeps one RecipeManager for as long as it is connected, so there is no telling when it changed.
        if (level.isClientSide) return new MachineRecipes(sorted(manager).stream().filter(h -> h.value().machine().equals(type.id)).toList());
        if (manager != cachedFrom) {
            Map<String, MachineRecipes> found = new HashMap<>();
            sorted(manager).stream().collect(Collectors.groupingBy(h -> h.value().machine())).forEach((machine, recipes) -> found.put(machine, new MachineRecipes(recipes)));
            cached = found;
            cachedFrom = manager;
        }
        return cached.getOrDefault(type.id, NONE);
    }

    private static List<RecipeHolder<MachineRecipe>> sorted(RecipeManager manager) {
        return manager.getAllRecipesFor(ModContent.MACHINE_RECIPE.get()).stream().sorted(Comparator.comparing((RecipeHolder<MachineRecipe> h) -> h.id())).toList();
    }
}
