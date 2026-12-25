package com.aetherworks.client.jei;

import com.aetherworks.client.belt.GhostScreen;
import com.aetherworks.client.belt.LoaderScreen;
import com.aetherworks.client.belt.SorterScreen;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Items dragged out of JEI become samples in loaders and sorters. */
final class BeltJei implements JeiFeature {
    @Override
    public void gui(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(LoaderScreen.class, new Samples<>());
        registration.addGhostIngredientHandler(SorterScreen.class, new Samples<>());
    }

    private static final class Samples<S extends GhostScreen<?>> implements IGhostIngredientHandler<S> {
        private record Sample<I>(GhostScreen<?> screen, int slot, ItemStack stack) implements Target<I> {
            @Override
            public Rect2i getArea() {
                return screen.sampleArea(slot);
            }

            @Override
            public void accept(I ingredient) {
                screen.setSample(slot, stack);
            }
        }

        @Override
        public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean start) {
            ItemStack stack = ingredient.getIngredient(VanillaTypes.ITEM_STACK).orElse(ItemStack.EMPTY);
            List<Target<I>> targets = new ArrayList<>();
            if (!stack.isEmpty()) for (int slot = 0; slot < screen.getMenu().samples().size(); slot++) targets.add(new Sample<>(screen, slot, stack));
            return targets;
        }

        @Override
        public void onComplete() {}
    }
}
