package com.aetherworks.gametest;

import com.aetherworks.finale.FinaleContent;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.material.PartItems;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.ritual.RitualContent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.List;

/** What the Unfinished leaves. The way to it needs ascendium, which needs a reactor. */
final class FinaleProgress implements ProgressRule {
    @Override
    public void apply(Progress progress) {
        if (!progress.has(RitualContent.ALTAR) || !progress.has(RitualContent.PEDESTAL)) return;
        boolean open = GuideBook.rituals(ServerLifecycleHooks.getCurrentServer().getRecipeManager()).stream().filter(r -> progress.allowed.test(r.id())).map(r -> r.value()).filter(r -> r.effect() == RitualRecipe.Effect.ASCEND)
                .anyMatch(r -> progress.has(r.center()) && r.pedestals().stream().allMatch(progress::has));
        if (open) progress.items.addAll(List.of(PartItems.UNFINISHED_PLATE.get(), PartItems.GODSPARK.get(), FinaleContent.UNFINISHED_TROPHY.asItem()));
    }
}
