package com.aetherworks.datagen;

import com.aetherworks.archive.menu.DeskBlock;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** The same for both desks and the Pocket Archive. */
final class DeskData implements FeatureData {
    private static List<DeskBlock> desks() {
        return List.of(DeskContent.DESK.get(), DeskContent.CRAFTING_DESK.get());
    }

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        var casing = p.modLoc("block/archive_casing");
        for (Block desk : desks()) {
            String id = DataGen.name(desk);
            var top = desk == DeskContent.CRAFTING_DESK.get() ? p.modLoc("block/crafting_archive_desk_top") : casing;
            ModelFile off = p.models().orientable(id, casing, p.modLoc("block/" + id), top), on = p.models().orientable(id + "_on", casing, p.modLoc("block/" + id + "_on"), top);
            p.getVariantBuilder(desk).forAllStates(s -> ConfiguredModel.builder().modelFile(s.getValue(DeskBlock.LIT) ? on : off)
                    .rotationY(((int) s.getValue(DeskBlock.FACING).toYRot() + 180) % 360).build());
            p.simpleBlockItem(desk, off);
        }
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.basicItem(DeskContent.POCKET_ARCHIVE.get());
        p.basicItem(DeskContent.BROADCAST_UPGRADE.get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.archive_desk", "Archive Desk");
        add.accept("block.aetherworks.crafting_archive_desk", "Crafting Archive Desk");
        add.accept("item.aetherworks.pocket_archive", "Pocket Archive");
        add.accept("item.aetherworks.broadcast_upgrade", "Broadcast Upgrade");
        add.accept("key.aetherworks.pocket_archive", "Open Pocket Archive");
        tooltip(add, "desk", "Shows everything in an archive.");
        tooltip(add, "crafting_desk", "Shows everything in an archive, crafts with it and writes blueprints.");
        tooltip(add, "broadcast_upgrade", "Right-click a Pocket Archive with this to make it work at any distance and in any dimension.");
        tooltip(add, "aether", "%s of %s aether");
        tooltip(add, "pocket.unlinked", "Use it on an Archive Heart to connect it");
        tooltip(add, "pocket.linked", "Connected to the Heart at %s");
        tooltip(add, "pocket.range", "Works within %s blocks of the Heart");
        tooltip(add, "pocket.anywhere", "Works everywhere");

        gui(add, "search", "Search");
        gui(add, "sort.name", "Sorted by name");
        gui(add, "sort.amount", "Sorted by amount");
        gui(add, "sort.mod", "Sorted by mod");
        gui(add, "ascending", "Ascending");
        gui(add, "descending", "Descending");
        gui(add, "show.all", "Shows everything");
        gui(add, "show.items", "Shows only items");
        gui(add, "show.fluids", "Shows only fluids");
        gui(add, "show.craftable", "Shows only what can be crafted");
        gui(add, "offline", "No running archive");
        gui(add, "loading", "Reading the list");
        gui(add, "empty", "The archive is empty");
        gui(add, "make", "Craft");
        gui(add, "stored", "Stored: %s");
        gui(add, "stored_fluid", "Stored: %s mB");
        gui(add, "fluid.hint", "Click with a bucket or tank to fill it");
        gui(add, "make.hint", "Middle-click or Ctrl-click to have some made");
        gui(add, "millibuckets", "%s mB");
        gui(add, "order", "How much?");
        gui(add, "order.next", "Make");
        gui(add, "keep", "Keep");
        gui(add, "back", "Back");
        gui(add, "plan", "%s %s");
        gui(add, "plan.start", "Start");
        gui(add, "plan.working", "Working it out");
        gui(add, "plan.changed", "Storage has changed. Check again.");
        gui(add, "plan.aether", "Uses about %s aether");
        gui(add, "plan.not_enough", "Something is missing");
        gui(add, "plan.too_complicated", "Too complicated. Try fewer.");
        gui(add, "plan.missing", "Missing");
        gui(add, "plan.made", "To be made");
        gui(add, "plan.stored", "From storage");
        gui(add, "jobs", "Jobs");
        gui(add, "jobs.none", "Nothing is being made");
        gui(add, "jobs.more", "and %s more");
        gui(add, "job.done", "%s of %s");
        gui(add, "job.waiting", "Waiting");
        gui(add, "job.cancelling", "Being cancelled");
        gui(add, "job.no_room", "Waiting for room");
        gui(add, "job.running", "%s for %s");
        gui(add, "job.owner", "Asked for by %s");
        gui(add, "job.automatic", "Asked for by the archive");
        gui(add, "job.steps", "Click to see its steps");
        gui(add, "job.cancel", "Cancel");
        gui(add, "job.forget", "Give up what is in the machines");
        gui(add, "job.forget.question", "The archive will no longer wait for these runs: %s. What is in the machines stays there.");
        gui(add, "step", "%s running, %s left");
        gui(add, "step.waiting", "Waiting, %s left");
        gui(add, "stock", "Stock");
        gui(add, "stock.none", "Nothing is kept in stock. Order something and choose Keep.");
        gui(add, "stock.hint", "Made again whenever there is less");
        gui(add, "stock.stop", "Stop keeping it");
        gui(add, "to_sheet", "Lay out a blueprint");
        gui(add, "to_grid", "Back to the crafting grid");
        gui(add, "clear_grid", "Empty the grid");
        gui(add, "clear_sheet", "Empty the sheet");
        gui(add, "exact", "Only the same items");
        gui(add, "substitutes", "Other items that fit may be used");
        gui(add, "crafting", "For crafting");
        gui(add, "processing", "For machines");
        gui(add, "write", "Write the blueprint");
        gui(add, "amount", "Amount");
        gui(add, "set", "Set");
        gui(add, "sheet.input", "What goes in. Click with an item, or right-click with a bucket for its fluid.");
        gui(add, "sheet.output", "What comes out, the main thing first");
        gui(add, "sheet.catalyst", "What must lie in the machine and is not used up, such as a die. May be empty.");
        gui(add, "sheet.machine", "The machine that has to do it. If empty, any machine that takes the things is used.");
        gui(add, "sheet.amount", "Scroll or middle-click to change the amount");

        message(add, "desk.stock_full", "An archive can keep %s kinds in stock");
        message(add, "desk.no_longer", "This can no longer be made");
        message(add, "desk.no_room", "There is no room for what lies in the grid");
        message(add, "desk.no_recipe", "This is not a recipe");
        message(add, "desk.incomplete", "At least one input and one output are needed");
        message(add, "desk.no_blueprint", "Put a blank blueprint in first");
        message(add, "desk.too_much_detail", "This is too much detail for a blueprint");
        message(add, "pocket.linked", "Connected to this archive");
        message(add, "pocket.not_linked", "Use the Pocket Archive on an Archive Heart first");
        message(add, "pocket.not_running", "The archive does not run");
        message(add, "pocket.not_loaded", "The Archive Heart cannot be reached");
        message(add, "pocket.too_far", "Too far away from the Archive Heart");
        message(add, "pocket.empty", "The Pocket Archive needs more aether");
        add.accept("jei.aetherworks.desk.missing", "Not everything is there. The rest will be laid out.");
        add.accept("jei.aetherworks.desk.no_sheet", "Choose \"Lay out a blueprint\" at the desk first");
        add.accept("jei.aetherworks.desk.not_a_recipe", "A blueprint cannot describe this");

        Steps.advancement(add, "archive_desk", "At Your Service", "Craft an Archive Desk to look into your archive");
        Steps.advancement(add, "crafting_archive_desk", "Everything Within Reach", "Craft a Crafting Archive Desk");
        Steps.advancement(add, "pocket_archive", "Deep Pockets", "Craft a Pocket Archive and take your storage with you");

        guide(add, "desks", "Desks");
        guide(add, "desk", "Shows all items and fluids of its archive in one list. Uses %s aether a tick.");
        guide(add, "desk.clicks", "Click to take a stack, right-click for half, and shift-click to move a stack to your inventory. Hold shift and scroll to move single items. Click the list with something in your hand to store it, or shift-click it in your inventory. Buckets and tanks are filled by clicking a fluid, and emptied by right-clicking the list.");
        guide(add, "desk.search", "The search finds names. Start a word with @ for a mod, # for a tag or $ for the text below a name. With several words, all have to fit.");
        guide(add, "desk.orders", "Things that the archive can craft are marked. Middle-click one to order it. You see what is needed before it starts. You can also keep an amount in stock, for up to %s things.");
        guide(add, "desk.crafting", "A desk with a crafting grid. After each craft the archive fills the grid again. Shift-click makes up to one stack. What lies in the grid stays there. Uses %s aether a tick.");
        guide(add, "desk.sheet", "The same desk writes blueprints. Switch to the blue sheet, lay out a recipe for crafting or for machines, put in a blank blueprint and press the pen. JEI can fill both the grid and the sheet.");
        guide(add, "desk.pocket", "A desk to carry around. Use it on a Heart to connect it. It works within %s blocks of the Heart, holds %s aether and uses %s a tick while it is open. Charge it in an Aether Battery. You can choose a key for it in the controls.");
        guide(add, "desk.broadcast", "Lets a Pocket Archive work at any distance and in any dimension, as long as the Heart is loaded. Right-click the Pocket Archive with it in your inventory.");
    }

