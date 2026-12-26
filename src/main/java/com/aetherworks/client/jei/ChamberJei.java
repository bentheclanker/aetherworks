package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.Order;
import com.aetherworks.client.chamber.ChamberScreen;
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
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.List;

/** What can be done with a node in the Node Engineering Chamber. */
final class ChamberJei implements JeiFeature {
    static final RecipeType<Order> CHAMBER = RecipeType.create(Aetherworks.MODID, "node_chamber", Order.class);

    @Override
    public void categories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ChamberCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addRecipes(CHAMBER, Order.all());
    }

    @Override
    public void catalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ChamberContent.CHAMBER, CHAMBER);
    }

    @Override
    public void gui(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(ChamberScreen.class, new IGuiContainerHandler<ChamberScreen>() {
            /** Keeps JEI's item list off the upgrade tab. */
            @Override
            public List<Rect2i> getGuiExtraAreas(ChamberScreen screen) {
                return List.of(screen.tabArea());
            }

            /** The arrow has a tooltip of its own while the chamber works, so JEI must not draw a second one over it. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(ChamberScreen screen, double mouseX, double mouseY) {
                return List.of(new IGuiClickableArea() {
                    @Override public Rect2i getArea() { return ChamberScreen.arrow(); }
                    @Override public boolean isTooltipEnabled() { return !screen.getMenu().running(); }
                    @Override public void onClick(IFocusFactory focuses, IRecipesGui gui) { gui.showTypes(List.of(CHAMBER)); }
                });
            }
        });
    }
}
