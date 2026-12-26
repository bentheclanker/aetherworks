package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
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
                .text("nodeglass").job(MachineType.AIR_SEPARATOR, "argon").job(MachineType.CHEMICAL_REACTOR, "radiance").job(MachineType.CHEMICAL_REACTOR, "nodeglass").craft(PartItems.FOCUS_LENS);
        ascendance(w);
        w.heading("useful").text("useful_text").job(MachineType.CHEMICAL_REACTOR, "bone_meal").job(MachineType.CHEMICAL_REACTOR, "paper")
                .job(MachineType.CHEMICAL_REACTOR, "aluminum_from_clay").job(MachineType.CHEMICAL_REACTOR, "silicon_from_sand").job(MachineType.CHEMICAL_REACTOR, "graphite")
                .job(MachineType.AETHER_FORGE, "diamond").job(MachineType.INFUSER, "glowstone_dust")
                .job(MachineType.INFUSER, "enchanted_golden_apple").job(MachineType.INFUSER, "elytra");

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

    /** The chemistry of 1.0, in the order in which it can be done. */
    private static void ascendance(Writer w) {
        w.heading("far").text("far_text").job(MachineType.ALLOY_KILN, "iridium_sintered").job(MachineType.ALLOY_KILN, "empyrium_sintered")
                .text("nitric").job(MachineType.CHEMICAL_REACTOR, "nitric_acid").job(MachineType.LEACHING_VAT, "iridium")
                .text("alkahest").job(MachineType.CHEMICAL_REACTOR, "alkahest").job(MachineType.LEACHING_VAT, "empyrium")
                .heading("light").text("light_text").job(MachineType.CHEMICAL_REACTOR, "helium").job(MachineType.CENTRIFUGE, "helium").job(MachineType.ELECTROLYSER, "deuterium")
                .text("mud").job(MachineType.CHEMICAL_REACTOR, "lithium").job(MachineType.CHEMICAL_REACTOR, "boron").craft(Aetherworks.id("storage_cell_lithium"))
                .job(MachineType.ALLOY_KILN, "duralumin_lithium").job(MachineType.ALLOY_KILN, "strong_magnet_boron")
                .heading("strong").text("strong_text").job(MachineType.ALLOY_KILN, "superalloy").job(MachineType.ALLOY_KILN, "tungsten_carbide").job(MachineType.ALLOY_KILN, "silicon_carbide")
                .craft(Aetherworks.id("drill_head_carbide")).job(MachineType.CHEMICAL_REACTOR, "polyimide")
                .text("winter").job(MachineType.CHEMICAL_REACTOR, "winterbreath").job(MachineType.ALLOY_KILN, "niobium_tin").job(MachineType.ALLOY_KILN, "mirrorsteel")
                .job(MachineType.INFUSER, "superconducting_coil")
                .heading("dark").text("dark_text").job(MachineType.CHEMICAL_REACTOR, "blackfire_first").job(MachineType.CHEMICAL_REACTOR, "eclipsite")
                .text("dawnsteel").job(MachineType.AETHER_FORGE, "dawnsteel").job(MachineType.AETHER_FORGE, "heavy_aetherium").craft(PartItems.FUEL_CELL, PartItems.CONTROL_ROD)
                .heading("after").entry(ModFluids.of(AetherMaterial.AETHER_PLASMA).bucket(), "plasma").entry(metal(AetherMaterial.SPENT_AETHERIUM, Form.INGOT), "spent")
                .job(MachineType.CHEMICAL_REACTOR, "blackfire").job(MachineType.CHEMICAL_REACTOR, "heavy_aetherium_recovered")
                .text("after_text").job(MachineType.AETHER_FORGE, "ascendium").job(MachineType.CHEMICAL_REACTOR, "coronium").job(MachineType.INFUSER, "horalite")
                .text("stillgold").job(MachineType.AETHER_FORGE, "stillgold").job(MachineType.INFUSER, "starweave").job(MachineType.INFUSER, "soarstone")
                .craft(PartItems.FLIGHT_CORE, PartItems.ASCENDANT_CORE).job(MachineType.INFUSER, "chronal_upgrade")
                .heading("quintessence").text("quintessence_text").job(MachineType.CHEMICAL_REACTOR, "panacea").text("axiomite").job(MachineType.AETHER_FORGE, "axiomite");
    }

    private ChemistryChapter() {}
}
