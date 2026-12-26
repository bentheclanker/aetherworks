package com.aetherworks.client.ascendant;

import com.aetherworks.corruption.CorruptionPayload;
import com.aetherworks.corruption.CorruptionStage;
import com.aetherworks.equipment.ascendant.AscendantArmorItem;
import com.aetherworks.equipment.ascendant.AscendantEffects;
import com.aetherworks.equipment.ascendant.Charge;
import com.aetherworks.equipment.ascendant.Power;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** Beside the hotbar: a gauge for each worn piece and a wing while flight is ready. Above it, how corrupted the land is. */
final class AscendantHud {
    /** Leaves room for the off hand and the attack indicator. */
    private static final int LEFT = 91 + 32, HEIGHT = 18, GAUGE = 4, GAP = 2;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final int BACKGROUND = 0xC0101820, BRASS = 0xFF6E5122, TROUGH = 0xFF26323A, TEAL = 0xFF4FE3D0, LOW = 0xFFFF6A5A, DIM = 0xFF56636A;
    /** One bit for each pixel, eight in a row. */
    private static final int[] WING = {0b00000111, 0b00011110, 0b01111100, 0b11111000, 0b01110000, 0b11100000, 0b01000000};

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator() || AscendantArmorItem.worn(player) == 0) return;
        int width = 4 + SLOTS.length * (GAUGE + GAP) + 10, x = Math.min(g.guiWidth() / 2 + LEFT, g.guiWidth() - width - 2), y = g.guiHeight() - HEIGHT - 2;
        g.fill(x, y, x + width, y + HEIGHT, BACKGROUND);
        g.renderOutline(x, y, width, HEIGHT, BRASS);
        for (int i = 0; i < SLOTS.length; i++) {
            int left = x + 3 + i * (GAUGE + GAP), bottom = y + HEIGHT - 3, full = HEIGHT - 6;
            ItemStack piece = player.getItemBySlot(SLOTS[i]);
            if (!(piece.getItem() instanceof AscendantArmorItem)) continue;
            float share = Charge.share(piece);
            int high = share <= 0 ? 0 : Math.max(1, Math.round(full * share));
            g.fill(left, bottom - full, left + GAUGE, bottom, TROUGH);
            g.fill(left, bottom - high, left + GAUGE, bottom, Charge.isEverfull(piece) ? 0xFF000000 | Charge.EVERFULL_COLOUR : share < AscendantEffects.LOW ? LOW : TEAL);
        }
        // Flight that comes from elsewhere is not the armour's.
        if (AscendantArmorItem.worn(player) == 4) {
            boolean ready = Power.FLIGHT.isActive(player), low = AscendantArmorItem.lowestShare(player) < AscendantEffects.LOW;
            // Blinks while the last of it is used up in the air.
            if (!low || !player.getAbilities().flying || player.tickCount % 10 < 6) wing(g, x + width - 11, y + 5, !ready ? DIM : low ? LOW : TEAL);
        }
        if (Power.SIGHT.isActive(player) && CorruptionPayload.received >= 1) {
            Component text = Component.translatable("hud.aetherworks.ascendant.corruption", Math.round(CorruptionPayload.received), CorruptionStage.of(CorruptionPayload.received).displayName());
            int wide = minecraft.font.width(text);
            g.drawString(minecraft.font, text, Math.min(x, g.guiWidth() - wide - 2), y - 11, 0xFFC79AF0);
        }
    }

    private static void wing(GuiGraphics g, int x, int y, int colour) {
        for (int row = 0; row < WING.length; row++) for (int column = 0; column < 8; column++)
            if ((WING[row] >> 7 - column & 1) != 0) g.fill(x + column, y + row, x + column + 1, y + row + 1, colour);
    }

    private AscendantHud() {}
}
