package com.aetherworks.client.jei;

import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.Operation;
import com.aetherworks.chamber.Order;
import com.aetherworks.client.GuiParts;
import com.aetherworks.config.Knob;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.guide.MachineFigures;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** One order of the chamber, shown with plain nodes of a common size. */
final class ChamberCategory implements IRecipeCategory<Order> {
    private static final int WIDTH = 160, TANK = 16, TANK_HEIGHT = 34, SLOT = 18, ARROW_X = 108, OUT_X = 138;
    private static final int TEXT = 0xFF505050;

    private static final IDrawable FRAME = new IDrawable() {
        @Override public int getWidth() { return TANK; }
        @Override public int getHeight() { return TANK_HEIGHT; }
        @Override public void draw(GuiGraphics g, int x, int y) { GuiParts.tank(g, x, y, TANK, TANK_HEIGHT, FluidStack.EMPTY, 1); }
    };

    private final IDrawable icon, arrow;

    ChamberCategory(IGuiHelper helper) {
        icon = helper.createDrawableItemLike(ChamberContent.CHAMBER);
        arrow = helper.createAnimatedRecipeArrow(60);
    }

    @Override public RecipeType<Order> getRecipeType() { return ChamberJei.CHAMBER; }
    @Override public Component getTitle() { return ChamberContent.CHAMBER.get().getName(); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return WIDTH; }
    @Override public int getHeight() { return TANK_HEIGHT + 48; }

    /** A node that the order can be done with. */
    private static NodeContents first(Order order) {
        NodeContents node = NodeContents.DEFAULT;
        if (order.operation() == Operation.MEND) return node.asDegraded();
        return order.operation() == Operation.RESHAPE && order.type() == node.type() ? node.withType(NodeType.VOLATILE) : node;
    }

    @Nullable
    private static NodeContents second(Order order) {
        return order.operation() == Operation.MERGE ? NodeContents.DEFAULT : null;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, Order order, IFocusGroup focuses) {
        Operation operation = order.operation();
        NodeContents a = first(order), b = second(order);
        builder.addInputSlot(4, 1).setStandardSlotBackground().addItemStack(NodeJarItem.filled(a));
        if (b != null) builder.addInputSlot(4 + SLOT, 1).setStandardSlotBackground().addItemStack(NodeJarItem.filled(b));
        List<ItemStack> reagents = order.reagents(b);
        for (int i = 0; i < reagents.size(); i++) builder.addInputSlot(4 + i * SLOT, 1 + SLOT + 1).setStandardSlotBackground().addItemStack(reagents.get(i));
        List<FluidStack> fluids = new ArrayList<>(List.of(ModFluids.LIQUID_AETHER.stack(operation.liquidAether), ModFluids.of(AetherMaterial.STILLWATER).stack(operation.stillwater())));
        if (operation.radiance > 0) fluids.add(ModFluids.of(AetherMaterial.RADIANCE).stack(operation.radiance));
        for (int i = 0; i < fluids.size(); i++)
            builder.addInputSlot(46 + i * 19, 2).setBackground(FRAME, 0, 0).setFluidRenderer(fluids.get(i).getAmount(), false, TANK, TANK_HEIGHT)
                    .addFluidStack(fluids.get(i).getFluid(), fluids.get(i).getAmount());
        builder.addOutputSlot(OUT_X, 10).setStandardSlotBackground().addItemStack(NodeJarItem.filled(order.result(a, b)));
    }

    @Override
    public void draw(Order order, IRecipeSlotsView slots, GuiGraphics g, double mouseX, double mouseY) {
        Operation operation = order.operation();
        arrow.draw(g, ARROW_X, 2 + (TANK_HEIGHT - arrow.getHeight()) / 2);
        centred(g, operation.text(), TANK_HEIGHT + 6);
        // As the chamber works with the settings of this world.
        double time = Math.max(1, Math.round(operation.time / Knob.MACHINE_SPEED.get()));
        centred(g, Component.translatable("guide.aetherworks.job", MachineFigures.decimal(time / 20), "%,d".formatted(Math.round(time * operation.energy * Knob.ENERGY_USE.get()))), TANK_HEIGHT + 16);
        centred(g, Component.translatable("jei.aetherworks.node_chamber.risk", MachineFigures.decimal(order.risk(first(order), second(order)))), TANK_HEIGHT + 26);
        centred(g, Component.translatable("jei.aetherworks.node_chamber.larger"), TANK_HEIGHT + 36);
    }

    private static void centred(GuiGraphics g, Component text, int y) {
        var font = Minecraft.getInstance().font;
        g.drawString(font, text, (WIDTH - font.width(text)) / 2, y, TEXT, false);
    }
}
