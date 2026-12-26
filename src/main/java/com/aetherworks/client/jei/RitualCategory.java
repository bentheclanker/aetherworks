package com.aetherworks.client.jei;

import com.aetherworks.client.GuiParts;
import com.aetherworks.client.LockClient;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.research.Entry;
import com.aetherworks.research.ResearchLocks;
import com.aetherworks.ritual.RitualContent;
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
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;

/** The altar's item in the middle, with its offerings in a ring as they stand in the world. */
final class RitualCategory implements IRecipeCategory<RecipeHolder<RitualRecipe>> {
    private static final int WIDTH = 160, RING = 94, COST_Y = 12 + RING + 2, LOCK_Y = COST_Y + 30, HEIGHT = LOCK_Y + 20;
    private static final int CENTRE_X = 48, CENTRE_Y = 12 + RING / 2, RADIUS = 37;
    private static final int TITLE = 0xFF14716B, TEXT = 0xFF505050;

    private final IDrawable icon, arrow;

    RitualCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemLike(RitualContent.ALTAR);
        arrow = helper.getRecipeArrow();
    }

    @Override public RecipeType<RecipeHolder<RitualRecipe>> getRecipeType() { return AetherJeiPlugin.RITUAL; }
    @Override public Component getTitle() { return Component.translatable("jei.aetherworks.rituals"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<RitualRecipe> holder, IFocusGroup focuses) {
        RitualRecipe recipe = holder.value();
        builder.addInputSlot(CENTRE_X - 8, CENTRE_Y - 8).setStandardSlotBackground().addIngredients(recipe.center());
        int count = recipe.pedestals().size();
        for (int i = 0; i < count; i++) {
            Ingredient offering = recipe.pedestals().get(i);
            double angle = Math.PI * 2 * i / count - Math.PI / 2;
            builder.addInputSlot(CENTRE_X - 8 + (int) Math.round(Math.cos(angle) * RADIUS), CENTRE_Y - 8 + (int) Math.round(Math.sin(angle) * RADIUS))
                    .setStandardSlotBackground().addIngredients(offering);
        }
        if (!recipe.result().isEmpty()) builder.addOutputSlot(132, CENTRE_Y - 8).setOutputSlotBackground().addItemStack(recipe.result());
    }

    @Override
    public void draw(RecipeHolder<RitualRecipe> holder, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        RitualRecipe recipe = holder.value();
        lines(g, RitualContent.ritualName(holder.id()), 0, 1, TITLE);
        if (!recipe.result().isEmpty()) arrow.draw(g, 98, CENTRE_Y - arrow.getHeight() / 2);
        lines(g, Component.translatable("guide.aetherworks.rituals.cost", recipe.aether(), GuideBook.ritualEffect(recipe)), COST_Y, 3, TEXT);
        Entry missing = LockClient.missing(holder.id());
        if (missing != null) lines(g, ResearchLocks.text(missing), LOCK_Y, 2, GuiParts.WARNING);
    }

    private static void lines(GuiGraphics g, Component text, int y, int most, int color) {
        var font = Minecraft.getInstance().font;
        for (FormattedCharSequence line : font.split(text, WIDTH)) {
            if (most-- <= 0) return;
            g.drawString(font, line, (WIDTH - font.width(line)) / 2, y, color, false);
            y += font.lineHeight + 1;
        }
    }
}
