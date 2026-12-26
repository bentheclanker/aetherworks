package com.aetherworks.datagen;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.CellItem;
import com.aetherworks.archive.block.ConnectorBlock;
import com.aetherworks.archive.block.HeartBlock;
import com.aetherworks.archive.block.ShelfBlock;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.vault.VaultContent;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** Models, text, loot, tags, recipes and advancements of the parts of an archive that store things. */
final class ArchiveData implements FeatureData {
    private static List<Block> connectors() {
        return List.of(ArchiveContent.INTAKE.get(), ArchiveContent.DISPATCHER.get(), ArchiveContent.ANNEX.get());
    }

    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        Block heart = ArchiveContent.HEART.get();
        ModelFile off = p.models().cubeAll("archive_heart", p.modLoc("block/archive_heart")), on = p.models().cubeAll("archive_heart_on", p.modLoc("block/archive_heart_on"));
        p.getVariantBuilder(heart).forAllStates(s -> ConfiguredModel.builder().modelFile(s.getValue(HeartBlock.LIT) ? on : off).build());
        p.simpleBlockItem(heart, off);

        var casing = p.modLoc("block/archive_casing");
        ModelFile[] shelves = new ModelFile[ShelfBlockEntity.SLOTS + 1];
        for (int i = 0; i < shelves.length; i++) shelves[i] = p.models().orientable("archive_shelf_" + i, casing, p.modLoc("block/archive_shelf_" + i), casing);
        p.getVariantBuilder(ArchiveContent.SHELF.get()).forAllStates(s -> ConfiguredModel.builder().modelFile(shelves[s.getValue(ShelfBlock.CRYSTALS)])
                .rotationY(((int) s.getValue(ShelfBlock.FACING).toYRot() + 180) % 360).build());
        p.simpleBlockItem(ArchiveContent.SHELF.get(), shelves[0]);

