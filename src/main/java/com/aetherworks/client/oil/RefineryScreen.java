package com.aetherworks.client.oil;

import com.aetherworks.client.GuiParts;
import com.aetherworks.client.MachineScreen;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.OilPlantBlockEntity.Status;
import com.aetherworks.oil.refinery.FlareBlock;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.oil.refinery.RefineryMenu;
import com.aetherworks.oil.refinery.RefiningRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Shows the tower as it stands, with the kind of each tray. */
public class RefineryScreen extends OilScreen<RefineryMenu> {
    private static final int ROW = 4;
    private static final int CASING = 0xFF93A1AC, SHADE = 0xFF5E6A74, FRACTION = 0xFFD9A441, WASHING = 0xFF4FB4D8, CRACKING = 0xFFB34FD8;

    public RefineryScreen(RefineryMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, RefineryMenu.WIDTH, 24, 104, 122, 140, 158, 176);
    }

    @Override
    protected Component tankName(int tank) {
        return Component.translatable("gui.aetherworks.oil.empty", (tank == 0 ? OilFluids.CRUDE_OIL : RefiningRecipe.PRODUCTS.get(tank - 1)).stack(1).getHoverName());
    }

    @Override
    protected boolean isStuck(int tank) {
        return tank > 0 && tank - 1 == menu.blocked();
    }

    private List<BlockPos> blocks(char letter) {
        RefineryBlockEntity tower = menu.plant;
        return RefineryBlockEntity.PATTERN.positions(tower.getBlockPos(), tower.facing(), menu.trays(), letter);
    }

    @Override
    protected void drawing(GuiGraphics g, int x, int y) {
        if (menu.trays() == 0) {
            GuiParts.cross(g, x + DRAWING_WIDTH / 2 - 6, y + GAUGE_HEIGHT / 2 - 5);
            return;
        }
        int bottom = y + GAUGE_HEIGHT - 1, middle = x + DRAWING_WIDTH / 2;
        boolean running = menu.status() == Status.REFINING;
        row(g, middle, bottom - ROW, running && System.currentTimeMillis() / 200 % 2 == 0 ? 0xFFFF9A2E : running ? 0xFFE8842A : 0xFF6E3A22);
        int at = bottom - ROW;
        for (BlockPos pos : blocks('T')) {
            BlockState tray = menu.plant.getLevel().getBlockState(pos);
            at -= ROW;
            row(g, middle, at, tray.is(OilContent.WASHING_TRAY.get()) ? WASHING : tray.is(OilContent.CRACKING_TRAY.get()) ? CRACKING : FRACTION);
        }
        at -= ROW;
        g.fill(middle - 8, at + 1, middle + 8, at + ROW, CASING);
        BlockState top = menu.plant.getLevel().getBlockState(blocks('F').getFirst());
        if (!(top.getBlock() instanceof FlareBlock)) return;
        g.fill(middle - 1, at - 2, middle + 1, at + 1, SHADE);
        if (!top.getValue(FlareBlock.LIT)) return;
        int flicker = (int) (System.currentTimeMillis() / 120 % 3) - 1;
        g.fill(middle - 2, at - 4, middle + 2, at - 2, 0xFFE8842A);
        g.fill(middle - 1 + flicker, at - 6, middle + 1 + flicker, at - 4, 0xFFFFD24A);
    }

    /** One layer of the tower: walls left and right, and what is in the middle. */
    private static void row(GuiGraphics g, int middle, int y, int color) {
        g.fill(middle - 8, y, middle - 6, y + ROW, CASING);
        g.fill(middle + 6, y, middle + 8, y + ROW, SHADE);
        g.fill(middle - 6, y + 1, middle + 6, y + 3, color);
    }

    @Override
    protected void drawingTooltip(List<Component> lines) {
        if (menu.trays() == 0) {
            lines.add(Component.translatable("gui.aetherworks.oil.status.not_formed").withStyle(ChatFormatting.RED));
            return;
        }
        int[] trays = new int[3];
        for (BlockPos pos : blocks('T')) {
            BlockState tray = menu.plant.getLevel().getBlockState(pos);
            trays[tray.is(OilContent.CRACKING_TRAY.get()) ? 1 : tray.is(OilContent.WASHING_TRAY.get()) ? 2 : 0]++;
        }
        lines.add(Component.translatable("gui.aetherworks.oil.trays", menu.trays()));
        lines.add(count(OilContent.FRACTION_TRAY.get().getName(), trays[0], FRACTION));
        if (trays[1] > 0) lines.add(count(OilContent.CRACKING_TRAY.get().getName(), trays[1], CRACKING));
        if (trays[2] > 0) lines.add(count(OilContent.WASHING_TRAY.get().getName(), trays[2], WASHING));
        lines.add(Component.translatable("gui.aetherworks.oil.rate", "%.2f".formatted(menu.rate())).withStyle(ChatFormatting.GRAY));
        if (MachineScreen.arrowShowsRecipes) lines.add(Component.translatable("gui.aetherworks.show_recipes").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component count(Component name, int count, int color) {
        return Component.literal(count + " x ").append(name).withColor(color & 0xFFFFFF);
    }

    @Override
    protected void slotTooltip(int slot, List<Component> lines) {
        String key = "gui.aetherworks.oil." + (slot == RefineryBlockEntity.SODA ? "soda_slot" : slot == RefineryBlockEntity.COKE ? "coke_slot" : "sulfur_slot");
        lines.add(Component.translatable(key));
        lines.add(Component.translatable(key + ".hint").withStyle(ChatFormatting.GRAY));
    }
}
