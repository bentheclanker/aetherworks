package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.Leaching;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.datagen.Steps.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/**
 * Everything the chemical machines make. A fluid must always enter a machine by the same tank, which is its place among
 * the fluids of the recipe, or pipes would block the machine. MaterialTests checks that.
 */
final class ChemistryData implements FeatureData {
    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        leaching(out);
        splitting(out);
        reactions(out);
        plastics(out);
        rareReactions(out);
        kiln(out);
        infusing(out);
        rareInfusing(out);
        farReactions(out);
        aetherReactions(out);
        farInfusing(out);
    }

    private static FluidStack fluid(AetherMaterial m, int amount) {
        return ModFluids.of(m).stack(amount);
    }

    private static FluidStack water(int amount) {
        return new FluidStack(Fluids.WATER, amount);
    }

    private static Item stuff(AetherMaterial m, Form form) {
        return MaterialItems.item(m, form);
    }

    /** Four dust from each raw ore instead of three, with other metals and without sludge. */
    private static void leaching(RecipeOutput out) {
        for (Leaching l : Leaching.ALL) {
            Job job = job(MachineType.LEACHING_VAT, 320, 40).corruption(0.2f).input(in(l.ore(), CRUSHED), Leaching.CRUSHED).fluid(fluid(l.acid(), Leaching.ACID))
                    .output(ModFluids.CLEAN.get(l.ore()).stack(Leaching.SLURRY));
            for (var byproduct : l.byproducts()) job.output(stuff(byproduct.metal(), NUGGET), byproduct.nuggets());
            job.save(out, l.ore().id);
        }
        job(MachineType.LEACHING_VAT, 320, 40).corruption(0.2f).input(in(MONAZITE, DUST), 4).fluid(fluid(HYDROCHLORIC_ACID, 400)).output(stuff(NEODYMIUM, NUGGET), 4)
                .output(stuff(THORIUM, NUGGET), 2).save(out, "monazite");
        job(MachineType.LEACHING_VAT, 320, 60).corruption(1).input(in(HOLLOWITE, CRYSTAL), 2).fluid(fluid(AQUA_AETHERIS, 500)).output(fluid(ICHOR, 1000)).save(out, "ichor");
    }

    private static void splitting(RecipeOutput out) {
        job(MachineType.AIR_SEPARATOR, 100, 30).output(fluid(NITROGEN, 400)).output(fluid(OXYGEN, 100)).save(out, "air");
        job(MachineType.AIR_SEPARATOR, 200, 40).catalyst(stuff(ZEPHYRITE, CRYSTAL)).output(fluid(ARGON, 200)).output(fluid(OXYGEN, 100)).save(out, "argon");

        // Hydrogen is never a fuel: with every upgrade, splitting water would cost less than burning it gives.
        job(MachineType.ELECTROLYSER, 200, 40).catalyst(stuff(IRON, ROD)).fluid(water(1000)).output(fluid(HYDROGEN, 1000)).output(fluid(OXYGEN, 500)).save(out, "water");
        job(MachineType.ELECTROLYSER, 200, 40).corruption(0.1f).catalyst(stuff(COPPER, PLATE)).input(in(SALT, DUST), 4).fluid(water(1000))
                .output(stuff(CAUSTIC_SODA, DUST), 2).output(stuff(MAGNESIUM, NUGGET), 2).output(fluid(HYDROGEN, 500)).output(fluid(CHLORINE, 500)).save(out, "brine");
        job(MachineType.ELECTROLYSER, 200, 40).corruption(0.5f).catalyst(stuff(SILVER, WIRE)).fluid(fluid(ICHOR, 500)).output(fluid(MIASMA, 500)).save(out, "ichor");

        // Heavy water is rare, so it takes four buckets. Platinum tells it from the light kind.
        job(MachineType.ELECTROLYSER, 800, 60).catalyst(stuff(PLATINUM, PLATE)).fluid(water(4000)).output(fluid(DEUTERIUM, 100)).output(fluid(OXYGEN, 2000)).save(out, "deuterium");

        job(MachineType.CENTRIFUGE, 100, 30).fluid(OilFluids.BRINE.stack(2000)).output(stuff(SALT, DUST), 3).output(stuff(MAGNESIUM, NUGGET), 1)
                .output(stuff(LITHIUM, NUGGET), 1).save(out, "brine");
        job(MachineType.CENTRIFUGE, 200, 40).fluid(OilFluids.PETROLEUM_GAS.stack(2000)).output(fluid(HELIUM, 50)).save(out, "helium");
        job(MachineType.CENTRIFUGE, 200, 20).fluid(water(1000)).output(stuff(SALT, DUST), 1).save(out, "sea_salt");
        job(MachineType.CENTRIFUGE, 200, 40).corruption(1).fluid(OilFluids.BLIGHT_OIL.stack(1000)).output(ModItems.essenceShard(Essence.UMBRA), 1)
                .output(OilFluids.CRUDE_OIL.stack(800)).save(out, "blight_oil");
        // Looked up by name, because tar sand belongs to the oil package.
        BuiltInRegistries.ITEM.getOptional(Aetherworks.id("tar_sand")).ifPresent(tar -> job(MachineType.CENTRIFUGE, 120, 20).input(Ingredient.of(tar), 4)
                .output(Items.SAND, 3).output(OilFluids.CRUDE_OIL.stack(250)).save(out, "tar_sand"));
    }

    private static void reactions(RecipeOutput out) {
        reactor(100, 40, 0.1f).input(in(SULFUR, DUST), 1).fluid(water(500)).fluid(fluid(OXYGEN, 500)).output(fluid(SULFURIC_ACID, 500)).save(out, "sulfuric_acid");
        reactor(100, 40, 0).input(in(SULFUR, DUST), 1).fluid(fluid(HYDROGEN, 300)).fluid(fluid(NITROGEN, 100)).output(Items.BONE_MEAL, 8).save(out, "bone_meal");
        reactor(200, 40, 0).input(Ingredient.of(Items.CLAY_BALL), 8).input(in(CAUSTIC_SODA, DUST), 1).fluid(water(500)).output(stuff(ALUMINUM, DUST), 1).save(out, "aluminum_from_clay");
        reactor(100, 20, 0).input(Ingredient.of(ItemTags.LOGS), 2).input(in(CAUSTIC_SODA, DUST), 1).fluid(water(500)).output(Items.PAPER, 12).save(out, "paper");

        reactor(200, 60, 0).input(in(TUNGSTEN, DUST), 2).fluid(fluid(HYDROGEN, 500)).output(stuff(TUNGSTEN, INGOT), 2).save(out, "tungsten");
        reactor(200, 40, 0.1f).input(in(TITANIUM, CRUSHED), 2).fluid(fluid(HYDROGEN, 100)).fluid(fluid(CHLORINE, 500)).output(stuff(TITANIUM, DUST), 3).save(out, "titanium_dust");

        reactor(100, 40, 0.1f).input(in(PYRELITH, CRYSTAL), 1).fluid(fluid(HYDROGEN, 500)).output(fluid(PHLOGISTON, 500)).save(out, "phlogiston");
        reactor(160, 60, 0.3f).input(in(TIDEGLASS, CRYSTAL), 1).fluid(ModFluids.LIQUID_AETHER.stack(250)).fluid(fluid(SULFURIC_ACID, 250))
                .output(fluid(AQUA_AETHERIS, 500)).save(out, "aqua_aetheris");
        reactor(300, 60, 0.3f).input(in(SILICON, CRYSTAL), 2).input(in(AETHERIUM, DUST), 1).fluid(ModFluids.LIQUID_AETHER.stack(100)).fluid(fluid(NITROGEN, 200))
                .output(stuff(RESONANT_SILICON, CRYSTAL), 2).save(out, "resonant_silicon");
        reactor(200, 60, 0).fluid(fluid(AQUA_AETHERIS, 100)).fluid(ModFluids.SLUDGE.stack(1000)).output(stuff(AETHERIUM, DUST), 2).output(water(900)).save(out, "sludge_recovery");
    }

    private static void plastics(RecipeOutput out) {
        reactor(60, 40, 0.1f).catalyst(PartItems.CATALYST_BED).fluid(OilFluids.NAPHTHA.stack(200)).output(fluid(ETHYLENE, 160)).save(out, "ethylene");
        reactor(60, 40, 0.1f).catalyst(PartItems.CATALYST_BED).fluid(OilFluids.PETROLEUM_GAS.stack(400)).output(fluid(ETHYLENE, 160)).save(out, "ethylene_from_gas");
        reactor(100, 40, 0.1f).catalyst(PartItems.CATALYST_BED).fluid(fluid(HYDROGEN, 100)).fluid(OilFluids.RESIDUE.stack(200)).output(OilFluids.DIESEL.stack(160)).save(out, "diesel");
        reactor(100, 40, 0.1f).input(in(ALUMINUM, NUGGET), 1).fluid(fluid(ETHYLENE, 500)).fluid(fluid(OXYGEN, 50)).output(stuff(POLYETHYLENE, SHEET), 2).save(out, "polyethylene");
        reactor(100, 40, 0.1f).input(in(SULFUR, DUST), 1).fluid(fluid(ETHYLENE, 500)).fluid(fluid(OXYGEN, 50)).output(stuff(RUBBER, SHEET), 2).save(out, "rubber");
        reactor(100, 40, 0.2f).fluid(fluid(ETHYLENE, 250)).fluid(ModFluids.SLUDGE.stack(250)).output(stuff(GLOAM_RESIN, SHEET), 2).save(out, "gloam_resin");
        reactor(100, 40, 0).input(in(POLYETHYLENE, SHEET), 2).input(in(COPPER, PLATE), 1).fluid(water(100)).fluid(fluid(CHLORINE, 100))
                .output(PartItems.CIRCUIT_BOARD, 2).save(out, "circuit_board");
    }

    /** The chemistry of 0.3. */
    private static void rareReactions(RecipeOutput out) {
        reactor(100, 40, 0.1f).input(in(SALT, DUST), 2).fluid(water(500)).fluid(fluid(SULFURIC_ACID, 250)).output(fluid(HYDROCHLORIC_ACID, 500)).save(out, "hydrochloric_acid");
        reactor(100, 40, 0.1f).input(in(COPPER, DUST), 1).fluid(fluid(ETHYLENE, 500)).fluid(fluid(CHLORINE, 250)).output(stuff(POLYVINYL, SHEET), 3).save(out, "polyvinyl");
        reactor(160, 40, 0.1f).input(in(CAUSTIC_SODA, DUST), 1).fluid(fluid(ETHYLENE, 500)).fluid(fluid(CHLORINE, 250)).output(fluid(EPOXY, 500)).save(out, "epoxy");
        reactor(400, 60, 0).input(in(GALLIUM, INGOT), 1).fluid(fluid(HYDROGEN, 200)).fluid(fluid(NITROGEN, 500)).output(stuff(GALLIUM_NITRIDE, CRYSTAL), 2).save(out, "gallium_nitride");
        reactor(200, 60, 0.1f).input(Ingredient.of(ItemTags.SMELTS_TO_GLASS), 4).input(Ingredient.of(ItemTags.COALS), 1).fluid(fluid(HYDROGEN, 100)).fluid(fluid(HYDROCHLORIC_ACID, 250))
                .output(stuff(SILICON, CRYSTAL), 4).save(out, "silicon_from_sand");
        reactor(200, 60, 0.2f).input(Ingredient.of(ItemTags.COALS), 4).fluid(water(100)).fluid(fluid(NITROGEN, 100)).output(stuff(GRAPHITE, DUST), 1).save(out, "graphite");

        reactor(200, 80, 0).input(in(LUMEN, MOTE), 1).fluid(ModFluids.LIQUID_AETHER.stack(250)).fluid(fluid(ARGON, 500)).output(fluid(RADIANCE, 1000)).save(out, "radiance");
        reactor(400, 80, 0.5f).input(in(DAWNGLASS, CRYSTAL), 4).input(in(HOLLOWITE, CRYSTAL), 1).fluid(fluid(RADIANCE, 250)).fluid(fluid(ARGON, 250))
                .output(stuff(NODEGLASS, CRYSTAL), 4).save(out, "nodeglass");
        reactor(200, 60, 0).input(in(TIDE, MOTE), 1).input(in(TIDEGLASS, CRYSTAL), 2).fluid(water(1000)).output(fluid(STILLWATER, 1000)).save(out, "stillwater");
        // Vexalite can be grown and miasma made from sludge, so the first archive needs nothing from the Tarnish.
        reactor(400, 60, 0.5f).input(Ingredient.of(Items.AMETHYST_SHARD), 2).fluid(fluid(MIASMA, 500)).output(stuff(VEXALITE, CRYSTAL), 1).save(out, "vexalite");
        reactor(200, 40, 0.5f).input(Ingredient.of(Items.SOUL_SAND), 1).fluid(water(100)).fluid(ModFluids.SLUDGE.stack(1000)).output(fluid(MIASMA, 250)).save(out, "miasma");
    }

    /** The ordinary chemistry of 1.0. */
    private static void farReactions(RecipeOutput out) {
        reactor(200, 60, 0.1f).input(in(PLATINUM, NUGGET), 1).fluid(water(1000)).fluid(fluid(NITROGEN, 1000)).output(fluid(NITRIC_ACID, 1000)).save(out, "nitric_acid");
        reactor(200, 40, 0).input(Ingredient.of(Items.MUD), 4).fluid(water(250)).fluid(fluid(SULFURIC_ACID, 250)).output(stuff(LITHIUM, NUGGET), 2).save(out, "lithium");
        reactor(200, 40, 0).input(Ingredient.of(Items.CALCITE), 4).fluid(water(500)).fluid(fluid(SULFURIC_ACID, 250)).output(stuff(BORON, DUST), 1).save(out, "boron");
        reactor(200, 40, 0).input(Ingredient.of(Items.END_STONE), 4).fluid(water(100)).output(Items.SAND, 4).output(fluid(HELIUM, 200)).save(out, "helium");
        reactor(200, 60, 0.1f).input(in(POLYETHYLENE, SHEET), 2).fluid(fluid(ETHYLENE, 1000)).fluid(fluid(NITRIC_ACID, 250)).output(stuff(POLYIMIDE, SHEET), 2).save(out, "polyimide");
    }

    /** The magical chemistry of 1.0. */
    private static void aetherReactions(RecipeOutput out) {
        // Eclipsite needs blackfire and the reactor needs eclipsite, so the first blackfire must not need a reactor.
        reactor(400, 80, 4).input(in(NULLITE, CRYSTAL), 1).fluid(fluid(MIASMA, 1000)).fluid(fluid(PHLOGISTON, 1000)).output(fluid(BLACKFIRE, 250)).save(out, "blackfire_first");
        reactor(200, 80, 2).input(in(SPENT_AETHERIUM, INGOT), 1).fluid(fluid(MIASMA, 500)).fluid(fluid(PHLOGISTON, 500)).output(fluid(BLACKFIRE, 1000)).save(out, "blackfire");
        reactor(400, 80, 1).input(in(NULLITE, CRYSTAL), 2).input(in(DAWNGLASS, CRYSTAL), 2).fluid(fluid(BLACKFIRE, 250)).output(stuff(ECLIPSITE, CRYSTAL), 2).save(out, "eclipsite");
        reactor(400, 100, 1).input(in(HOLLOWITE, CRYSTAL), 1).fluid(fluid(ICHOR, 500)).fluid(fluid(NITRIC_ACID, 500)).output(fluid(ALKAHEST, 500)).save(out, "alkahest");
        // Only a quarter comes back, so fuel never pays for itself.
        reactor(600, 120, 2).input(in(SPENT_AETHERIUM, INGOT), 4).fluid(fluid(ALKAHEST, 500)).output(stuff(HEAVY_AETHERIUM, INGOT), 1).save(out, "heavy_aetherium_recovered");
        reactor(400, 100, 0).input(in(QUINTESSENCE, MOTE), 1).input(in(AETHER_SALT, DUST), 4).fluid(fluid(STILLWATER, 1000)).output(fluid(PANACEA, 1000)).save(out, "panacea");
        reactor(200, 80, 0).fluid(fluid(STILLWATER, 500)).fluid(fluid(HELIUM, 500)).output(fluid(WINTERBREATH, 1000)).save(out, "winterbreath");
        reactor(400, 120, 0).fluid(fluid(AETHER_PLASMA, 500)).fluid(fluid(HELIUM, 500)).output(fluid(CORONIUM, 250)).save(out, "coronium");
    }

    private static Job reactor(int time, int energy, float corruption) {
        return job(MachineType.CHEMICAL_REACTOR, time, energy).corruption(corruption);
    }

    private static void kiln(RecipeOutput out) {
        // The first rubber, before there is any oil.
        job(MachineType.ALLOY_KILN, 160, 20).input(in(SULFUR, DUST), 1).input(Ingredient.of(Items.SLIME_BALL), 4).output(stuff(RUBBER, SHEET), 2).save(out, "rubber_from_slime");
        job(MachineType.ALLOY_KILN, 200, 30).input(Ingredient.of(Tags.Items.GEMS_QUARTZ), 2).input(Ingredient.of(ItemTags.COALS), 1).output(stuff(SILICON, CRYSTAL), 2).save(out, "silicon");
        job(MachineType.ALLOY_KILN, 100, 20).input(Ingredient.of(ItemTags.COALS), 2).output(PartItems.COKE, 1).save(out, "coke");
        job(MachineType.ALLOY_KILN, 300, 80).input(in(SILICON, CRYSTAL), 1).input(in(GRAPHITE, DUST), 1).output(stuff(SILICON_CARBIDE, CRYSTAL), 1).save(out, "silicon_carbide");
    }

    private static void infusing(RecipeOutput out) {
        job(MachineType.INFUSER, 100, 50).corruption(0.1f).input(in(SALT, DUST), 2).fluid(ModFluids.LIQUID_AETHER.stack(100)).output(stuff(AETHER_SALT, DUST), 2).save(out, "aether_salt");
        infusion(100).corruption(0.2f).input(in(FLUORITE, CRYSTAL), 1).input(shard(Essence.LUMEN), 1).input(Ingredient.of(Tags.Items.GLASS_BLOCKS_CHEAP), 1)
                .output(stuff(DAWNGLASS, CRYSTAL), 2).save(out, "dawnglass");
        grow(out, PYRELITH, Essence.EMBER);
        grow(out, TIDEGLASS, Essence.TIDE);
        grow(out, ZEPHYRITE, Essence.GALE);
        infusion(500).input(in(BRASS, GEAR), 1).input(in(ZEPHYRITE, CRYSTAL), 2).input(Ingredient.of(Tags.Items.DUSTS_REDSTONE), 4)
                .output(ModItems.SPEED_UPGRADE, 2).save(out, "speed_upgrade_zephyrite");
        infusion(500).input(in(HUSHSTEEL, PLATE), 1).input(Ingredient.of(Tags.Items.GEMS_LAPIS), 4).input(shard(Essence.UMBRA), 1)
                .output(PartItems.WARD_UPGRADE, 1).save(out, "ward_upgrade");
    }

    private static void rareInfusing(RecipeOutput out) {
        for (Essence essence : Essence.values()) {
            AetherMaterial mote = AetherMaterial.of(essence);
            job(MachineType.INFUSER, 400, 60).corruption(0.5f).input(shard(essence), 8).input(in(AETHER_SALT, DUST), 1).fluid(ModFluids.LIQUID_AETHER.stack(250))
                    .output(stuff(mote, MOTE), 1).save(out, mote.id + "_mote");
        }
        job(MachineType.INFUSER, 200, 50).corruption(1).input(Ingredient.of(Items.AMETHYST_SHARD), 4).fluid(fluid(ICHOR, 250)).output(ModItems.essenceShard(Essence.UMBRA), 4).save(out, "umbra_from_ichor");
        job(MachineType.INFUSER, 400, 80).corruption(1).input(in(VEXALITE, CRYSTAL), 4).input(in(RESONANT_SILICON, CRYSTAL), 2).input(in(UMBRA, MOTE), 1)
                .fluid(ModFluids.LIQUID_AETHER.stack(1000)).output(stuff(MNEMOSITE, CRYSTAL), 4).save(out, "mnemosite");
        job(MachineType.INFUSER, 200, 60).corruption(0.2f).input(in(POLYETHYLENE, SHEET), 4).input(in(TERRA, MOTE), 1).fluid(ModFluids.LIQUID_AETHER.stack(250))
                .output(stuff(AETHERWEAVE, FIBER), 4).save(out, "aetherweave");
        job(MachineType.INFUSER, 100, 50).corruption(0.1f).input(in(MONAZITE, DUST), 1).input(Ingredient.of(Tags.Items.DUSTS_REDSTONE), 2).fluid(ModFluids.LIQUID_AETHER.stack(100))
                .output(Items.GLOWSTONE_DUST, 3).save(out, "glowstone_dust");
        job(MachineType.INFUSER, 200, 50).input(in(BRASS, PLATE), 1).input(in(SILVER, WIRE), 2).fluid(fluid(STILLWATER, 250)).output(ModItems.PRESERVATION_UPGRADE, 1).save(out, "preservation_upgrade_still");
        job(MachineType.INFUSER, 100, 50).input(Ingredient.of(PartItems.CIRCUIT_BOARD), 1).input(Ingredient.of(Tags.Items.GLASS_PANES), 2).fluid(fluid(EPOXY, 100))
                .output(PartItems.SEALED_BOARD, 2).save(out, "sealed_board");
        job(MachineType.INFUSER, 200, 80).corruption(0.2f).input(in(MNEMOSITE, CRYSTAL), 2).input(in(COBALT, NUGGET), 4).input(in(CHIMESILVER, WIRE), 2).fluid(fluid(EPOXY, 250))
                .output(PartItems.DATA_MATRIX, 1).save(out, "data_matrix");
    }

    private static void farInfusing(RecipeOutput out) {
        job(MachineType.INFUSER, 400, 80).corruption(0.5f).input(in(AETHERWEAVE, FIBER), 4).input(in(POLYIMIDE, SHEET), 2).input(in(EMPYRIUM, INGOT), 1)
                .fluid(ModFluids.LIQUID_AETHER.stack(500)).output(stuff(STARWEAVE, FIBER), 4).save(out, "starweave");
        job(MachineType.INFUSER, 400, 100).corruption(0.5f).input(in(ZEPHYRITE, CRYSTAL), 4).input(in(NULLITE, CRYSTAL), 1).input(in(GALE, MOTE), 1)
                .fluid(fluid(RADIANCE, 500)).output(stuff(SOARSTONE, CRYSTAL), 2).save(out, "soarstone");
        job(MachineType.INFUSER, 600, 100).corruption(0.5f).input(Ingredient.of(Items.CLOCK), 1).input(Ingredient.of(Items.AMETHYST_SHARD), 4).input(in(LUMEN, MOTE), 1)
                .fluid(fluid(CORONIUM, 250)).output(stuff(HORALITE, CRYSTAL), 2).save(out, "horalite");
        job(MachineType.INFUSER, 400, 100).input(in(NIOBIUM_TIN, WIRE), 8).input(in(POLYIMIDE, SHEET), 2).input(in(MIRRORSTEEL, PLATE), 1)
                .fluid(fluid(WINTERBREATH, 500)).output(PartItems.SUPERCONDUCTING_COIL, 2).save(out, "superconducting_coil");
        job(MachineType.INFUSER, 400, 100).corruption(0.5f).input(in(HORALITE, CRYSTAL), 1).input(Ingredient.of(ModItems.SPEED_UPGRADE), 2).input(in(STILLGOLD, WIRE), 2)
                .fluid(ModFluids.LIQUID_AETHER.stack(1000)).output(PartItems.CHRONAL_UPGRADE, 1).save(out, "chronal_upgrade");
        job(MachineType.INFUSER, 400, 80).input(Ingredient.of(Items.GOLDEN_APPLE), 1).fluid(fluid(PANACEA, 1000)).output(Items.ENCHANTED_GOLDEN_APPLE, 1).save(out, "enchanted_golden_apple");
        job(MachineType.INFUSER, 600, 100).corruption(0.5f).input(Ingredient.of(Items.PHANTOM_MEMBRANE), 2).input(in(STARWEAVE, FIBER), 2).input(in(SOARSTONE, CRYSTAL), 1)
                .fluid(ModFluids.LIQUID_AETHER.stack(1000)).output(Items.ELYTRA, 1).save(out, "elytra");
    }

    /** For worlds whose explored land has none of this crystal. */
    private static void grow(RecipeOutput out, AetherMaterial crystal, Essence essence) {
        infusion(100).corruption(0.2f).input(Ingredient.of(Items.AMETHYST_SHARD), 4).input(shard(essence), 1).output(stuff(crystal, CRYSTAL), 2).save(out, crystal.id);
    }

    // ---- Advancements ----

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        var reactor = item(save, step("infuser"), "reactor_chem", machine(MachineType.CHEMICAL_REACTOR), AdvancementType.TASK);
        var acid = item(save, reactor, "acid", ModFluids.of(SULFURIC_ACID).bucket(), AdvancementType.TASK);
        var byproduct = item(save, acid, "byproduct", stuff(CHROMIUM, NUGGET), AdvancementType.TASK);
        var stainless = item(save, byproduct, "stainless", stuff(STAINLESS_STEEL, INGOT), AdvancementType.TASK);
        item(save, byproduct, "rare_earth", stuff(NEODYMIUM, NUGGET), AdvancementType.TASK);
        var motes = all(save, reactor, "six_motes", stuff(LUMEN, MOTE), AdvancementType.GOAL, 50, Stream.of(Essence.values()).map(e -> stuff(AetherMaterial.of(e), MOTE)).toArray(Item[]::new));
        var titanium = item(save, stainless, "titanium", stuff(TITANIUM, INGOT), AdvancementType.GOAL);
        var far = any(save, titanium, "far_ores", stuff(EMPYRIUM, RAW), AdvancementType.TASK, stuff(IRIDIUM, RAW), stuff(EMPYRIUM, RAW), stuff(NULLITE, CRYSTAL));
        item(save, far, "ascendium", stuff(ASCENDIUM, INGOT), AdvancementType.CHALLENGE);
        item(save, motes, "quintessence", stuff(QUINTESSENCE, MOTE), AdvancementType.GOAL);
        // The refinery and what leads to it belong to other packages.
        item(save, step("refinery"), "plastic", stuff(POLYETHYLENE, SHEET), AdvancementType.TASK);
        var engine = item(save, step("refinery"), "engine", machine(MachineType.FUEL_ENGINE), AdvancementType.TASK);
        item(save, engine, "phlogiston", ModFluids.of(PHLOGISTON).bucket(), AdvancementType.GOAL);
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        advancement(add, "reactor_chem", "Mixed Results", "Build a Chemical Reactor");
        advancement(add, "acid", "Acid Test", "Fill a bucket with sulphuric acid");
        advancement(add, "byproduct", "Nothing Wasted", "Find chromium in iron ore with a Leaching Vat");
        advancement(add, "rare_earth", "Rare Earth", "Get neodymium out of monazite");
        advancement(add, "six_motes", "Six in Hand", "Make a mote of every essence");
        advancement(add, "stainless", "Spotless", "Make stainless steel");
        advancement(add, "titanium", "Light and Strong", "Make titanium, which no furnace can");
        advancement(add, "far_ores", "Beyond the Dragon", "Mine iridium, empyrium or nullite in the outer islands of the End");
        advancement(add, "quintessence", "The Fifth Element", "Bind a mote of every essence into quintessence");
        advancement(add, "ascendium", "Ascendant", "Make ascendium, which needs plasma from an Aether Reactor");
        advancement(add, "plastic", "Noble Plastic", "Make polyethylene from oil");
        advancement(add, "engine", "Internal Combustion", "Build a Fuel Engine");
        advancement(add, "phlogiston", "Fire Without Smoke", "Fill a canister with phlogiston, the cleanest fuel");

        add.accept("jei.aetherworks.engine.bucket", "%s aether from a bucket");
        add.accept("jei.aetherworks.engine.speed", "%s aether each tick, for %s s");
        add.accept("jei.aetherworks.engine.corruption", "Causes %s corruption");

        guide((key, text) -> add.accept("guide.aetherworks.chemistry." + key, text));
    }

    private static void guide(BiConsumer<String, String> t) {
        t.accept("title", "Chemistry");
        t.accept("intro", "Chemistry gets more metal out of your ore, finds metals that have no ore of their own, and makes acids, plastics and fuels.");
        t.accept("gases", "Gases are fluids. Pipes, tanks, filters and buckets work on them as usual, but a gas cannot be poured out.");
        t.accept("land", "The new ores are only in land that nobody has visited before. You need sulphur from the Nether, titanium from the sea, tungsten from mountains and fluorite and monazite from forests, so travel if you are in an older world.");

        t.accept("first", "The first machines");
        t.accept("gasket", "Tight machines need rubber. Until you have oil, make it from slime and sulphur in the Alloy Kiln.");
        t.accept("reactor", "Its lowest slot is for a Catalyst Bed, which some reactions need and none use up.");
        t.accept("electrolyser", "Splits water with an iron rod in its lowest slot, and salt water with a copper plate. Neither wears out.");
        t.accept("separator", "Needs nothing but aether. It takes nitrogen and oxygen from the air. Its slot can stay empty, or hold a zephyrite crystal, which catches argon instead of nitrogen and never wears out.");
        t.accept("one_job", "Give each machine one job, and use filters to keep other ingredients out. If it holds the ingredients of two recipes, it picks the one that uses more. Filters cannot help when one recipe is part of another: a kiln that runs out of quartz turns its coal into coke, and one that runs out of steel makes nichrome instead of stainless steel.");
        t.accept("full", "A full tank stops a machine, even if you do not want what is in it. Send spare oxygen, nitrogen or hydrogen into a Fluid Drain, where it does no harm.");

        t.accept("acid", "Acid and ore");
        t.accept("acid_text", "Sulphuric acid needs sulphur, water and oxygen.");
        t.accept("leach", "Acid dissolves crushed ore into clean slurry, which goes straight to the Crystalliser. One raw ore gives %s dust, against %s through washing, and leaves no sludge. This is iron:");
        t.accept("aqua", "Aetherium needs a stronger acid, Aqua Aetheris.");
        t.accept("byproducts", "Some ores hold other metals. The vat always gives the same amount:");
        t.accept("byproduct", "%s nuggets from every %s crushed %s ore.");
        t.accept("spill", "Spilt acid corrupts the land, and chlorine that gets out poisons whoever is near. Empty the tanks before you break a machine.");

        t.accept("salt", "Salt water");
        t.accept("salt_text", "Rock salt and water give chlorine, caustic soda and a little magnesium. The Centrifuge gets salt from plain water, and more of it from the brine of an oil well.");

        t.accept("hot", "Stubborn metals");
        t.accept("hot_text", "No furnace can melt titanium or tungsten. Titanium dust comes from chlorine or from acid, and becomes metal with a little magnesium. Tungsten dust needs hydrogen.");
        t.accept("stainless", "Chromium, nickel and steel make stainless steel in the Alloy Kiln. It is needed for the Centrifuge and for everything that handles oil.");

        t.accept("magic", "Aether in the flask");
        t.accept("magic_text", "Pyrelith, tideglass and zephyrite can also be grown from amethyst in the Infuser. Aqua Aetheris even gets aetherium back out of Aether Sludge.");

        t.accept("plastic", "Plastics and circuits");
        t.accept("plastic_text", "With a Catalyst Bed in its slot, the Reactor turns naphtha or petroleum gas into ethylene. Everything here starts from that.");

        t.accept("rare", "Rare metals");
        t.accept("rare_text", "Acid finds cobalt, platinum, indium, gallium, bismuth and tantalum in ordinary ores. Platinum is the scarcest, so keep your nickel ore for the vat.");
        t.accept("monazite", "Hydrochloric acid, made from salt, takes neodymium out of monazite. Strong magnets need it, and one magnet makes several Aether Motors.");
        t.accept("solder", "Most of the finer parts are held together with solder.");
        t.accept("electronics", "Finer parts");
        t.accept("electronics_text", "Gallium nitride, epoxy and polyvinyl go into the parts that store and sort things.");
        t.accept("data", "The last of these needs chimesilver, and so dusksilver from the Tarnish.");

        t.accept("motes", "Motes");
        t.accept("motes_text", "The Infuser presses many shards of one essence into a mote. This is ember; the other five work the same way.");
        t.accept("motes_use", "Each mote makes something of its own. Ember goes into murksteel, tide into stillwater, terra into aetherweave, gale into chimesilver, lumen into radiance and hallowbrass, and umbra into mnemosite.");

        t.accept("tarnish", "Dark chemistry");
        t.accept("tarnish_text", "Vexalite can be grown from amethyst in miasma, a gas made from Aether Sludge and soul sand. Four vexalite become mnemosite, which remembers.");
        t.accept("hollowite", "Aqua Aetheris turns hollowite into ichor, and a silver wire in the Electrolyser turns ichor into miasma. Both corrupt the land if they get out.");
        t.accept("murkite", "No furnace can melt murkite dust, but the Alloy Kiln can. The Aether Forge makes murksteel from it, with miasma.");
        t.accept("nodeglass", "Radiance is light held in argon. It turns dawnglass and a little hollowite into nodeglass.");

        t.accept("far", "Ores of the End");
        t.accept("far_text", "Iridium, empyrium and nullite lie in the outer islands of the End, and only in land that nobody has visited before. Neither metal melts in a furnace. Turn the ore into dust with the slurry machines or acid, then sinter it in the Alloy Kiln.");
        t.accept("nitric", "Nitric acid dissolves crushed iridium and leaves osmium behind. It uses up a little platinum.");
        t.accept("alkahest", "Empyrium gives in to nothing but alkahest, which is made from hollowite and ichor. Until you have it, crush the ore and send it through the slurry machines like any other.");
        t.accept("light", "Light and rare");
        t.accept("light_text", "End stone holds helium, and so does petroleum gas. A platinum plate in the Electrolyser finds a little deuterium in a lot of water.");
        t.accept("mud", "Sulphuric acid gets lithium out of mud and boron out of calcite. Lithium makes more storage cells and duralumin, and boron makes more magnets.");
        t.accept("strong", "Hard and cold");
        t.accept("strong_text", "Superalloy and tungsten carbide are hard enough to work inside a reactor, and polyimide stays supple in any cold. Carbide also makes several drill heads at once.");
        t.accept("winter", "Winterbreath is the coldest of all liquids. In it, wire of niobium and tin carries power without loss.");
        t.accept("dark", "Towards the reactor");
        t.accept("dark_text", "Eclipsite stops what would leak out of a reactor. It needs blackfire, and the first of that comes from nullite. It is wasteful and corrupts the land, but you need only a little.");
        t.accept("dawnsteel", "Dawnsteel holds the heat, and heavy aetherium is the fuel. Both come from the Aether Forge.");
        t.accept("after", "What a reactor gives");
        t.accept("plasma", "A working Aether Reactor gives this gas. No other machine can make it.");
        t.accept("spent", "What is left of a fuel cell. It makes far more blackfire than nullite does, and alkahest turns some of it back into fuel.");
        t.accept("after_text", "Plasma goes into ascendium, the best metal there is, and into coronium. Coronium stops time in a clock, which makes horalite.");
        t.accept("stillgold", "Stillgold and starweave need no plasma, but most of what they are for does.");
        t.accept("quintessence", "Six in one");
        t.accept("quintessence_text", "The altar binds a mote of every essence into quintessence. Panacea, made from it, cures the land: use a bucket of it on the ground.");
        t.accept("axiomite", "With coronium, nullite and a Godspark, the Aether Forge makes axiomite from it. No material is harder to come by.");
        t.accept("useful", "Also useful");
        t.accept("useful_text", "Fertiliser, paper, silicon from sand, glowstone, diamonds from graphite, and aluminium for those who live far from any ore. Much later also golden apples and elytra.");

        t.accept("engine", "Fuel Engine");
        t.accept("engine_text", "The Fuel Engine burns liquid and gas fuels, listed here from the richest. It stops while it is full, so no fuel is lost.");
        t.accept("fuel", "%s aether from a bucket, at %s each tick.");
        t.accept("no_water_power", "Hydrogen does not burn here. Splitting water always costs aether.");
        t.accept("steel", "Phlogiston, or oxygen with coke, makes twice as much steel in one run of the Aether Forge.");
    }
}
