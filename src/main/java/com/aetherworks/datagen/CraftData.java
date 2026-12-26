package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.archive.craft.MakerBlock;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** The same for autocrafting. */
final class CraftData implements FeatureData {
    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        var casing = p.modLoc("block/archive_casing");
        for (Block block : List.of(CraftContent.FOREMAN.get(), CraftContent.ASSEMBLER.get())) {
            String id = DataGen.name(block);
            ModelFile off = p.models().cubeColumn(id, p.modLoc("block/" + id), casing), on = p.models().cubeColumn(id + "_on", p.modLoc("block/" + id + "_on"), casing);
            p.getVariantBuilder(block).forAllStates(s -> ConfiguredModel.builder().modelFile(s.getValue(MakerBlock.LIT) ? on : off).build());
            p.simpleBlockItem(block, off);
        }
        Block core = CraftContent.PLANNING_CORE.get();
        p.simpleBlockWithItem(core, p.models().cubeAll("planning_core", p.modLoc("block/planning_core")));
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        ModelFile written = p.withExistingParent("blueprint_written", "item/generated").texture("layer0", p.modLoc("item/blueprint"));
        p.withExistingParent("blueprint", "item/generated").texture("layer0", p.modLoc("item/blueprint_blank")).override().predicate(Aetherworks.id("written"), 1).model(written);
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("item.aetherworks.blueprint", "Blueprint");
        add.accept("block.aetherworks.archive_foreman", "Archive Foreman");
        add.accept("block.aetherworks.archive_assembler", "Archive Assembler");
        add.accept("block.aetherworks.planning_core", "Planning Core");

        tooltip(add, "blank", "Blank. Write a recipe on it at a Crafting Archive Desk.");
        tooltip(add, "makes", "Makes");
        tooltip(add, "needs", "From");
        tooltip(add, "crafting", "Crafted by an Archive Assembler");
        tooltip(add, "substitutes", "Crafted by an Archive Assembler, also with similar items");
        tooltip(add, "machine", "Made in: %s, next to an Archive Foreman");
        tooltip(add, "any_machine", "Made in any machine next to an Archive Foreman");
        tooltip(add, "catalyst", "Needs a %s in the machine");
        tooltip(add, "clear", "Sneak and right-click to clear");
        tooltip(add, "foreman", "Lets an archive use machines beside it or on its conduits. Holds blueprints for them.");
        tooltip(add, "assembler", "Crafts things for an archive. Holds blueprints for them.");
        tooltip(add, "planning_core", "Lets an archive work on one more job at once, up to %s.");

        gui(add, "items", "%s %s");
        gui(add, "fluid", "%s mB of %s");
        gui(add, "priority.hint", "A blueprint in the block with the highest priority is used first.");
        gui(add, "sets", "Sets at once: %s");
        gui(add, "sets.hint", "How many times the things for one run may be in a machine together, up to %s.");
        gui(add, "machines", "Machines in reach: %s");
        gui(add, "time", "Ticks for one craft: %s");

        waiting(add, "missing", "Missing: %s");
        waiting(add, "earlier", "Waits for %s from an earlier step");
        waiting(add, "broken", "The recipe of this blueprint is gone");
        waiting(add, "busy", "Every machine for it is busy");
        waiting(add, "leftover", "Old fluid is in the way and storage has no room for it: %s. Shift-click its tank to empty it.");
        waiting(add, "no_assembler", "No Assembler has the blueprint");
        waiting(add, "no_foreman", "No Foreman has the blueprint");
        waiting(add, "no_machine", "The Foreman does not reach a machine: %s");
        waiting(add, "any_machine", "any that takes it");
        waiting(add, "unloaded", "The machine is in a place that is not loaded");
        waiting(add, "closed", "Something cannot get into the machine: %s. Check its sides and the conduits.");
        waiting(add, "unfinished", "The structure is not complete: %s");
        waiting(add, "no_catalyst", "%s needs a %s");
        waiting(add, "no_power", "Not enough aether");
        waiting(add, "where", "%s at %s");
        waiting(add, "far", "%s is not loaded");
        waiting(add, "unreachable", "No Foreman reaches %s any more");
        waiting(add, "still", "%s does not work. Check its power.");
        waiting(add, "silent", "%s has given nothing for a minute");
        waiting(add, "elsewhere", "The result was taken somewhere else: %s. Put it into storage, or cancel.");
        waiting(add, "offline", "The archive is not running");
        waiting(add, "queued", "Waits for its turn. A Planning Core allows one more job at once.");

        add.accept("message.aetherworks.craft.finished", "Your archive has finished: %s");
        jobs(add, "list", "%s archives have a file of jobs (page %s of %s)");
        jobs(add, "entry", "%s: %s");
        jobs(add, "place", "its Heart was last at %s in %s");
        jobs(add, "no_place", "its Heart does not stand anywhere");
        jobs(add, "none", "There are no jobs with the id %s");
        jobs(add, "restored", "Made an Archive Heart with the jobs of %s");

