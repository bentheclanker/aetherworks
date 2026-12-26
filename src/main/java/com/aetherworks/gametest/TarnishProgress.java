package com.aetherworks.gametest;

import com.aetherworks.fluid.ModFluids;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.tarnish.TarnishContent;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.util.List;

/** What the Tarnish gives besides its ores, such as ichor from pools and crystal clusters. */
final class TarnishProgress implements ProgressRule {
    /** Whether the way there can be opened with what was reached so far. */
    static boolean isOpen(Progress progress) {
        if (!progress.has(RitualContent.ALTAR) || !progress.has(RitualContent.PEDESTAL)) return false;
        return GuideBook.rituals(ServerLifecycleHooks.getCurrentServer().getRecipeManager()).stream().filter(r -> progress.allowed.test(r.id())).map(r -> r.value()).filter(r -> r.effect() == RitualRecipe.Effect.OPEN_RIFT)
                .anyMatch(r -> progress.has(r.center()) && r.pedestals().stream().allMatch(progress::has));
    }

    @Override
    public void apply(Progress progress) {
        if (!isOpen(progress)) return;
        // An axe strips the log; no recipe does.
        for (ItemLike found : List.<ItemLike>of(TarnishContent.TARNSTONE, TarnishContent.DEEP_TARNSTONE, TarnishContent.RUST_PLATE, TarnishContent.ASH_SOIL, TarnishContent.SLUDGE_ICE,
                TarnishContent.HUSHWOOD_LOG, TarnishContent.STRIPPED_HUSHWOOD_LOG, TarnishContent.HUSHWOOD_LEAVES, TarnishContent.HUSHWOOD_SAPLING, TarnishContent.VEXALITE_CLUSTER, TarnishContent.DEAD_CONDUIT,
                MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), TarnishContent.HOMEWARD_BELL, Items.CRYING_OBSIDIAN)) progress.items.add(found.asItem());
        progress.fluids.add(ModFluids.of(AetherMaterial.ICHOR).source().get());
    }
}
