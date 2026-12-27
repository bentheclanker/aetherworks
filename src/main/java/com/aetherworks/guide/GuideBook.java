package com.aetherworks.guide;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.modulararms.ModularArmsCondition;
import com.aetherworks.compat.modulararms.ModularArmsHooks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.config.Preset;
import com.aetherworks.corruption.CleansingSaltItem;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.corruption.CorruptionContent;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.HollowEngineer;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.fluid.PumpBlockEntity;
import com.aetherworks.fluid.TankBlockEntity;
import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.machine.Upgrades;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.material.PartItems;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.node.aura.AuraLevel;
import com.aetherworks.node.aura.AuraRules;
import com.aetherworks.node.aura.NodeAuras;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.Plant;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Stream;

/**
 * What the guide says, without how it looks. Recipes and rituals come from the loaded data and numbers from the code
 * and settings, so the book stays right when those change. Text keys are guide.aetherworks.(chapter).(name).
 */
public final class GuideBook {
    public sealed interface Element {}

    /** An illustration, scaled down if the page is too small for it. */
    public record Picture(ResourceLocation texture, int width, int height) implements Element {}

    public record Heading(Component text) implements Element {}

    public record Text(Component text) implements Element {}

    /** An item beside its name and a short description. */
    public record Entry(ItemStack icon, Component name, Component text) implements Element {}

    /** Crafting recipes by id, shown side by side. */
    public record Crafting(List<ResourceLocation> recipes) implements Element {}

    public record Job(MachineRecipe recipe) implements Element {}

    /** Horizontal slices of a structure, row by row, with the front at the bottom. Width and depth are the same for all. */
    public record Layers(List<Layer> layers, int width, int depth) implements Element {
        public Layers {
            for (Layer layer : layers) if (layer.cells.size() != width * depth) throw new IllegalArgumentException("Layer of " + layer.cells.size() + " cells, not " + width + " x " + depth);
        }

        public Layers(List<Layer> layers) {
            this(layers, 3, 3);
        }

        /** Drawn from the pattern that the game checks, so the two cannot differ. Name is given the layer's number, from 1. */
        public static Layers of(FixedPattern pattern, int repeats, ItemLike controller, IntFunction<Component> name) {
            List<Layer> layers = new ArrayList<>();
            for (var cells : pattern.drawing(repeats))
                layers.add(new Layer(name.apply(layers.size() + 1), cells.stream().map(state -> state == null ? new ItemStack(controller) : new ItemStack(state.getBlock())).toList()));
            return new Layers(layers, pattern.width(), pattern.depth());
        }
    }

    public record Layer(Component name, List<ItemStack> cells) {}

    public record Ritual(ResourceLocation id, RitualRecipe recipe) implements Element {}

    public record Chapter(String id, ItemStack icon, List<Element> elements) {
        public Component title() {
            return Component.translatable("guide.aetherworks." + id + ".title");
        }
    }

    /** Collects the elements of one chapter. */
    static final class Writer {
        final String id;
        final RecipeManager recipes;
        final List<Element> elements = new ArrayList<>();

        Writer(String id, RecipeManager recipes) {
            this.id = id;
            this.recipes = recipes;
        }

        MutableComponent say(String key, Object... args) {
            return Component.translatable("guide.aetherworks." + id + "." + key, args);
        }

        Writer picture(String name, int width, int height) {
            elements.add(new Picture(Aetherworks.id("textures/gui/guide/" + name + ".png"), width, height));
            return this;
        }

        Writer heading(String key) {
            elements.add(new Heading(say(key)));
            return this;
        }

        Writer text(String key, Object... args) {
            elements.add(new Text(say(key, args)));
            return this;
        }

        Writer entry(ItemLike item, String key, Object... args) {
            ItemStack icon = new ItemStack(item);
            elements.add(new Entry(icon, icon.getHoverName(), say(key, args)));
            return this;
        }

        /** Shaped and shapeless recipes named after what they make. */
        Writer craft(ItemLike... items) {
            return craft(Stream.of(items).map(i -> Aetherworks.id(BuiltInRegistries.ITEM.getKey(i.asItem()).getPath())).toArray(ResourceLocation[]::new));
        }

        Writer craft(ResourceLocation... ids) {
            elements.add(new Crafting(List.of(ids)));
            return this;
        }

        Writer layers(Layers layers) {
            elements.add(layers);
            return this;
        }

        Writer jobs(MachineType machine) {
            for (var holder : machineRecipes(recipes, machine)) elements.add(new Job(holder.value()));
            return this;
        }

