package com.aetherworks.datagen;

import net.minecraft.world.level.storage.loot.predicates.ExplosionCondition;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootPool;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.PartItems;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.critereon.StatePropertiesPredicate;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.functions.CopyBlockState;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.InvertedLootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.function.BiConsumer;

import static com.aetherworks.datagen.Job.*;
import static com.aetherworks.material.AetherMaterial.*;
import static com.aetherworks.material.Form.*;

/** Machines, their parts and everything they make. */
final class MachineData implements FeatureData {
    // ---- Models, names, tags and loot ----

    @Override
    public void blockStates(BlockStateProvider p) {
        // Metal corners that lie on top of a raised machine, a little outside of it so that they do not flicker.
        var trims = new ModelFile[MachineType.MAX_LEVEL];
        for (int i = 0; i < trims.length; i++) {
            var texture = p.modLoc("block/machine_trim_" + (i + 1));
            trims[i] = p.models().getBuilder("machine_trim_" + (i + 1)).renderType("cutout").texture("particle", texture).texture("trim", texture)
                    .element().from(-0.03f, -0.03f, -0.03f).to(16.03f, 16.03f, 16.03f).allFaces((side, face) -> face.uvs(0, 0, 16, 16).texture("#trim").cullface(side)).end();
        }
        for (MachineType type : MachineType.values()) {
            var side = p.modLoc("block/" + type.id + "_side");
            var top = p.modLoc("block/" + type.id + "_top");
            var off = p.models().orientable(type.id, side, p.modLoc("block/" + type.id + "_front"), top);
            var on = p.models().orientable(type.id + "_on", side, p.modLoc("block/" + type.id + "_front_on"), top);
            var parts = p.getMultipartBuilder(machine(type));
            for (Direction facing : Direction.Plane.HORIZONTAL) for (boolean lit : new boolean[]{false, true})
                parts.part().modelFile(lit ? on : off).rotationY((int) (facing.toYRot() + 180) % 360).addModel()
                        .condition(MachineBlock.FACING, facing).condition(MachineBlock.LIT, lit).end();
            for (int level = 1; level <= MachineType.MAX_LEVEL; level++) parts.part().modelFile(trims[level - 1]).addModel().condition(MachineBlock.LEVEL, level).end();
            p.simpleBlockItem(machine(type), off);
        }
        p.simpleBlockWithItem(ModBlocks.MACHINE_FRAME.get(), p.cubeAll(ModBlocks.MACHINE_FRAME.get()));
    }

    @Override
    public void itemModels(ItemModelProvider p) {
        p.handheldItem(ModItems.WRENCH.get());
        for (var item : List.of(ModItems.PIPE_FILTER, ModItems.SPEED_UPGRADE, ModItems.EFFICIENCY_UPGRADE, ModItems.CONDUIT_UPGRADE,
                ModItems.PRESERVATION_UPGRADE, ModItems.SIPHON_UPGRADE, ModItems.PLATE_DIE,
                ModItems.GEAR_DIE, ModItems.ROD_DIE, ModItems.WIRE_DIE, ModItems.AETHER_CORE, ModItems.HOLLOW_CORE)) p.basicItem(item.get());
        for (Essence e : Essence.values()) p.basicItem(ModItems.essenceShard(e));
        ModItems.MACHINE_KITS.forEach(kit -> p.basicItem(kit.get()));
        for (Upgrades.Kind kind : Upgrades.Kind.values()) for (int step = 1; step < Upgrades.STEPS; step++) p.basicItem(kind.item(step));
    }

    @Override
    public void tags(TagSink tags) {
        for (MachineType type : MachineType.values()) tags.block(BlockTags.MINEABLE_WITH_PICKAXE, machine(type));
        tags.block(BlockTags.MINEABLE_WITH_PICKAXE, ModBlocks.MACHINE_FRAME.get());
        tags.item(Tags.Items.TOOLS_WRENCH, ModItems.WRENCH.get());
    }

    @Override
    public void blockLoot(BlockLoot loot) {
        for (MachineType type : MachineType.values()) if (type != MachineType.BATTERY)
            loot.add(machine(type), LootTable.lootTable().withPool(LootPool.lootPool().when(ExplosionCondition.survivesExplosion())
                    .add(LootItem.lootTableItem(machine(type)).apply(level(machine(type))))));
        loot.add(machine(MachineType.BATTERY), LootTable.lootTable().withPool(LootPool.lootPool().when(ExplosionCondition.survivesExplosion())
                .add(LootItem.lootTableItem(machine(MachineType.BATTERY)).apply(CopyComponentsFunction.copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                        .include(EquipmentContent.STORED_AETHER.get())).apply(level(machine(MachineType.BATTERY))))));
        loot.dropSelf(ModBlocks.MACHINE_FRAME.get());
    }

