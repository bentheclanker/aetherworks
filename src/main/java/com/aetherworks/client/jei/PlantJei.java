package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.plant.OrePlantScreen;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.List;

/** What the ore plant makes of each ore in each stage. */
final class PlantJei implements JeiFeature {
    static final RecipeType<RecipeHolder<PlantRecipe>> ORE_PLANT = RecipeType.createRecipeHolderType(Aetherworks.id("ore_plant"));

    @Override
    public void categories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new OrePlantCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addRecipes(ORE_PLANT, PlantRecipe.all(recipes));
    }

    @Override
    public void catalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(PlantContent.ORE_PLANT, ORE_PLANT);
        registration.addRecipeCatalyst(PlantContent.ORE_DRUM, ORE_PLANT);
        registration.addRecipeCatalyst(PlantContent.SLURRY_DRUM, ORE_PLANT);
        registration.addRecipeCatalyst(PlantContent.LEACHING_RACK, ORE_PLANT);
    }

    @Override
    public void gui(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(OrePlantScreen.class, new IGuiContainerHandler<OrePlantScreen>() {
            /** Keeps JEI's item list off the upgrade tab. */
            @Override
            public List<Rect2i> getGuiExtraAreas(OrePlantScreen screen) {
                return List.of(screen.tabArea());
            }

            /** The arrows of the lanes. They have a tooltip of their own, so JEI must not draw a second one over it. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(OrePlantScreen screen, double mouseX, double mouseY) {
                return OrePlantScreen.arrows().stream().<IGuiClickableArea>map(area -> new IGuiClickableArea() {
                    @Override public Rect2i getArea() { return area; }
                    @Override public boolean isTooltipEnabled() { return false; }
                    @Override public void onClick(IFocusFactory focuses, IRecipesGui gui) { gui.showTypes(List.of(ORE_PLANT)); }
                }).toList();
            }
        });
    }
}