        Writer job(MachineType machine, String name) {
            recipes.byKey(jobId(machine, name)).ifPresent(h -> {
                if (h.value() instanceof MachineRecipe recipe) elements.add(new Job(recipe));
            });
            return this;
        }

        Chapter bind(ItemLike icon) {
            return new Chapter(id, new ItemStack(icon), List.copyOf(elements));
        }
    }

    private static ResourceLocation jobId(MachineType machine, String name) {
        return Aetherworks.id(machine.id + "/" + name);
    }

    public static List<RecipeHolder<MachineRecipe>> machineRecipes(RecipeManager recipes, MachineType machine) {
        return recipes.getAllRecipesFor(ModContent.MACHINE_RECIPE.get()).stream().filter(h -> h.value().machine().equals(machine.id))
                .sorted(Comparator.comparing((RecipeHolder<MachineRecipe> h) -> h.id())).toList();
    }

    /** Every ritual, cheapest first. */
    public static List<RecipeHolder<RitualRecipe>> rituals(RecipeManager recipes) {
        return recipes.getAllRecipesFor(ModContent.RITUAL_RECIPE.get()).stream()
                .sorted(Comparator.comparingInt((RecipeHolder<RitualRecipe> h) -> h.value().aether()).thenComparing(RecipeHolder::id)).toList();
    }

    public static Component ritualEffect(RitualRecipe recipe) {
        String key = "guide.aetherworks.ritual_effect." + recipe.effect().getSerializedName();
        return recipe.effect() == RitualRecipe.Effect.STABILISE ? Component.translatable(key, AltarBlockEntity.NODE_RANGE) : Component.translatable(key);
    }

    /** Built each time the guide opens, so it matches the loaded data, settings and installed mods. */
    public static List<Chapter> chapters(RecipeManager recipes) {
        List<Chapter> book = new ArrayList<>(List.of(start(recipes), materials(recipes), machines(recipes), fluids(recipes),
                ChemistryChapter.build(recipes), OilChapter.build(recipes), PlantChapter.build(recipes), VaultChapter.build(recipes), BeltChapter.build(recipes),
                pipes(recipes), ArchiveChapter.build(recipes), CraftChapter.build(recipes), nodes(recipes), corruption(recipes), forge(recipes),
                rituals(new Writer("rituals", recipes)), equipment(recipes), ChamberChapter.build(recipes), TarnishChapter.build(recipes), WellmawChapter.build(recipes),
                ReactorChapter.build(recipes), FinaleChapter.build(recipes), AscendantChapter.build(recipes), EverwellChapter.build(recipes), settings(recipes)));
        // A chapter that nobody has written yet.
        book.removeIf(chapter -> chapter.elements().isEmpty());
        if (ModularArmsCondition.module(ModularArmsHooks.CORE).test()) book.add(modularArms(recipes));
        return book;
    }

    static ItemLike machine(MachineType type) {
        return ModBlocks.MACHINES.get(type);
    }

    static ItemLike metal(AetherMaterial m, Form form) {
        return MaterialItems.item(m, form);
    }

    static String number(int value) {
        return "%,d".formatted(value);
    }

    private static Chapter start(RecipeManager recipes) {
        Writer w = new Writer("start", recipes)
                .picture("logo", 146, 85)
                .text("intro").text("journal", Component.keybind("key.aetherworks.journal"))
                .heading("first").text("ores").text("bronze").craft(Aetherworks.id("bronze_dust_by_hand"))
                .text("frame").craft(ModBlocks.MACHINE_FRAME, machine(MachineType.AETHER_BURNER), machine(MachineType.CRUSHER), machine(MachineType.ALLOY_KILN), machine(MachineType.PRESS))
                .text("power").text("dies").craft(ModItems.PLATE_DIE, ModItems.GEAR_DIE, ModItems.ROD_DIE, ModItems.WIRE_DIE)
                .heading("next").text("step1").text("step2").text("step3").text("step4").text("step5").text("step6").text("step7").text("step8").text("step9").text("step10").text("step11")
                .heading("research").text("research_text").text("study", Component.keybind("key.aetherworks.study"));
        w.text(AetherConfig.RESEARCH_LOCKS.get() ? "locks" : "locks_off").text("found");
        if (AetherConfig.SHARED_RESEARCH.get()) w.text("teams");
        return w.text("lost").craft(GuideContent.GUIDE)
                .bind(GuideContent.GUIDE);
    }

