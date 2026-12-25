package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultControllerBlock;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.datagen.Job.*;

/** Giant tanks and batteries. */
final class VaultData implements FeatureData {
    // ---- Models ----

    @Override
    public void blockStates(BlockStateProvider p) {
        p.simpleBlockWithItem(VaultContent.VAULT_CASING.get(), p.cubeAll(VaultContent.VAULT_CASING.get()));
        StructureData.port(p, VaultContent.VAULT_VALVE.get());
        StructureData.port(p, VaultContent.BATTERY_TERMINAL.get());
        controller(p, VaultContent.TANK_CONTROLLER.get());
        controller(p, VaultContent.BATTERY_CONTROLLER.get());
        for (Block cell : List.of(VaultContent.CHARGE_CELL.get(), VaultContent.DENSE_CHARGE_CELL.get())) {
            String id = DataGen.name(cell);
            p.simpleBlockWithItem(cell, p.models().cubeColumn(id, p.modLoc("block/" + id + "_side"), p.modLoc("block/" + id + "_top")));
        }
    }

    /** Its front can look in all six directions. */
    private static void controller(BlockStateProvider p, Block block) {
        String id = DataGen.name(block);
        var side = p.modLoc("block/vault_casing");
        var off = p.models().orientable(id, side, p.modLoc("block/" + id + "_front"), side);
        var on = p.models().orientable(id + "_on", side, p.modLoc("block/" + id + "_front_on"), side);
        p.getVariantBuilder(block).forAllStates(state -> {
            Direction facing = state.getValue(VaultControllerBlock.FACING);
            return ConfiguredModel.builder().modelFile(state.getValue(VaultControllerBlock.LIT) ? on : off)
                    .rotationX(facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0)
                    .rotationY(facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360).build();
        });
        p.simpleBlockItem(block, off);
    }

    // ---- Text ----

    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("block.aetherworks.vault_casing", "Vault Casing");
        add.accept("block.aetherworks.tank_controller", "Tank Controller");
        add.accept("block.aetherworks.battery_controller", "Battery Controller");
        add.accept("block.aetherworks.vault_valve", "Vault Valve");
        add.accept("block.aetherworks.battery_terminal", "Battery Terminal");
        add.accept("block.aetherworks.charge_cell", "Charge Cell");
        add.accept("block.aetherworks.dense_charge_cell", "Dense Charge Cell");
        tooltip(add, "casing", "For the walls of giant tanks and batteries.");
        tooltip(add, "controller", "Keeps its contents when broken.");
        tooltip(add, "cell", "Holds %s aether inside a giant battery.");
        tooltip(add, "fluid", "%s: %s mB");
        tooltip(add, "aether", "%s aether");

        add.accept("port_mode.aetherworks.vault_in", "In");
        add.accept("port_mode.aetherworks.vault_out", "Out");
        add.accept("message.aetherworks.vault_two_fluids", "Two different fluids: %s, %s");
        add.accept("message.aetherworks.vault_too_much", "The controllers hold too much for one vault");
        add.accept("message.aetherworks.vault_no_cells", "There is no Charge Cell inside");
        for (Direction way : Direction.values()) add.accept("message.aetherworks.vault_open." + way.getName(),
                "No wall found " + switch (way) {
                    case UP -> "above";
                    case DOWN -> "below";
                    default -> "to the " + way.getName();
                } + ". A side can be up to %s blocks long");

        gui(add, "status.sealed", "Sealed: the walls are not complete");
        gui(add, "status.working", "Working");
        gui(add, "status.overfull", "Too full: it only gives");
        gui(add, "status.two_fluids", "The controllers hold different fluids");
        gui(add, "status.too_much", "The controllers hold too much together");
        gui(add, "status.no_cells", "Needs Charge Cells inside");
        gui(add, "empty", "Empty");
        gui(add, "fluid", "%s mB");
        gui(add, "aether", "%s aether");
        gui(add, "room", "of %s");
        gui(add, "size", "Size: %s x %s x %s");
        gui(add, "in", "In: %s a second");
        gui(add, "out", "Out: %s a second");
        gui(add, "valves", "Valves: %s");
        gui(add, "terminals", "Terminals: %s");