    /** A raised machine keeps its level. Others get nothing, so that they still stack with new ones. */
    private static LootItemFunction.Builder level(Block machine) {
        return CopyBlockState.copyState(machine).copy(MachineBlock.LEVEL).when(InvertedLootItemCondition.invert(LootItemBlockStatePropertyCondition.hasBlockStateProperties(machine)
                .setProperties(StatePropertiesPredicate.Builder.properties().hasProperty(MachineBlock.LEVEL, 0))));
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        for (MachineType type : MachineType.values()) add.accept("block.aetherworks." + type.id, type.displayName);
        add.accept("block.aetherworks.machine_frame", "Machine Frame");
        add.accept("itemGroup.aetherworks", "Aetherworks");

        item(add, "aether_wrench", "Aether Wrench", "Right-click a side to change it. Sneak to change the far side.");
        item(add, "pipe_filter", "Pipe Filter", "Right-click a side of an item or fluid pipe while holding a sample in your other hand.");
        item(add, "speed_upgrade", "Speed Upgrade", "Machine works 50%% faster and uses 70%% more aether.");
        item(add, "efficiency_upgrade", "Efficiency Upgrade", "Machine uses 20%% less aether.");
        item(add, "plate_die", "Plate Die", "Goes in the Press. Never wears out.");
        item(add, "gear_die", "Gear Die", "Goes in the Press. Never wears out.");
        item(add, "rod_die", "Rod Die", "Goes in the Press. Never wears out.");
        item(add, "wire_die", "Wire Die", "Goes in the Press. Never wears out.");
        item(add, "hollow_core", "Hollow Core", "Taken from the Hollow Engineer. It still hums.");
        add.accept("item.aetherworks.aether_core", "Aether Core");
        for (Essence e : Essence.values()) add.accept("item.aetherworks." + e.id + "_shard", capitalise(e.id) + " Shard");

        add.accept("message.aetherworks.side", "%s: %s");
        add.accept("message.aetherworks.side_mode.both", "Input and output");
        add.accept("message.aetherworks.side_mode.input", "Input only");
        add.accept("message.aetherworks.side_mode.output", "Output only");
        add.accept("message.aetherworks.side_mode.off", "Closed");
        for (String direction : new String[]{"north", "south", "east", "west"}) add.accept("message.aetherworks.direction." + direction, capitalise(direction) + " side");
        add.accept("message.aetherworks.direction.up", "Top");
        add.accept("message.aetherworks.direction.down", "Bottom");

        add.accept("gui.aetherworks.aether", "Aether");
        add.accept("gui.aetherworks.amount", "%s / %s");
        add.accept("gui.aetherworks.millibuckets", "%s / %s mB");
        add.accept("gui.aetherworks.stored", "%s of %s aether");
        add.accept("gui.aetherworks.empty", "Empty");
        add.accept("gui.aetherworks.empty_tank", "Shift-click to throw away");
        add.accept("gui.aetherworks.upgrade_slot", "Upgrade slot");
        item(add, "conduit_upgrade", "Conduit Upgrade", "Fits every machine. Aether can then pass through it, as through a conduit.");
        add.accept("gui.aetherworks.upgrade_slot.hint.tap", "Conduit: lets aether pass through. Preservation: never harms the node");
        item(add, "preservation_upgrade", "Preservation Upgrade", "Fits a Node Tap. Its node never degrades, but below 10%% it is drawn at half speed.");
        item(add, "siphon_upgrade", "Siphon Upgrade", "Lets a machine power itself from a node within 4 blocks. Never takes the last 10%%.");
        essences(add);
        levels(add);
        add.accept("gui.aetherworks.upgrade_slot.hint", "Holds up to 2 speed, efficiency, siphon or ward upgrades, or one chronal or conduit upgrade");
        add.accept("gui.aetherworks.upgrade_slot.more", "A machine kit adds another slot");
        add.accept("gui.aetherworks.upgrade_slot.hint.burner", "Holds up to 2 ward upgrades, or one conduit upgrade. Others do not help here");
        add.accept("gui.aetherworks.incomplete", "Structure incomplete");
        add.accept("gui.aetherworks.incomplete.hint", "Finish the Aether Forge around this controller");
        add.accept("gui.aetherworks.running", "Running");
        add.accept("gui.aetherworks.idle", "Idle");
        add.accept("gui.aetherworks.progress", "%s%% done, %s s left");
        add.accept("gui.aetherworks.show_recipes", "Click to show recipes");
        add.accept("gui.aetherworks.fuel_left", "Fuel left: %s s");
        add.accept("gui.aetherworks.paused", "Paused: check aether and free space");
        configLang(add);
    }

