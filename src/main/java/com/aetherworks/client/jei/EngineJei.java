package com.aetherworks.client.jei;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.GuiParts;
import com.aetherworks.client.MachineScreen;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.guide.EngineFuels;
import com.aetherworks.guide.EngineFuels.Fuel;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.machine.MachineType;
import com.aetherworks.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Collection;
import java.util.List;

/** What the Fuel Engine burns. */
final class EngineJei implements JeiFeature {
    private static final RecipeType<Fuel> TYPE = RecipeType.create(Aetherworks.MODID, "engine_fuel", Fuel.class);

    @Override
    public void categories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new Category(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void recipes(IRecipeRegistration registration, RecipeManager recipes) {
        registration.addRecipes(TYPE, EngineFuels.all());
    }

    @Override
    public void catalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModBlocks.MACHINES.get(MachineType.FUEL_ENGINE), TYPE);
    }

    /** The flame in the engine's own screen. */
    @Override
    public void gui(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(MachineScreen screen, double mouseX, double mouseY) {
                return screen.getMenu().type != MachineType.FUEL_ENGINE ? List.of()
                        : List.of(IGuiClickableArea.createBasic(MachineScreen.ARROW_X, MachineScreen.ARROW_Y, GuiParts.FLAME_SIZE, GuiParts.FLAME_SIZE + 2, TYPE));
            }
        });
    }

    /** The fuel on the left and what a bucket of it gives beside it. */
    private static final class Category implements IRecipeCategory<Fuel> {
        private static final int WIDTH = 160, HEIGHT = 48, TEXT_X = 44, TEXT = 0xFF505050;

        private final IDrawable icon;

        Category(IGuiHelper helper) {
            icon = helper.createDrawableItemLike(ModBlocks.MACHINES.get(MachineType.FUEL_ENGINE));
        }

        @Override public RecipeType<Fuel> getRecipeType() { return TYPE; }
        @Override public Component getTitle() { return ModBlocks.MACHINES.get(MachineType.FUEL_ENGINE).get().getName(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return WIDTH; }
        @Override public int getHeight() { return HEIGHT; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Fuel fuel, IFocusGroup focuses) {
            var fluid = fuel.bucket();
            builder.addInputSlot(2, (HEIGHT - 16) / 2).setStandardSlotBackground().setFluidRenderer(1000, false, 16, 16).addFluidStack(fluid.getFluid(), fluid.getAmount());
        }

        @Override
        public void draw(Fuel fuel, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
            GuiParts.flame(g, 24, (HEIGHT - GuiParts.FLAME_SIZE) / 2, 1);
            int y = lines(g, Component.translatable("jei.aetherworks.engine.bucket", "%,d".formatted(fuel.aether())), 1);
            y = lines(g, Component.translatable("jei.aetherworks.engine.speed", "%,d".formatted(fuel.output()), MachineFigures.decimal(fuel.ticks() / 20.0)), y);
            if (fuel.corruption() > 0 && Corruption.enabled())
                lines(g, Component.translatable("jei.aetherworks.engine.corruption", MachineFigures.decimal(fuel.corruption())), y);
        }

        private static int lines(GuiGraphics g, Component text, int y) {
            var font = Minecraft.getInstance().font;
            for (var line : font.split(text, WIDTH - TEXT_X)) {
                g.drawString(font, line, TEXT_X, y, TEXT, false);
                y += font.lineHeight;
            }
            return y;
        }
    }
}
