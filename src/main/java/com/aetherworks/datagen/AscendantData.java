package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.curios.CuriosHooks;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.EverfullRecipe;
import com.aetherworks.equipment.ascendant.StaffRecipe;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.aetherworks.equipment.ascendant.AscendantContent.*;

/** Data of the ascendant gear. */
final class AscendantData implements FeatureData {
    @Override
    public void itemModels(ItemModelProvider p) {
        AscendantContent.armour().forEach(piece -> p.basicItem(piece.get()));
        p.basicItem(RING.get());
        p.handheldItem(STAFF.get());
        p.handheldItem(TOOL.get());
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        String[][] items = {{"ascendant_crown", "Ascendant Crown"}, {"ascendant_plate", "Ascendant Chestplate"}, {"ascendant_greaves", "Ascendant Greaves"}, {"ascendant_boots", "Ascendant Boots"},
                {"ascendant_staff", "Ascendant Staff"}, {"ascendant_tool", "Ascendant Multitool"}, {"aether_ring", "Aether Ring"}};
        for (String[] item : items) add.accept("item.aetherworks." + item[0], item[1]);

        String[][] powers = {{"sight", "Sight", "Shows nodes, corruption and ores of the held material. Keeps blindness away"}, {"heart", "Second Heart", "Heals you when you are close to death"},
                {"tide", "Tide", "Moves you quickly through fluids"}, {"earth", "Firm Step", "You step up whole blocks and cannot be pushed"}, {"feather", "Feather", "Falls do not hurt"},
                {"fleet", "Fleet", "Makes you faster"}, {"flight", "Flight", "Full set: you can fly. Every piece uses aether for it"}};
        for (String[] power : powers) {
            add.accept("power.aetherworks." + power[0], power[1]);
            tooltip(add, "power." + power[0], power[2]);
        }
        tooltip(add, "aether", "Aether: %s / %s");
        tooltip(add, "everfull", "Always full");
        tooltip(add, "off", "%s (off)");
        tooltip(add, "set", "Full set: flight, and corruption cannot hurt you");
        tooltip(add, "tool", "Pickaxe, axe and shovel. Uses %s aether for each block");
        tooltip(add, "tool.wide", "Digs 3 by 3 blocks. Sneak to dig one");
        tooltip(add, "tool.single", "Digs single blocks");
        tooltip(add, "staff.bolt", "Right-click to fire a bolt. Uses %s aether");
        tooltip(add, "staff.beam", "Hold right-click for a beam. Uses %s aether per tick");
        tooltip(add, "staff.blink", "Sneak and right-click to jump ahead. Uses %s aether");
        tooltip(add, "ring", "Pulls items within %s blocks to you. Works in the hotbar or off hand. Sneak to pause it");
        tooltip(add, "ring.on", "On. Right-click to switch");
        tooltip(add, "ring.off", "Off. Right-click to switch");

        message(add, "on", "%s is on");
        message(add, "off", "%s is off");
        message(add, "no_landing", "No safe place to land");
        message(add, "staff.bolt", "Bolts");
        message(add, "staff.beam", "Beam");
        message(add, "tool.wide", "3 by 3 blocks");
        message(add, "tool.single", "Single blocks");
        message(add, "ring.on", "The ring pulls items");
        message(add, "ring.off", "The ring rests");

        add.accept("hud.aetherworks.ascendant.corruption", "Corruption %s: %s");
        add.accept("gui.aetherworks.ascendant.title", "Powers of the Armour");
        add.accept("gui.aetherworks.ascendant.on", "On");
        add.accept("gui.aetherworks.ascendant.off", "Off");
        add.accept("key.aetherworks.ascendant_powers", "Ascendant Powers");
        add.accept("key.aetherworks.ascendant_mode", "Switch Mode of Held Tool");
        add.accept("key.aetherworks.ascendant_flight", "Switch Flight On or Off");

        add.accept("jei.aetherworks.everfull", "Put a piece of ascendant gear and an axiomite crystal into a crafting grid. The piece is then always full of aether. It keeps its enchantments.");
        add.accept("jei.aetherworks.aether_ring", "Pulls items within %s blocks to you. It works in the hotbar, in the off hand or, with the mod Curios, in a ring slot.");
        Steps.advancement(add, OFF_THE_GROUND, "Off the Ground", "Fly with a full set of ascendant armour");

        guide(add, "title", "Ascendant Gear");
        guide(add, "intro", "The last gear you will need. It never breaks and runs on aether. Charge it in an Aether Battery. An empty piece still protects you, but loses its powers.");
        guide(add, "armour", "The armour");
        guide(add, "charge", "Each piece holds %s aether. Press the key for Ascendant Powers to switch single powers off. The gauges beside the hotbar show how full each piece is.");
        guide(add, "crown", "Shows nodes and corruption like an Aether Lens, and keeps blindness away. Hold an ore, ingot, dust or gem to see its ores through walls, up to %s blocks away.");
        guide(add, "plate", "At %s health or less it heals %s health. That uses %s aether and works again after %s seconds.");
        guide(add, "greaves", "You move quickly through water, lava and other fluids, step up whole blocks and cannot be pushed.");
        guide(add, "boots", "Falls do not hurt, and you are %s%% faster.");
        guide(add, "flight", "Flight");
        guide(add, "fly", "With all four pieces charged you can fly, as in creative mode, and corruption cannot hurt you. Flying uses %s aether per tick, shared by the four pieces. A full charge lasts about %s minutes.");
        guide(add, "empty", "Below %s%% charge you fly at half speed. When a piece is empty, or you take it off in the air, you float down slowly and land unhurt.");
        guide(add, "tools", "Tools");
        guide(add, "staff", "Holds %s aether, and keeps what was in the Aether Staff. A bolt does %s damage and uses %s aether. The beam hits every creature on its line within %s blocks for %s damage every %s seconds, and uses %s aether per tick. The mode key switches between them.");
        guide(add, "blink", "Sneak and right-click to jump up to %s blocks ahead for %s aether. You only jump where you can land safely, and never through walls.");
        guide(add, "tool", "Pickaxe, axe and shovel in one. Holds %s aether and uses %s for each block. It digs 3 by 3 blocks, or single ones after pressing the mode key or while you sneak. It leaves machines and chests around the block alone. Empty, it is slow.");
        guide(add, "ring", "Pulls items within %s blocks to you while it is in your hotbar or off hand. It needs no aether. Right-click switches it on and off, and sneaking pauses it.");
        guide(add, "curios", "It also fits a ring slot of Curios.");
        guide(add, "endless", "Always full");
        guide(add, "everfull", "Craft a piece of ascendant armour, the staff or the multitool together with an axiomite crystal. From then on it is always full. It keeps its enchantments and its name. No aether can be drawn out of it.");
    }