        Steps.advancement(add, "giant_tank", "Think Big", "Craft a Tank Controller for a giant tank");
        Steps.advancement(add, "giant_battery", "Fully Charged", "Craft a Battery Controller and a Dense Charge Cell");
        guide((key, text) -> add.accept("guide.aetherworks.vaults." + key, text));
    }

    private static void tooltip(BiConsumer<String, String> add, String id, String text) {
        add.accept("tooltip.aetherworks.vault." + id, text);
    }

    private static void gui(BiConsumer<String, String> add, String id, String text) {
        add.accept("gui.aetherworks.vault." + id, text);
    }

    private static void guide(BiConsumer<String, String> add) {
        add.accept("title", "Tanks and Batteries");
        add.accept("intro", "Giant tanks and batteries are hollow boxes of Vault Casing. The larger the box, the more it can hold.");
        add.accept("box", "Building a box");
        add.accept("box_text", "Each side can be %s to %s blocks long, walls included. The sides need not be equal.");
        add.accept("walls", "All edges and corners must be Vault Casing. In the rest of the walls you can use Aetherglass, valves or terminals as well.");
        add.accept("controller", "One controller goes anywhere in a wall but not on an edge, with its face outward. This is the smallest tank:");
        add.accept("layer", "Layer %s");
        add.accept("help", "Sneak and right-click the controller with empty hands to see the first thing that is wrong.");
        add.accept("tank", "Giant tank");
        add.accept("tank_text", "Holds one fluid, %s mB for each block of space inside. Leave the inside empty.");
        add.accept("valve", "Pipes connect here. An Aether Wrench sets it to let fluid only in or only out. Pipes must be set to extract to take fluid out.");
        add.accept("windows", "Shows the fluid behind it.");
        add.accept("battery", "Giant battery");
        add.accept("battery_text", "Holds as much aether as all of the Charge Cells inside it. They can stand anywhere, and the rest may stay empty.");
        add.accept("cell", "%s aether.");
        add.accept("dense_cell", "%s aether.");
        add.accept("terminal", "Moves up to %s aether a tick each way. When a wrench sets it to Out, it also sends aether into the block in front of it.");
        add.accept("breaking", "Breaking and moving");
        add.accept("breaking_text", "If a wall breaks, nothing is lost. The controller seals the contents until the wall is mended.");
        add.accept("moving", "If you break the controller, its item keeps everything. Place it in another box to go on.");
        add.accept("smaller", "In a smaller box it may hold more than there is room for. Then it only gives until it fits again.");
        add.accept("merging", "Put several controllers in one box to join what they hold. One of them gets it all. Two different fluids do not go together: shift-click the gauge of one to throw its fluid away.");
        add.accept("comparator", "A comparator on a controller, valve or terminal shows how full it is.");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        var casing = VaultContent.VAULT_CASING;
        var dawnglass = in(AetherMaterial.DAWNGLASS, Form.CRYSTAL);
        var hushsteel = in(AetherMaterial.HUSHSTEEL, Form.PLATE);
        var wire = in(AetherMaterial.LEYGOLD, Form.WIRE);
        save(out, shaped(casing, 8, "DSD", "SPS", "DSD").define('D', in(AetherMaterial.DURALUMIN, Form.PLATE)).define('S', in(AetherMaterial.STEEL, Form.PLATE))
                .define('P', in(AetherMaterial.POLYETHYLENE, Form.SHEET)), MaterialItems.item(AetherMaterial.POLYETHYLENE, Form.SHEET));
        save(out, shaped(VaultContent.TANK_CONTROLLER, 1, "CEC", "GTG", "C C").define('C', casing).define('E', PartItems.ETCHED_CIRCUIT)
                .define('G', in(AetherMaterial.TIDEGLASS, Form.CRYSTAL)).define('T', empty(ModBlocks.TANK)), casing);
        save(out, shaped(VaultContent.BATTERY_CONTROLLER, 1, "CRC", "HBH", "CDC").define('C', casing).define('R', PartItems.RESONANT_CIRCUIT)
                .define('H', hushsteel).define('B', empty(machine(MachineType.BATTERY))).define('D', dawnglass), casing);
        save(out, shaped(VaultContent.CHARGE_CELL, 1, "SAS", "ADA", "SAS").define('S', PartItems.STORAGE_CELL).define('A', in(AetherMaterial.ALUMINUM, Form.PLATE))
                .define('D', dawnglass), PartItems.STORAGE_CELL);
        save(out, shaped(VaultContent.DENSE_CHARGE_CELL, 1, "HRH", "WCW", "HDH").define('H', hushsteel).define('R', PartItems.RESONANT_CIRCUIT).define('W', wire)
                .define('C', VaultContent.CHARGE_CELL).define('D', dawnglass), VaultContent.CHARGE_CELL);
        shapeless(out, VaultContent.VAULT_VALVE, Ingredient.of(casing), in(AetherMaterial.STAINLESS_STEEL, Form.PLATE), Ingredient.of(PartItems.RUBBER_GASKET), Ingredient.of(ModBlocks.FLUID_PIPE));
        shapeless(out, VaultContent.BATTERY_TERMINAL, Ingredient.of(casing), hushsteel, wire, wire, Ingredient.of(ModBlocks.CONDUIT));
    }

    /** Only while there is nothing in it, so that no fluid or aether vanishes. */
    private static Ingredient empty(ItemLike item) {
        return DataComponentIngredient.of(true, new ItemStack(item));
    }

    private static void shapeless(RecipeOutput out, ItemLike result, Ingredient... from) {
        var builder = ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, result);
        for (Ingredient ingredient : from) builder.requires(ingredient);
        builder.unlockedBy("has_vault_casing", DataGen.has(VaultContent.VAULT_CASING)).save(out, Aetherworks.id(DataGen.name(result)));
    }

    // ---- Everything else ----

    @Override
    public void tags(TagSink tags) {
        StructureData.tags(tags, VaultContent.VAULT_CASING.get(), VaultContent.TANK_CONTROLLER.get(), VaultContent.BATTERY_CONTROLLER.get(), VaultContent.VAULT_VALVE.get(),
                VaultContent.BATTERY_TERMINAL.get(), VaultContent.CHARGE_CELL.get(), VaultContent.DENSE_CHARGE_CELL.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        for (Block block : List.of(VaultContent.VAULT_CASING.get(), VaultContent.VAULT_VALVE.get(), VaultContent.BATTERY_TERMINAL.get(), VaultContent.CHARGE_CELL.get(),
                VaultContent.DENSE_CHARGE_CELL.get())) loot.dropSelf(block);
        keeper(loot, VaultContent.TANK_CONTROLLER.get(), ModContent.FLUID.get());
        keeper(loot, VaultContent.BATTERY_CONTROLLER.get(), VaultContent.STORED_ENERGY.get());
    }

    /** Always drops, also from explosions, together with what it holds. */
    private static void keeper(BlockLoot loot, Block block, DataComponentType<?> contents) {
        loot.add(block, LootTable.lootTable().withPool(LootPool.lootPool().add(LootItem.lootTableItem(block)
                .apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY).include(contents)))));
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.item(save, Steps.step("plastic"), "giant_tank", VaultContent.TANK_CONTROLLER, AdvancementType.TASK);
        Steps.all(save, Steps.step("plastic"), "giant_battery", VaultContent.BATTERY_CONTROLLER, AdvancementType.GOAL, 0, VaultContent.BATTERY_CONTROLLER, VaultContent.DENSE_CHARGE_CELL);
    }
}
