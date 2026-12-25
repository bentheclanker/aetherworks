package com.aetherworks.guide;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.material.PartItems;
import com.aetherworks.oil.LeySounderItem;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.oil.refinery.RefiningRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.crafting.RecipeManager;

import java.math.BigDecimal;
import java.math.RoundingMode;

import static com.aetherworks.guide.GuideBook.number;

/** Finding oil, pumping it up and splitting it. */
final class OilChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("oil", recipes);
        w.text("intro");
        w.heading("find").entry(OilContent.TAR_SAND, "seep")
                .entry(OilContent.LEY_SOUNDER, "sounder", LeySounderItem.RANGE, LeySounderItem.FAR_RANGE, number(LeySounderItem.COST)).craft(OilContent.LEY_SOUNDER);

        w.heading("pumpjack").text("pumpjack_text")
                .layers(GuideBook.Layers.of(PumpjackBlockEntity.PATTERN, 0, OilContent.PUMPJACK, n -> w.say("pumpjack_layer", n)))
                .craft(OilContent.PUMPJACK, OilContent.WELL_PIPE)
                .text("ports")
                .text("drill", number((int) Math.round(Knob.ENERGY_USE.scale(PumpjackBlockEntity.DRILL_ENERGY) / Knob.MACHINE_SPEED.get())), PumpjackBlockEntity.METRES_PER_PIPE)
                .text("pump", number(Knob.ENERGY_USE.scale(PumpjackBlockEntity.PUMP_ENERGY)), Math.round(100 * (PumpjackBlockEntity.LUBRICATED - 1)))
                .text("wells");
        w.heading("deplete").text(AetherConfig.OIL_DEPLETES.get() ? "deplete_text" : "endless").text("brine").text("gas").text("blight", Math.round(Corruption.MUTATION));

        int trays = RefineryBlockEntity.MIN_TRAYS;
        w.heading("refinery").text("refinery_text", trays, RefineryBlockEntity.MAX_TRAYS);
        // One tray layer stands for all of them.
        w.layers(GuideBook.Layers.of(RefineryBlockEntity.PATTERN, 1, OilContent.REFINERY,
                n -> n == 2 ? w.say("refinery_tray", trays + 1) : w.say("refinery_layer", n == 1 ? 1 : trays + 2)));
        w.craft(PartItems.HEATING_COIL, OilContent.REFINERY, OilContent.EMBER_COIL).text("full");
        w.heading("trays").entry(OilContent.FRACTION_TRAY, "fraction", BigDecimal.valueOf(RefineryBlockEntity.SPEED * Knob.MACHINE_SPEED.get()).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
        for (var holder : RefiningRecipe.all(recipes)) {
            RefiningRecipe recipe = holder.value();
            if (!recipe.input().ingredient().test(OilFluids.CRUDE_OIL.stack(1))) continue;
            var products = recipe.outputs().stream().<Component>map(f -> w.say("amount", f.getAmount(), f.getHoverName())).toList();
            w.text("yield", recipe.minTrays(), recipe.input().amount(), ComponentUtils.formatList(products, Component.literal(", ")));
        }
        w.entry(OilContent.CRACKING_TRAY, "cracking", RefineryBlockEntity.CRACKED, RefineryBlockEntity.CRACKED_INTO)
                .entry(OilContent.WASHING_TRAY, "washing", RefineryBlockEntity.MAX_WASHING)
                .text("energy", number(Knob.ENERGY_USE.scale(RefineryBlockEntity.TRAY_ENERGY)))
                .craft(OilContent.FRACTION_TRAY, OilContent.CRACKING_TRAY, OilContent.WASHING_TRAY)
                .entry(OilContent.FLARE_STACK, "flare").craft(OilContent.FLARE_STACK);
        w.heading("essences").text("essences_text").text("essence_pumpjack").text("essence_refinery");
        return w.bind(OilFluids.CRUDE_OIL.bucket());
    }

    private OilChapter() {}
}