    private static void item(BiConsumer<String, String> add, String id, String name, String hint) {
        add.accept("item.aetherworks." + id, name);
        add.accept("item.aetherworks." + id + ".tooltip", hint);
    }

    private static String capitalise(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    private static void configLang(BiConsumer<String, String> add) {
        add.accept(AetherConfig.key("title"), "Aetherworks Settings");
        add.accept(AetherConfig.key("section.aetherworks.common.toml"), "Shared settings");
        add.accept(AetherConfig.key("section.aetherworks.common.toml.title"), "Aetherworks: shared settings");
        add.accept(AetherConfig.key("section.aetherworks.server.toml"), "World settings");
        add.accept(AetherConfig.key("section.aetherworks.server.toml.title"), "Aetherworks: world settings");

        add.accept(AetherConfig.key("section.aetherworks.client.toml"), "Display settings");
        add.accept(AetherConfig.key("section.aetherworks.client.toml.title"), "Aetherworks: display settings");

        option(add, "preset", "Difficulty preset", "Sets every multiplier for this world. CUSTOM uses the values you enter below.");
        option(add, "globalPreset", "World generation preset", "Used for ores, nodes and changed vanilla recipes. CUSTOM uses the world generation values below.");
        option(add, "recipeGating", "Harder vanilla recipes", "Diamond gear and some key vanilla recipes need Aetherworks materials. PRESET turns this off for RELAXED and on for the others.");
        option(add, "modularArms.enabled", "Connect to Modular Arms", "Adds Aetherworks metals and traits to Modular Arms when it is installed.");
        option(add, "modularArms.tierLimits", "Limit parts by tier", "Tier 2 metals must be cast. They cannot be shaped in the part builder.");
        option(add, "corruption", "Corruption", "Machines and damaged nodes corrupt the land.");
        // One key serves both the switch and the multiplier of the same name.
        option(add, "nodeDegradation", "Node degradation", "Over-drained nodes can be permanently weakened. The multiplier sets how likely this is, and is used only when the preset is CUSTOM.");
        option(add, "mutatedMobs", "Mutated mobs", "Corrupted land spawns mutated mobs.");
        option(add, "lensFindsPlacedNodes", "Lens finds placed nodes", "The Aether Lens also points to nodes that players have placed.");
        option(add, "ravenousNodes", "Ravenous nodes", "Ravenous nodes pull in and hurt nearby creatures.");
        option(add, "dischargeBlockDamage", "Discharges break blocks", "Volatile node discharges can break blocks.");
        option(add, "oilDepletes", "Oil runs dry", "Wells give less as their oil field runs dry.");
        option(add, "gasHazards", "Gas hazards", "Chlorine that gets out poisons nearby creatures.");
        option(add, "beltsMoveCreatures", "Belts move creatures", "Conveyor belts carry players and creatures.");
        option(add, "rustlingsEatMetal", "Rustlings eat metal", "Rustlings in the Tarnish eat metal items that lie on the ground.");
        option(add, "reactorMeltdown", "Reactor meltdowns", "An Aether Reactor that overheats explodes. When this is off, it only ruins its core.");
        option(add, "reactorBlockDamage", "Meltdowns break blocks", "The blasts of a meltdown break blocks. When this is off, they only hurt creatures.");
        option(add, "keepItemsInCrucible", "Keep items in the Crucible", "Players who die in the Crucible get their items back.");
        option(add, "nodeEffects", "Node effects", "Nodes affect the players and crops near them.");
        option(add, "harmfulNodeEffects", "Harmful node effects", "Volatile, tainted and ravenous nodes hinder players near them.");
        option(add, "researchLocks", "Research locks", "Some recipes and rituals need an entry of the journal first. When this is off, everything can be made at once and the journal is only a guide.");
        option(add, "sharedResearch", "Shared research", "Members of a team share what they learn. Each player still gets every reward once.");
        option(add, "feBridge", "Connect to FE machines", "Machines, batteries and items of other mods that use FE can trade it with aether, one for one. After changing this, open the world again.");
        option(add, "maxVaultSize", "Largest tank or battery", "Longest side of a giant tank or battery in blocks, walls included.");
        option(add, "beltItemDistance", "Belt item distance", "Items on belts are drawn up to this many blocks away. 0 hides them.");
        option(add, "beltModelDistance", "Belt model distance", "Up to this many blocks away, items on belts are drawn as full models. Farther ones are flat pictures.");
        option(add, "beltItemLimit", "Belt item limit", "Most items on belts drawn at once, nearest first.");
        option(add, "nodeEffectIcons", "Node effect icons", "Shows the node effects you are under at the edge of the screen.");
        option(add, "journalToasts", "Journal notes", "Shows a note when an entry of the journal is finished.");

        section(add, "features", "Features", "Turn whole features on or off.");
        section(add, "machines", "Machines", "Machine speed, aether use and generator output.");
        section(add, "fluids", "Fluids and pipes", "Slurry yields, pipes, pumps and oil.");
        section(add, "nodes", "Nodes", "How nodes recover, wear out and hinder players.");
        section(add, "corruption", "Corruption", "How corruption builds, spreads and fades.");
        section(add, "combat", "Combat", "Strength of mutated mobs and bosses.");
        section(add, "archive", "Archive", "Aether use of archives and the speed of autocrafting.");
        section(add, "tarnish", "The Tarnish", "Dangers of the corrupted dimension.");
        section(add, "reactor", "Aether Reactor", "Output, heat and meltdowns of the Aether Reactor.");
        section(add, "equipment", "Equipment", "What the powers of ascendant gear cost.");
        section(add, "worldgen", "World generation", "Ores, nodes and oil. Mostly affects new chunks.");
        section(add, "modularArms", "Modular Arms", "Connection to the Modular Arms mod.");

        for (Knob knob : Knob.values()) {
            if (knob == Knob.NODE_DEGRADATION) continue;
            option(add, knob.key(), capitalise(knob.name().replace('_', ' ')), knob.description + " A multiplier, used only when the preset is CUSTOM. Relaxed "
                    + knob.forPreset(Preset.RELAXED) + ", Challenging " + knob.forPreset(Preset.CHALLENGING) + ", Hardcore " + knob.forPreset(Preset.HARDCORE) + ".");
        }
    }

    private static void option(BiConsumer<String, String> add, String name, String text, String tooltip) {
        add.accept(AetherConfig.key(name), text);
        add.accept(AetherConfig.key(name) + ".tooltip", tooltip);
    }

    private static void section(BiConsumer<String, String> add, String name, String text, String tooltip) {
        option(add, "section." + name, text, tooltip);
        add.accept(AetherConfig.key("section." + name) + ".button", "Edit");
    }

    // ---- Recipes ----

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        craftingParts(out);
        craftingMachines(out);
        crushing(out);
        alloys(out);
        pressing(out);
        slurries(out);
        infusing(out);
        forging(out);
    }

