package com.aetherworks.client.oil;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.oil.PumpjackMenu;
import com.aetherworks.oil.OilPlantBlockEntity.Status;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Shows the borehole on its way down to the field, and how much is left in it. */
public class PumpjackScreen extends OilScreen<PumpjackMenu> {
    /** In the order of the pumpjack's tanks. */
    private static final List<ModFluids.Entry> FLUIDS = List.of(OilFluids.LUBRICANT, OilFluids.CRUDE_OIL, OilFluids.BLIGHT_OIL, OilFluids.PETROLEUM_GAS, OilFluids.BRINE);
    /** Layers of ground from the top down: colour and height. */
    private static final int[][] GROUND = {{0xFF5D7A3A, 2}, {0xFF6E5236, 8}, {0xFF7B7B7B, 18}, {0xFF686868, 14}, {0xFF4B4B52, 18}};

    public PumpjackScreen(PumpjackMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, PumpjackMenu.WIDTH, 24, 101, 119, 137, 155);
    }

    @Override
    protected Component tankName(int tank) {
        return Component.translatable("gui.aetherworks.oil.empty", FLUIDS.get(tank).stack(1).getHoverName());
    }

    @Override
    protected void drawing(GuiGraphics g, int x, int y) {
        int top = y;
        for (int[] layer : GROUND) {
            g.fill(x, top, x + DRAWING_WIDTH, top + layer[1], layer[0]);
            top += layer[1];
        }
        int target = menu.target();
        if (target == 0) return;
        // The pocket: dark rock with the oil that is left at its bottom.
        int full = 12, left = Math.round(full * menu.pressure()), bottom = y + GAUGE_HEIGHT - 4;
        for (int row = 0; row < full; row++) {
            int in = row == 0 || row == full - 1 ? 6 : row == 1 || row == full - 2 ? 4 : 3, at = bottom - row - 1;
            g.fill(x + in, at, x + DRAWING_WIDTH - in, at + 1, row < left ? 0xFF14100E : 0xFF35353B);
            if (row == left - 1) g.fill(x + in, at, x + DRAWING_WIDTH - in, at + 1, 0xFF4A3A2C);
        }
        int middle = x + DRAWING_WIDTH / 2, deepest = bottom - full + 3, end = y + Math.round((deepest - y) * Math.min(1f, (float) menu.depth() / target));
        if (menu.depth() == 0) return;
        g.fill(middle - 2, y, middle + 2, end, 0xFF23282E);
        g.fill(middle - 1, y, middle + 1, end, 0xFFA9B4BE);
        g.fill(middle, y, middle + 1, end, 0xFF6D7883);
        // Bubbles rise while it pumps.
        if (menu.status() == Status.PUMPING) for (int i = 0; i < 4; i++) {
            int at = end - (int) ((System.currentTimeMillis() / 40 + i * 13) % Math.max(1, end - y));
            g.fill(middle - 1, at - 2, middle + 1, at, 0xFF14100E);
        }
    }

    @Override
    protected void drawingTooltip(List<Component> lines) {
        int target = menu.target();
        if (target == 0) {
            lines.add(Component.translatable("gui.aetherworks.oil.status.no_oil"));
            lines.add(Component.translatable("gui.aetherworks.oil.no_oil.hint").withStyle(ChatFormatting.GRAY));
            return;
        }
        lines.add(Component.translatable("gui.aetherworks.oil.depth", menu.depth(), target));
        if (menu.reserve() == 0) return;
        lines.add(Component.translatable("gui.aetherworks.oil.left", count(menu.left()), count(menu.reserve())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.aetherworks.oil.pressure", Math.round(menu.pressure() * 100)).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.aetherworks.oil.rate", "%.2f".formatted(menu.rate())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("gui.aetherworks.oil.wells", menu.wells()).withStyle(ChatFormatting.GRAY));
    }

    @Override
    protected void slotTooltip(int slot, List<Component> lines) {
        lines.add(Component.translatable("gui.aetherworks.oil.pipe_slot"));
        lines.add(Component.translatable("gui.aetherworks.oil.pipe_slot.hint", PumpjackBlockEntity.METRES_PER_PIPE).withStyle(ChatFormatting.GRAY));
    }
}
