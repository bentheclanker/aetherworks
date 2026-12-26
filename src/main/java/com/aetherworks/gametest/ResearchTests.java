package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.craft.CraftContent;
import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.NodeChamberBlockEntity;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.machine.MachineType;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.aura.AuraLevel;
import com.aetherworks.node.aura.NodeAuras;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.plant.OrePlantBlockEntity;
import com.aetherworks.plant.PlantContent;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.recipe.MachineRecipe;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModItems;
import com.aetherworks.research.Chapter;
import com.aetherworks.research.Entry;
import com.aetherworks.research.Facts;
import com.aetherworks.research.Goal;
import com.aetherworks.research.Journal;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Perks;
import com.aetherworks.research.PlayerBook;
import com.aetherworks.research.Research;
import com.aetherworks.research.ResearchData;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.structure.FixedPattern;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.InventoryChangeTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** The journal: whether it can be finished, what it remembers, teams, saving and old worlds. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class ResearchTests {
    /** Longer than the time until the server has looked at every player again. */
    private static final int SETTLE = 25;

    // ---- Help ----

    static String name() {
        return "rt" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
    }

    static ServerPlayer join(GameTestHelper helper) {
        return join(helper, UUID.randomUUID(), name(), player -> {});
    }

    /**
     * A real player with a name of their own, because teams go by names. The other helpers use one name for all.
     *
     * @param before what the player had and did before, in an old world
     */
    static ServerPlayer join(GameTestHelper helper, UUID id, String name, Consumer<ServerPlayer> before) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(id, name), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level.getServer().overworld(), cookie.gameProfile(), cookie.clientInformation());
        before.accept(player);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new net.minecraft.core.BlockPos(4, 2, 4)));
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        player.hasChangedDimension();
        whenFailed(helper, () -> leave(id, level));
        return player;
    }

    static void whenFailed(GameTestHelper helper, Runnable action) {
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { action.run(); }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
        });
    }

    private static void leave(UUID id, ServerLevel level) {
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(id);
        if (online != null) level.getServer().getPlayerList().remove(online);
    }

    static void leave(ServerPlayer... players) {
        for (ServerPlayer player : players) leave(player.getUUID(), player.serverLevel());
    }

    private static PlayerBook book(ServerPlayer player) {
        return ResearchData.of(player.server).getOrCreate(player.getUUID());
    }

    private static String item(String name) {
        return Facts.item(id(name).toString());
    }

    private static ResourceLocation id(String name) {
        return name.contains(":") ? ResourceLocation.parse(name) : Aetherworks.id(name);
    }

    private static Item get(String name) {
        return BuiltInRegistries.ITEM.getOptional(id(name)).orElseThrow();
    }

    private static List<Goal.Fact> facts(Goal goal) {
        return switch (goal) {
            case Goal.Fact fact -> List.of(fact);
            case Goal.Some some -> some.facts();
        };
    }

    /** What must be done for this entry or one before it, without a choice. */
    private static Set<String> needed(String entry) {
        Set<String> needed = new HashSet<>();
        for (String id : Journal.withParents(entry)) for (Goal goal : Journal.get(id).goals()) if (goal instanceof Goal.Fact fact) needed.add(fact.fact());
        return needed;
    }

    private static Set<String> ids(Predicate<Entry> wanted) {
        Set<String> ids = new LinkedHashSet<>();
        Journal.entries().stream().filter(wanted).forEach(entry -> ids.add(entry.id()));
        return ids;
    }

    private static Set<String> without(Set<String> all, Set<String> some) {
        Set<String> left = new TreeSet<>(all);
        left.removeAll(some);
        return left;
    }

    // ---- 12, 13 and 16: whether it can be done ----

    /** Plays the journal together with everything that can be had. A locked recipe counts only once its entry is finished. */
    private static final class Playthrough {
        final GameTestHelper helper;
        final Set<String> facts = new HashSet<>(), done = new HashSet<>();
        final Progress progress;
        /** Settings that take something out of the world. */
        boolean corruption = true, mutants = true, ravenous = true;
        /** Which entries may be finished, and an item that nothing may make. */
        Predicate<Entry> entries = entry -> true;
        Item forbidden = Items.AIR;

        Playthrough(GameTestHelper helper) {
            this.helper = helper;
            progress = new Progress(GuideTests.PROGRESS_RULES, this::allowed);
            Stream.of(AetherMaterial.values()).filter(m -> m.hasOreBlock() && !m.has(Form.TARN_ORE)).forEach(this::mine);
            progress.fluids.add(Fluids.WATER);
            progress.fluids.add(Fluids.LAVA);
        }

        private boolean allowed(ResourceLocation recipe) {
            Entry lock = Journal.lockOf(recipe);
            if (lock != null && !done.contains(lock.id())) return false;
            return forbidden == Items.AIR || helper.getLevel().getRecipeManager().byKey(recipe).map(r -> !r.value().getResultItem(helper.getLevel().registryAccess()).is(forbidden)
                    && !(r.value() instanceof MachineRecipe job && job.outputs().stream().anyMatch(stack -> stack.is(forbidden)))).orElse(true);
        }

        private void mine(AetherMaterial m) {
            progress.items.add(MaterialItems.item(m, m.oreDrop()));
            for (Form form : Form.values()) if (form.isOreBlock() && m.has(form)) progress.items.add(MaterialItems.item(m, form));
        }

        Playthrough play() {
            int before;
            do {
                before = size();
                while (progress.step(helper.getLevel().getRecipeManager().getRecipes(), helper.getLevel().registryAccess())) {}
                if (TarnishProgress.isOpen(progress)) Stream.of(AetherMaterial.values()).filter(m -> m.has(Form.TARN_ORE)).forEach(this::mine);
                for (Entry entry : Journal.entries()) for (Goal goal : entry.goals()) for (Goal.Fact fact : facts(goal)) if (canLearn(fact.fact())) facts.add(fact.fact());
                for (Entry entry : Journal.entries())
                    if (entries.test(entry) && done.containsAll(entry.parents()) && entry.goals().stream().allMatch(goal -> goal.met(facts))) done.add(entry.id());
            } while (size() > before);
            return this;
        }

        private int size() {
            return progress.items.size() + progress.fluids.size() + facts.size() + done.size();
        }

        private boolean canLearn(String fact) {
            String kind = fact.substring(0, fact.indexOf(':')), what = fact.substring(kind.length() + 1);
            boolean lens = progress.has(NodeFeatureContent.LENS);
            return switch (kind) {
                case "item" -> progress.has(get(what));
                case "study" -> lens && progress.has(get(what));
                case "scan" -> lens && canFind(what);
                case "adv" -> canDo(what);
                case "ritual" -> canHold(what);
                case "event" -> switch (what) {
                    case "stabilised" -> canHold("node_stabilising");
                    case "cleansed" -> corruption && canHold("land_cleansing");
                    case "everfull" -> has("axiomite_crystal", "ascendant_tool");
                    default -> throw new IllegalStateException("no rule for " + fact);
                };
                default -> throw new IllegalStateException("no rule for " + fact);
            };
        }

        private boolean canFind(String what) {
            boolean tarnish = TarnishProgress.isOpen(progress);
            if (what.equals("node") || what.startsWith("essence/")) return true;
            if (what.equals("great_node")) return canMerge();
            if (what.startsWith("type/")) return ravenous || !what.equals("type/ravenous");
            if (what.startsWith("ore/")) {
                AetherMaterial m = Stream.of(AetherMaterial.values()).filter(a -> a.id.equals(what.substring(4))).findFirst().orElseThrow();
                return progress.items.contains(MaterialItems.item(m, m.oreDrop()));
            }
            return switch (what) {
                case "entity/aether_thrall", "entity/shardling" -> corruption && mutants || tarnish;
                case "entity/hollow_engineer" -> canHold("hollow_summoning");
                case "entity/unfinished" -> canDo("dim/crucible");
                case "entity/wellmaw" -> tarnish && progress.has(TarnishMobContent.WELL_OFFERING);
                default -> tarnish;
            };
        }

        private boolean canDo(String advancement) {
            return switch (advancement) {
                case "hollow_engineer" -> canHold("hollow_summoning");
                case "voidsteel_armour" -> has("voidsteel_helmet", "voidsteel_chestplate", "voidsteel_leggings", "voidsteel_boots");
                case "delegation" -> has("archive_heart", "crafting_archive_desk", "archive_assembler", "archive_foreman", "blueprint");
                case "other_side" -> TarnishProgress.isOpen(progress);
                case "wellmaw" -> TarnishProgress.isOpen(progress) && progress.has(TarnishMobContent.WELL_OFFERING);
                case "safe_hands" -> canMerge();
                case "controlled_burn" -> canBurn();
                case "dim/crucible", "unfinished" -> canBurn() && canHold("ascend");
                case "off_the_ground" -> has("ascendant_crown", "ascendant_plate", "ascendant_greaves", "ascendant_boots");
                case "nothing_left_to_prove" -> progress.has(EverwellContent.ITEM);
                default -> throw new IllegalStateException("no rule for the advancement " + advancement);
            };
        }

        private boolean canMerge() {
            return parts(NodeChamberBlockEntity.PATTERN, ChamberContent.CHAMBER).stream().allMatch(progress::has) && has("stillwater_bucket");
        }

        private boolean canBurn() {
            return parts(ReactorBlockEntity.PATTERN, ReactorContent.REACTOR).stream().allMatch(progress::has) && has("fuel_cell");
        }

        private boolean has(String... items) {
            return Stream.of(items).map(ResearchTests::get).allMatch(progress::has);
        }

        /** Whether the ritual is unlocked and everything for it can be had. */
        boolean canHold(String ritual) {
            if (!allowed(Aetherworks.id(ritual)) || !progress.has(RitualContent.ALTAR) || !progress.has(RitualContent.PEDESTAL) || !progress.has(ModItems.WRENCH)) return false;
            RitualRecipe recipe = (RitualRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id(ritual)).orElseThrow().value();
            return progress.has(recipe.center()) && recipe.pedestals().stream().allMatch(progress::has);
        }
    }

    /** Blocks that a pattern draws but that may be left out or be casing instead. */
    private static final Set<String> OPTIONAL = Set.of("flare_stack", "slurry_drum", "leaching_rack");

    private static Set<Block> parts(FixedPattern pattern, ItemLike controller) {
        Set<Block> parts = new LinkedHashSet<>(Set.of(Block.byItem(controller.asItem())));
        // The drawing has null where the controller goes.
        pattern.drawing(pattern.minRepeats()).forEach(layer -> layer.forEach(state -> {
            if (state != null && !state.isAir() && !OPTIONAL.contains(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath())) parts.add(state.getBlock());
        }));
        return parts;
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void everyEntryCanBeFinished(GameTestHelper helper) {
        Set<String> all = ids(entry -> true), main = ids(entry -> !entry.side());
        helper.assertValueEqual(all.size(), 118, "entries");
        helper.assertValueEqual(main.size(), 78, "main entries");
        Set<String> left = without(all, new Playthrough(helper).play().done);
        helper.assertTrue(left.isEmpty(), "cannot be finished: " + left);
        helper.succeed();
    }

    /** With everything that a setting can take away gone, and without a single side entry. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void theMainWayNeedsNoSettingAndNoSideEntry(GameTestHelper helper) {
        Playthrough poor = new Playthrough(helper);
        poor.corruption = poor.mutants = poor.ravenous = false;
        poor.entries = entry -> !entry.side();
        Set<String> left = without(ids(entry -> !entry.side()), poor.play().done);
        helper.assertTrue(left.isEmpty(), "cannot be finished: " + left);
        helper.assertValueEqual(without(ids(entry -> !entry.side()), Journal.withParents("everwell")), Set.of(), "main entries that the Everwell does not need");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 200)
    public static void calmingRitualsComeEarly(GameTestHelper helper) {
        Set<String> early = Journal.withParents("altar");
        Playthrough start = new Playthrough(helper);
        start.entries = entry -> early.contains(entry.id());
        start.play();
        helper.assertTrue(start.done.contains("altar"), "the altar cannot be reached");
        for (String ritual : List.of("node_stabilising", "land_cleansing")) helper.assertTrue(start.canHold(ritual), ritual + " cannot be held after the altar");
        helper.succeed();
    }

    /** Whoever follows the journal must not be stopped by something that it never asked for. */
    @GameTest(template = "arena", timeoutTicks = 400)
    public static void nothingEssentialIsLeftOut(GameTestHelper helper) {
        Map<String, Set<Block>> machines = new LinkedHashMap<>();
        machines.put("steel", Set.of(ModBlocks.MACHINES.get(MachineType.AETHER_FORGE).get(), ForgeContent.CASING.get(), ForgeContent.VENT.get()));
        machines.put("crude_oil", parts(PumpjackBlockEntity.PATTERN, OilContent.PUMPJACK));
        machines.put("plastic", parts(RefineryBlockEntity.PATTERN, OilContent.REFINERY));
        machines.put("ore_plant", parts(OrePlantBlockEntity.PATTERN, PlantContent.ORE_PLANT));
        machines.put("safe_hands", parts(NodeChamberBlockEntity.PATTERN, ChamberContent.CHAMBER));
        machines.put("burn", parts(ReactorBlockEntity.PATTERN, ReactorContent.REACTOR));
        machines.put("giant_tank", Set.of(Block.byItem(get("vault_casing")), Block.byItem(get("tank_controller"))));
        machines.put("giant_battery", Set.of(Block.byItem(get("vault_casing")), Block.byItem(get("battery_controller")), Block.byItem(get("charge_cell"))));
        Set<String> missing = new TreeSet<>();
        machines.forEach((entry, parts) -> {
            Set<String> needed = needed(entry);
            for (Block part : parts) if (!needed.contains(Facts.item(BuiltInRegistries.ITEM.getKey(part.asItem()).toString()))) missing.add(part + " for " + entry);
        });
        // Without a die, everything that can no longer be finished must have asked for it, or come after what did.
        for (Item die : List.of(ModItems.PLATE_DIE.get(), ModItems.GEAR_DIE.get(), ModItems.ROD_DIE.get(), ModItems.WIRE_DIE.get())) {
            Playthrough poor = new Playthrough(helper);
            poor.forbidden = die;
            for (String entry : without(ids(entry -> !entry.side()), poor.play().done))
                if (!needed(entry).contains(Facts.item(BuiltInRegistries.ITEM.getKey(die).toString()))) missing.add(die + " for " + entry);
        }
        helper.assertTrue(missing.isEmpty(), "never asked for: " + missing);
        helper.succeed();
    }

    // ---- 14, 15, 17 and 18: what the entries say ----

    /** Items, blocks and creatures are looked up when the journal is made, so making it is half of this test. */
    @GameTest(template = "arena")
    public static void everythingInTheJournalExists(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        Set<String> wrong = new TreeSet<>(), seen = new HashSet<>();
        for (Entry entry : Journal.entries()) {
            for (String parent : entry.parents()) {
                Entry before = Journal.get(parent);
                if (before == null) wrong.add(entry.id() + " has no parent " + parent);
                else if (!entry.side() && before.side()) wrong.add(entry.id() + " waits for the side entry " + parent);
                else if (before.chapter() == entry.chapter() && !seen.contains(parent)) wrong.add(entry.id() + " stands before its parent " + parent);
                if (Journal.withParents(parent).contains(entry.id())) wrong.add(entry.id() + " waits for itself");
            }
            seen.add(entry.id());
            if (entry.goals().isEmpty()) wrong.add(entry.id() + " asks for nothing");
            for (ResourceLocation recipe : entry.unlocks()) if (server.getRecipeManager().byKey(recipe).isEmpty()) wrong.add("recipe " + recipe);
            for (String proof : entry.proofs()) if (server.getAdvancements().get(Aetherworks.id("progress/" + proof)) == null) wrong.add("advancement " + proof);
            for (Goal goal : entry.goals()) {
                if (goal instanceof Goal.Some some && (some.needed() < 1 || some.needed() > some.facts().size())) wrong.add(entry.id() + " asks for too much");
                for (Goal.Fact fact : facts(goal)) {
                    String name = fact.fact();
                    if (fact.icon().isEmpty()) wrong.add("picture of " + name);
                    if (name.startsWith("scan:ore/")) {
                        var tag = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores/" + name.substring("scan:ore/".length())));
                        if (BuiltInRegistries.BLOCK.getTag(tag).map(blocks -> blocks.size() == 0).orElse(true)) wrong.add("ore " + name);
                    } else if (name.startsWith("adv:") && !name.equals(Facts.CRUCIBLE)) {
                        if (server.getAdvancements().get(Aetherworks.id("progress/" + name.substring(4))) == null) wrong.add("advancement " + name);
                    } else if (name.startsWith("ritual:")) {
                        if (!(server.getRecipeManager().byKey(Aetherworks.id(name.substring(7))).map(r -> (Object) r.value()).orElse(null) instanceof RitualRecipe)) wrong.add(name);
                    }
                }
            }
        }
        for (Perk perk : Perk.values()) if (Journal.giving(perk) == null) wrong.add("nothing gives " + perk);
        helper.assertTrue(wrong.isEmpty(), "wrong: " + wrong);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void noFreeRecipeMakesALockedItem(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var recipes = helper.getLevel().getRecipeManager().getRecipes();
        Set<Item> locked = new HashSet<>();
        int locks = 0;
        for (var recipe : recipes) {
            if (Journal.lockOf(recipe.id()) == null) continue;
            locks++;
            ItemStack result = recipe.value().getResultItem(access);
            if (!result.isEmpty()) locked.add(result.getItem());
        }
        helper.assertTrue(locks >= 25 && locks <= 40, locks + " locks");
        Set<String> wrong = new TreeSet<>();
        for (var recipe : recipes) {
            if (Journal.lockOf(recipe.id()) != null) continue;
            List<ItemStack> results = recipe.value() instanceof MachineRecipe job ? job.outputs() : List.of(recipe.value().getResultItem(access));
            // Making a piece everfull needs the piece.
            for (ItemStack result : results)
                if (locked.contains(result.getItem()) && recipe.value().getIngredients().stream().noneMatch(i -> i.test(new ItemStack(result.getItem())))) wrong.add(recipe.id().toString());
        }
        helper.assertTrue(wrong.isEmpty(), "these go around a lock: " + wrong);
        helper.succeed();
    }

    /** Everything that lies in chests or that creatures leave. */
    private static Set<Item> loot(GameTestHelper helper) {
        Set<String> names = new HashSet<>();
        var access = helper.getLevel().getServer().reloadableRegistries().get();
        access.registryOrThrow(Registries.LOOT_TABLE).entrySet().forEach(entry -> {
            String path = entry.getKey().location().getPath();
            if (!path.startsWith("chests/") && !path.startsWith("entities/")) return;
            names(LootTable.DIRECT_CODEC.encodeStart(access.createSerializationContext(JsonOps.INSTANCE), entry.getValue()).getOrThrow(), names);
        });
        Set<Item> loot = new HashSet<>();
        for (String name : names) Stream.ofNullable(ResourceLocation.tryParse(name)).flatMap(id -> BuiltInRegistries.ITEM.getOptional(id).stream()).forEach(loot::add);
        return loot;
    }

    private static void names(JsonElement in, Set<String> found) {
        if (in.isJsonArray()) in.getAsJsonArray().forEach(e -> names(e, found));
        else if (in.isJsonObject()) in.getAsJsonObject().entrySet().forEach(e -> {
            if (e.getKey().equals("name") && e.getValue().isJsonPrimitive()) found.add(e.getValue().getAsString());
            else names(e.getValue(), found);
        });
    }

    @GameTest(template = "arena")
    public static void lootProvesNothing(GameTestHelper helper) {
        Set<Item> loot = loot(helper);
        helper.assertTrue(loot.contains(CraftContent.BLUEPRINT.get()) && loot.contains(MaterialItems.item(AetherMaterial.STEEL, Form.INGOT)), "the loot was not read");
        var server = helper.getLevel().getServer();
        Set<String> wrong = new TreeSet<>();
        for (Entry entry : Journal.entries()) {
            for (ResourceLocation recipe : entry.unlocks())
                if (loot.contains(server.getRecipeManager().byKey(recipe).orElseThrow().value().getResultItem(server.registryAccess()).getItem())) wrong.add(recipe + " of " + entry.id());
            for (String proof : entry.proofs()) {
                var advancement = server.getAdvancements().get(Aetherworks.id("progress/" + proof)).value();
                // One group is enough, because all groups are needed. Within a group any one will do.
                boolean good = advancement.requirements().requirements().stream().anyMatch(group -> group.stream().noneMatch(name -> isLoot(advancement.criteria().get(name), loot)));
                if (!good) wrong.add("advancement " + proof + " of " + entry.id());
            }
        }
        helper.assertTrue(wrong.isEmpty(), "can be found in a chest: " + wrong);
        helper.succeed();
    }

    /** Whether holding something out of a chest is enough. A kill, a dimension or an action is not. */
    private static boolean isLoot(Criterion<?> criterion, Set<Item> loot) {
        if (criterion.trigger() != CriteriaTriggers.INVENTORY_CHANGED || !(criterion.triggerInstance() instanceof InventoryChangeTrigger.TriggerInstance held)) return false;
        return held.items().stream().allMatch(item -> item.items().map(set -> set.stream().anyMatch(holder -> loot.contains(holder.value()))).orElse(true));
    }

    /** Never a reward, from the rules of the old quest book. Without a namespace they belong to this mod. */
    private static final List<Pattern> FORBIDDEN = Stream.of("""
            minecraft:(diamond|emerald|netherite|ancient_debris|gold_block|iron_block|enchanted|golden_apple|golden_carrot|totem|elytra|beacon|nether_star|dragon|echo_shard|shulker|end_crystal|trident|mace|heavy_core).*
            minecraft:(ender_pearl|ender_eye|blaze_rod|blaze_powder|ghast_tear|wither_skeleton_skull|conduit|heart_of_the_sea|nautilus_shell|experience_bottle|spawner|written_book|writable_book|obsidian|crying_obsidian)
            .*spawn_egg creative_.* minecraft:.*(_smithing_template|_music_disc|music_disc_.*|command_block|_ore)
            hollow_core godspark unfinished_.* wellbone .*_trophy well_offering crucible_key rift_anchor everwell axiomite_crystal quintessence_mote .*_mote node_catalyst node_jar
            aether_core ascendant_.* ascendium_.* .*_upgrade .*_core .*_controller .*_block .*_ore archive_.* .*memory_crystal.* fluid_crystal_.* pocket_archive blueprint data_matrix
            (voidsteel|murksteel|dawnsteel|hushsteel|stillgold|empyrium|iridium|osmium|platinum|heavy_aetherium|superalloy|mirrorsteel|chimesilver|hallowbrass)_.* fuel_cell spent_aetherium_ingot
            (nullite|hollowite|vexalite|eclipsite|horalite|soarstone|mnemosite|nodeglass)_crystal .*_shard homeward_bell rift_compass quench_charge superconducting_coil flight_core aether_ring
            machine_frame press crusher alloy_kiln infuser centrifuge electrolyser purifier battery pump pumpjack refinery everwell aether_(burner|furnace|forge|reactor|lens|motor|staff)
            .*_(tap|vat|reactor|engine|separator|mixer|washer|chamber|plant|drum|rack|coil|vent|casing|altar|pedestal)
            """.split("\\s+")).map(rule -> Pattern.compile(rule.contains(":") ? rule : "aetherworks:" + rule)).toList();

    @GameTest(template = "arena")
    public static void rewardsAreSmall(GameTestHelper helper) {
        Set<String> wrong = new TreeSet<>();
        for (Entry entry : Journal.entries()) {
            ItemStack gift = entry.reward().item();
            int experience = entry.reward().experience();
            if (experience < 0 || experience > 100 || gift.getCount() > 16 || gift.isEmpty() && experience == 0) wrong.add(entry.id() + " gives " + gift + " and " + experience);
            if (gift.isEmpty()) continue;
            String name = BuiltInRegistries.ITEM.getKey(gift.getItem()).toString();
            if (FORBIDDEN.stream().anyMatch(rule -> rule.matcher(name).matches())) wrong.add(entry.id() + " gives " + name);
            Set<String> before = Journal.withParents(entry.id());
            for (Entry later : Journal.entries()) for (Goal goal : later.goals()) for (Goal.Fact fact : facts(goal))
                if (fact.fact().equals(Facts.item(name)) && !before.contains(later.id())) wrong.add(entry.id() + " gives " + name + ", which " + later.id() + " asks for");
        }
        helper.assertTrue(wrong.isEmpty(), "wrong rewards: " + wrong);
        helper.succeed();
    }

    /** Every text is written and uses all of its numbers. */
    @GameTest(template = "arena")
    public static void everythingInTheJournalIsWritten(GameTestHelper helper) {
        JsonObject lang = GuideTests.lang();
        Set<String> wrong = new TreeSet<>();
        for (Chapter chapter : Chapter.values()) GuideTests.checkText(lang, chapter.title(), wrong);
        for (Perk perk : Perk.values()) GuideTests.checkText(lang, perk.text(), wrong);
        for (Entry entry : Journal.entries()) {
            for (Component text : List.of(entry.title(), entry.text(), entry.notes())) GuideTests.checkText(lang, text, wrong);
            for (Goal goal : entry.goals()) {
                if (goal instanceof Goal.Some some) GuideTests.checkText(lang, some.text(), wrong);
                for (Goal.Fact fact : facts(goal)) GuideTests.checkText(lang, fact.text(), wrong);
            }
        }
        for (Essence essence : Essence.values()) for (AuraLevel level : AuraLevel.values()) GuideTests.checkText(lang, NodeAuras.describe(essence, level), wrong);
        helper.assertTrue(wrong.isEmpty(), "missing texts: " + wrong);
        helper.succeed();
    }

    // ---- 19: rules of one book ----

    @GameTest(template = "arena")
    public static void factsWaitForTheirEntry(GameTestHelper helper) {
        PlayerBook book = new PlayerBook(UUID.randomUUID());
        book.facts.add(item("machine_frame"));
        book.facts.add(item("bronze_ingot"));
        helper.assertTrue(book.complete().isEmpty(), "finished without the first entry");
        book.facts.addAll(List.of(item("minecraft:raw_copper"), item("raw_tin"), item("minecraft:raw_iron")));
        helper.assertValueEqual(book.complete().stream().map(Entry::id).toList(), List.of("ores", "bronze", "frame"), "finished at once");
        helper.assertTrue(book.complete().isEmpty(), "finished twice");
        book.facts.clear();
        book.complete();
        helper.assertTrue(book.done.contains("frame"), "a finished entry was lost");

        // Two of a list: the same one twice is still one.
        Goal.Some two = (Goal.Some) Journal.get("forge_plan").goals().getLast();
        String ember = Facts.essence("ember"), tide = Facts.essence("tide");
        helper.assertFalse(two.met(new HashSet<>(Arrays.asList(ember, ember))), "one essence counted twice");
        helper.assertTrue(two.met(Set.of(ember, tide)), "two essences are not enough");
        helper.assertValueEqual(two.count(Set.of(ember, tide, Facts.NODE)), 2, "essences counted");
        helper.succeed();
    }

    // ---- 20: noticing things ----

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void whatIsHeldForAMomentCounts(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Research.grant(player.server, player.getUUID(), "frame");
        helper.startSequence().thenIdle(2)
                .thenExecute(() -> player.getInventory().setItem(3, new ItemStack(get("aether_burner"))))
                // Placed at once.
                .thenExecuteAfter(2, () -> player.getInventory().setItem(3, ItemStack.EMPTY))
                // Never in a slot: made and used up in the next recipe.
                .thenExecute(() -> EventHooks.firePlayerCraftingEvent(player, new ItemStack(get("crusher")), player.inventoryMenu.getCraftSlots()))
                .thenExecuteAfter(1, () -> helper.assertTrue(book(player).done.contains("burner"), "not noticed: " + book(player).facts))
                // The same while a window is open.
                .thenExecute(() -> player.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inventory, p) -> new CraftingMenu(id, inventory), net.minecraft.network.chat.Component.empty())))
                .thenExecuteAfter(1, () -> player.getInventory().setItem(3, new ItemStack(get("alloy_kiln"))))
                .thenExecuteAfter(2, () -> player.getInventory().setItem(3, ItemStack.EMPTY))
                .thenExecute(() -> helper.assertTrue(book(player).done.contains("kiln"), "not noticed in a window"))
                .thenExecute(() -> leave(player))
                .thenSucceed();
    }

    /** A new body has no listener and no bonus of its own. */
    @GameTest(template = "arena", timeoutTicks = 100)
    public static void aNewBodyKeepsWatchAndBonuses(GameTestHelper helper) {
        ServerPlayer old = join(helper);
        Research.grant(old.server, old.getUUID(), "alloys");
        helper.assertTrue(old.getAttribute(Attributes.BLOCK_BREAK_SPEED).hasModifier(Perks.id(Perk.DEFT_HANDS)), "no bonus");
        ServerPlayer player = old.server.getPlayerList().respawn(old, true, Entity.RemovalReason.CHANGED_DIMENSION);
        helper.assertTrue(player.getAttribute(Attributes.BLOCK_BREAK_SPEED).hasModifier(Perks.id(Perk.DEFT_HANDS)), "the bonus was lost with the old body");
        helper.startSequence().thenIdle(2)
                .thenExecute(() -> player.inventoryMenu.getSlot(10).set(new ItemStack(get("battery"))))
                .thenExecute(player.inventoryMenu::broadcastChanges)
                .thenExecute(() -> helper.assertTrue(book(player).done.contains("battery"), "the new body is not watched"))
                .thenExecute(() -> {
                    Research.reset(player.server, player.getUUID());
                    helper.assertFalse(player.getAttribute(Attributes.BLOCK_BREAK_SPEED).hasModifier(Perks.id(Perk.DEFT_HANDS)), "the bonus outlasted the reset");
                    leave(player);
                }).thenSucceed();
    }

    // ---- 21: teams ----

    @GameTest(template = "arena", batch = "research_teams", timeoutTicks = 400)
    public static void teamsShareWhatTheyLearn(GameTestHelper helper) {
        ServerPlayer a = join(helper), b = join(helper);
        Scoreboard board = a.server.getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name()), other = board.addPlayerTeam(name());
        whenFailed(helper, () -> AetherConfig.SHARED_RESEARCH.set(true));
        PlayerBook one = book(a), two = book(b);
        String copper = item("minecraft:raw_copper"), tin = item("raw_tin"), iron = item("minecraft:raw_iron"), bronze = item("bronze_ingot"), frame = item("machine_frame"), burner = item("aether_burner"),
                crusher = item("crusher");
        Research.note(a, List.of(copper, tin));
        Research.note(b, List.of(iron));
        helper.assertFalse(two.facts.contains(copper), "strangers share");
        board.addPlayerToTeam(a.getScoreboardName(), team);
        board.addPlayerToTeam(b.getScoreboardName(), team);
        helper.startSequence().thenIdle(SETTLE).thenExecute(() -> {
            helper.assertTrue(one.done.contains("ores") && two.done.contains("ores"), "the books were not united");
            // Each gets the reward once.
            for (ServerPlayer player : List.of(a, b)) {
                helper.assertTrue(Research.claim(player, "ores"), "no reward");
                helper.assertFalse(Research.claim(player, "ores"), "a second reward");
            }
            leave(b);
            Research.note(a, List.of(bronze));
            helper.assertTrue(two.done.contains("bronze"), "a member who is offline learns nothing");
            board.removePlayerFromTeam(b.getScoreboardName());
            Research.note(a, List.of(frame));
            helper.assertFalse(two.facts.contains(frame), "still shares after leaving");
            helper.assertTrue(two.done.contains("bronze"), "lost something by leaving");
            helper.assertFalse(Research.claim(a, "ores"), "a reward again after the team changed");
            // Another team brings what its members know, and nothing is lost when it is deleted.
            board.addPlayerToTeam(b.getScoreboardName(), other);
            board.addPlayerToTeam(a.getScoreboardName(), other);
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertTrue(two.done.contains("frame"), "an offline member of the new team was not united");
            board.removePlayerTeam(other);
            board.removePlayerTeam(team);
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertTrue(one.done.contains("frame") && one.team.isEmpty(), "deleting the team took something away");
            PlayerTeam third = board.addPlayerTeam(name());
            board.addPlayerToTeam(b.getScoreboardName(), third);
            board.addPlayerToTeam(a.getScoreboardName(), third);
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertFalse(one.team.isEmpty(), "the new team was not noticed");
            AetherConfig.SHARED_RESEARCH.set(false);
            Research.note(a, List.of(burner));
            helper.assertFalse(two.facts.contains(burner), "shares although it is switched off");
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertTrue(one.team.isEmpty(), "the team is still noted");
            AetherConfig.SHARED_RESEARCH.set(true);
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertTrue(two.facts.contains(burner), "switching it on again did not unite the books");
            Research.note(a, List.of(crusher));
            helper.assertTrue(two.done.contains("burner"), "does not share again");
            board.removePlayerTeam(board.getPlayersTeam(a.getScoreboardName()));
            leave(a);
        }).thenSucceed();
    }

    /** What two members finish together is new, even if one is away and somebody without any past is the first to bring it together. */
    @GameTest(template = "arena", batch = "research_teams", timeoutTicks = 200)
    public static void aNewPlayerCostsNobodyAReward(GameTestHelper helper) {
        ServerPlayer a = join(helper), c = join(helper);
        String newcomer = name();
        Scoreboard board = a.server.getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name());
        Research.note(a, List.of(item("minecraft:raw_copper"), item("raw_tin")));
        Research.note(c, List.of(item("minecraft:raw_iron")));
        board.addPlayerToTeam(a.getScoreboardName(), team);
        helper.startSequence().thenIdle(SETTLE).thenExecute(() -> {
            leave(c);
            board.addPlayerToTeam(c.getScoreboardName(), team);
            board.addPlayerToTeam(newcomer, team);
        }).thenIdle(SETTLE).thenExecute(() -> {
            helper.assertFalse(book(a).done.contains("ores"), "united before anybody came");
            ServerPlayer d = join(helper, UUID.randomUUID(), newcomer, p -> {});
            ServerPlayer back = join(helper, c.getUUID(), c.getScoreboardName(), p -> {});
            for (ServerPlayer player : List.of(a, back, d)) {
                helper.assertTrue(book(player).done.contains("ores"), "the books were not united");
                helper.assertTrue(book(player).old.isEmpty(), "something new counts as old: " + book(player).old);
                helper.assertTrue(Research.claim(player, "ores"), "no reward");
            }
            board.removePlayerTeam(team);
            leave(a, back, d);
        }).thenSucceed();
    }

    /** Members know the same, so one of them cannot be emptied alone. Otherwise the others would give everything back, with all rewards. */
    @GameTest(template = "arena", batch = "research_teams", timeoutTicks = 200)
    public static void aResetTakesTheWholeTeam(GameTestHelper helper) {
        ServerPlayer a = join(helper), b = join(helper);
        Scoreboard board = a.server.getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name());
        board.addPlayerToTeam(a.getScoreboardName(), team);
        board.addPlayerToTeam(b.getScoreboardName(), team);
        List<String> ores = List.of(item("minecraft:raw_copper"), item("raw_tin"), item("minecraft:raw_iron"));
        helper.startSequence().thenIdle(SETTLE).thenExecute(() -> {
            Research.note(a, ores);
            for (ServerPlayer player : List.of(a, b)) helper.assertTrue(Research.claim(player, "ores"), "no reward");
            Research.reset(a.server, a.getUUID());
            leave(a);
            ServerPlayer again = join(helper, a.getUUID(), a.getScoreboardName(), p -> {});
            for (ServerPlayer player : List.of(again, b)) {
                helper.assertTrue(book(player).done.isEmpty() && book(player).facts.isEmpty(), "still there after the reset: " + book(player).done + book(player).facts);
                expectNoRewards(helper, player);
            }
            // Outside the team it is the player's own matter.
            Research.note(again, ores);
            board.removePlayerFromTeam(b.getScoreboardName());
            Research.reset(b.server, b.getUUID());
            helper.assertTrue(book(b).done.isEmpty() && book(again).done.contains("ores"), "a reset after leaving the team took the wrong books");
            board.removePlayerTeam(team);
            leave(again, b);
        }).thenSucceed();
    }

    /** Somebody else has taken the old name of a player who has not been back since. */
    @GameTest(template = "arena", batch = "research_teams", timeoutTicks = 100)
    public static void anOldNameLeadsToNoStranger(GameTestHelper helper) {
        String name = name();
        ServerPlayer first = join(helper, UUID.randomUUID(), name, player -> {});
        PlayerBook old = book(first);
        leave(first);
        ServerPlayer second = join(helper, UUID.randomUUID(), name, player -> {});
        helper.assertValueEqual(old.name, "", "name in the old book");
        Scoreboard board = second.server.getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name());
        ServerPlayer friend = join(helper);
        board.addPlayerToTeam(name, team);
        board.addPlayerToTeam(friend.getScoreboardName(), team);
        Research.note(friend, List.of(item("raw_tin")));
        helper.assertTrue(book(second).facts.contains(item("raw_tin")), "the member with the name learned nothing");
        helper.assertFalse(old.facts.contains(item("raw_tin")), "a stranger learned something");
        board.removePlayerTeam(team);
        leave(second, friend);
        helper.succeed();
    }

    // ---- 22: saving ----

    @GameTest(template = "arena")
    public static void booksAreSaved(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ResearchData data = new ResearchData();
        PlayerBook book = data.getOrCreate(UUID.randomUUID());
        book.name = "Someone";
        book.team = "red";
        book.credited = true;
        book.facts.addAll(List.of(item("raw_tin"), "scan:something/new"));
        book.done.addAll(List.of("ores", "of_a_later_version"));
        book.claimed.add("ores");
        book.old.add("of_a_later_version");
        CompoundTag tag = data.save(new CompoundTag(), registries);
        ListTag players = tag.getList("Players", CompoundTag.TAG_COMPOUND);
        // No id, and one that is no player at all.
        players.add(new CompoundTag());
        CompoundTag broken = new CompoundTag();
        broken.putString("Id", "nobody");
        players.add(broken);
        tag.putInt("Version", 99);

        ResearchData loaded = ResearchData.load(tag, Map.of("ores", "dig_in"));
        helper.assertValueEqual(loaded.all().size(), 1, "books loaded");
        PlayerBook found = loaded.get(book.id);
        helper.assertTrue(found.name.equals("Someone") && found.team.equals("red") && found.credited, "lost the name, the team or the mark");
        helper.assertValueEqual(found.facts, book.facts, "facts");
        helper.assertValueEqual(found.done, Set.of("dig_in", "of_a_later_version"), "finished entries");
        helper.assertValueEqual(found.claimed, Set.of("dig_in"), "claimed entries");
        helper.assertValueEqual(found.old, Set.of("of_a_later_version"), "credited entries");

        // A book whose lists are of the wrong kind is empty rather than an error.
        CompoundTag odd = new CompoundTag();
        odd.putUUID("Id", UUID.randomUUID());
        odd.put("Facts", StringTag.valueOf("no list"));
        ListTag list = new ListTag();
        list.add(odd);
        CompoundTag second = new CompoundTag();
        second.put("Players", list);
        helper.assertTrue(ResearchData.load(second, registries).all().iterator().next().facts.isEmpty(), "read something from nothing");
        helper.succeed();
    }

    // ---- 23: old worlds ----

    private static void award(ServerPlayer player, String... names) {
        for (String name : names) {
            var advancement = player.server.getAdvancements().get(Aetherworks.id("progress/" + name));
            for (String criterion : advancement.value().criteria().keySet()) player.getAdvancements().award(advancement, criterion);
        }
    }

    private static void expectNoRewards(GameTestHelper helper, ServerPlayer player) {
        for (Entry entry : Journal.entries()) helper.assertFalse(Research.claim(player, entry.id()), "a reward for " + entry.id());
    }

    @GameTest(template = "arena", batch = "research_old", timeoutTicks = 100)
    public static void anAdvancementCreditsWhatCameBefore(GameTestHelper helper) {
        ServerPlayer player = join(helper, UUID.randomUUID(), name(), p -> award(p, "delegation"));
        Set<String> done = book(player).done;
        for (String entry : List.of("delegation", "archive", "desk", "logic", "steel", "lens", "ores")) helper.assertTrue(done.contains(entry), entry + " was not credited");
        for (String entry : List.of("hollow_engineer", "rift_theory", "other_side", "murkite", "treasures", "motes")) helper.assertFalse(done.contains(entry), entry + " was credited");
        expectNoRewards(helper, player);
        leave(player);
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "research_old", timeoutTicks = 100)
    public static void statisticsAndTheEnderChestCredit(GameTestHelper helper) {
        ServerPlayer maker = join(helper, UUID.randomUUID(), name(), p -> p.getStats().setValue(p, Stats.ITEM_CRAFTED.get(get("node_tap")), 1));
        helper.assertTrue(book(maker).done.containsAll(Journal.withParents("core")), "crafting a Node Tap did not credit its entry");
        expectNoRewards(helper, maker);

        ServerPlayer keeper = join(helper, UUID.randomUUID(), name(), p -> p.getEnderChestInventory().setItem(5, new ItemStack(get("archive_heart"))));
        helper.assertTrue(book(keeper).done.containsAll(Journal.withParents("logic")), "the ender chest was not read");

        // Finished by facts alone, without any proof.
        ServerPlayer finder = join(helper, UUID.randomUUID(), name(), p -> {
            for (Item item : List.of(Items.RAW_COPPER, Items.RAW_IRON, get("raw_tin"), get("node_tap"))) p.getStats().setValue(p, Stats.ITEM_PICKED_UP.get(item), 1);
            p.getStats().setValue(p, Stats.BLOCK_MINED.get(Block.byItem(get("tin_ore"))), 1);
            p.getStats().setValue(p, Stats.ENTITY_KILLED.get(BuiltInRegistries.ENTITY_TYPE.get(Aetherworks.id("shardling"))), 1);
        });
        helper.assertValueEqual(book(finder).done, Set.of("ores"), "entries finished by what was picked up");
        helper.assertTrue(book(finder).facts.containsAll(List.of(Facts.ore("tin"), Facts.entity("shardling"))), "mined ores and killed creatures do not count");
        expectNoRewards(helper, finder);

        // A blueprint can lie in a chest.
        ServerPlayer looter = join(helper, UUID.randomUUID(), name(), p -> p.getInventory().setItem(0, new ItemStack(CraftContent.BLUEPRINT.get())));
        helper.assertTrue(book(looter).done.isEmpty(), "a blueprint credited " + book(looter).done);

        // Only once: what is done later gives its reward.
        leave(looter);
        ServerPlayer again = join(helper, looter.getUUID(), looter.getScoreboardName(), p -> p.getStats().setValue(p, Stats.ITEM_CRAFTED.get(get("node_tap")), 1));
        helper.assertTrue(book(again).done.isEmpty(), "old progress was read twice");
        leave(maker, keeper, finder, again);
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "research_old", timeoutTicks = 100)
    public static void aTeammateGetsNoRewardForOldProgress(GameTestHelper helper) {
        String veteran = name(), novice = name();
        Scoreboard board = helper.getLevel().getServer().getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name());
        board.addPlayerToTeam(veteran, team);
        board.addPlayerToTeam(novice, team);
        ServerPlayer young = join(helper, UUID.randomUUID(), novice, p -> {});
        Research.note(young, List.of(item("minecraft:raw_copper"), item("raw_tin"), item("minecraft:raw_iron")));
        ServerPlayer old = join(helper, UUID.randomUUID(), veteran, p -> award(p, "hollow_engineer"));
        helper.assertTrue(book(old).done.contains("hollow_engineer") && book(young).done.containsAll(book(old).done), "the books were not united");
        helper.assertTrue(Research.claim(young, "ores"), "lost the reward for something finished before");
        expectNoRewards(helper, young);
        expectNoRewards(helper, old);
        board.removePlayerTeam(team);
        leave(young, old);
        helper.succeed();
    }

    /** Old things that finish nothing alone, but do together with what a member knows. */
    @GameTest(template = "arena", batch = "research_old", timeoutTicks = 100)
    public static void oldThingsGiveNoRewardTogetherEither(GameTestHelper helper) {
        String veteran = name();
        ServerPlayer young = join(helper);
        Scoreboard board = young.server.getScoreboard();
        PlayerTeam team = board.addPlayerTeam(name());
        board.addPlayerToTeam(young.getScoreboardName(), team);
        board.addPlayerToTeam(veteran, team);
        Research.note(young, List.of(item("minecraft:raw_copper"), item("raw_tin")));
        ServerPlayer old = join(helper, UUID.randomUUID(), veteran, p -> p.getStats().setValue(p, Stats.ITEM_PICKED_UP.get(Items.RAW_IRON), 1));
        for (ServerPlayer player : List.of(young, old)) {
            helper.assertTrue(book(player).done.contains("ores"), "the books were not united");
            expectNoRewards(helper, player);
        }
        board.removePlayerTeam(team);
        leave(young, old);
        helper.succeed();
    }

    /** An operator may grant something to a player who has not been here since the journal came. */
    @GameTest(template = "arena", batch = "research_old", timeoutTicks = 100)
    public static void whatWasGrantedBeforeTheFirstLoginHasItsReward(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        UUID fresh = UUID.randomUUID(), veteran = UUID.randomUUID(), maker = UUID.randomUUID();
        Research.grant(server, fresh, "bronze");
        ServerPlayer one = join(helper, fresh, name(), p -> {});
        helper.assertValueEqual(book(one).done, Set.of("ores", "bronze"), "finished entries");
        for (String entry : List.of("ores", "bronze")) helper.assertTrue(Research.claim(one, entry), "no reward for the granted entry " + entry);

        // What the player had really done stays without a reward.
        Research.grant(server, veteran, "bronze");
        ServerPlayer two = join(helper, veteran, name(), p -> {
            for (Item item : List.of(Items.RAW_COPPER, Items.RAW_IRON, get("raw_tin"))) p.getStats().setValue(p, Stats.ITEM_PICKED_UP.get(item), 1);
        });
        helper.assertTrue(!Research.claim(two, "ores") && Research.claim(two, "bronze"), "the wrong reward");

        // So does what an old thing finishes on top of a grant.
        Research.grant(server, maker, "ores");
        ServerPlayer three = join(helper, maker, name(), p -> p.getStats().setValue(p, Stats.ITEM_PICKED_UP.get(get("bronze_ingot")), 1));
        helper.assertTrue(book(three).done.contains("bronze"), "a grant and an old thing do not add up");
        helper.assertTrue(Research.claim(three, "ores") && !Research.claim(three, "bronze"), "the wrong reward on top of a grant");
        leave(one, two, three);
        helper.succeed();
    }

    private ResearchTests() {}
}