    private static Chapter materials(RecipeManager recipes) {
        Writer w = new Writer("materials", recipes);
        w.text("intro").text("yields", dustPerRaw(recipes, false), dustPerRaw(recipes, true)).heading("ores");
        Stream.of(AetherMaterial.values()).filter(AetherMaterial::hasOreBlock).forEach(m -> w.entry(metal(m, m.oreDrop()), m.id));
        w.heading("alloys").text("kiln").jobs(MachineType.ALLOY_KILN).text("forged");
        w.heading("shapes").text("press").job(MachineType.PRESS, "bronze_plate").job(MachineType.PRESS, "bronze_gear")
                .job(MachineType.PRESS, "iron_rod").job(MachineType.PRESS, "copper_wire");
        return w.heading("vanilla").text("gating").bind(metal(AetherMaterial.AETHERIUM, Form.INGOT));
    }

    /** Dust from one raw iron, through the crusher alone or the whole slurry chain, at the current settings. */
    static String dustPerRaw(RecipeManager recipes, boolean slurry) {
        MachineRecipe crush = job(recipes, MachineType.CRUSHER, "raw_iron");
        if (crush == null) return "?";
        double amount = crush.outputs().getFirst().getCount();
        if (slurry) {
            MachineRecipe mix = job(recipes, MachineType.SLURRY_MIXER, "iron"), wash = job(recipes, MachineType.SLURRY_WASHER, "iron"), grow = job(recipes, MachineType.CRYSTALLISER, "iron");
            if (mix == null || wash == null || grow == null) return "?";
            amount *= (double) mix.fluidOutputs().getFirst().getAmount() / wash.fluidInputs().getFirst().amount()
                    * MachineFigures.fluidOutputs(wash).getFirst().getAmount() / grow.fluidInputs().getFirst().amount() * grow.outputs().getFirst().getCount();
        }
        return MachineFigures.decimal(amount);
    }

    /** Dust from one raw iron through the Leaching Vat, at the current settings. */
    static String dustPerRawLeached(RecipeManager recipes) {
        MachineRecipe crush = job(recipes, MachineType.CRUSHER, "raw_iron"), leach = job(recipes, MachineType.LEACHING_VAT, "iron"), grow = job(recipes, MachineType.CRYSTALLISER, "iron");
        if (crush == null || leach == null || grow == null) return "?";
        return MachineFigures.decimal((double) crush.outputs().getFirst().getCount() / leach.inputs().getFirst().count()
                * MachineFigures.fluidOutputs(leach).getFirst().getAmount() / grow.fluidInputs().getFirst().amount() * grow.outputs().getFirst().getCount());
    }

    /** Null if there is no such recipe. */
    static MachineRecipe job(RecipeManager recipes, MachineType machine, String name) {
        return recipes.byKey(jobId(machine, name)).map(h -> h.value() instanceof MachineRecipe r ? r : null).orElse(null);
    }

    private static Chapter machines(RecipeManager recipes) {
        Writer w = new Writer("machines", recipes);
        w.text("intro").text("sides").text("breaking").craft(ModItems.WRENCH).heading("tier1");
        for (MachineType type : MachineType.values()) {
            if (type == MachineType.NODE_TAP) w.entry(machine(MachineType.AETHER_FURNACE), "aether_furnace").craft(machine(MachineType.AETHER_FURNACE)).heading("tier2").text("core").craft(ModItems.AETHER_CORE);
            // The forge has a chapter of its own.
            if (type.isMultiblock() || type.smelts()) continue;
            Object[] args = switch (type) {
                case BATTERY -> new Object[]{number(type.energy)};
                case NODE_TAP -> new Object[]{MachineBlockEntity.TAP_RANGE};
                default -> new Object[0];
            };
            w.entry(machine(type), type.id, args);
        }
        w.craft(machine(MachineType.BATTERY), machine(MachineType.NODE_TAP), machine(MachineType.INFUSER), machine(MachineType.SLURRY_MIXER),
                        machine(MachineType.SLURRY_WASHER), machine(MachineType.CRYSTALLISER), machine(MachineType.PURIFIER))
                .heading("infusing").jobs(MachineType.INFUSER)
                .heading("levels").text("levels_text", MachineType.MAX_LEVEL + 1, MachineType.SPEED_PER_LEVEL);
        for (var kit : ModItems.MACHINE_KITS) w.entry(kit, "kit", kit.get().level, kit.get().level + 1).craft(kit);
        w.heading("upgrades").text("slots", MachineType.UPGRADES).entry(ModItems.SPEED_UPGRADE, "speed").entry(ModItems.EFFICIENCY_UPGRADE, "efficiency").entry(ModItems.CONDUIT_UPGRADE, "conduit_upgrade")
                .entry(ModItems.PRESERVATION_UPGRADE, "preservation_upgrade").entry(ModItems.SIPHON_UPGRADE, "siphon_upgrade", MachineBlockEntity.TAP_RANGE)
                .entry(PartItems.WARD_UPGRADE, "ward_upgrade").entry(PartItems.CHRONAL_UPGRADE, "chronal_upgrade", Math.round(100 * Upgrades.CHRONAL))
                .heading("better").text("better_text", Math.round(100 * (1 - Upgrades.LEAST_USE)));
        for (Upgrades.Kind kind : Upgrades.Kind.values()) for (int step = 1; step < Upgrades.STEPS; step++) w.entry(kind.item(step), "better_line", step + 1);
        w.heading("essence").text("essence_text");
        for (MachineType type : MachineType.values()) {
            var bonuses = EssenceBonus.of(type);
            w.entry(machine(type), "essence_line", bonuses.get(0).name(), bonuses.get(0).text(), bonuses.get(1).name(), bonuses.get(1).text());
        }
        for (Plant plant : Plant.values()) if (!plant.bonuses.isEmpty()) plant.block().ifPresent(block ->
            w.entry(block, "essence_line", plant.bonuses.get(0).name(), plant.bonuses.get(0).text(), plant.bonuses.get(1).name(), plant.bonuses.get(1).text()));
        return w.bind(ModBlocks.MACHINE_FRAME);
    }

