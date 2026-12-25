package com.aetherworks.client.jei;

import com.aetherworks.client.GuiParts;
import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.plant.PlantRecipe;
import com.aetherworks.plant.Stage;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.stream.Stream;

/** Two ores in one stage of the ore plant, because the byproducts only come out even with two. */
final class OrePlantCategory implements IRecipeCategory<RecipeHolder<PlantRecipe>> {
    private static final int WIDTH = 160, TANK = 16, TANK_HEIGHT = 34, SLOT = 18, ORES = 2, IN_X = 4, ARROW_X = 64, OUT_X = 96, SLUDGE_X = 138;
    private static final int TEXT = 0xFF505050;

    private static final IDrawable FRAME = new IDrawable() {
        @Override public int getWidth() { return TANK; }
        @Override public int getHeight() { return TANK_HEIGHT; }
        @Override public void draw(GuiGraphics g, int x, int y) { GuiParts.tank(g, x, y, TANK, TANK_HEIGHT, FluidStack.EMPTY, 1); }
    };

    private final IDrawable icon, arrow;

    OrePlantCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemLike(PlantContent.ORE_PLANT);
        arrow = helper.createAnimatedRecipeArrow(60);
    }

    @Override public RecipeType<RecipeHolder<PlantRecipe>> getRecipeType() { return PlantJei.ORE_PLANT; }
    @Override public Component getTitle() { return PlantContent.ORE_PLANT.get().getName(); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return TANK_HEIGHT + 38; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<PlantRecipe> holder, IFocusGroup focuses) {
        PlantRecipe r = holder.value();
        builder.addInputSlot(IN_X, 10).setStandardSlotBackground().addItemStacks(Stream.of(r.ingredient().getItems()).map(s -> s.copyWithCount(ORES)).toList());
        if (r.lubricant() > 0) tank(builder.addInputSlot(IN_X + 19, 2), OilFluids.LUBRICANT.stack(r.lubricant() * ORES));
        if (r.water() > 0) tank(builder.addInputSlot(IN_X + 38, 2), new FluidStack(Fluids.WATER, r.water() * ORES));
        else if (!r.acid().isEmpty()) tank(builder.addInputSlot(IN_X + 38, 2), r.acid().copyWithAmount(r.acid().getAmount() * ORES));

        // As the plant would make them with the settings of this world.
        int dust = r.result().getCount() * ORES;
        if (r.stage() != Stage.CRUSH) dust = Math.max(1, (int) (dust * Knob.SLURRY_YIELD.get() + 1e-6));
        builder.addOutputSlot(OUT_X, r.byproducts().isEmpty() ? 10 : 1).setStandardSlotBackground().addItemStack(r.result().copyWithCount(dust));
        List<ItemStack> more = r.byproducts();
        for (int i = 0; i < more.size(); i++) builder.addOutputSlot(OUT_X + i % 2 * SLOT, 1 + SLOT + i / 2 * SLOT).setStandardSlotBackground().addItemStack(more.get(i));
        int sludge = (int) (r.sludge() * ORES * Knob.SLUDGE_AMOUNT.get());
        if (sludge > 0) tank(builder.addOutputSlot(SLUDGE_X, 2), ModFluids.SLUDGE.stack(sludge));
    }

    private static void tank(IRecipeSlotBuilder slot, FluidStack fluid) {
        slot.setBackground(FRAME, 0, 0).setFluidRenderer(fluid.getAmount(), false, TANK, TANK_HEIGHT).addFluidStack(fluid.getFluid(), fluid.getAmount());
    }

    @Override
    public void draw(RecipeHolder<PlantRecipe> holder, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        PlantRecipe r = holder.value();
        arrow.draw(g, ARROW_X, 2 + (TANK_HEIGHT - arrow.getHeight()) / 2);
        centred(g, r.stage().text(), TANK_HEIGHT + 6);
        String seconds = MachineFigures.decimal(Math.max(1, Math.round(r.time() / Knob.MACHINE_SPEED.get())) / 20.0);
        centred(g, Component.translatable("jei.aetherworks.ore_plant.batch", seconds), TANK_HEIGHT + 16);
        double energy = r.energy() * Knob.ENERGY_USE.get() / Knob.MACHINE_SPEED.get();
        centred(g, Component.translatable("jei.aetherworks.ore_plant.energy", "%,d".formatted(Math.round(energy))), TANK_HEIGHT + 26);
    }

    private static void centred(GuiGraphics g, Component text, int y) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, text, (WIDTH - font.width(text)) / 2, y, TEXT, false);
    }
}
