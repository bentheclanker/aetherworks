package com.aetherworks.client.ascendant;

import com.aetherworks.client.GuiParts;
import com.aetherworks.equipment.ascendant.Power;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.Map;

/** Switches for the powers of the armour that is worn. The game goes on meanwhile. */
final class PowersScreen extends Screen {
    private static final int WIDTH = 176, ROW = 22, TOP = 22, SWITCH = 44;

    private final Map<Power, Button> buttons = new EnumMap<>(Power.class);
    private int left, top;

    PowersScreen() {
        super(Component.translatable("gui.aetherworks.ascendant.title"));
    }

    private static int height() {
        return TOP + Power.values().length * ROW + 6;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - height()) / 2;
        buttons.clear();
        for (Power power : Power.values()) {
            Button button = Button.builder(Component.empty(), b -> AscendantClient.send(power.ordinal())).bounds(left + WIDTH - SWITCH - 8, top + TOP + power.ordinal() * ROW, SWITCH, 18)
                    .tooltip(Tooltip.create(Component.translatable("tooltip.aetherworks.ascendant.power." + power.id()))).build();
            buttons.put(power, addRenderableWidget(button));
        }
        tick();
    }

    private ItemStack piece(Power power) {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getItemBySlot(power.slot);
    }

    /** The server answers by changing the piece, so the buttons always show what is true. */
    @Override
    public void tick() {
        buttons.forEach((power, button) -> {
            ItemStack piece = piece(power);
            button.active = power.isOn(piece);
            button.setMessage(!button.active ? Component.literal("-") : Component.translatable("gui.aetherworks.ascendant." + (power.isSwitchedOff(piece) ? "off" : "on")));
        });
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        GuiParts.panel(g, left, top, WIDTH, height());
        g.drawString(font, title, left + 8, top + 8, GuiParts.TEXT, false);
        for (Power power : Power.values()) {
            int y = top + TOP + power.ordinal() * ROW;
            GuiParts.slot(g, left + 8, y + 1);
            ItemStack piece = piece(power);
            if (power.isOn(piece)) g.renderItem(piece, left + 8, y + 1);
            g.drawString(font, power.label(), left + 30, y + 5, power.isOn(piece) ? GuiParts.TEXT : 0xFF8B8B8B, false);
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        boolean own = AscendantClient.POWERS.matches(key, scan) && AscendantClient.POWERS.getKeyModifier().isActive(null);
        if (own || minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