    private static void tooltip(BiConsumer<String, String> add, String key, String text) {
        add.accept("tooltip.aetherworks.ascendant." + key, text);
    }

    private static void message(BiConsumer<String, String> add, String key, String text) {
        add.accept("message.aetherworks.ascendant." + key, text);
    }

    private static void guide(BiConsumer<String, String> add, String key, String text) {
        add.accept("guide.aetherworks.ascendant." + key, text);
    }

    @Override
    public void tags(TagSink tags) {
        tags.item(ItemTags.HEAD_ARMOR, CROWN);
        tags.item(ItemTags.CHEST_ARMOR, PLATE);
        tags.item(ItemTags.LEG_ARMOR, GREAVES);
        tags.item(ItemTags.FOOT_ARMOR, BOOTS);
        tags.item(ItemTags.TRIMMABLE_ARMOR, CROWN, PLATE, GREAVES, BOOTS);
        tags.item(ItemTags.PICKAXES, TOOL);
        tags.item(ItemTags.AXES, TOOL);
        tags.item(ItemTags.SHOVELS, TOOL);
        tags.item(ItemTags.CLUSTER_MAX_HARVESTABLES, TOOL);
        tags.item(Tags.Items.MINING_TOOL_TOOLS, TOOL);
        tags.item(Tags.Items.RANGED_WEAPON_TOOLS, STAFF);
        // Lets the ring into a slot of Curios. Without that mod nobody asks for the tag.
        tags.item(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(CuriosHooks.CURIOS, "ring")), RING);
    }

    @Override
    public void recipes(RecipeOutput out, HolderLookup.Provider registries) {
        TagKey<Item> plate = Form.PLATE.itemTag(AetherMaterial.ASCENDIUM), ingot = Form.INGOT.itemTag(AetherMaterial.ASCENDIUM), rod = Form.ROD.itemTag(AetherMaterial.ASCENDIUM);
        TagKey<Item> horalite = Form.CRYSTAL.itemTag(AetherMaterial.HORALITE), fibre = Form.FIBER.itemTag(AetherMaterial.STARWEAVE), soarstone = Form.CRYSTAL.itemTag(AetherMaterial.SOARSTONE);
        ascendant(RecipeCategory.COMBAT, CROWN, "PHP", "PCP", " U ").define('P', plate).define('H', horalite).save(out);
        ascendant(RecipeCategory.COMBAT, PLATE, "PCP", "SFS", "PUP").define('P', plate).define('S', fibre).define('F', PartItems.FLIGHT_CORE).save(out);
        ascendant(RecipeCategory.COMBAT, GREAVES, "PCP", "PUP", "S S").define('P', plate).define('S', fibre).save(out);
        ascendant(RecipeCategory.COMBAT, BOOTS, "PCP", "PUP", "S S").define('P', plate).define('S', soarstone).save(out);
        ascendant(RecipeCategory.TOOLS, TOOL, "III", "URC", " R ").define('I', ingot).define('R', rod).save(out);
        ascendant(RecipeCategory.COMBAT, STAFF, " CH", "RSU", "R  ").define('H', horalite).define('R', rod).define('S', EquipmentContent.STAFF).save(new StaffOutput(out));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, RING).pattern(" A ").pattern("I I").pattern("M M").define('A', ModItems.AETHER_CORE).define('I', ingot).define('M', PartItems.STRONG_MAGNET)
                .unlockedBy("has_ascendium", DataGen.has(ingot)).save(out);
        SpecialRecipeBuilder.special(EverfullRecipe::new).save(out, Aetherworks.id("everfull"));
    }

    /** Everything ascendant needs a core, C, and an unfinished plate, U. */
    private static ShapedRecipeBuilder ascendant(RecipeCategory category, ItemLike result, String... rows) {
        var recipe = ShapedRecipeBuilder.shaped(category, result);
        for (String row : rows) recipe.pattern(row);
        return recipe.define('C', PartItems.ASCENDANT_CORE).define('U', PartItems.UNFINISHED_PLATE).unlockedBy("has_unfinished_plate", DataGen.has(PartItems.UNFINISHED_PLATE));
    }

    /** Turns the recipe of the staff into one that keeps the aether of the old staff. */
    private record StaffOutput(RecipeOutput out) implements RecipeOutput {
        @Override
        public Advancement.Builder advancement() {
            return out.advancement();
        }

        @Override
        public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement, ICondition... conditions) {
            out.accept(id, new StaffRecipe((ShapedRecipe) recipe), advancement, conditions);
        }
    }

    @Override
    public void advancements(Consumer<AdvancementHolder> save, HolderLookup.Provider registries) {
        Steps.display(Steps.step("unfinished"), OFF_THE_GROUND, PLATE, AdvancementType.CHALLENGE)
                .addCriterion(OFF_THE_GROUND, CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance())).save(save, Steps.id(OFF_THE_GROUND));
    }
}
