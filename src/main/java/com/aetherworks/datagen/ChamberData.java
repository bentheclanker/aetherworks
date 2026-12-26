package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.Order;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.in;
import static com.aetherworks.datagen.Job.save;
import static com.aetherworks.datagen.Job.shaped;

/** The Node Engineering Chamber and its parts. */
final class ChamberData implements FeatureData {
    private static List<Block> blocks() {
        return List.of(ChamberContent.CHAMBER.get(), ChamberContent.CASING.get(), ChamberContent.FOCUS.get(), ChamberContent.PORT.get());
    }

    @Override
    public void blockStates(BlockStateProvider p) {
        Block chamber = ChamberContent.CHAMBER.get(), casing = ChamberContent.CASING.get(), focus = ChamberContent.FOCUS.get();
        var side = p.modLoc("block/chamber_casing");
        var off = p.models().orientable("node_chamber", side, p.modLoc("block/node_chamber_front"), side);
        var on = p.models().orientable("node_chamber_on", side, p.modLoc("block/node_chamber_front_on"), side);
        p.horizontalBlock(chamber, state -> state.getValue(PlantControllerBlock.LIT) ? on : off);
        p.simpleBlockItem(chamber, off);
        p.simpleBlockWithItem(casing, p.cubeAll(casing));
        // A lens on both ends, so that it fits the floor and the ceiling.
        p.simpleBlockWithItem(focus, p.models().cubeColumn("chamber_focus", side, p.modLoc("block/chamber_focus")));
        p.simpleBlockWithItem(ChamberContent.WINDOW.get(), p.models().cubeAll("chamber_window", p.modLoc("block/chamber_window")).renderType("translucent"));
        StructureData.port(p, ChamberContent.PORT.get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.node_chamber", "Node Engineering Chamber");
        add.accept("block.aetherworks.chamber_port", "Chamber Port");
        block(add, "chamber_casing", "Chamber Casing", "Walls of a Node Engineering Chamber.");
        block(add, "chamber_focus", "Chamber Focus", "One goes in the middle of the floor of a Node Engineering Chamber, and one in the middle of its ceiling.");
        block(add, "chamber_window", "Chamber Window", "Fills the four sides of a Node Engineering Chamber.");
        add.accept("port_mode.aetherworks.chamber_input", "Input");
        add.accept("port_mode.aetherworks.chamber_results", "Results");
        gui((key, text) -> add.accept("gui.aetherworks.chamber." + key, text));
        add.accept("jei.aetherworks.node_chamber.risk", "Goes wrong: %s%%");
        add.accept("jei.aetherworks.node_chamber.larger", "Larger nodes are riskier");
        Steps.advancement(add, ChamberContent.SAFE_HANDS, "Safe Hands", "Merge two nodes in a Node Engineering Chamber without a mishap");
        guide((key, text) -> add.accept("guide.aetherworks.chamber." + key, text));
    }

    private static void block(BiConsumer<String, String> add, String id, String name, String tooltip) {
        add.accept("block.aetherworks." + id, name);
        add.accept("block.aetherworks." + id + ".tooltip", tooltip);
    }

    private static void gui(BiConsumer<String, String> gui) {
        operation(gui, "merge", "Merge", "Makes one node out of two. It keeps the type of the first.");
        operation(gui, "grow", "Grow", "Gives the node " + Order.GROWTH + " more capacity.");
        operation(gui, "reshape", "Reshape", "Turns the node into the type you choose. Nothing else changes.");
        operation(gui, "shift", "Shift essence", "Moves " + Order.SHIFT + " from the other essences to the one you choose.");
        operation(gui, "mend", "Mend", "Makes a degraded node whole again, so that it refills at full speed. Nothing else changes.");

        gui.accept("status.not_formed", "Not finished");
        gui.accept("status.working", "Working");
        gui.accept("status.ready", "Ready");
        gui.accept("status.no_node", "Put a jar with a node in the first slot");
        gui.accept("status.no_second", "Needs a second node");
        gui.accept("status.ravenous", "The second node must not be ravenous");
        gui.accept("status.largest", "A node cannot get any larger");
        gui.accept("status.same_type", "The node is of this type already");
        gui.accept("status.one_essence", "The node has no other essence to give");
        gui.accept("status.not_degraded", "The node is not degraded");
        gui.accept("status.result_full", "Take the last result out first");
        gui.accept("status.no_reagents", "Needs more reagents");
        gui.accept("status.no_liquid_aether", "Needs more Liquid Aether");
        gui.accept("status.no_radiance", "Needs more radiance");
        gui.accept("status.no_stillwater", "Needs more stillwater");
        gui.accept("status.no_aether", "Needs aether");

        gui.accept("becomes", "%s, capacity %s");
        gui.accept("becomes_degraded", "%s, %s, degraded");
        gui.accept("risk", "Goes wrong: %s%%");
        gui.accept("no_risk", "Cannot go wrong");
        gui.accept("mishaps", "Degraded %s%%, volatile %s%%, tainted %s%%");
        gui.accept("risk.hint", "If it goes wrong, the work is still done, but one thing happens to the node:");
        gui.accept("mishap.degraded", "%s in 100: it is degraded");
        gui.accept("mishap.volatile", "%s in 100: it becomes volatile");
        gui.accept("mishap.tainted", "%s in 100: it becomes tainted");
        gui.accept("risk.always", "It also causes %s corruption here. The node is never lost.");
        gui.accept("risk.never", "The node is never lost.");
        gui.accept("start", "Start");
        gui.accept("stop", "Stop");
        gui.accept("stop.hint", "Shift-click to stop. You get the nodes back as they were, but nothing that was used up.");
        gui.accept("progress", "%s%%, %s s left");
        gui.accept("cost.time", "Takes %s s");
        gui.accept("cost.aether", "%s aether, %s in each tick");
        gui.accept("cost.fluid", "%s mB %s");
        gui.accept("item", "%s x %s");
        gui.accept("fluid.liquid_aether", "Liquid Aether");
        gui.accept("fluid.stillwater", "stillwater");
        gui.accept("fluid.radiance", "radiance");
        gui.accept("slot.first", "First node");
        gui.accept("slot.first.hint", "The node to be worked on, in its jar");
        gui.accept("slot.second", "Second node");
        gui.accept("slot.second.hint", "Only for merging. Its empty jar stays here.");
        gui.accept("slot.reagent", "Reagents");
        gui.accept("slot.result", "Result");
        gui.accept("upgrades", "Takes Speed, Efficiency and Ward Upgrades. They count for work that starts after they are put in.");
        gui.accept("tank.liquid_aether", "Empty (Liquid Aether)");
        gui.accept("tank.stillwater", "Empty (stillwater)");
        gui.accept("tank.radiance", "Empty (radiance)");
    }

    private static void operation(BiConsumer<String, String> gui, String id, String name, String hint) {
        gui.accept("operation." + id, name);
        gui.accept("operation." + id + ".hint", hint);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "Node Chamber");
        add.accept("intro", "The Node Engineering Chamber works on nodes in Node Jars. It merges, enlarges and changes them, and can make a node of up to %s capacity.");
        add.accept("build", "Building it");
        add.accept("build_text", "The Node Engineering Chamber itself goes in the middle of the front, in layer 2. The four sides are Chamber Windows. Up to %s of the %s Chamber Casings may be Chamber Ports.");
        add.accept("layer", "Layer %s");
        add.accept("supplies", "Supplies");
        add.accept("supplies_text", "It holds %s aether. Its tanks hold %s mB of Liquid Aether, %s mB of stillwater to cool it and %s mB of radiance. Everything goes in and out through the ports, and an Aether Wrench sets each one to everything, input or results.");
        add.accept("operations", "Operations");
        add.accept("operations_text", "Put a jar with a node in the first slot and choose what to do. The screen shows what will come out, what it takes and how likely it is to go wrong. Nothing happens until you press Start.");
        add.accept("merge", "Merge. The new node has the larger capacity and %s%% of the smaller, the type of the first node, a mix of the essences of both, and %s%% of their aether. Takes one aetherium plate for each %s capacity of the second node, which must not be ravenous.");
        add.accept("grow", "Grow. Adds %s capacity. Takes a vexalite crystal and a terra mote.");
        add.accept("reshape", "Reshape. Gives the node any type. Takes a terra mote for stable, two lumen motes for bright, an ember mote for volatile, a tide mote for fading, an umbra mote for tainted, and an umbra mote with a hollowite crystal for ravenous.");
        add.accept("shift", "Shift essence. Adds %s to one essence and takes as much from the others. Takes a mote of that essence.");
        add.accept("mend", "Mend. Makes a degraded node whole again. Takes an aetherium plate.");
        add.accept("cost", "%s: %s s, %s aether, %s mB of Liquid Aether, %s mB of stillwater.");
        add.accept("cost_radiance", "%s: %s s, %s aether, %s mB of Liquid Aether, %s mB of stillwater, %s mB of radiance.");
        add.accept("risk", "When it goes wrong");
        add.accept("risk_text", "Merging goes wrong %s times in 100, reshaping %s, growing and shifting %s, and mending %s. Add %s for each full %s capacity of the result above %s, and %s if the first node is troubled. It is never more than %s.");
        add.accept("mishap_text", "The work is done even then. But out of 100 mishaps, %s leave the node degraded, %s make it volatile and %s make it tainted. Each causes %s corruption. A node is never lost.");
        add.accept("breaking", "Interruptions");
        add.accept("breaking_text", "Without aether or stillwater, or with a hole in the wall, the work waits. If you stop it or break the controller, you get both jars back as they were. What was used up is lost.");
        add.accept("essences", "Essences");
        add.accept("essences_text", "Lumen makes mishaps rarer by %s in 100. With Umbra the chamber uses 25%% less aether and fluids, but mishaps are more common by as much. One shard lasts for %s operations.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var hallowbrass = in(AetherMaterial.HALLOWBRASS, Form.PLATE);
        var murksteel = in(AetherMaterial.MURKSTEEL, Form.PLATE);
        save(out, shaped(ChamberContent.CASING, 4, "HTH", "MFM", "HTH").define('H', hallowbrass).define('T', in(AetherMaterial.TUNGSTEN, Form.INGOT)).define('M', murksteel)
                .define('F', ModBlocks.MACHINE_FRAME), MaterialItems.item(AetherMaterial.HALLOWBRASS, Form.PLATE));
        save(out, shaped(ChamberContent.FOCUS, 1, "HLH", "RCR", "H H").define('H', hallowbrass).define('L', PartItems.FOCUS_LENS).define('R', in(AetherMaterial.GRAPHITE, Form.ROD))
                .define('C', ModItems.AETHER_CORE), PartItems.FOCUS_LENS);
        save(out, shaped(ChamberContent.WINDOW, 8, "GGG", "GNG", "GGG").define('G', StructureContent.AETHERGLASS).define('N', in(AetherMaterial.NODEGLASS, Form.CRYSTAL)),
                MaterialItems.item(AetherMaterial.NODEGLASS, Form.CRYSTAL));
        save(out, shaped(ChamberContent.CHAMBER, 1, "PLP", "CFC", "MRM").define('P', in(AetherMaterial.PLATINUM, Form.PLATE)).define('L', PartItems.FOCUS_LENS).define('C', ModItems.AETHER_CORE)
                .define('F', ModBlocks.MACHINE_FRAME).define('M', murksteel).define('R', PartItems.RESONANT_CIRCUIT), PartItems.FOCUS_LENS);
        ShapelessRecipeBuilder.shapeless(RecipeCategory.BUILDING_BLOCKS, ChamberContent.PORT)
                .requires(ChamberContent.CASING).requires(ModBlocks.CONDUIT).requires(ModBlocks.ITEM_PIPE).requires(ModBlocks.FLUID_PIPE)
                .unlockedBy("has_chamber_casing", DataGen.has(ChamberContent.CASING))
                .save(out, Aetherworks.id("chamber_port"));
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, blocks().toArray(Block[]::new));
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ChamberContent.WINDOW.get());
        tags.block(BlockTags.IMPERMEABLE, ChamberContent.WINDOW.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        blocks().forEach(loot::dropSelf);
        loot.dropSelf(ChamberContent.WINDOW.get());
    }

    /** Given by the chamber itself, to whoever started the work. */
    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.display(Steps.step("altar"), ChamberContent.SAFE_HANDS, ChamberContent.CHAMBER, AdvancementType.CHALLENGE).rewards(AdvancementRewards.Builder.experience(100))
                .addCriterion(ChamberContent.SAFE_HANDS, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())).save(save, Steps.id(ChamberContent.SAFE_HANDS));
    }
}
