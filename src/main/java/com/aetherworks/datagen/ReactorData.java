package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.ReactorBlock;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.reactor.ReactorModel;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageScaling;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.in;
import static com.aetherworks.datagen.Job.save;
import static com.aetherworks.datagen.Job.shaped;

/** The Aether Reactor, its parts, and what is needed when it gets too hot. */
final class ReactorData implements FeatureData {
    private static final String[] ALERTS = {"on", "warm", "alarm", "critical"};

    private static List<Block> blocks() {
        return List.of(ReactorContent.REACTOR.get(), ReactorContent.CASING.get(), ReactorContent.CORE.get(), ReactorContent.COIL.get(), ReactorContent.VENT.get(), ReactorContent.PORT.get(),
                ReactorContent.RUINED_CORE.get());
    }

    @Override
    public void blockStates(BlockStateProvider p) {
        var side = p.modLoc("block/reactor_casing");
        ModelFile off = p.models().orientable("aether_reactor", side, p.modLoc("block/aether_reactor_front"), side);
        ModelFile[] alerts = new ModelFile[ALERTS.length];
        for (int i = 0; i < ALERTS.length; i++) alerts[i] = p.models().orientable("aether_reactor_" + ALERTS[i], side, p.modLoc("block/aether_reactor_front_" + ALERTS[i]), side);
        // A hot reactor shows it even while it makes nothing.
        p.horizontalBlock(ReactorContent.REACTOR.get(), state -> state.getValue(ReactorBlock.ALERT) > 0 || state.getValue(PlantControllerBlock.LIT) ? alerts[state.getValue(ReactorBlock.ALERT)] : off);
        p.simpleBlockItem(ReactorContent.REACTOR.get(), off);
        p.simpleBlockWithItem(ReactorContent.CASING.get(), p.cubeAll(ReactorContent.CASING.get()));
        p.simpleBlockWithItem(ReactorContent.WINDOW.get(), p.models().cubeAll("reactor_window", p.modLoc("block/reactor_window")).renderType("translucent"));
        for (Block part : new Block[]{ReactorContent.CORE.get(), ReactorContent.COIL.get(), ReactorContent.RUINED_CORE.get()}) {
            String id = DataGen.name(part);
            p.simpleBlockWithItem(part, p.models().cubeColumn(id, p.modLoc("block/" + id), p.modLoc("block/reactor_coil_end")));
        }
        p.simpleBlockWithItem(ReactorContent.VENT.get(), p.models().cubeColumn("reactor_vent", side, p.modLoc("block/reactor_vent")));
        StructureData.port(p, ReactorContent.PORT.get());
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(ReactorContent.QUENCH_CHARGE.get());
        p.basicItem(ReactorContent.CORE_REPAIR.get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        int seconds = ReactorModel.COUNTDOWN / 20;
        add.accept("block.aetherworks.aether_reactor", "Aether Reactor");
        add.accept("block.aetherworks.reactor_port", "Reactor Port");
        item(add, "block", "reactor_casing", "Reactor Casing", "Walls, floor and ceiling of an Aether Reactor.");
        item(add, "block", "reactor_window", "Reactor Window", "May take the place of casings in the four sides of an Aether Reactor.");
        item(add, "block", "reactor_core", "Reactor Core", "Goes in the very middle of an Aether Reactor.");
        item(add, "block", "reactor_coil", "Reactor Coil", "Two go below the core of an Aether Reactor and two above it.");
        item(add, "block", "reactor_vent", "Reactor Vent", "Goes in the middle of the ceiling of an Aether Reactor.");
        item(add, "block", "ruined_core", "Ruined Core", "Left behind by a meltdown. A Core Repair Kit makes it whole again.");
        item(add, "item", "quench_charge", "Quench Charge", "Use it on any block of a hot Aether Reactor to take away " + whole(ReactorModel.QUENCHED) + " heat at once. It turns all fuel cells into spent aetherium.");
        item(add, "item", "reactor_core_repair", "Core Repair Kit", "Use it on a Ruined Core, or on the controller of its reactor.");
        add.accept("tooltip.aetherworks.fuel_cell", "%s%% left");
        add.accept("port_mode.aetherworks.reactor_items", "Items");
        add.accept("port_mode.aetherworks.reactor_fluids", "Fluids");
        add.accept("port_mode.aetherworks.reactor_aether", "Aether");
        add.accept("port_mode.aetherworks.reactor_rods", "Redstone moves the control rods");
        add.accept("port_mode.aetherworks.reactor_alarm", "Redstone alarm");

        gui((key, text) -> add.accept("gui.aetherworks.reactor." + key, text));
        messages((key, text) -> add.accept("message.aetherworks.reactor." + key, text));
        guide((key, text) -> add.accept("guide.aetherworks.reactor." + key, text));

        add.accept("jei.aetherworks.reactor.plasma", "An Aether Reactor makes Aether Plasma while its control rods are at " + ReactorModel.PLASMA_ROD + "% or more.");
        add.accept("jei.aetherworks.reactor.spent", "Each fuel cell that is used up in an Aether Reactor leaves %s ingots.");
        add.accept("jei.aetherworks.reactor.fuel_cell", "Fuel for the Aether Reactor. It can be taken out and put back at any time. Once used up, it leaves %s ingots of spent aetherium.");
        add.accept("jei.aetherworks.reactor.ruined_core", "What a meltdown leaves of a Reactor Core. Use a Core Repair Kit on it.");

        Steps.advancement(add, ReactorContent.CONTROLLED_BURN, "Controlled Burn", "Run an Aether Reactor steadily at " + ReactorModel.SAFE_ROD + "% or more");
        Steps.advancement(add, ReactorContent.CLOSE_CALL, "Close Call", "Stop a meltdown during its last " + seconds + " seconds");
        Steps.advancement(add, ReactorContent.LOAD_BEARING, "That Was Load-Bearing", "Be there when an Aether Reactor melts down");

        add.accept("death.attack.aetherworks.reactor_steam", "%1$s was cooked by the steam of an Aether Reactor");
        add.accept("death.attack.aetherworks.reactor_steam.player", "%1$s was cooked by the steam of an Aether Reactor while fighting %2$s");
        add.accept("death.attack.aetherworks.meltdown", "%1$s stood too close to an Aether Reactor");
        add.accept("death.attack.aetherworks.meltdown.player", "%1$s stood too close to an Aether Reactor while fighting %2$s");
    }

    private static String whole(double value) {
        return "%,d".formatted((int) value);
    }

    private static void item(BiConsumer<String, String> add, String kind, String id, String name, String tooltip) {
        add.accept(kind + ".aetherworks." + id, name);
        add.accept(kind + ".aetherworks." + id + ".tooltip", tooltip);
    }

    private static void gui(BiConsumer<String, String> gui) {
        gui.accept("status.not_formed", "Not finished");
        gui.accept("status.ruined", "The core is ruined");
        gui.accept("status.meltdown", "Meltdown!");
        gui.accept("status.cooling", "Held, cooling");
        gui.accept("status.critical", "Critical!");
        gui.accept("status.alarm", "Too hot!");
        gui.accept("status.tripped", "Was shut down");
        gui.accept("status.no_cells", "No fuel cells");
        gui.accept("status.spent_full", "Spent slots full");
        gui.accept("status.throttled", "Aether is full");
        gui.accept("status.off", "Off");
        gui.accept("status.warm", "Warm");
        gui.accept("status.running", "Running");
        gui.accept("meltdown", "Meltdown: %s s");
        gui.accept("flow", "%s aether/t");
        gui.accept("rods", "Rods");
        gui.accept("rods.now", "Control rods: at %s%% now");
        gui.accept("rods.hint", "More power, but heat grows faster still. Scroll to change it by 1%.");
        gui.accept("rods.limit", "Above %s%% only without the automatic shutdown");
        gui.accept("rods.remote", "A port sets this whenever its redstone signal changes");
        gui.accept("target", "Hold at");
        gui.accept("target.hint", "Coolant is only used while the reactor is hotter than this. Winterbreath is used first.");
        gui.accept("auto", "Automatic shutdown: %s");
        gui.accept("auto.hint", "Shuts the reactor down at " + whole(ReactorModel.CRITICAL) + " heat");
        gui.accept("auto.warning", "Shift-click to turn it off. Without it, the reactor can melt down.");
        gui.accept("auto.off_now", "This reactor can melt down");
        gui.accept("auto_off", "Automatic shutdown is off");
        gui.accept("throttle", "Stop when full: %s");
        gui.accept("throttle.hint", "Stops while the reactor can hold no more aether. Otherwise it stays hot and the rest is lost.");
        gui.accept("boost", "Deuterium boost: %s");
        gui.accept("boost.hint", "Uses deuterium for " + percent(ReactorModel.BOOST_POWER) + "% more aether and " + percent(ReactorModel.BOOST_HEAT) + "% more heat");
        gui.accept("stop", "Shut down");
        gui.accept("stop.hint", "Lowers the control rods all the way. The reactor stays hot for a while.");
        gui.accept("heat", "Heat: %s / %s");
        gui.accept("heat.gain", "+%s in each tick");
        gui.accept("heat.loss", "-%s in each tick");
        gui.accept("heat.stages", "Warm at %s, alarm at %s, critical at %s");
        gui.accept("tank.water", "Water");
        gui.accept("tank.water.hint", "Cools a little");
        gui.accept("tank.winterbreath", "Winterbreath");
        gui.accept("tank.winterbreath.hint", "Cools a lot, and is used first");
        gui.accept("tank.deuterium", "Deuterium");
        gui.accept("tank.deuterium.hint", "Only for the boost");
        gui.accept("tank.plasma", "Aether Plasma");
        gui.accept("tank.plasma.hint", "Made with the rods at " + ReactorModel.PLASMA_ROD + "% or more. The reactor goes on when it is full.");
        gui.accept("slot.cell", "Fuel cell");
        gui.accept("slot.cell.hint", "Working now: %s");
        gui.accept("slot.spent", "Spent aetherium");
        gui.accept("slot.spent.hint", "A fuel cell only works while there is room here for what it leaves");
    }

    private static long percent(double factor) {
        return Math.round((factor - 1) * 100);
    }

    private static void messages(BiConsumer<String, String> message) {
        message.accept("alarm", "The Aether Reactor at %s, %s, %s is too hot! Shut it down or give it more coolant.");
        message.accept("tripped", "The Aether Reactor at %s, %s, %s became critical and is shutting itself down. Keep away until it has cooled.");
        message.accept("critical", "The Aether Reactor at %s, %s, %s is critical, and its automatic shutdown is off! Shut it down now.");
        message.accept("countdown", "The Aether Reactor at %s, %s, %s melts down in %s seconds! Shut it down, use a Quench Charge on it, or run.");
        message.accept("lost", "The Aether Reactor at %s, %s, %s has lost its controller and melts down in %s seconds! Only a Quench Charge can stop it now.");
        message.accept("resumes", "The meltdown at %s, %s, %s goes on in %s seconds! Run!");
        message.accept("saved", "The meltdown was stopped.");
        message.accept("ruined", "The core of the Aether Reactor is ruined.");
        message.accept("over", "The meltdown is over.");
        message.accept("quenched", "Quenched. All of its fuel cells are spent.");
        message.accept("not_hot", "This reactor is not hot enough for a Quench Charge");
        message.accept("bar", "Meltdown in %s s");
        message.accept("bar_held", "Meltdown held back: keep it shut down");
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "The Aether Reactor");
        add.accept("intro", "The Aether Reactor makes more aether than anything else, up to %s in each tick without overdriving it. It also makes Aether Plasma and spent aetherium. In return it must be cooled.");
        add.accept("build", "Building it");
        add.accept("build_text", "It is %s blocks long, wide and high. The Aether Reactor block itself goes in the middle of the front, in layer 3. The windows may also be casings, and up to %s casings may be Reactor Ports.");
        add.accept("layer", "Layer %s");
        add.accept("ports", "An Aether Wrench sets each port to everything, items, fluids or aether, or to one of two uses for redstone. See below.");
        add.accept("fuel", "Fuel");
        add.accept("fuel_text", "It takes up to %s fuel cells. Each one gives %s aether in all, however fast you use it, and leaves %s ingots of spent aetherium. All cells work at once, and more of them give more power and more heat. You can take one out at any time.");
        add.accept("rods", "Control rods");
        add.accept("rods_text", "The first slider moves the control rods. At 100%% and with all cells, the reactor makes %s aether and %s heat in each tick. At half of that setting it makes half the aether, but only a quarter of the heat. It holds %s aether.");
        add.accept("plasma", "At %s%% or more it also fills its tank with up to %s mB of Aether Plasma in each second. A full tank does no harm.");
        add.accept("boost", "With the boost on, %s mB of deuterium in each second give %s%% more aether and %s%% more heat.");
        add.accept("coolant", "Keeping it cool");
        add.accept("water", "Water takes away up to %s heat in each tick, and uses %s mB for that. With all cells, that is enough for rods at %s%%.");
        add.accept("winterbreath", "Winterbreath takes away up to %s heat in each tick and uses only %s mB in a second. It is used first. Both coolants are only used while the reactor is hotter than the second slider says.");
        add.accept("start", "For your first start, fill both coolant tanks, leave the automatic shutdown on, and set the rods to %s%%. Raise them slowly while you watch the heat.");
        add.accept("warnings", "Warnings");
        add.accept("warm", "At %s heat the lamps turn yellow. Nothing is wrong yet.");
        add.accept("alarm", "At %s a siren can be heard %s blocks away, and everyone within %s blocks gets a message.");
        add.accept("critical", "At %s the ground shakes and steam hurts everyone within %s blocks of the walls. The automatic shutdown lowers the rods now.");
        add.accept("countdown", "At %s a countdown of %s seconds begins, which everyone within %s blocks can see. The automatic shutdown is there to prevent this. Only where the settings make a reactor heat up far faster than usual can it be too late.");
        add.accept("stop", "How to stop it");
        add.accept("stop_text", "Shut the reactor down. As long as its walls are whole and its rods are all the way in, the countdown stands still. It ends once the heat is below %s. The rods need a few seconds to get there, so do not wait until the end.");
        add.accept("quench", "Used on any block of the reactor, it takes away %s heat at once, but all fuel cells become spent. It works from %s heat, also with a hole in the wall. Keep one nearby.");
        add.accept("afterheat", "After a shutdown the fuel gives off some heat for another minute.");
        add.accept("overdrive", "Above %s%%");
        add.accept("overdrive_text", "Without the automatic shutdown the rods go up to %s%%. The heat then grows much faster than the power. Watch it all the time.");
        add.accept("meltdown", "Meltdown");
        add.accept("meltdown_none", "In this world a meltdown makes all fuel cells spent and ruins the core. Nothing else happens.");
        add.accept("meltdown_soft", "In this world the blasts of a meltdown break no blocks. They hurt creatures up to %s blocks away and leave corruption. All fuel cells become spent and the core is ruined.");
        add.accept("meltdown_full", "A meltdown blows up the reactor and everything within about %s blocks. It hurts creatures up to %s blocks away and leaves corruption. A few nullite crystals remain, far less than what was lost.");
        add.accept("damage", "Damage");
        add.accept("damage_text", "With a hole in the wall, the rods fall in and no coolant flows. If the controller of a reactor breaks at %s heat or more, the countdown begins at once, and only a Quench Charge can stop it. Below that, it drops with its fuel cells and spent aetherium, but its fluids and stored aether are lost.");
        add.accept("damage_text_none", "With a hole in the wall, the rods fall in and no coolant flows. If the controller of a reactor breaks at %s heat or more, all fuel cells become spent and the core is ruined at once. Below that, it drops with its fuel cells and spent aetherium, but its fluids and stored aether are lost.");
        add.accept("ruined_core", "What a meltdown leaves of a Reactor Core. A Core Repair Kit makes it whole again.");
        add.accept("repair", "Mends the core of a reactor that melted down but still stands. Use it on the controller.");
        add.accept("redstone", "Redstone");
        add.accept("redstone_rods", "A port that moves the control rods sets them to %s%% for each step of its signal, whenever that signal changes.");
        add.accept("redstone_alarm", "A port with the alarm gives a signal of %s from the alarm and %s once the reactor is critical. With a hole in the wall, the ports give no signal.");
        add.accept("redstone_read", "A comparator at the controller reads the rods. At a port it reads what suits its use: the number of fuel cells, the fuller of the two coolant tanks, the stored aether, or the heat for the alarm.");
        add.accept("unloaded", "A reactor stands still while part of it is not loaded, and goes on later as if nothing had happened.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var dawnsteel = in(AetherMaterial.DAWNSTEEL, Form.PLATE);
        var superalloy = in(AetherMaterial.SUPERALLOY, Form.PLATE);
        ItemLike unlock = MaterialItems.item(AetherMaterial.DAWNSTEEL, Form.PLATE);
        save(out, shaped(ReactorContent.CASING, 4, "DSD", "TFT", "DSD").define('D', dawnsteel).define('S', superalloy).define('T', in(AetherMaterial.STAINLESS_STEEL, Form.PLATE))
                .define('F', ModBlocks.MACHINE_FRAME), unlock);
        save(out, shaped(ReactorContent.WINDOW, 8, "GGG", "GEG", "GGG").define('G', StructureContent.AETHERGLASS).define('E', in(AetherMaterial.ECLIPSITE, Form.CRYSTAL)),
                MaterialItems.item(AetherMaterial.ECLIPSITE, Form.CRYSTAL));
        save(out, shaped(ReactorContent.CORE, 1, "MRM", "DCD", "MIM").define('M', in(AetherMaterial.MIRRORSTEEL, Form.PLATE)).define('R', PartItems.CONTROL_ROD).define('D', dawnsteel)
                .define('C', ModItems.AETHER_CORE).define('I', PartItems.RESONANT_CIRCUIT), PartItems.CONTROL_ROD);
        save(out, shaped(ReactorContent.COIL, 1, "WPW", "WCW", "WPW").define('W', in(AetherMaterial.NIOBIUM_TIN, Form.WIRE)).define('P', superalloy)
                .define('C', PartItems.SUPERCONDUCTING_COIL), PartItems.SUPERCONDUCTING_COIL);
        save(out, shaped(ReactorContent.VENT, 1, "BPB", "PCP", "BPB").define('B', Items.IRON_BARS).define('P', superalloy).define('C', ReactorContent.CASING), ReactorContent.CASING);
        save(out, shaped(ReactorContent.REACTOR, 1, "DPD", "LFL", "RCR").define('D', dawnsteel).define('P', PartItems.DISPLAY_PANEL).define('L', PartItems.LOGIC_CORE)
                .define('F', ModBlocks.MACHINE_FRAME).define('R', PartItems.CONTROL_ROD).define('C', ModItems.AETHER_CORE), PartItems.CONTROL_ROD);
        save(out, shaped(ReactorContent.CORE_REPAIR, 1, " D ", "DCD", " D ").define('D', dawnsteel).define('C', ModItems.AETHER_CORE), unlock);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ReactorContent.PORT)
                .requires(ReactorContent.CASING).requires(ModBlocks.CONDUIT).requires(ModBlocks.ITEM_PIPE).requires(ModBlocks.FLUID_PIPE)
                .unlockedBy("has_reactor_casing", DataGen.has(ReactorContent.CASING))
                .save(out, Aetherworks.id("reactor_port"));
        ItemLike winterbreath = ModFluids.of(AetherMaterial.WINTERBREATH).bucket().get();
        ShapelessRecipeBuilder.shapeless(RecipeCategory.TOOLS, ReactorContent.QUENCH_CHARGE)
                .requires(in(AetherMaterial.BORON, Form.DUST), 2).requires(winterbreath).requires(Items.TNT)
                .unlockedBy("has_" + DataGen.name(winterbreath), DataGen.has(winterbreath))
                .save(out, Aetherworks.id("quench_charge"));
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, blocks().toArray(Block[]::new));
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ReactorContent.WINDOW.get());
        tags.block(BlockTags.IMPERMEABLE, ReactorContent.WINDOW.get());
        tags.damageType(DamageTypeTags.IS_EXPLOSION, List.of(ReactorContent.MELTDOWN_DAMAGE));
        tags.damageType(DamageTypeTags.NO_KNOCKBACK, List.of(ReactorContent.STEAM_DAMAGE));
        tags.damageType(DamageTypeTags.BYPASSES_ARMOR, List.of(ReactorContent.STEAM_DAMAGE));
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        blocks().forEach(loot::dropSelf);
        loot.dropSelf(ReactorContent.WINDOW.get());
    }

    /** The same on every difficulty: the settings decide how strong a meltdown is. */
    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        c.register(ReactorContent.STEAM_DAMAGE, new DamageType("aetherworks.reactor_steam", DamageScaling.NEVER, 0.1f));
        c.register(ReactorContent.MELTDOWN_DAMAGE, new DamageType("aetherworks.meltdown", DamageScaling.NEVER, 0.1f));
    }

    /** All are given by the reactor itself, to whoever is near. */
    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        var burn = given(save, Steps.step("far_ores"), ReactorContent.CONTROLLED_BURN, ReactorContent.REACTOR, AdvancementType.CHALLENGE, 100);
        given(save, burn, ReactorContent.CLOSE_CALL, ReactorContent.QUENCH_CHARGE, AdvancementType.CHALLENGE, 50);
        given(save, burn, ReactorContent.LOAD_BEARING, ReactorContent.RUINED_CORE, AdvancementType.TASK, 0);
    }

    private static AdvancementHolder given(Consumer<AdvancementHolder> save, AdvancementHolder parent, String name, ItemLike icon, AdvancementType type, int experience) {
        var builder = Steps.display(parent, name, icon, type);
        if (experience > 0) builder.rewards(AdvancementRewards.Builder.experience(experience));
        return builder.addCriterion(name, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())).save(save, Steps.id(name));
    }
}