        Steps.advancement(add, "written_down", "Written Down", "Craft a Blueprint");
        Steps.advancement(add, CraftContent.DELEGATION, "Delegation", "Let your archive finish an order for you");
        guide((key, text) -> add.accept("guide.aetherworks.autocrafting." + key, text));
    }

    private static void tooltip(BiConsumer<String, String> add, String id, String text) {
        add.accept("tooltip.aetherworks.craft." + id, text);
    }

    private static void gui(BiConsumer<String, String> add, String id, String text) {
        add.accept("gui.aetherworks.craft." + id, text);
    }

    private static void waiting(BiConsumer<String, String> add, String id, String text) {
        gui(add, "wait." + id, text);
    }

    private static void jobs(BiConsumer<String, String> add, String id, String text) {
        add.accept("message.aetherworks.jobs." + id, text);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "Autocrafting");
        add.accept("intro", "An archive can make what it does not have. Write down how with blueprints, give them to an Assembler or a Foreman, and order at a desk.");
        add.accept("writing", "Blueprints");
        add.accept("blueprint", "Holds one recipe, written at a Crafting Archive Desk. It can be for a crafting table or for a machine. Sneak and right-click to clear it.");
        add.accept("substitutes", "A crafting blueprint may allow similar items. Then any planks do, not only the kind that is drawn.");
        add.accept("makers", "Who Does the Work");
        add.accept("assembler", "Crafts from up to %s blueprints. One craft takes %s ticks and %s aether a tick. It uses %s aether a tick otherwise.");
        add.accept("speed", "Each Speed Upgrade halves the time of an Assembler. Up to %s fit.");
        add.accept("foreman", "Holds up to %s blueprints for machines. It brings things into every machine that touches it, or that item and fluid conduits join to it, and takes the results back. It uses %s aether a tick.");
        add.accept("conduits", "Conduits have to touch the Foreman with the same colour as the machine. Slow conduits make it wait before it sends more. Fluids need a fluid conduit or a machine that touches it.");
        add.accept("machine", "The machine must be empty, powered and ready, with its die in place. A Foreman puts in one set of things at a time. You can allow up to %s. It does not use chests, tanks and the like.");
        add.accept("several", "When several machines can do the same work, a job uses all of them at once.");
        add.accept("ordering", "Orders");
        add.accept("plan", "Before a job starts you see what it takes from storage, what it makes on the way and what is missing. Nothing is taken until you start it.");
        add.accept("planning_core", "An archive works on %s job at once. Each Planning Core allows one more, up to %s. It uses %s aether a tick.");
        add.accept("stock", "You can also keep things in stock. When there is less than you set, the archive makes more. If there is not enough for all of it, it makes what it can. It does so for up to %s kinds.");
        add.accept("trouble", "When Something Goes Wrong");
        add.accept("cancel", "When you cancel a job, everything it has goes back to storage. Machines finish what is in them first. If storage is full, the job waits until there is room.");
        add.accept("broken", "If a machine is broken while it works, its things drop on the ground. The job takes new ones from storage, or shows what is missing.");
        add.accept("elsewhere", "If something else empties a machine first, such as an extracting conduit, the job waits until the results are in storage. It does not make them again.");
        add.accept("abandon", "If a machine gives nothing for %s seconds, a cancelled job can give up on it. What is in the machine stays there.");
        add.accept("restart", "Jobs are saved with the world, and belong to the Heart. If you move the Heart, they go with it.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var steel = in(AetherMaterial.STAINLESS_STEEL, Form.PLATE);
        var mnemosite = in(AetherMaterial.MNEMOSITE, Form.CRYSTAL);
        save(out, shaped(CraftContent.BLUEPRINT, 8, "PMP", " F ", "PSP").define('P', Items.PAPER).define('M', mnemosite).define('F', in(AetherMaterial.AETHERWEAVE, Form.FIBER))
                .define('S', in(AetherMaterial.SOLDER, Form.WIRE)), Items.PAPER);
        save(out, shaped(CraftContent.FOREMAN, 1, "PLP", "WAW", "PMP").define('P', steel).define('L', PartItems.LOGIC_CORE).define('A', ModItems.AETHER_CORE).define('M', PartItems.AETHER_MOTOR)
                .define('W', in(AetherMaterial.DUSKSILVER, Form.WIRE)), PartItems.LOGIC_CORE);
        save(out, shaped(CraftContent.ASSEMBLER, 1, "PLP", "MCM", "PWP").define('P', steel).define('L', PartItems.LOGIC_CORE).define('C', Items.CRAFTING_TABLE).define('M', PartItems.AETHER_MOTOR)
                .define('W', in(AetherMaterial.NICHROME, Form.WIRE)), PartItems.LOGIC_CORE);
        save(out, shaped(CraftContent.PLANNING_CORE, 1, "HMH", "PLP", "H H").define('H', in(AetherMaterial.HALLOWBRASS, Form.PLATE)).define('P', in(AetherMaterial.PLATINUM, Form.PLATE))
                .define('L', PartItems.LOGIC_CORE).define('M', mnemosite), PartItems.LOGIC_CORE);
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, CraftContent.FOREMAN.get(), CraftContent.ASSEMBLER.get(), CraftContent.PLANNING_CORE.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(CraftContent.FOREMAN.get());
        loot.dropSelf(CraftContent.ASSEMBLER.get());
        loot.dropSelf(CraftContent.PLANNING_CORE.get());
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        AdvancementHolder written = Steps.item(save, Steps.step("total_recall"), "written_down", CraftContent.BLUEPRINT, AdvancementType.TASK);
        Steps.display(written, CraftContent.DELEGATION, CraftContent.FOREMAN, AdvancementType.GOAL)
                .addCriterion(CraftContent.DELEGATION, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())).save(save, Steps.id(CraftContent.DELEGATION));
    }
}
