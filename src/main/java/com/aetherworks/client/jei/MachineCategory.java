package com.aetherworks.client.jei;

import com.aetherworks.client.GuiParts;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.machine.MachineType;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/** Recipes of one machine: tanks and slots on the left, what it makes on the right, time and aether below. */
final class MachineCategory implements IRecipeCategory<RecipeHolder<MachineRecipe>> {
    private static final int WIDTH = 150, HEIGHT = 78, SLOT = 18, ROWS = 3 * SLOT, ARROW = 24;
    private static final int TEXT = 0xFF505050;

    /** JEI's own slot background is square, so tanks use the frame from the machine screen. */
    private static final IDrawable TANK = new IDrawable() {
        @Override public int getWidth() { return 16; }
        @Override public int getHeight() { return ROWS - 2; }
        @Override public void draw(GuiGraphics g, int x, int y) { GuiParts.tank(g, x, y, 16, ROWS - 2, FluidStack.EMPTY, 1); }
    };

    private final MachineType type;
    private final IDrawable icon, arrow;

    MachineCategory(MachineType type, IGuiHelper helper) {
        this.type = type;
        this.icon = helper.createDrawableItemLike(ModBlocks.MACHINES.get(type));
        this.arrow = helper.createAnimatedRecipeArrow(60);
    }

    @Override public RecipeType<RecipeHolder<MachineRecipe>> getRecipeType() { return AetherJeiPlugin.MACHINES.get(type); }
    @Override public Component getTitle() { return ModBlocks.MACHINES.get(type).get().getName(); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return HEIGHT; }

    private int inputColumns() {
        return type.tanksIn + (type.itemsIn > 0 ? 1 : 0);
    }

    /** Left edge, chosen so that the whole machine is centred. */
    private int left() {
        int columns = inputColumns() + type.tanksOut + (type.itemsOut > 0 ? 1 : 0);
        return (WIDTH - columns * SLOT - ARROW - 12) / 2;
    }

    private int arrowX() {
        return left() + inputColumns() * SLOT + 6;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<MachineRecipe> holder, IFocusGroup focuses) {
        MachineRecipe recipe = holder.value();
        int x = left() + 1;
        for (int i = 0; i < type.tanksIn; i++, x += SLOT) {
            if (i >= recipe.fluidInputs().size()) continue;
            var wanted = recipe.fluidInputs().get(i);
            var slot = builder.addInputSlot(x, 1).setBackground(TANK, 0, 0).setFluidRenderer(wanted.amount(), false, 16, ROWS - 2);
            for (FluidStack fluid : wanted.getFluids()) slot.addFluidStack(fluid.getFluid(), fluid.getAmount());
        }
        int count = recipe.inputs().size() + (recipe.catalyst().isPresent() ? 1 : 0);
        for (int i = 0; i < recipe.inputs().size(); i++)
            builder.addInputSlot(x, slotY(count, i)).setStandardSlotBackground().addItemStacks(List.of(recipe.inputs().get(i).getItems()));
        recipe.catalyst().ifPresent(die -> builder.addSlot(RecipeIngredientRole.CATALYST, left() + type.tanksIn * SLOT + 1, slotY(count, count - 1))
                .setStandardSlotBackground().addIngredients(die)
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable("jei.aetherworks.not_used").withStyle(ChatFormatting.GRAY))));

        x = arrowX() + ARROW + 7;
        for (int i = 0; i < recipe.outputs().size(); i++)
            builder.addOutputSlot(x, slotY(recipe.outputs().size(), i)).setStandardSlotBackground().addItemStack(recipe.outputs().get(i));
        if (type.itemsOut > 0) x += SLOT;
        for (FluidStack fluid : MachineFigures.fluidOutputs(recipe)) {
            builder.addOutputSlot(x, 1).setBackground(TANK, 0, 0).setFluidRenderer(fluid.getAmount(), false, 16, ROWS - 2)
                    .addFluidStack(fluid.getFluid(), fluid.getAmount());
            x += SLOT;
        }
    }

    /** Slots are stacked in one column and centred on the arrow. */
    private static int slotY(int count, int index) {
        return 1 + (ROWS - count * SLOT) / 2 + index * SLOT;
    }

    @Override
    public void draw(RecipeHolder<MachineRecipe> holder, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        arrow.draw(g, arrowX(), (ROWS - arrow.getHeight()) / 2);
        centred(g, MachineFigures.cost(holder.value()), ROWS + 3);
        if (holder.value().corruption() > 0) centred(g, Component.translatable("jei.aetherworks.corrupts"), ROWS + 13);
    }

    private static void centred(GuiGraphics g, Component text, int y) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, text, (WIDTH - font.width(text)) / 2, y, TEXT, false);
    }
}
