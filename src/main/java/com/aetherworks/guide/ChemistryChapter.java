package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.Form;
import com.aetherworks.material.Leaching;
import com.aetherworks.material.PartItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

import static com.aetherworks.guide.GuideBook.*;

/** Gases, acids, plastics and engine fuels. */
final class ChemistryChapter {
    static Chapter build(RecipeManager recipes) {
        Writer w = new Writer("chemistry", recipes);
        w.text("intro").text("gases").text("land")
                .heading("first").text("gasket").job(MachineType.ALLOY_KILN, "rubber_from_slime").craft(PartItems.RUBBER_GASKET)
                .entry(machine(MachineType.CHEMICAL_REACTOR), "reactor")
                .entry(machine(MachineType.ELECTROLYSER), "electrolyser").job(MachineType.ELECTROLYSER, "water")
                .entry(machine(MachineType.AIR_SEPARATOR), "separator").job(MachineType.AIR_SEPARATOR, "air")
                .craft(machine(MachineType.CHEMICAL_REACTOR), machine(MachineType.ELECTROLYSER), machine(MachineType.AIR_SEPARATOR))
                .text("one_job").text("full");

        w.heading("acid").text("acid_text").job(MachineType.CHEMICAL_REACTOR, "sulfuric_acid")
                .text("leach", dustPerRawLeached(recipes), dustPerRaw(recipes, true)).craft(machine(MachineType.LEACHING_VAT)).job(MachineType.LEACHING_VAT, "iron")
                .text("aqua").job(MachineType.CHEMICAL_REACTOR, "aqua_aetheris").text("byproducts");
        for (Leaching leaching : Leaching.ALL)
            for (var byproduct : leaching.byproducts())
                w.entry(metal(byproduct.metal(), Form.NUGGET), "byproduct", byproduct.nuggets(), Leaching.CRUSHED, leaching.ore().displayName.toLowerCase(java.util.Locale.ROOT));
        w.text("spill");

        w.heading("salt").text("salt_text").job(MachineType.ELECTROLYSER, "brine").job(MachineType.CENTRIFUGE, "sea_salt").job(MachineType.CENTRIFUGE, "brine")
                .heading("hot").text("hot_text").job(MachineType.CHEMICAL_REACTOR, "titanium_dust").job(MachineType.ALLOY_KILN, "titanium").job(MachineType.CHEMICAL_REACTOR, "tungsten")
                .text("stainless").job(MachineType.ALLOY_KILN, "stainless_steel").craft(PartItems.AETHER_MOTOR, machine(MachineType.CENTRIFUGE), PartItems.DRILL_HEAD)
                .heading("magic").text("magic_text").job(MachineType.CHEMICAL_REACTOR, "resonant_silicon").job(MachineType.CHEMICAL_REACTOR, "sludge_recovery")
                .heading("plastic").text("plastic_text").craft(PartItems.CATALYST_BED).job(MachineType.CHEMICAL_REACTOR, "ethylene").job(MachineType.CHEMICAL_REACTOR, "ethylene_from_gas")
                .job(MachineType.CHEMICAL_REACTOR, "polyethylene").job(MachineType.CHEMICAL_REACTOR, "rubber").job(MachineType.CHEMICAL_REACTOR, "gloam_resin")
                .job(MachineType.CHEMICAL_REACTOR, "circuit_board").craft(PartItems.ETCHED_CIRCUIT, PartItems.RESONANT_CIRCUIT, PartItems.MEMBRANE, PartItems.STORAGE_CELL)
                .heading("rare").text("rare_text").text("monazite").job(MachineType.CHEMICAL_REACTOR, "hydrochloric_acid").job(MachineType.LEACHING_VAT, "monazite")
                .job(MachineType.ALLOY_KILN, "strong_magnet").craft(Aetherworks.id("aether_motor_magnet"), Aetherworks.id("catalyst_bed_platinum"))
                .text("solder").job(MachineType.ALLOY_KILN, "solder")
                .heading("electronics").text("electronics_text").job(MachineType.CHEMICAL_REACTOR, "gallium_nitride").job(MachineType.CHEMICAL_REACTOR, "epoxy")
                .job(MachineType.CHEMICAL_REACTOR, "polyvinyl").job(MachineType.INFUSER, "sealed_board").craft(PartItems.LOGIC_CORE, PartItems.DISPLAY_PANEL)
                .craft(Aetherworks.id("aether_conduit_polyvinyl")).text("data").job(MachineType.INFUSER, "data_matrix")
                .heading("motes").text("motes_text").job(MachineType.INFUSER, "ember_mote").text("motes_use").job(MachineType.CHEMICAL_REACTOR, "stillwater")
                .job(MachineType.INFUSER, "aetherweave").craft(Aetherworks.id("pipe_filter_weave")).job(MachineType.ALLOY_KILN, "hallowbrass")
                .heading("tarnish").text("tarnish_text").job(MachineType.CHEMICAL_REACTOR, "miasma").job(MachineType.CHEMICAL_REACTOR, "vexalite").job(MachineType.INFUSER, "mnemosite")
                .text("hollowite").job(MachineType.LEACHING_VAT, "ichor").job(MachineType.ELECTROLYSER, "ichor")
                .text("murkite").job(MachineType.ALLOY_KILN, "murkite_sintered").job(MachineType.AETHER_FORGE, "murksteel").job(MachineType.ALLOY_KILN, "chimesilver")
                .text("nodeglass").job(MachineType.AIR_SEPARATOR, "argon").job(MachineType.CHEMICAL_REACTOR, "radiance").job(MachineType.CHEMICAL_REACTOR, "nodeglass").craft(PartItems.FOCUS_LENS)
                .heading("useful").text("useful_text").job(MachineType.CHEMICAL_REACTOR, "bone_meal").job(MachineType.CHEMICAL_REACTOR, "paper")
                .job(MachineType.CHEMICAL_REACTOR, "aluminum_from_clay").job(MachineType.CHEMICAL_REACTOR, "silicon_from_sand").job(MachineType.CHEMICAL_REACTOR, "graphite")
                .job(MachineType.AETHER_FORGE, "diamond").job(MachineType.INFUSER, "glowstone_dust");

        w.heading("engine").text("engine_text").craft(machine(MachineType.FUEL_ENGINE));
        for (EngineFuels.Fuel fuel : EngineFuels.all()) {
            ItemStack bucket = new ItemStack(fuel.bucket().getFluid().getBucket());
            Component name = fuel.bucket().getHoverName();
            w.elements.add(new Entry(bucket, name, w.say("fuel", number(fuel.aether()), number(fuel.output()))));
        }
        return w.job(MachineType.CHEMICAL_REACTOR, "phlogiston").text("no_water_power").text("steel")
                .job(MachineType.AETHER_FORGE, "steel_phlogiston").job(MachineType.AETHER_FORGE, "steel_coke")
                .bind(machine(MachineType.CHEMICAL_REACTOR));
    }

    private ChemistryChapter() {}
}
