package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.tarnish.HomewardBellItem;
import com.aetherworks.tarnish.QuietLanternBlockEntity;
import com.aetherworks.tarnish.RiftBlock;
import com.aetherworks.tarnish.RiftBlockEntity;
import com.aetherworks.tarnish.RiftCompassItem;
import com.aetherworks.tarnish.SludgeBlock;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishHazards;
import net.minecraft.world.item.crafting.RecipeManager;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The corrupted dimension: how to get there, and what waits. */
final class TarnishChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("tarnish", recipes);
        w.text("intro").craft(TarnishContent.RIFT_ANCHOR).craft(Aetherworks.id("rift_anchor_from_murkite"));
        w.heading("way").text("open", AltarBlockEntity.NODE_RANGE).text("pass", RiftBlock.WAIT / 20)
                .text("dormant", RiftBlockEntity.NODE_RANGE).text("close", RiftBlockEntity.FADING / 1200)
                .entry(TarnishContent.HOMEWARD_BELL, "bell", HomewardBellItem.TIME / 20).craft(TarnishContent.HOMEWARD_BELL);

        double often = Knob.TARNISH_HAZARDS.get();
        w.heading("land").text("corrupted", Math.round(Corruption.BELOW_BASE), Math.round(Corruption.MUTATION), Math.round(Corruption.MAX))
                .entry(TarnishContent.RUST_PLATE, "rust_flats", minutes(TarnishHazards.STORM_PAUSE_MIN / often), minutes(TarnishHazards.STORM_PAUSE_MAX / often),
                        TarnishHazards.STORM_MIN / 20, TarnishHazards.STORM_MAX / 20, plain(TarnishHazards.STORM_HURT * often), TarnishHazards.STORM_INTERVAL / 20, TarnishHazards.PIECES)
                .entry(TarnishContent.VEXALITE_CLUSTER, "weeping_spires", plain(TarnishHazards.CRYSTAL_HURT * often), TarnishHazards.WARNING / 20, TarnishHazards.ROOF)
                .entry(TarnishContent.SLUDGE_ICE, "drowned_works", plain(SludgeBlock.DAMAGE), SludgeBlock.DAMAGE_INTERVAL / 20)
                .entry(TarnishContent.HUSHWOOD_SAPLING, "quiet_wood", TarnishHazards.BRIGHTEST, Math.round(100 * TarnishHazards.NOTICED))
                .entry(TarnishContent.QUIET_LANTERN, "lantern", QuietLanternBlockEntity.RANGE).craft(TarnishContent.QUIET_LANTERN);
        w.heading("finds").entry(MaterialItems.item(AetherMaterial.MURKITE, Form.TARN_ORE), "ores").entry(ModFluids.of(AetherMaterial.ICHOR).bucket().get(), "ichor")
                .text("nodes", TarnishContent.NODE_CAPACITY - 100)
                .entry(TarnishContent.TARNSTONE, "rock").craft(TarnishContent.POLISHED_TARNSTONE, TarnishContent.TARNSTONE_BRICKS)
                .entry(TarnishContent.HUSHWOOD_LOG, "wood").craft(TarnishContent.HUSHWOOD_PLANKS).entry(TarnishContent.DEAD_CONDUIT, "scrap");
        w.heading("ruins").text("ruins_text").entry(TarnishContent.RIFT_COMPASS, "compass", RiftCompassItem.RANGE * 16, RiftCompassItem.COOLDOWN / 20).craft(TarnishContent.RIFT_COMPASS);
        return w.bind(TarnishContent.RIFT_ANCHOR);
    }

    private static String minutes(double ticks) {
        return plain(ticks / 1200);
    }

    private static String plain(double number) {
        return BigDecimal.valueOf(number).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    private TarnishChapter() {}
}
