package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.oil.OilScreen;
import com.aetherworks.client.oil.PumpjackScreen;
import com.aetherworks.client.oil.RefineryScreen;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.refinery.RefiningRecipe;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.List;

/** Refining, and where the things come from that no recipe shows. */
final class OilJei implements JeiFeature {
    static final RecipeType<RecipeHolder<RefiningRecipe>> REFINING = RecipeType.createRecipeHolderType(Aetherworks.id("refining"));

    @Override
    public void categories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new RefiningCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addRecipes(REFINING, RefiningRecipe.all(recipes));
        info(registration, OilFluids.CRUDE_OIL, "crude_oil");
        info(registration, OilFluids.BRINE, "brine");
        info(registration, OilFluids.BLIGHT_OIL, "blight_oil");
        registration.addIngredientInfo(OilContent.TAR_SAND, Component.translatable("jei.aetherworks.tar_sand"));
        registration.addIngredientInfo(OilContent.CRACKING_TRAY, Component.translatable("jei.aetherworks.cracking_tray"));
        registration.addIngredientInfo(OilContent.WASHING_TRAY, Component.translatable("jei.aetherworks.washing_tray"));
    }

    private static void info(IRecipeRegistration registration, ModFluids.Entry fluid, String key) {
        Component text = Component.translatable("jei.aetherworks." + key);
        registration.addIngredientInfo(fluid.stack(1000), NeoForgeTypes.FLUID_STACK, text);
        registration.addItemStackInfo(new ItemStack(fluid.bucket().get()), text);
    }

    @Override
    public void catalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(OilContent.REFINERY, REFINING);
        registration.addRecipeCatalyst(OilContent.FRACTION_TRAY, REFINING);
    }

    @Override
    public void gui(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PumpjackScreen.class, new Handler<>());
        registration.addGuiContainerHandler(RefineryScreen.class, new Handler<>() {
            /** The drawing of the tower. It has a tooltip of its own, so JEI must not draw a second one over it. */
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(RefineryScreen screen, double mouseX, double mouseY) {
                return List.of(new IGuiClickableArea() {
                    @Override public Rect2i getArea() { return OilScreen.drawingArea(); }
                    @Override public boolean isTooltipEnabled() { return false; }
                    @Override public void onClick(IFocusFactory focuses, IRecipesGui gui) { gui.showTypes(List.of(REFINING)); }
                });
            }
        });
    }

    /** Keeps JEI's item list off the upgrade tab. */
    private static class Handler<T extends OilScreen<?>> implements IGuiContainerHandler<T> {
        @Override
        public List<Rect2i> getGuiExtraAreas(T screen) {
            return List.of(screen.tabArea());
        }
    }
}