    private static Chapter fluids(RecipeManager recipes) {
        return new Writer("fluids", recipes)
                .text("intro", dustPerRaw(recipes, true), dustPerRaw(recipes, false))
                .entry(machine(MachineType.SLURRY_MIXER), "mix").job(MachineType.SLURRY_MIXER, "iron")
                .entry(machine(MachineType.SLURRY_WASHER), "wash").job(MachineType.SLURRY_WASHER, "iron")
                .entry(machine(MachineType.CRYSTALLISER), "crystallise").job(MachineType.CRYSTALLISER, "iron")
                .heading("sludge").text("sludge_text", MachineFigures.decimal(Corruption.PER_SLUDGE_BUCKET * Knob.CORRUPTION_GAIN.get()))
                .entry(machine(MachineType.PURIFIER), "purify")
                .heading("handling")
                .entry(ModBlocks.PUMP, "pump", Knob.ENERGY_USE.scale(PumpBlockEntity.ENERGY_PER_BUCKET))
                .entry(ModBlocks.TANK, "tank", number(TankBlockEntity.CAPACITY))
                .entry(ModBlocks.DRAIN, "drain")
                .craft(ModBlocks.PUMP, ModBlocks.TANK, ModBlocks.DRAIN)
                .text("buckets")
                .heading("liquid").entry(ModFluids.LIQUID_AETHER.bucket(), "liquid_text")
                .bind(ModFluids.LIQUID_AETHER.bucket());
    }

    private static Chapter pipes(RecipeManager recipes) {
        return new Writer("pipes", recipes)
                .text("intro")
                .entry(ModBlocks.CONDUIT, "conduit", number(PipeNetworks.CONDUIT_LIMIT)).entry(ModBlocks.ITEM_PIPE, "item").entry(ModBlocks.FLUID_PIPE, "fluid")
                .entry(ModBlocks.LIQUID_AETHER_CONDUIT, "liquid_aether").entry(ModBlocks.REDSTONE_CONDUIT, "redstone")
                .craft(ModBlocks.CONDUIT, ModBlocks.ITEM_PIPE, ModBlocks.FLUID_PIPE, ModBlocks.LIQUID_AETHER_CONDUIT, ModBlocks.REDSTONE_CONDUIT)
                .heading("sharing").text("adding").entry(ModItems.FACADE, "facade").craft(ModItems.FACADE)
                .heading("tiers").entry(ModBlocks.conduit(PipeKind.ITEM, ConduitTier.IMPROVED), "improved", ConduitTier.IMPROVED.speed)
                .entry(ModBlocks.conduit(PipeKind.ITEM, ConduitTier.ADVANCED), "advanced", ConduitTier.ADVANCED.speed)
                .craft(ModBlocks.conduit(PipeKind.ITEM, ConduitTier.IMPROVED), ModBlocks.conduit(PipeKind.ITEM, ConduitTier.ADVANCED))
                .heading("settings").entry(ModItems.WRENCH, "modes").text("extract").text("priority")
                .entry(ModItems.PIPE_FILTER, "filter").text("colours").text("control").craft(ModItems.PIPE_FILTER)
                .bind(ModBlocks.ITEM_PIPE);
    }

