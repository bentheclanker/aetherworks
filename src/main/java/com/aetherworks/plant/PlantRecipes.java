package com.aetherworks.plant;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The ore plant's recipes by item. Pipes ask about these every few ticks, so the server keeps them until a data reload. */
public final class PlantRecipes {
    // Only touched by the server thread. A data reload always makes a new RecipeManager.
    private static RecipeManager cachedFrom;
    private static PlantRecipes cached;

    private final Map<Item, Map<Stage, RecipeHolder<PlantRecipe>>> byItem = new HashMap<>();
    private final Set<Fluid> acids = new HashSet<>();

    private PlantRecipes(RecipeManager manager) {
        for (var holder : PlantRecipe.all(manager)) {
            PlantRecipe recipe = holder.value();
            // A barrier stands in for an empty tag.
            for (ItemStack stack : recipe.ingredient().getItems())
                if (!stack.is(Items.BARRIER)) byItem.computeIfAbsent(stack.getItem(), i -> new EnumMap<>(Stage.class)).putIfAbsent(recipe.stage(), holder);
            if (!recipe.acid().isEmpty()) acids.add(recipe.acid().getFluid());
        }
    }

    public static PlantRecipes of(Level level) {
        RecipeManager manager = level.getRecipeManager();
        // A client keeps one RecipeManager for as long as it is connected, so there is no telling when it changed.
        if (level.isClientSide) return new PlantRecipes(manager);
        if (manager != cachedFrom) {
            cached = new PlantRecipes(manager);
            cachedFrom = manager;
        }
        return cached;
    }

    boolean uses(ItemStack stack) {
        return byItem.containsKey(stack.getItem());
    }

    boolean isAcid(Fluid fluid) {
        return acids.contains(fluid);
    }

    @Nullable
    public RecipeHolder<PlantRecipe> find(ItemStack stack, Stage stage) {
        return byItem.getOrDefault(stack.getItem(), Map.of()).get(stage);
    }
}
