package com.aetherworks.machine;

import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModContent;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.Level;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Machine recipes grouped by machine. Pipes ask about these every few ticks, so the server's grouping is kept until a data reload. */
final class MachineRecipes {
    // Only touched by the server thread. A data reload always makes a new RecipeManager.
    private static RecipeManager cachedFrom;
    private static Map<String, List<RecipeHolder<MachineRecipe>>> cached = Map.of();

    static List<RecipeHolder<MachineRecipe>> of(Level level, MachineType type) {
        RecipeManager manager = level.getRecipeManager();
        if (level.isClientSide) return group(manager).getOrDefault(type.id, List.of());
        if (manager != cachedFrom) {
            cached = group(manager);
            cachedFrom = manager;
        }
        return cached.getOrDefault(type.id, List.of());
    }

    private static Map<String, List<RecipeHolder<MachineRecipe>>> group(RecipeManager manager) {
        return manager.getAllRecipesFor(ModContent.MACHINE_RECIPE.get()).stream()
                .sorted(Comparator.comparing((RecipeHolder<MachineRecipe> h) -> h.id()))
                .collect(Collectors.groupingBy(h -> h.value().machine()));
    }

    private MachineRecipes() {}
}
