package com.aetherworks.guide;

import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.craft.Blueprints;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.craft.ForemanBlockEntity;
import com.aetherworks.archive.craft.JobData;
import com.aetherworks.archive.craft.MakerBlockEntity;
import com.aetherworks.archive.craft.PlanningCoreBlockEntity;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.Upgrades;
import net.minecraft.world.item.crafting.RecipeManager;

/** Blueprints and jobs. */
final class CraftChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        return new GuideBook.Writer("autocrafting", recipes).text("intro")
                .heading("writing").entry(CraftContent.BLUEPRINT, "blueprint").text("substitutes").craft(CraftContent.BLUEPRINT)
                .heading("makers")
                .entry(CraftContent.ASSEMBLER, "assembler", MakerBlockEntity.SLOTS, Math.max(1, Math.round(Blueprints.CRAFT_TIME / Knob.CRAFT_SPEED.get())), Knob.ARCHIVE_POWER.scale(Blueprints.CRAFT_POWER), cost(MakerBlockEntity.UPKEEP))
                .text("speed", Upgrades.PER_SLOT)
                .entry(CraftContent.FOREMAN, "foreman", MakerBlockEntity.SLOTS, cost(MakerBlockEntity.UPKEEP)).text("conduits").text("machine", ForemanBlockEntity.MAX_SETS).text("several")
                .craft(CraftContent.ASSEMBLER, CraftContent.FOREMAN)
                .heading("ordering").text("plan")
                .entry(CraftContent.PLANNING_CORE, "planning_core", JobData.BASE_JOBS, JobData.MAX_JOBS, cost(PlanningCoreBlockEntity.UPKEEP)).craft(CraftContent.PLANNING_CORE)
                .text("stock", JobBoard.MAX_STOCK)
                .heading("trouble").text("cancel").text("broken").text("elsewhere").text("abandon", JobData.SILENCE / 20).text("restart")
                .bind(CraftContent.BLUEPRINT);
    }

    private static String cost(int upkeep) {
        return MachineFigures.decimal(upkeep * Knob.ARCHIVE_POWER.get());
    }

    private CraftChapter() {}
}
