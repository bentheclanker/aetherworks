package com.aetherworks.client.jei;

import com.aetherworks.client.GuiParts;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.refinery.RefiningRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;

/** What a refinery makes of a batch, for each number of fraction trays that makes a difference. */
final class RefiningCategory implements IRecipeCategory<RecipeHolder<RefiningRecipe>> {
    private static final int WIDTH = 160, TANK = 16, TANK_HEIGHT = 40, ARROW_X = 28, OUT_X = 62;
    private static final int TEXT = 0xFF505050;

    private static final IDrawable FRAME = new IDrawable() {
        @Override public int getWidth() { return TANK; }
        @Override public int getHeight() { return TANK_HEIGHT; }
        @Override public void draw(GuiGraphics g, int x, int y) { GuiParts.tank(g, x, y, TANK, TANK_HEIGHT, FluidStack.EMPTY, 1); }
    };

    private final IDrawable icon, arrow;

    RefiningCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemLike(OilContent.REFINERY);
        arrow = helper.createAnimatedRecipeArrow(60);
    }

    @Override public RecipeType<RecipeHolder<RefiningRecipe>> getRecipeType() { return OilJei.REFINING; }
    @Override public Component getTitle() { return OilContent.REFINERY.get().getName(); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return TANK_HEIGHT + 26; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RefiningRecipe> holder, IFocusGroup focuses) {
        RefiningRecipe recipe = holder.value();
        int full = recipe.input().amount();
        var in = builder.addInputSlot(6, 2).setBackground(FRAME, 0, 0).setFluidRenderer(full, false, TANK, TANK_HEIGHT);
        for (FluidStack fluid : recipe.input().getFluids()) in.addFluidStack(fluid.getFluid(), full);
        // Every tank shows its share of the batch, so the heights can be compared.
        for (FluidStack fluid : recipe.outputs())
            builder.addOutputSlot(OUT_X + 19 * RefiningRecipe.product(fluid), 2).setBackground(FRAME, 0, 0).setFluidRenderer(full, false, TANK, TANK_HEIGHT)
                    .addFluidStack(fluid.getFluid(), fluid.getAmount());
    }

    @Override
    public void draw(RecipeHolder<RefiningRecipe> holder, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, ARROW_X, 2 + (TANK_HEIGHT - arrow.getHeight()) / 2);
        centred(g, Component.translatable("jei.aetherworks.min_trays", holder.value().minTrays()), TANK_HEIGHT + 6);
        if (holder.value().corruption() > 0) centred(g, Component.translatable("jei.aetherworks.corrupts"), TANK_HEIGHT + 16);
    }

    private static void centred(GuiGraphics g, Component text, int y) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, text, (WIDTH - font.width(text)) / 2, y, TEXT, false);
    }
}
