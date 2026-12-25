package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.belt.BeltBlock;
import com.aetherworks.belt.BeltContent;
import com.aetherworks.belt.BeltPath;
import com.aetherworks.belt.Pile;
import com.aetherworks.registry.ModItems;
import net.minecraft.world.item.crafting.RecipeManager;

/** Conveyor belts and what works with them. */
final class BeltChapter {
    /** Piles that fit on one belt. */
    private static final int PILES = 4;

    static GuideBook.Chapter build(RecipeManager recipes) {
        return new GuideBook.Writer("belts", recipes).text("intro")
                .entry(BeltContent.BELT, "conveyor", blocks(BeltBlock.SPEED), items(BeltBlock.SPEED))
                .entry(BeltContent.FAST_BELT, "fast", blocks(BeltBlock.FAST), items(BeltBlock.FAST))
                .craft(Aetherworks.id("conveyor_belt"), Aetherworks.id("conveyor_belt_from_rubber"), Aetherworks.id("fast_conveyor_belt"))
                .heading("laying").text("placing").text("corners").entry(ModItems.WRENCH, "slopes").text("riding")
                .heading("joining").text("ends").entry(BeltContent.LOADER, "loader").text("loader_settings").craft(BeltContent.LOADER)
                .heading("sharing").entry(BeltContent.SPLITTER, "splitter").entry(BeltContent.SORTER, "sorter").craft(BeltContent.SPLITTER, BeltContent.SORTER)
                .bind(BeltContent.BELT);
    }

    private static String blocks(int speed) {
        return Float.toString(20f * speed / BeltPath.LENGTH);
    }

    private static String items(int speed) {
        return MachineFigures.decimal(20.0 * speed / BeltPath.LENGTH * PILES * Pile.MAX);
    }

    private BeltChapter() {}
}
