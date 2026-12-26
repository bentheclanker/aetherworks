package com.aetherworks.guide;

import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.Mishap;
import com.aetherworks.chamber.NodeChamberBlockEntity;
import com.aetherworks.chamber.Operation;
import com.aetherworks.chamber.Order;
import com.aetherworks.config.Knob;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.structure.Plant;
import net.minecraft.world.item.crafting.RecipeManager;

import static com.aetherworks.guide.GuideBook.number;

/** The Node Engineering Chamber. */
final class ChamberChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("chamber", recipes);
        var layers = GuideBook.Layers.of(NodeChamberBlockEntity.PATTERN, 0, ChamberContent.CHAMBER, n -> w.say("layer", n));
        long casings = layers.layers().stream().flatMap(l -> l.cells().stream()).filter(s -> s.is(ChamberContent.CASING.asItem())).count();
        w.text("intro", number(NodeContents.ABSOLUTE_MAX)).heading("build").text("build_text", NodeChamberBlockEntity.MAX_PORTS, casings).layers(layers)
                .craft(ChamberContent.CHAMBER, ChamberContent.CASING, ChamberContent.FOCUS, ChamberContent.WINDOW, ChamberContent.PORT);
        w.heading("supplies").text("supplies_text", number(NodeChamberBlockEntity.ENERGY), number(NodeChamberBlockEntity.LIQUID_AETHER), number(NodeChamberBlockEntity.STILLWATER),
                number(NodeChamberBlockEntity.RADIANCE));

        w.heading("operations").text("operations_text")
                .entry(MaterialItems.item(AetherMaterial.AETHERIUM, Form.PLATE), "merge", Order.MERGE_PERCENT, Order.AETHER_PERCENT, Order.CAPACITY_PER_PLATE)
                .entry(MaterialItems.item(AetherMaterial.VEXALITE, Form.CRYSTAL), "grow", Order.GROWTH)
                .entry(MaterialItems.item(AetherMaterial.HOLLOWITE, Form.CRYSTAL), "reshape")
                .entry(Order.mote(Essence.UMBRA), "shift", Order.SHIFT)
                .entry(MaterialItems.item(AetherMaterial.AETHERIUM, Form.PLATE), "mend");
        for (Operation operation : Operation.values()) cost(w, operation);

        w.heading("risk").text("risk_text", risk(Operation.MERGE.risk), risk(Operation.RESHAPE.risk), risk(Operation.GROW.risk), risk(Operation.MEND.risk),
                        risk(Order.RISK_PER_STEP), number(Order.RISK_STEP), number(Order.RISK_STEP), risk(Order.RISK_TROUBLED), Order.MAX_RISK)
                .text("mishap_text", Mishap.DEGRADED.share, Mishap.VOLATILE.share, Mishap.TAINTED.share, MachineFigures.decimal(Mishap.CORRUPTION * Knob.CORRUPTION_GAIN.get()));
        w.heading("breaking").text("breaking_text");
        w.heading("essences").text("essences_text", Order.RISK_ESSENCE, Plant.NODE_CHAMBER.uses());
        return w.bind(ChamberContent.CHAMBER);
    }

    /** With the settings of this world, but without upgrades. */
    private static void cost(GuideBook.Writer w, Operation operation) {
        int time = Math.max(1, (int) Math.round(operation.time / Knob.MACHINE_SPEED.get())), energy = (int) Math.round(operation.energy * Knob.ENERGY_USE.get());
        String seconds = MachineFigures.decimal(time / 20.0), aether = "%,d".formatted((long) time * energy), liquid = number(operation.liquidAether), coolant = number(operation.stillwater());
        if (operation.radiance > 0) w.text("cost_radiance", operation.text(), seconds, aether, liquid, coolant, number(operation.radiance));
        else w.text("cost", operation.text(), seconds, aether, liquid, coolant);
    }

    private static String risk(int points) {
        return MachineFigures.decimal(points * Knob.CHAMBER_RISK.get());
    }

    private ChamberChapter() {}
}