    private static void essences(BiConsumer<String, String> add) {
        for (EssenceBonus.Effect effect : EssenceBonus.Effect.values()) add.accept(effect.translationKey(), effect.text.replace("%", "%%"));
        add.accept("gui.aetherworks.essence", "Essence slot");
        add.accept("gui.aetherworks.essence.active", "Active, %s left");
        add.accept("gui.aetherworks.essence.lasts", "A shard lasts for %s");
        add.accept("gui.aetherworks.essence.jobs", "%s jobs");
        add.accept("gui.aetherworks.essence.fuel", "%s pieces of fuel");
        add.accept("gui.aetherworks.essence.units", "%s units of fuel");
        add.accept("gui.aetherworks.essence.seconds", "%s seconds of work");
        add.accept("tooltip.aetherworks.shard", "Goes in the essence slot of:");
    }

    private static void craftingParts(RecipeOutput out) {
        Item bronze = MaterialItems.item(BRONZE, INGOT);
        save(out, shaped(ModItems.WRENCH, 1, "I I", " B ", " I ").define('I', in(IRON, INGOT)).define('B', in(BRONZE, INGOT)), bronze);
        save(out, shaped(ModItems.PIPE_FILTER, 2, "NSN", "SPS", "NSN").define('N', Items.IRON_NUGGET).define('S', Items.STRING).define('P', Items.PAPER), ModBlocks.MACHINE_FRAME);
        // Each die is iron around a sample of the shape it makes.
        die(out, ModItems.PLATE_DIE, Ingredient.of(Items.STONE_PRESSURE_PLATE));
        die(out, ModItems.GEAR_DIE, in(BRONZE, INGOT));
        die(out, ModItems.ROD_DIE, Ingredient.of(Tags.Items.RODS_WOODEN));
        die(out, ModItems.WIRE_DIE, Ingredient.of(Tags.Items.STRINGS));
        save(out, shaped(ModItems.AETHER_CORE, 1, "WQW", "QAQ", "WQW").define('W', in(ELECTRUM, WIRE)).define('Q', Tags.Items.GEMS_AMETHYST).define('A', in(AETHERIUM, INGOT)),
                MaterialItems.item(AETHERIUM, INGOT));
        save(out, shaped(ModItems.MACHINE_KITS.get(0), 1, "PGP", "WRW", "PGP").define('P', in(INVAR, PLATE)).define('G', in(BRONZE, GEAR)).define('W', in(ELECTRUM, WIRE))
                .define('R', Tags.Items.STORAGE_BLOCKS_REDSTONE), ModBlocks.MACHINE_FRAME);
        save(out, shaped(ModItems.MACHINE_KITS.get(1), 1, "PCP", "MAM", "PCP").define('P', in(TITANIUM, PLATE)).define('C', PartItems.RESONANT_CIRCUIT).define('M', PartItems.AETHER_MOTOR)
                .define('A', ModItems.AETHER_CORE), PartItems.RESONANT_CIRCUIT);
        save(out, shaped(ModItems.MACHINE_KITS.get(2), 1, "PCP", "WMW", "PCP").define('P', in(MURKSTEEL, PLATE)).define('C', in(MNEMOSITE, CRYSTAL)).define('W', in(CHIMESILVER, WIRE))
                .define('M', in(UMBRA, MOTE)), MaterialItems.item(MNEMOSITE, CRYSTAL));
        save(out, shaped(ModBlocks.MACHINE_FRAME, 1, "BIB", "ICI", "BIB").define('B', in(BRONZE, INGOT)).define('I', in(IRON, INGOT)).define('C', in(COPPER, INGOT)), bronze);
    }

