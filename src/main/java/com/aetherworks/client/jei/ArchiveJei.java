package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.KeyFilter;
import com.aetherworks.client.archive.ConnectorScreen;
import com.aetherworks.client.archive.FilterScreen;
import com.aetherworks.client.archive.ShelfScreen;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/** Items and fluids dragged out of JEI become samples in shelves, Intakes, Dispatchers and Annexes. */
@JeiPlugin
public final class ArchiveJei implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return Aetherworks.id("archive");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(ShelfScreen.class, new Samples<>());
        registration.addGhostIngredientHandler(ConnectorScreen.class, new Samples<>());
    }

    private static final class Samples<S extends FilterScreen<?>> implements IGhostIngredientHandler<S> {
        private record Sample<I>(FilterScreen<?> screen, int slot, ArchiveKey key) implements Target<I> {
            @Override
            public Rect2i getArea() {
                return screen.sampleArea(slot);
            }

            @Override
            public void accept(I ingredient) {
                screen.setSample(slot, key);
            }
        }

        @Override
        public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean start) {
            ArchiveKey item = ingredient.getIngredient(VanillaTypes.ITEM_STACK).map(ArchiveKey::of).orElse(null);
            ArchiveKey key = item != null ? item : ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).map(ArchiveKey::of).orElse(null);
            List<Target<I>> targets = new ArrayList<>();
            if (key != null) for (int slot = 0; slot < KeyFilter.SIZE; slot++) targets.add(new Sample<>(screen, slot, key));
            return targets;
        }

        @Override
        public void onComplete() {}
    }
}
