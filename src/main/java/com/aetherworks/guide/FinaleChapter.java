package com.aetherworks.guide;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.entity.finale.Unfinished;
import com.aetherworks.entity.finale.Unfinished.Attack;
import com.aetherworks.entity.finale.UnfinishedHand;
import com.aetherworks.finale.AscendRitual;
import com.aetherworks.finale.Crucible;
import com.aetherworks.finale.FinaleContent;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.recipe.RitualRecipe;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.Locale;

/** The chapter about the Crucible and the Unfinished. */
final class FinaleChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("finale", recipes);
        w.text("intro").heading("way").entry(FinaleContent.CRUCIBLE_KEY, "key").craft(FinaleContent.CRUCIBLE_KEY);
        for (var holder : GuideBook.rituals(recipes)) if (holder.value().effect() == RitualRecipe.Effect.ASCEND) w.elements.add(new GuideBook.Ritual(holder.id(), holder.value()));
        w.text("ritual", AscendRitual.REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20, String.format(Locale.ROOT, "%,d", AscendRitual.ENERGY))
                .text("question", Crucible.ASK_RANGE, Crucible.ASK_TICKS / 20)
                .text("rules", Math.round(Crucible.FALL_DAMAGE))
                .text(!AetherConfig.SERVER_SPEC.isLoaded() || AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.get() ? "death_kept" : "death_lost")
                .text("leaving", Crucible.EMPTY_TICKS / 20, Crucible.RESUME_TICKS / 1200);

        w.heading("fight").text("boss", Math.round(Unfinished.HEALTH * Knob.BOSS_HEALTH.get()), Math.round(Unfinished.REACH))
                .text("attacks", hit(Unfinished.BEAM_DAMAGE), hit(Unfinished.PLATE_DAMAGE), hit(Unfinished.PULSE_DAMAGE))
                .text("phase_1", Math.round(UnfinishedHand.HEALTH * Knob.BOSS_HEALTH.get()), hit(Unfinished.SLAM_DAMAGE), Attack.OPEN.recovery / 20)
                .text("phase_2", Math.round(100 * Unfinished.SECOND), Unfinished.ESSENCE_TICKS / 20, Unfinished.OPPOSITE)
                .text("phase_3", Math.round(100 * Unfinished.THIRD), Unfinished.VALVE_TICKS / 20, Unfinished.HEAT_TICKS / 20, Attack.STUNNED.recovery / 20, hit(Unfinished.BLAST_DAMAGE))
                .text("phase_4", Math.round(100 * Unfinished.LAST), Attack.COLLAPSE.windup / 20, Unfinished.FALLEN_TICKS / 20)
                .entry(PartItems.UNFINISHED_PLATE, "share").entry(PartItems.GODSPARK, "godspark").entry(FinaleContent.UNFINISHED_TROPHY, "trophy").text("again");
        return w.bind(PartItems.UNFINISHED_PLATE);
    }

    private static long hit(float base) {
        return Math.round(base * Knob.BOSS_DAMAGE.get());
    }

    private FinaleChapter() {}
}