    private static void die(RecipeOutput out, ItemLike die, Ingredient sample) {
        save(out, shaped(die, 1, " I ", "ISI", " I ").define('I', in(IRON, INGOT)).define('S', sample), machine(MachineType.PRESS));
    }

    private static void craftingMachines(RecipeOutput out) {
        var frame = ModBlocks.MACHINE_FRAME;
        var core = ModItems.AETHER_CORE;
        save(out, machineShape(MachineType.AETHER_BURNER, "CCC", "CFC", "IUI").define('C', in(COPPER, INGOT)).define('I', in(IRON, INGOT)).define('U', Items.FURNACE), frame);
        save(out, machineShape(MachineType.CRUSHER, "LLL", "BFB", "IPI").define('L', Items.FLINT).define('B', in(BRONZE, INGOT)).define('I', in(IRON, INGOT)).define('P', Items.PISTON), frame);
        save(out, machineShape(MachineType.ALLOY_KILN, "KBK", "KFK", "KUK").define('K', Items.BRICKS).define('B', in(BRONZE, INGOT)).define('U', Items.FURNACE), frame);
        save(out, machineShape(MachineType.AETHER_FURNACE, "CBC", "BFB", "CUC").define('C', in(COPPER, INGOT)).define('B', in(BRONZE, INGOT)).define('U', Items.FURNACE), frame);
        save(out, machineShape(MachineType.PRESS, "IPI", "BFB", "III").define('B', in(BRONZE, INGOT)).define('I', in(IRON, INGOT)).define('P', Items.PISTON), frame);
        save(out, machineShape(MachineType.BATTERY, "PWP", "RFR", "PWP").define('P', in(LEAD, PLATE)).define('W', in(ELECTRUM, WIRE)).define('R', Tags.Items.DUSTS_REDSTONE), frame);

        save(out, machineShape(MachineType.NODE_TAP, "WCW", "BFB", "LBL").define('C', core).define('W', in(SILVER, WIRE)).define('B', in(BRASS, PLATE)).define('L', in(LEAD, PLATE)), core);
        save(out, machineShape(MachineType.INFUSER, "GCG", "EFE", "BBB").define('C', core).define('G', Tags.Items.GLASS_BLOCKS).define('E', in(ELECTRUM, PLATE)).define('B', in(BRASS, PLATE)), core);
        save(out, machineShape(MachineType.SLURRY_MIXER, "PUP", "GFG", "PCP").define('C', core).define('P', in(TIN, PLATE)).define('U', Items.CAULDRON).define('G', in(BRONZE, GEAR)), core);
        save(out, machineShape(MachineType.SLURRY_WASHER, "PUP", "BFB", "PCP").define('C', core).define('P', in(INVAR, PLATE)).define('U', Items.CAULDRON).define('B', Items.IRON_BARS), core);
        save(out, machineShape(MachineType.CRYSTALLISER, "QQQ", "GFG", "PCP").define('C', core).define('Q', Tags.Items.GEMS_AMETHYST).define('G', Tags.Items.GLASS_BLOCKS).define('P', in(INVAR, PLATE)), core);
        save(out, machineShape(MachineType.PURIFIER, "LCL", "HFH", "LGL").define('C', core).define('L', in(LEAD, PLATE)).define('H', Items.CHARCOAL).define('G', in(BRASS, GEAR)), core);
        save(out, machineShape(MachineType.AETHER_FORGE, "PCP", "CFC", "PUP").define('C', core).define('P', in(AETHERIUM, PLATE)).define('U', Items.BLAST_FURNACE), core);
    }

