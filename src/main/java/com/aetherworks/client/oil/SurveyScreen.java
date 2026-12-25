package com.aetherworks.client.oil;

import com.aetherworks.client.GuiParts;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.oil.LeySounderItem;
import com.aetherworks.oil.SurveyPayload;
import com.aetherworks.oil.SurveyPayload.Found;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** The Ley Sounder's map, one square for each chunk with north at the top. On the right is the field under the mouse, or else the nearest. */
public class SurveyScreen extends Screen {
    private static final int CELL = 10, CHUNKS = 2 * LeySounderItem.RANGE + 1, MAP = CELL * CHUNKS;
    private static final int WIDTH = MAP + 134, HEIGHT = MAP + 28, MAP_X = 8, MAP_Y = 20, TEXT_X = MAP_X + MAP + 8, TEXT_WIDTH = WIDTH - TEXT_X - 6;

    private final SurveyPayload survey;
    private int left, top;

    public SurveyScreen(SurveyPayload survey) {
        super(Component.translatable("item.aetherworks.ley_sounder"));
        this.survey = survey;
    }

    public static void open(SurveyPayload survey) {
        Minecraft.getInstance().setScreen(new SurveyScreen(survey));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** The key that opens the inventory closes this too, as in every other window. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (super.keyPressed(key, scan, modifiers)) return true;
        if (!minecraft.options.keyInventory.matches(key, scan)) return false;
        onClose();
        return true;
    }

    @Nullable
    private Found at(int chunkX, int chunkZ) {
        for (Found field : survey.fields()) if (field.contains(chunkX, chunkZ)) return field;
        return null;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        GuiParts.panel(g, left, top, WIDTH, HEIGHT);
        int x0 = left + MAP_X, y0 = top + MAP_Y;
        g.fill(x0 - 1, y0 - 1, x0 + MAP + 1, y0 + MAP + 1, 0xFF1B2126);
        for (int x = 0; x < CHUNKS; x++) for (int z = 0; z < CHUNKS; z++) {
            Found field = at(survey.centre().x + x - LeySounderItem.RANGE, survey.centre().z + z - LeySounderItem.RANGE);
            g.fill(x0 + x * CELL, y0 + z * CELL, x0 + (x + 1) * CELL - 1, y0 + (z + 1) * CELL - 1, field == null ? 0xFF2B343C : color(field.pressure()));
            if (field != null && field.wells() > 0 && field.x() == survey.centre().x + x - LeySounderItem.RANGE && field.z() == survey.centre().z + z - LeySounderItem.RANGE)
                GuiParts.gem(g, x0 + x * CELL + 2, y0 + z * CELL + 2, 0xFFF2F4F8);
        }
        // The player's own chunk.
        int own = LeySounderItem.RANGE * CELL;
        g.renderOutline(x0 + own - 1, y0 + own - 1, CELL + 1, CELL + 1, 0xFF4FE3D0);
        g.drawString(font, title, left + MAP_X, top + 7, GuiParts.TEXT, false);
        Component north = Component.translatable("gui.aetherworks.survey.north");
        g.drawString(font, north, x0 + MAP - font.width(north), top + 9, GuiParts.TEXT, false);
    }

    /** From amber for a full field to a dull grey for an empty one. */
    private static int color(float pressure) {
        int r = Math.round(0x58 + (0xF2 - 0x58) * pressure), g = Math.round(0x50 + (0xA4 - 0x50) * pressure), b = Math.round(0x4C + (0x2E - 0x4C) * pressure);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        int x = Math.floorDiv(mouseX - left - MAP_X, CELL), z = Math.floorDiv(mouseY - top - MAP_Y, CELL);
        boolean onMap = x >= 0 && z >= 0 && x < CHUNKS && z < CHUNKS;
        Found field = onMap ? at(survey.centre().x + x - LeySounderItem.RANGE, survey.centre().z + z - LeySounderItem.RANGE) : null;
        if (field == null && !survey.fields().isEmpty()) field = survey.fields().getFirst();
        int y = top + MAP_Y;
        if (field == null) {
            y = say(g, y, Component.translatable("gui.aetherworks.survey.none"));
            say(g, y + 4, survey.distance() < 0 ? Component.translatable("gui.aetherworks.survey.nothing", LeySounderItem.FAR_RANGE)
                    : Component.translatable("gui.aetherworks.survey.nearest", survey.distance(), Component.translatable("direction.aetherworks." + AetherLensItem.DIRECTIONS[survey.direction()])));
        } else {
            y = say(g, y, field.kind().text()) + 3;
            y = say(g, y, Component.translatable("gui.aetherworks.survey.place", SectionPos.sectionToBlockCoord(field.x(), 8), SectionPos.sectionToBlockCoord(field.z(), 8))) + 3;
            y = say(g, y, Component.translatable("gui.aetherworks.oil.left", "%,d".formatted(field.left()), "%,d".formatted(field.reserve()))) + 3;
            y = say(g, y, Component.translatable("gui.aetherworks.oil.pressure", Math.round(field.pressure() * 100))) + 3;
            y = say(g, y, Component.translatable("gui.aetherworks.survey.flow", "%.1f".formatted(field.flow()))) + 3;
            y = say(g, y, Component.translatable("gui.aetherworks.survey.depth", field.depth())) + 3;
            say(g, y, Component.translatable("gui.aetherworks.oil.wells", field.wells()));
        }
    }

    /** Writes on the right and returns where the next line goes. */
    private int say(GuiGraphics g, int y, Component text) {
        g.drawWordWrap(font, text, left + TEXT_X, y, TEXT_WIDTH, GuiParts.TEXT);
        return y + font.wordWrapHeight(text, TEXT_WIDTH);
    }
}