    private static void tooltip(BiConsumer<String, String> add, String id, String text) {
        add.accept("tooltip.aetherworks.desk." + id, text);
    }

    private static void gui(BiConsumer<String, String> add, String id, String text) {
        add.accept("gui.aetherworks.desk." + id, text);
    }

    private static void message(BiConsumer<String, String> add, String id, String text) {
        add.accept("message.aetherworks." + id, text);
    }

    private static void guide(BiConsumer<String, String> add, String id, String text) {
        add.accept("guide.aetherworks.archive." + id, text);
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var solder = in(AetherMaterial.SOLDER, Form.WIRE);
        var bell = in(AetherMaterial.CHIMESILVER, Form.WIRE);
        save(out, shaped(DeskContent.DESK, 1, "PDP", "PFP", " S ").define('P', in(AetherMaterial.STEEL, Form.PLATE)).define('D', PartItems.DISPLAY_PANEL)
                .define('F', ModBlocks.MACHINE_FRAME).define('S', solder), PartItems.DISPLAY_PANEL);
        save(out, shaped(DeskContent.CRAFTING_DESK, 1, " C ", "WDW", " S ").define('C', Items.CRAFTING_TABLE).define('W', in(AetherMaterial.DUSKSILVER, Form.WIRE))
                .define('D', DeskContent.DESK).define('S', solder), DeskContent.DESK);
        // Only an empty battery, because its aether would be lost.
        save(out, shaped(DeskContent.POCKET_ARCHIVE, 1, "WDW", "CBT").define('W', bell).define('D', DeskContent.DESK)
                .define('C', in(AetherMaterial.COBALT, Form.INGOT)).define('T', in(AetherMaterial.TANTALUM, Form.INGOT))
                .define('B', DataComponentIngredient.of(true, new ItemStack(machine(MachineType.BATTERY)))), DeskContent.DESK);
        save(out, shaped(DeskContent.BROADCAST_UPGRADE, 1, " V ", "WEW", " G ").define('V', in(AetherMaterial.VEXALITE, Form.CRYSTAL)).define('W', bell)
                .define('E', Items.ENDER_PEARL).define('G', in(AetherMaterial.GALLIUM, Form.INGOT)), DeskContent.POCKET_ARCHIVE);
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, desks().toArray(Block[]::new));
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        desks().forEach(loot::dropSelf);
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        var desk = Steps.item(save, Steps.step("total_recall"), "archive_desk", DeskContent.DESK, AdvancementType.TASK);
        Steps.item(save, desk, "crafting_archive_desk", DeskContent.CRAFTING_DESK, AdvancementType.TASK);
        Steps.item(save, desk, "pocket_archive", DeskContent.POCKET_ARCHIVE, AdvancementType.GOAL);
    }
}