    private static void crushing(RecipeOutput out) {
        for (AetherMaterial m : AetherMaterial.values()) {
            if (m.isOre()) {
                job(MachineType.CRUSHER, 120, 20).input(in(m, RAW), 1).output(MaterialItems.item(m, CRUSHED), 2).save(out, "raw_" + m.id);
                job(MachineType.CRUSHER, 160, 20).input(in(m, ORE), 1).output(MaterialItems.item(m, CRUSHED), 2).save(out, m.id + "_ore");
            } else if (m.hasOreBlock()) {
                job(MachineType.CRUSHER, 160, 20).input(in(m, ORE), 1).output(MaterialItems.item(m, m.oreDrop()), m.oreDrop() == CRYSTAL ? 2 : 3).save(out, m.id + "_ore");
            }
            if (m.has(INGOT) && m.has(DUST)) job(MachineType.CRUSHER, 80, 20).input(in(m, INGOT), 1).output(MaterialItems.item(m, DUST), 1).save(out, m.id + "_dust");
        }
        job(MachineType.CRUSHER, 80, 10).input(Ingredient.of(Items.COBBLESTONE), 1).output(Items.GRAVEL, 1).save(out, "gravel");
        job(MachineType.CRUSHER, 80, 10).input(Ingredient.of(Items.GRAVEL), 1).output(Items.SAND, 1).save(out, "sand");
        job(MachineType.CRUSHER, 60, 10).input(Ingredient.of(Items.BONE), 1).output(Items.BONE_MEAL, 5).save(out, "bone_meal");
        job(MachineType.CRUSHER, 60, 10).input(Ingredient.of(Items.BLAZE_ROD), 1).output(Items.BLAZE_POWDER, 4).save(out, "blaze_powder");
    }

    private static Ingredient ingotOrDust(AetherMaterial m) {
        return CompoundIngredient.of(in(m, INGOT), in(m, DUST));
    }

    private static void alloys(RecipeOutput out) {
        alloy(out, BRONZE, 4, COPPER, 3, TIN, 1);
        alloy(out, BRASS, 4, COPPER, 3, ZINC, 1);
        alloy(out, INVAR, 3, IRON, 2, NICKEL, 1);
        alloy(out, ELECTRUM, 2, GOLD, 1, SILVER, 1);
    }

    private static void alloy(RecipeOutput out, AetherMaterial result, int count, AetherMaterial a, int countA, AetherMaterial b, int countB) {
        job(MachineType.ALLOY_KILN, 40 * count, 20).input(ingotOrDust(a), countA).input(ingotOrDust(b), countB)
                .output(MaterialItems.item(result, INGOT), count).save(out, result.id);
    }

    private static void pressing(RecipeOutput out) {
        for (AetherMaterial m : AetherMaterial.values()) {
            press(out, m, PLATE, ModItems.PLATE_DIE, 1, 1);
            press(out, m, GEAR, ModItems.GEAR_DIE, 2, 1);
            press(out, m, ROD, ModItems.ROD_DIE, 1, 2);
            press(out, m, WIRE, ModItems.WIRE_DIE, 1, 3);
        }
    }

    private static void press(RecipeOutput out, AetherMaterial m, Form form, ItemLike die, int ingots, int count) {
        if (!m.has(form)) return;
        job(MachineType.PRESS, 80, 20).catalyst(die).input(in(m, m.mainForm()), ingots).output(MaterialItems.item(m, form), count).save(out, form.id(m));
    }