    private static Chapter nodes(RecipeManager recipes) {
        Writer w = new Writer("nodes", recipes);
        w.text("intro").entry(NodeFeatureContent.LENS, "lens", (int) AetherLensItem.SEARCH_RANGE).craft(NodeFeatureContent.LENS)
                .heading("using").text("tap", MachineBlockEntity.TAP_RANGE, percent(MachineBlockEntity.SAFE_LEVEL)).text("overdrain").text("degraded", percent(NodeContents.DEGRADED_REGENERATION))
                .text("ley", (int) NodeIndex.LINK_RANGE, NodeIndex.MAX_LINKS)
                .entry(NodeFeatureContent.JAR, "jar").craft(NodeFeatureContent.JAR)
                .entry(NodeFeatureContent.CATALYST, "catalyst", number(NodeContents.CATALYST_MAX)).craft(NodeFeatureContent.CATALYST)
                .heading("types");
        for (NodeType type : NodeType.values())
            w.elements.add(new Text(w.say("type." + type.id, Component.translatable(type.translationKey()).withStyle(s -> s.withBold(true)))));
        w.text("troubled");
        effects(w);
        w.heading("essences").text("essence_use");
        for (Essence essence : Essence.values()) w.entry(ModItems.essenceShard(essence), "essence." + essence.id);
        return w.bind(NodeFeatureContent.LENS);
    }

    /** What nodes do to those nearby, as {@link NodeAuras} applies it. */
    private static void effects(Writer w) {
        w.heading("effects");
        if (!AetherConfig.NODE_EFFECTS.get()) {
            w.text("effects_off");
            return;
        }
        boolean harm = AetherConfig.HARMFUL_NODE_EFFECTS.get();
        w.text("effects_text").text("effects_range", (int) NodeAuras.MIN_RANGE, (int) NodeAuras.MAX_RANGE, (int) NodeAuras.BRIGHT_BONUS);
        for (Essence essence : Essence.values()) {
            Component help = NodeAuras.describe(essence, AuraLevel.HELP), weak = NodeAuras.describe(essence, AuraLevel.WEAK);
            Component text = harm ? w.say("effect", help, weak, NodeAuras.describe(essence, AuraLevel.HARM)) : w.say("effect_harmless", help, weak);
            w.elements.add(new Entry(new ItemStack(ModItems.essenceShard(essence)), Component.translatable("essence.aetherworks." + essence.id), text));
        }
        w.text("effects_nearest");
        if (harm) w.text("effects_cure");
        w.text("effects_limits", (int) AuraRules.BOSS_RANGE);
    }

    static String percent(float share) {
        return Math.round(share * 100) + "%";
    }

    private static Chapter corruption(RecipeManager recipes) {
        return new Writer("corruption", recipes)
                .text("intro").text("causes")
                .entry(CorruptionContent.CORRUPTION_GAUGE, "gauge", (int) Corruption.MAX)
                .heading("effects").text("haze", (int) Corruption.HAZE).text("crops", (int) Corruption.CROPS)
                .text("mutation", (int) Corruption.MUTATION).text("damage", (int) Corruption.DAMAGE)
                .heading("cleaning").text("decay")
                .entry(CorruptionContent.CLEANSING_SALT, "salt", (int) CleansingSaltItem.AMOUNT)
                .entry(machine(MachineType.PURIFIER), "purifier").entry(RitualContent.ALTAR, "ritual")
                .craft(CorruptionContent.CORRUPTION_GAUGE, CorruptionContent.CLEANSING_SALT)
                .bind(CorruptionContent.CORRUPTION_GAUGE);
    }

    /** The Aether Forge from the bottom up, seen from above. ForgePattern is what the game checks; a game test compares the two. */
    public static List<Layer> forgeLayers() {
        String[] maps = {"CCCCCCCCC", "CCCC CCFC", "CCCC CCCC", "CCCCVCCCC"};
        List<Layer> layers = new ArrayList<>();
        for (int y = 0; y < maps.length; y++) {
            List<ItemStack> cells = maps[y].chars().mapToObj(c -> switch (c) {
                case 'C' -> new ItemStack(ForgeContent.CASING);
                case 'V' -> new ItemStack(ForgeContent.VENT);
                case 'F' -> new ItemStack(machine(MachineType.AETHER_FORGE));
                default -> ItemStack.EMPTY;
            }).toList();
            layers.add(new Layer(Component.translatable("guide.aetherworks.forge.layer", y + 1), cells));
        }
        return layers;
    }

