package com.aetherworks.guide;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.Meltdowns;
import com.aetherworks.reactor.ReactorAlarm;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.reactor.ReactorModel;
import net.minecraft.world.item.crafting.RecipeManager;

import static com.aetherworks.guide.GuideBook.number;
import static com.aetherworks.guide.MachineFigures.decimal;

/** The Aether Reactor: how to build it, how to run it, and how to stop it in time. */
final class ReactorChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("reactor", recipes);
        var layers = GuideBook.Layers.of(ReactorBlockEntity.PATTERN, 0, ReactorContent.REACTOR, n -> w.say("layer", n));
        String power = whole(ReactorModel.POWER * Knob.REACTOR_OUTPUT.get());
        w.text("intro", power).heading("build").text("build_text", layers.width(), ReactorBlockEntity.MAX_PORTS).layers(layers)
                .craft(ReactorContent.REACTOR, ReactorContent.CASING, ReactorContent.WINDOW, ReactorContent.CORE, ReactorContent.COIL, ReactorContent.VENT, ReactorContent.PORT).text("ports");
        w.heading("fuel").text("fuel_text", ReactorModel.CELLS, whole(ReactorModel.CELL_ENERGY * Knob.REACTOR_OUTPUT.get()), ReactorBlockEntity.SPENT_PER_CELL).craft(PartItems.FUEL_CELL);
        w.heading("rods").text("rods_text", power, decimal(ReactorModel.HEATING * Knob.REACTOR_HEAT.get()), whole(ReactorBlockEntity.ENERGY))
                .text("plasma", ReactorModel.PLASMA_ROD, whole(ReactorModel.PLASMA * 20))
                .text("boost", decimal(ReactorModel.BOOST_FLOW * 20), Math.round(100 * (ReactorModel.BOOST_POWER - 1)), Math.round(100 * (ReactorModel.BOOST_HEAT - 1)));

        w.heading("coolant").text("water", decimal(ReactorModel.WATER_FLOW * ReactorModel.WATER_COOLING), whole(ReactorModel.WATER_FLOW), safeWithWater())
                .text("winterbreath", decimal(ReactorModel.WINTERBREATH_FLOW * ReactorModel.WINTERBREATH_COOLING), decimal(ReactorModel.WINTERBREATH_FLOW * 20))
                .text("start", ReactorModel.PLASMA_ROD);
        w.heading("warnings").text("warm", whole(ReactorModel.WARM)).text("alarm", whole(ReactorModel.ALARM), ReactorAlarm.SIREN, ReactorAlarm.MESSAGE)
                .text("critical", whole(ReactorModel.CRITICAL), ReactorBlockEntity.STEAM_RANGE)
                .text("countdown", whole(ReactorModel.MAX_HEAT), ReactorModel.COUNTDOWN / 20, ReactorAlarm.COUNTDOWN);
        w.heading("stop").text("stop_text", whole(ReactorModel.SAVED)).text("afterheat")
                .entry(ReactorContent.QUENCH_CHARGE, "quench", whole(ReactorModel.QUENCHED), whole(ReactorModel.WARM)).craft(ReactorContent.QUENCH_CHARGE);

        w.heading("damage").text(AetherConfig.REACTOR_MELTDOWN.get() ? "damage_text" : "damage_text_none", whole(ReactorModel.ALARM)).text("unloaded");
        w.heading("meltdown");
        int range = (int) Meltdowns.DAMAGE_RANGE;
        if (!AetherConfig.REACTOR_MELTDOWN.get()) w.text("meltdown_none");
        else if (!AetherConfig.REACTOR_BLOCK_DAMAGE.get()) w.text("meltdown_soft", range);
        else w.text("meltdown_full", Meltdowns.blastRadius(), range);
        w.entry(ReactorContent.RUINED_CORE, "ruined_core").entry(ReactorContent.CORE_REPAIR, "repair").craft(ReactorContent.CORE_REPAIR);

        w.heading("redstone").text("redstone_rods", ReactorBlockEntity.ROD_STEP).text("redstone_alarm", ReactorBlockEntity.signal(ReactorModel.Stage.ALARM), ReactorBlockEntity.signal(ReactorModel.Stage.CRITICAL))
                .text("redstone_read");
        return w.bind(ReactorContent.REACTOR);
    }

    /** The setting at which water alone keeps a full reactor from getting warm. */
    private static int safeWithWater() {
        double cooling = ReactorModel.WATER_FLOW * ReactorModel.WATER_COOLING + ReactorModel.PASSIVE_LOSS * ReactorModel.WARM / ReactorModel.MAX_HEAT;
        return Math.min(ReactorModel.SAFE_ROD, (int) (100 * Math.sqrt(cooling / (ReactorModel.HEATING * Knob.REACTOR_HEAT.get()))));
    }

    private static String whole(double value) {
        return number((int) Math.round(value));
    }

    private ReactorChapter() {}
}