    /** One crushed ore becomes 300 mB, and 200 mB becomes a dust, so a raw ore gives three dusts instead of two. */
    private static void slurries(RecipeOutput out) {
        AetherMaterial.ores().forEach(m -> {
            var dirty = ModFluids.DIRTY.get(m);
            var clean = ModFluids.CLEAN.get(m);
            job(MachineType.SLURRY_MIXER, 80, 30).input(in(m, CRUSHED), 1).fluid(new FluidStack(Fluids.WATER, 300)).output(dirty.stack(300)).save(out, m.id);
            job(MachineType.SLURRY_WASHER, 40, 30).corruption(0.05f).fluid(dirty.stack(100)).fluid(new FluidStack(Fluids.WATER, 100))
                    .output(clean.stack(100)).output(ModFluids.SLUDGE.stack(25)).save(out, m.id);
            job(MachineType.CRYSTALLISER, 120, 40).fluid(clean.stack(200)).output(MaterialItems.item(m, DUST), 1).save(out, m.id);
        });
    }

    /** The kits that raise machines and the better versions of upgrades. */
    private static void levels(BiConsumer<String, String> add) {
        add.accept("item.aetherworks.reinforced_machine_kit", "Reinforced Machine Kit");
        add.accept("item.aetherworks.aetheric_machine_kit", "Aetheric Machine Kit");
        add.accept("item.aetherworks.umbral_machine_kit", "Umbral Machine Kit");
        add.accept("tooltip.aetherworks.machine_kit", "Right-click a machine of level %s to raise it to level %s. Everything in it stays.");
        add.accept("tooltip.aetherworks.machine_kit.gives", "%s upgrade slots, %s times the storage, %s%% faster");
        add.accept("tooltip.aetherworks.machine_level", "Level %s");
        add.accept("gui.aetherworks.machine_level", "%s (Level %s)");
        add.accept("message.aetherworks.kit.done", "This machine is already level %s");
        add.accept("message.aetherworks.kit.early", "This machine needs the %s first");
        add.accept("message.aetherworks.kit.raised", "The machine is now level %s");
        add.accept("tooltip.aetherworks.needs_level", "Needs a machine of level %s");
        add.accept("tooltip.aetherworks.needs_level.or_plant", "Needs a machine of level %s, or any plant");
        add.accept("tooltip.aetherworks.efficiency_most", "Efficiency Upgrades together save at most %s%%");
        item(add, "speed_upgrade_2", "Speed Upgrade II", "Machine works 75%% faster and uses 100%% more aether.");
        item(add, "speed_upgrade_3", "Speed Upgrade III", "Machine works 100%% faster and uses 130%% more aether.");
        item(add, "efficiency_upgrade_2", "Efficiency Upgrade II", "Machine uses 30%% less aether.");
        item(add, "efficiency_upgrade_3", "Efficiency Upgrade III", "Machine uses 40%% less aether.");
        item(add, "siphon_upgrade_2", "Siphon Upgrade II", "As fast as two Siphon Upgrades.");
        item(add, "siphon_upgrade_3", "Siphon Upgrade III", "As fast as three Siphon Upgrades.");
        item(add, "ward_upgrade_2", "Ward Upgrade II", "Machine causes 50%% less corruption.");
        item(add, "ward_upgrade_3", "Ward Upgrade III", "Machine causes 60%% less corruption.");
    }

    /** Each better upgrade is made from the one before it. */
    private static void betterUpgrades(RecipeOutput out) {
        better(out, Upgrades.Kind.SPEED, in(ZEPHYRITE, CRYSTAL), in(GALE, MOTE));
        better(out, Upgrades.Kind.EFFICIENCY, in(TIDEGLASS, CRYSTAL), in(TIDE, MOTE));
        better(out, Upgrades.Kind.SIPHON, shard(Essence.LUMEN), in(LUMEN, MOTE));
        better(out, Upgrades.Kind.WARD, shard(Essence.UMBRA), in(UMBRA, MOTE));
    }

    private static void better(RecipeOutput out, Upgrades.Kind kind, Ingredient second, Ingredient third) {
        job(MachineType.INFUSER, 300, 60).corruption(0.5f).input(Ingredient.of(kind.item(0)), 1).input(in(RESONANT_SILICON, CRYSTAL), 2).input(second, 4)
                .fluid(ModFluids.LIQUID_AETHER.stack(500)).output(kind.item(1), 1).save(out, kind.id + "_2");
        job(MachineType.INFUSER, 400, 80).corruption(1).input(Ingredient.of(kind.item(1)), 1).input(in(MNEMOSITE, CRYSTAL), 2).input(third, 1)
                .fluid(ModFluids.LIQUID_AETHER.stack(1000)).output(kind.item(2), 1).save(out, kind.id + "_3");
    }