    private static Chapter forge(RecipeManager recipes) {
        List<Layer> layers = forgeLayers();
        long casings = layers.stream().flatMap(l -> l.cells().stream()).filter(s -> s.is(ForgeContent.CASING.get().asItem())).count();
        Writer w = new Writer("forge", recipes).text("intro").text("build", casings);
        w.elements.add(new Layers(layers));
        return w.text("front").text("ports", ForgePattern.MAX_PORTS).text("help")
                .craft(machine(MachineType.AETHER_FORGE), ForgeContent.CASING, ForgeContent.VENT, ForgeContent.PORT)
                .heading("making").text("making_text").jobs(MachineType.AETHER_FORGE)
                .bind(machine(MachineType.AETHER_FORGE));
    }

    private static Chapter rituals(Writer w) {
        w.text("intro").text("setup", AltarBlockEntity.PEDESTAL_RANGE, AltarBlockEntity.MAX_PEDESTALS).text("begin", AltarBlockEntity.NODE_RANGE).text("fail")
                .craft(RitualContent.ALTAR, RitualContent.PEDESTAL).heading("list");
        for (var holder : rituals(w.recipes)) w.elements.add(new Ritual(holder.id(), holder.value()));
        return w.bind(RitualContent.ALTAR);
    }

    private static Chapter equipment(RecipeManager recipes) {
        double health = DefaultAttributes.getSupplier(EntityContent.HOLLOW_ENGINEER.get()).getBaseValue(Attributes.MAX_HEALTH) * Knob.BOSS_HEALTH.get();
        return new Writer("equipment", recipes)
                .text("intro")
                .entry(GearSet.STEEL.pickaxe, "steel").craft(GearSet.STEEL.pickaxe, GearSet.STEEL.sword, GearSet.STEEL.chestplate)
                .entry(GearSet.VOIDSTEEL.sword, "voidsteel", percent(EquipmentContent.VOIDSTEEL_BANE - 1), percent(1 - EquipmentContent.VOIDSTEEL_WARD))
                .entry(GearSet.MURKSTEEL.sword, "murksteel", (int) EquipmentContent.MURKSTEEL_LIMIT).text("shapes")
                .entry(EquipmentContent.STAFF, "staff", MachineFigures.decimal(AetherStaffItem.DAMAGE), number(AetherStaffItem.COST), number(AetherStaffItem.CAPACITY))
                .craft(EquipmentContent.STAFF)
                .heading("mobs").text("thrall").text("shardling")
                .heading("boss").picture("hollow_engineer", 92, 128).text("summon").text("health", number((int) Math.round(health))).text("phase1").text("phase2").text("phase3")
                .text("leave", (int) HollowEngineer.ARENA_RADIUS)
                .entry(ModItems.HOLLOW_CORE, "drops")
                .bind(GearSet.VOIDSTEEL.sword);
    }

    private static Chapter settings(RecipeManager recipes) {
        Writer w = new Writer("settings", recipes).text("intro");
        // Clients are sent the server's settings when they join.
        if (AetherConfig.SERVER_SPEC.isLoaded()) w.text("current", w.say("preset." + AetherConfig.PRESET.get().name().toLowerCase(java.util.Locale.ROOT)));
        w.heading("presets");
        for (Preset preset : Preset.values()) {
            String id = "preset." + preset.name().toLowerCase(java.util.Locale.ROOT);
            w.text(id + ".text", w.say(id).withStyle(s -> s.withBold(true)));
        }
        return w.heading("where").text("world").text("shared").text("switches").bind(ModItems.WRENCH);
    }

    private static Chapter modularArms(RecipeManager recipes) {
        Writer w = new Writer("modular_arms", recipes).text("intro").text("parts").text("traits");
        if (ModularArmsCondition.module(ModularArmsHooks.SMELTERY).test()) {
            w.heading("smeltery").text("melting").text("forged").text("fuel");
            if (ModularArmsHooks.castOnly()) w.text("cast_only");
        }
        if (ModularArmsCondition.module(ModularArmsHooks.POWER).test()) w.heading("power").text("power_text");
        return w.bind(metal(AetherMaterial.BRONZE, Form.INGOT));
    }

    private GuideBook() {}
}