        // Their front touches another block, so the sign is at the back.
        for (Block block : connectors()) {
            String id = DataGen.name(block);
            ModelFile model = p.models().cube(id, casing, casing, p.modLoc("block/archive_port"), p.modLoc("block/" + id), casing, casing).texture("particle", casing);
            p.getVariantBuilder(block).forAllStates(s -> {
                Direction facing = s.getValue(ConnectorBlock.FACING);
                return ConfiguredModel.builder().modelFile(model).rotationX(facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0)
                        .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360).build();
            });
            // In a hand it shows its sign.
            p.simpleBlockItem(block, p.models().orientable(id + "_item", casing, p.modLoc("block/" + id), casing));
        }
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        for (var list : List.of(ArchiveContent.ITEM_CRYSTALS, ArchiveContent.FLUID_CRYSTALS)) for (var crystal : list) p.basicItem(crystal.get());
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        block(add, "heart", "Archive Heart", "Runs an archive. Each archive needs exactly one.");
        block(add, "shelf", "Archive Shelf", "Holds up to 8 memory crystals. Use a crystal on it to put it in.");
        block(add, "intake", "Archive Intake", "Stores what is in the block in front of it.");
        block(add, "dispatcher", "Archive Dispatcher", "Sends chosen things from storage into the block in front of it.");
        block(add, "annex", "Archive Annex", "Makes the chest, tank or machine in front of it part of the storage.");
        String[] items = {"4k", "32k", "262k", "2M"}, fluids = {"64", "512", "4k", "32k"};
        for (int i = 0; i < items.length; i++) {
            add.accept(ArchiveContent.ITEM_CRYSTALS.get(i).get().getDescriptionId(), items[i] + " Memory Crystal");
            add.accept(ArchiveContent.FLUID_CRYSTALS.get(i).get().getDescriptionId(), fluids[i] + " Fluid Crystal");
        }
        tooltip(add, "crystal", "Holds %s items of up to %s kinds");
        tooltip(add, "fluid_crystal", "Holds %s buckets of up to %s fluids");
        tooltip(add, "crystal.used", "%s of %s items, %s of %s kinds");
        tooltip(add, "fluid_crystal.used", "%s of %s buckets, %s of %s fluids");
        tooltip(add, "crystal.unknown", "%s kinds from missing mods. They are kept safe.");
        tooltip(add, "crystal.use", "Works in an Archive Shelf. Keeps its contents when taken out.");

        gui(add, "allow", "Only these");
        gui(add, "deny", "All but these");
        gui(add, "deny.hint", "Whether it takes only what is above, or everything else. Without samples it takes everything.");
        gui(add, "same", "Same item");
        gui(add, "exact", "Exact match");
        gui(add, "exact.hint", "Same item: damage, names and enchantments do not matter. Exact match: they have to be the same.");
        gui(add, "sample.hint", "Click with an item, or shift-click one below, to set a sample. Right-click with a bucket for its fluid. The item stays yours.");
        gui(add, "send.hint", "Click with an item, or shift-click one below, to send it. Right-click with a bucket for its fluid. Click a sample to choose it, and again to clear it.");
        gui(add, "priority", "Priority: %s");
        gui(add, "priority.hint", "Things go to the highest priority first, and are taken from the lowest first.");
        gui(add, "choose", "Set or choose a sample");
        gui(add, "send_always", "Send always");
        gui(add, "keep", "Keep %s there");
        gui(add, "keep_fluid", "Keep %s mB there");
        gui(add, "keep.hint", "Send it as long as it fits, or only until the block has a chosen amount. This cannot count what is behind a conduit.");
        gui(add, "amount.hint", "Changes the amount to keep. Hold shift for bigger steps.");
        gui(add, "order", "Make it if missing");
        gui(add, "no_order", "Only from storage");
        gui(add, "order.hint", "Whether the archive crafts it when there is not enough. This needs a blueprint for it.");
        gui(add, "control.hint", "When it works.");
        gui(add, "status.idle", "Waiting");
        gui(add, "status.working", "Working");
        gui(add, "status.showing", "Part of the storage");
        gui(add, "status.offline", "No running archive");
        gui(add, "status.no_target", "Nothing in front that it can use");
        gui(add, "status.shared", "An Annex already uses that block");
        gui(add, "status.switched_off", "Switched off by redstone");
        gui(add, "status.full", "No room");
        gui(add, "status.no_count", "Cannot count behind a conduit");
        gui(add, "crystal.loading", "Being read");
        gui(add, "crystal.copy", "Another crystal with the same contents is in use, so this one waits");
        gui(add, "crystal.unknown", "Its contents were not found in this world");
        gui(add, "heart.running", "Running");
        gui(add, "heart.starting", "Starting");
        gui(add, "heart.no_power", "Not enough aether");
        gui(add, "heart.two_hearts", "There is a second Heart at %s. Remove one of them.");
        gui(add, "heart.two_hearts_far", "There is a second Heart at %s in another dimension. Remove one of them.");
        gui(add, "heart.too_many", "Too many devices. An archive can have %s.");
        gui(add, "heart.cost", "Uses %s aether a tick");
        gui(add, "heart.devices", "Devices: %s");
        gui(add, "heart.crystals", "Memory crystals: %s");
        gui(add, "heart.kinds", "Kinds stored: %s");
        gui(add, "heart.items", "Items: %s of %s");
        gui(add, "heart.fluid", "Buckets: %s of %s");
        gui(add, "heart.energy", "%s of %s aether");

        cells(add, "list", "%s memory crystals have contents (page %s of %s)");
        cells(add, "entry", "%s: %s, %s kinds, %s in total, %s");
        cells(add, "unreadable", "%s: cannot be read");
        cells(add, "unused", "not in a loaded shelf");
        cells(add, "in_shelf", "in the shelf at %s in %s");
        cells(add, "none", "There are no contents with the id %s");
        cells(add, "restored", "Made a %s with the contents of %s");

        Steps.advancement(add, "total_recall", "Total Recall", "Craft an Archive Heart to store everything in one place");
        guide((key, text) -> add.accept("guide.aetherworks.archive." + key, text));
    }

    private static void block(BiConsumer<String, String> add, String id, String name, String tooltip) {
        add.accept("block.aetherworks.archive_" + id, name);
        tooltip(add, id, tooltip);
    }

    private static void tooltip(BiConsumer<String, String> add, String id, String text) {
        add.accept("tooltip.aetherworks.archive." + id, text);
    }

    private static void gui(BiConsumer<String, String> add, String id, String text) {
        add.accept("gui.aetherworks.archive." + id, text);
    }

    private static void cells(BiConsumer<String, String> add, String id, String text) {
        add.accept("message.aetherworks.cells." + id, text);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "The Archive");
        add.accept("intro", "An archive keeps all your items and fluids in one place. You can reach them from every desk, and machines can use them too.");
        add.accept("building", "Building One");
        add.accept("heart", "Every archive needs exactly one. Bring aether to it with conduits: it stores %s and pays for all other devices. It uses %s a tick itself.");
        add.accept("joining", "Devices belong together when they touch, or when conduits join them. Items and fluids do not travel through the conduits themselves, so plain ones do for any size.");
        add.accept("colours", "Two archives can share conduits if the sides that touch their devices have different colours.");
        add.accept("two", "With two Hearts on one network, both stop until you remove one. The window of each says where the other is.");
        add.accept("power", "Without enough aether everything stops, but nothing is lost. An archive can have %s devices.");
        add.accept("crystals", "Memory Crystals");
        add.accept("shelf", "Holds %s crystals and uses %s aether a tick. Samples in its window decide what may go in, and priority decides which shelf is filled first.");
        add.accept("crystal", "%s items of %s kinds. Uses %s aether a tick.");
        add.accept("fluid_crystal", "%s buckets of %s fluids. Uses %s aether a tick.");
        add.accept("moving", "A crystal keeps its contents when you take it out, and fire and explosions do not hurt it. Only empty, unused crystals can be crafted into bigger ones.");
        add.accept("safety", "The contents are saved with the world, and the crystal only points to them. A copy made in creative mode shares them and does nothing while the original is in use. In another world it does nothing.");
        add.accept("connecting", "Joining Other Blocks");
        add.accept("front", "Click a block with one of these to put it there with the right side in front. An Aether Wrench turns it.");
        add.accept("intake", "Takes up to %s items and %s mB every %s ticks out of the block in front. Uses %s aether a tick.");
        add.accept("dispatcher", "Sends what you choose, as fast as an Intake. Each sample is sent always, or only until the block has the amount you set. For an amount it must touch the block itself, because it cannot count behind a conduit. Uses %s aether a tick.");
        add.accept("ordering", "A Dispatcher can also have things made when there are not enough of them, if the archive has a blueprint for them.");
        add.accept("upgrades", "Each Speed Upgrade doubles the amount of an Intake or Dispatcher. Up to %s fit.");
        add.accept("annex", "Shows what is in a chest, tank, giant tank or machine as part of the storage, and fills it too. Things that others put there appear after a moment. Uses %s aether a tick.");
        add.accept("annex_one", "Only one Annex can use a block, and an Intake or Dispatcher leaves it alone.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var steel = in(AetherMaterial.STEEL, Form.PLATE);
        var sheet = in(AetherMaterial.POLYVINYL, Form.SHEET);
        var solder = in(AetherMaterial.SOLDER, Form.WIRE);
        save(out, shaped(ArchiveContent.HEART, 1, "PTP", "WAW", "PLP").define('P', in(AetherMaterial.STAINLESS_STEEL, Form.PLATE)).define('T', in(AetherMaterial.TANTALUM, Form.INGOT))
                .define('W', in(AetherMaterial.ELECTRUM, Form.WIRE)).define('A', ModItems.AETHER_CORE).define('L', PartItems.LOGIC_CORE), PartItems.LOGIC_CORE);
        save(out, shaped(ArchiveContent.SHELF, 1, "PCP", "VHV", "PSP").define('P', steel).define('V', sheet).define('H', Items.CHEST)
                .define('C', PartItems.ETCHED_CIRCUIT).define('S', solder), PartItems.ETCHED_CIRCUIT);
        var gear = in(AetherMaterial.BRASS, Form.GEAR);
        connector(out, ArchiveContent.INTAKE, Items.HOPPER, gear);
        connector(out, ArchiveContent.DISPATCHER, Items.DROPPER, gear);
        connector(out, ArchiveContent.ANNEX, Items.CHEST, in(AetherMaterial.BISMUTH, Form.INGOT));
        crystals(out, ArchiveContent.ITEM_CRYSTALS, AetherMaterial.RESONANT_SILICON);
        crystals(out, ArchiveContent.FLUID_CRYSTALS, AetherMaterial.TIDEGLASS);
    }

    private static void connector(RecipeOutput out, ItemLike result, ItemLike middle, Ingredient part) {
        save(out, shaped(result, 1, " C ", "SMG", " V ").define('C', PartItems.ETCHED_CIRCUIT).define('S', in(AetherMaterial.SOLDER, Form.WIRE)).define('M', middle).define('G', part)
                .define('V', in(AetherMaterial.POLYVINYL, Form.SHEET)), PartItems.ETCHED_CIRCUIT);
    }

    /** Each is made from three of the size below. */
    private static void crystals(RecipeOutput out, List<DeferredItem<CellItem>> sizes, AetherMaterial glass) {
        var plate = in(AetherMaterial.MURKSTEEL, Form.PLATE);
        save(out, shaped(sizes.get(0), 1, "PGP", "SCS", "PGP").define('P', in(AetherMaterial.STEEL, Form.PLATE)).define('G', in(glass, Form.CRYSTAL)).define('S', in(AetherMaterial.SOLDER, Form.WIRE))
                .define('C', PartItems.ETCHED_CIRCUIT), PartItems.ETCHED_CIRCUIT);
        save(out, shaped(sizes.get(1), 1, " M ", "CCC", " I ").define('C', unused(sizes.get(0))).define('M', in(AetherMaterial.MNEMOSITE, Form.CRYSTAL))
                .define('I', in(AetherMaterial.COBALT, Form.INGOT)), sizes.get(0));
        save(out, shaped(sizes.get(2), 1, "PMP", "CCC").define('C', unused(sizes.get(1))).define('M', PartItems.DATA_MATRIX).define('P', plate), sizes.get(1));
        save(out, shaped(sizes.get(3), 1, "PWP", "CCC", "M M").define('C', unused(sizes.get(2))).define('M', PartItems.DATA_MATRIX).define('P', plate)
                .define('W', TarnishMobContent.WELLBONE), sizes.get(2));
    }

    /** Never one with contents, which would be lost. */
    private static Ingredient unused(ItemLike crystal) {
        return DataComponentIngredient.of(true, new ItemStack(crystal));
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, ArchiveContent.SHELF.get(), ArchiveContent.INTAKE.get(), ArchiveContent.DISPATCHER.get(), ArchiveContent.ANNEX.get());
        // Without a level of tool, so that it always drops.
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ArchiveContent.HEART.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        loot.dropSelf(ArchiveContent.SHELF.get());
        connectors().forEach(loot::dropSelf);
        // Always, also from explosions, together with its jobs and aether.
        loot.add(ArchiveContent.HEART.get(), LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(ArchiveContent.HEART)
                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(ArchiveContent.HEART_ID.get()).include(VaultContent.STORED_ENERGY.get())))));
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.item(save, Steps.step("plastic"), "total_recall", ArchiveContent.HEART, AdvancementType.GOAL);
    }
}