    private static void infusing(RecipeOutput out) {
        betterUpgrades(out);
        infusion(500).input(in(BRASS, GEAR), 1).input(Ingredient.of(Tags.Items.DUSTS_REDSTONE), 4).input(shard(Essence.GALE), 1).output(ModItems.SPEED_UPGRADE, 1).save(out, "speed_upgrade");
        infusion(500).input(in(INVAR, GEAR), 1).input(Ingredient.of(Tags.Items.GEMS_LAPIS), 4).input(shard(Essence.TERRA), 1).output(ModItems.EFFICIENCY_UPGRADE, 1).save(out, "efficiency_upgrade");
        infusion(500).input(in(ELECTRUM, PLATE), 1).input(Ingredient.of(ModBlocks.CONDUIT), 4).input(shard(Essence.LUMEN), 1).output(ModItems.CONDUIT_UPGRADE, 1).save(out, "conduit_upgrade");
        infusion(500).input(in(BRASS, PLATE), 1).input(in(SILVER, WIRE), 4).input(shard(Essence.TERRA), 1).output(ModItems.PRESERVATION_UPGRADE, 1).save(out, "preservation_upgrade");
        infusion(1000).input(Ingredient.of(ModItems.AETHER_CORE), 1).input(in(ELECTRUM, WIRE), 4).input(shard(Essence.LUMEN), 1).output(ModItems.SIPHON_UPGRADE, 1).save(out, "siphon_upgrade");
        // Half the aetherium, amethyst and wire of the crafted core.
        infusion(250).input(in(AETHERIUM, INGOT), 1).input(Ingredient.of(Tags.Items.GEMS_AMETHYST), 4).input(in(ELECTRUM, WIRE), 4).output(ModItems.AETHER_CORE, 2).save(out, "aether_core");
        infusion(100).input(Ingredient.of(Tags.Items.GEMS_QUARTZ), 1).output(Items.AMETHYST_SHARD, 1).save(out, "amethyst_shard");
        infusion(250).input(Ingredient.of(Items.GLASS_BOTTLE), 3).input(Ingredient.of(Tags.Items.GEMS_LAPIS), 1).input(shard(Essence.LUMEN), 1).output(Items.EXPERIENCE_BOTTLE, 3).save(out, "experience_bottle");
        infusion(100).input(Ingredient.of(Items.GUNPOWDER), 1).input(shard(Essence.EMBER), 1).output(Items.BLAZE_POWDER, 2).save(out, "blaze_powder");
        infusion(100).input(Ingredient.of(Tags.Items.GEMS_QUARTZ), 2).input(shard(Essence.TIDE), 1).output(Items.PRISMARINE_CRYSTALS, 4).save(out, "prismarine_crystals");
        infusion(100).input(Ingredient.of(Items.CLAY_BALL), 4).input(shard(Essence.TERRA), 1).output(Items.SLIME_BALL, 4).save(out, "slime_ball");
        infusion(100).input(Ingredient.of(Items.FEATHER), 1).input(shard(Essence.GALE), 1).output(Items.PHANTOM_MEMBRANE, 1).save(out, "phantom_membrane");
        // Voidsteel needs umbra, so there is a way to get it far from a dark node.
        infusion(250).input(Ingredient.of(Tags.Items.ENDER_PEARLS), 1).input(Ingredient.of(Tags.Items.GEMS_AMETHYST), 1).output(ModItems.essenceShard(Essence.UMBRA), 1).save(out, "umbra_shard");
    }

    private static void forging(RecipeOutput out) {
        job(MachineType.AETHER_FORGE, 1200, 160).corruption(2).input(ingotOrDust(IRON), 2).input(Ingredient.of(ItemTags.COALS), 2)
                .output(MaterialItems.item(STEEL, INGOT), 2).save(out, "steel");
        job(MachineType.AETHER_FORGE, 2400, 240).corruption(6).fluid(ModFluids.LIQUID_AETHER.stack(500)).input(in(STEEL, INGOT), 2).input(in(AETHERIUM, INGOT), 1)
                .input(shard(Essence.UMBRA), 1).output(MaterialItems.item(VOIDSTEEL, INGOT), 2).save(out, "voidsteel");
    }
}
