package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * An altar reaches nodes 16 blocks away and a boss further still, which is beyond the edge of a test arena. Each test
 * that runs a ritual therefore has a batch of its own, and first clears what earlier tests left nearby.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class RitualTests {
    private static final BlockPos ALTAR = new BlockPos(4, 2, 4), ALTAR_LARGE = new BlockPos(8, 2, 8);
    private static final int[][] RING = {{-2, -2}, {0, -2}, {2, -2}, {2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}};
    /** Time for a new node to load before the ritual begins, and for the ritual with a little to spare. */
    private static final int SETTLE = 5, RITUAL = AltarBlockEntity.DURATION + 10;

    /** An altar and node ready for one ritual. */
    private record Scene(GameTestHelper helper, BlockPos altarPos, RitualRecipe recipe) {
        AltarBlockEntity altar() {
            return helper.getBlockEntity(altarPos);
        }

        PedestalBlockEntity pedestal(int i) {
            return helper.getBlockEntity(pedestalPos(i));
        }

        BlockPos pedestalPos(int i) {
            return altarPos.offset(RING[i][0], 0, RING[i][1]);
        }

        BlockPos nodePos() {
            return altarPos.offset(0, 3, -3);
        }

        NodeBlockEntity node() {
            return helper.getBlockEntity(nodePos());
        }

        /** Puts the right item on the altar and on each pedestal. */
        void fill() {
            altar().setItem(sample(recipe.center()));
            for (int i = 0; i < recipe.pedestals().size(); i++) pedestal(i).setItem(sample(recipe.pedestals().get(i)));
        }

        int offeringsLeft() {
            int count = 0;
            for (int i = 0; i < recipe.pedestals().size(); i++) if (!pedestal(i).item().isEmpty()) count++;
            return count;
        }

        void assertUntouched(String when) {
            helper.assertFalse(altar().isActive(), "the ritual started " + when);
            helper.assertTrue(!altar().item().isEmpty() && offeringsLeft() == recipe.pedestals().size(), "items were used up " + when);
        }

        void start() {
            String message = altar().start().getString();
            helper.assertTrue(altar().isActive(), "the ritual did not start: " + message);
        }

        void clean() {
            clearNodes(helper, altarPos);
        }
    }

    private static ItemStack sample(Ingredient ingredient) {
        return ingredient.getItems()[0].copyWithCount(1);
    }

    private static void clearNodes(GameTestHelper helper, BlockPos around) {
        ServerLevel level = helper.getLevel();
        for (NodeBlockEntity node : NodeIndex.within(level, helper.absolutePos(around), 48))
            level.setBlockAndUpdate(node.getBlockPos(), Blocks.AIR.defaultBlockState());
    }

    private static Scene scene(GameTestHelper helper, BlockPos altar, String ritual, NodeType type, int capacity, int aether) {
        RitualRecipe recipe = helper.getLevel().getRecipeManager().byKey(Aetherworks.id(ritual))
                .map(h -> (RitualRecipe) h.value()).orElseThrow(() -> new IllegalStateException("no ritual called " + ritual));
        Scene scene = new Scene(helper, altar, recipe);
        scene.clean();
        Corruption.set(helper.getLevel(), helper.absolutePos(altar), 0);
        helper.setBlock(altar, RitualContent.ALTAR.get());
        for (int i = 0; i < recipe.pedestals().size(); i++) helper.setBlock(scene.pedestalPos(i), RitualContent.PEDESTAL.get());
        scene.fill();
        helper.setBlock(scene.nodePos(), BuiltInRegistries.BLOCK.get(Aetherworks.id("aether_node")));
        scene.node().setContents(new NodeContents(type, List.of(20, 20, 20, 20, 20, 20), capacity, aether, false));
        return scene;
    }

    private static Scene crafting(GameTestHelper helper) {
        return scene(helper, ALTAR, "core_condensing", NodeType.STABLE, 1000, 1000);
    }

    private static void assertCrafted(Scene scene) {
        scene.helper.assertTrue(ItemStack.matches(scene.altar().item(), scene.recipe.result()), "the altar holds " + scene.altar().item());
        scene.helper.assertValueEqual(scene.offeringsLeft(), 0, "offerings left");
        // Nodes regain a little while the ritual runs.
        int spent = 1000 - scene.node().aether();
        scene.helper.assertTrue(spent <= scene.recipe.aether() && spent >= scene.recipe.aether() - 25,
                "drew " + spent + " aether instead of " + scene.recipe.aether());
    }

    /** Up to 1.2.0 a ritual failed if a pedestal had something that suits two ingredients and the wrong one took it. */
    @GameTest(template = "arena")
    public static void theOrderOfThePedestalsDoesNotMatter(GameTestHelper helper) {
        RitualRecipe recipe = new RitualRecipe(Ingredient.of(Items.STICK), List.of(Ingredient.of(Items.GOLD_INGOT, Items.IRON_INGOT), Ingredient.of(Items.GOLD_INGOT)), 0, RitualRecipe.Effect.CRAFT, new ItemStack(Items.DIAMOND));
        ItemStack stick = new ItemStack(Items.STICK), gold = new ItemStack(Items.GOLD_INGOT), iron = new ItemStack(Items.IRON_INGOT);
        helper.assertTrue(recipe.matches(stick, List.of(gold, iron)) && recipe.matches(stick, List.of(iron, gold)) && recipe.matches(stick, List.of(gold, gold)), "a ritual with everything it needs fails");
        helper.assertFalse(recipe.matches(stick, List.of(iron, iron)) || recipe.matches(stick, List.of(gold)) || recipe.matches(stick, List.of(gold, iron, gold)) || recipe.matches(gold, List.of(gold, iron)), "a ritual without the right things works");
        helper.succeed();
    }

    // ---- Effects ----

    @GameTest(template = "arena", batch = "ritual_craft", timeoutTicks = 200)
    public static void craftingRitualMakesItsResult(GameTestHelper helper) {
        Scene scene = crafting(helper);
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                // Offerings go one at a time, so part way through some are gone and some are not.
                .thenExecuteAfter(50, () -> helper.assertTrue(scene.offeringsLeft() > 0 && scene.offeringsLeft() < scene.recipe.pedestals().size(),
                        "half way through, " + scene.offeringsLeft() + " offerings are left"))
                .thenExecuteAfter(RITUAL - 50, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual did not end");
                    assertCrafted(scene);
                    scene.clean();
                }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "ritual_stabilise", timeoutTicks = 200)
    public static void stabilisingRitualSettlesNode(GameTestHelper helper) {
        Scene scene = scene(helper, ALTAR, "node_stabilising", NodeType.FADING, 800, 800);
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                .thenExecuteAfter(RITUAL, () -> {
                    helper.assertValueEqual(scene.node().type(), NodeType.STABLE, "node type");
                    helper.assertTrue(scene.altar().item().isEmpty() && scene.offeringsLeft() == 0, "the offerings were not used up");
                    scene.fill();
                    scene.altar().start();
                    scene.assertUntouched("with nothing left to stabilise");
                    scene.clean();
                }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "ritual_cleanse", timeoutTicks = 200)
    public static void cleansingRitualRemovesCorruption(GameTestHelper helper) {
        Scene scene = scene(helper, ALTAR, "land_cleansing", NodeType.STABLE, 1000, 1000);
        BlockPos at = helper.absolutePos(ALTAR);
        Corruption.set(helper.getLevel(), at, 300);
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                .thenExecuteAfter(RITUAL, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual did not end");
                    helper.assertTrue(Corruption.get(helper.getLevel(), at) < 20, "corruption is still " + Corruption.get(helper.getLevel(), at));
                    helper.assertTrue(scene.altar().item().isEmpty(), "the altar's item was not used up");
                    scene.clean();
                }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "ritual_summon", timeoutTicks = 200)
    public static void summoningRitualCallsOneBoss(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(Aetherworks.id("hollow_engineer")).orElse(null);
        helper.assertTrue(type != null, "the Hollow Engineer does not exist");
        AABB area = new AABB(helper.absolutePos(ALTAR_LARGE)).inflate(100);
        level.getEntities(type, area, e -> true).forEach(Entity::discard);
        Scene scene = scene(helper, ALTAR_LARGE, "hollow_summoning", NodeType.STABLE, 1600, 1600);
        helper.startSequence().thenExecuteAfter(SETTLE, () -> {
                    Difficulty before = level.getDifficulty();
                    level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
                    scene.altar().start();
                    // Put it back at once: the setting is shared by every test.
                    level.getServer().setDifficulty(before, true);
                    scene.assertUntouched("in Peaceful");
                    scene.start();
                })
                .thenExecuteAfter(RITUAL, () -> {
                    List<? extends Entity> bosses = level.getEntities(type, area, Entity::isAlive);
                    helper.assertValueEqual(bosses.size(), 1, "bosses summoned");
                    helper.assertTrue(scene.altar().item().isEmpty() && scene.offeringsLeft() == 0, "the offerings were not used up");
                    scene.fill();
                    scene.node().setContents(scene.node().contents().withAether(1600));
                    scene.altar().start();
                    boolean second = scene.altar().isActive();
                    bosses.forEach(Entity::discard);
                    helper.assertFalse(second, "a second boss can be called next to the first");
                    scene.clean();
                }).thenSucceed();
    }

    // ---- Refusals and failures ----

    @GameTest(template = "arena", batch = "ritual_wrong_items")
    public static void wrongOfferingsDoNothing(GameTestHelper helper) {
        Scene scene = crafting(helper);
        scene.pedestal(0).setItem(new ItemStack(Items.DIRT));
        helper.runAfterDelay(SETTLE, () -> {
            scene.altar().start();
            scene.assertUntouched("with a wrong offering");
            scene.fill();
            ItemStack kept = scene.pedestal(0).item();
            scene.pedestal(0).setItem(ItemStack.EMPTY);
            scene.altar().start();
            helper.assertFalse(scene.altar().isActive(), "the ritual started with an offering missing");
            scene.pedestal(0).setItem(kept);
            scene.altar().setItem(ItemStack.EMPTY);
            scene.altar().start();
            helper.assertFalse(scene.altar().isActive(), "the ritual started with an empty altar");
            helper.assertValueEqual(scene.node().aether(), 1000, "aether after refused rituals");
            scene.clean();
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "ritual_no_aether")
    public static void ritualNeedsAether(GameTestHelper helper) {
        Scene scene = scene(helper, ALTAR, "core_condensing", NodeType.STABLE, 1000, 100);
        helper.runAfterDelay(SETTLE, () -> {
            scene.altar().start();
            scene.assertUntouched("with too little aether");
            scene.clean();
            scene.altar().start();
            scene.assertUntouched("without a node");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "ritual_runs_dry", timeoutTicks = 200)
    public static void ritualFailsSafelyWhenNodeRunsDry(GameTestHelper helper) {
        Scene scene = crafting(helper);
        int total = scene.recipe.pedestals().size();
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                .thenExecuteAfter(50, () -> {
                    helper.assertTrue(scene.altar().isActive(), "the ritual stopped early");
                    scene.clean();
                })
                .thenExecuteAfter(5, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual goes on without aether");
                    helper.assertTrue(scene.recipe.center().test(scene.altar().item()), "the altar's item was lost");
                    helper.assertTrue(scene.offeringsLeft() > 0 && scene.offeringsLeft() < total, scene.offeringsLeft() + " of " + total + " offerings are left");
                    int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(ALTAR)).inflate(3)).stream().mapToInt(e -> e.getItem().getCount()).sum();
                    helper.assertValueEqual(dropped, total - scene.offeringsLeft(), "offerings given back");
                    helper.assertTrue(Corruption.get(helper.getLevel(), helper.absolutePos(ALTAR)) > 0, "a failed ritual should release corruption");
                }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "ritual_interrupted", timeoutTicks = 200)
    public static void removingAnOfferingStopsTheRitual(GameTestHelper helper) {
        Scene scene = crafting(helper);
        int total = scene.recipe.pedestals().size();
        helper.startSequence().thenExecuteAfter(SETTLE, () -> {
                    scene.start();
                    scene.pedestal(3).setItem(ItemStack.EMPTY);
                })
                .thenExecuteAfter(3, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual goes on without an offering");
                    helper.assertValueEqual(scene.offeringsLeft(), total - 1, "offerings left");
                    scene.fill();
                    scene.start();
                    // Breaking the altar must give its item back.
                    helper.setBlock(ALTAR, Blocks.AIR);
                    helper.assertItemEntityPresent(sample(scene.recipe.center()).getItem(), ALTAR, 2);
                    helper.assertValueEqual(scene.offeringsLeft(), total, "offerings left after breaking the altar");
                    scene.clean();
                }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "ritual_reload", timeoutTicks = 200)
    public static void ritualSurvivesReload(GameTestHelper helper) {
        Scene scene = crafting(helper);
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(ALTAR);
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                .thenExecuteAfter(50, () -> {
                    CompoundTag saved = scene.altar().saveWithFullMetadata(level.registryAccess());
                    level.removeBlockEntity(at);
                    BlockEntity loaded = BlockEntity.loadStatic(at, level.getBlockState(at), saved, level.registryAccess());
                    helper.assertTrue(loaded instanceof AltarBlockEntity altar && altar.isActive(), "the ritual was not saved");
                    level.setBlockEntity(loaded);
                })
                .thenExecuteAfter(RITUAL - 50, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual started again from the beginning");
                    assertCrafted(scene);
                    scene.clean();
                }).thenSucceed();
    }

    // ---- Pedestals ----

    @GameTest(template = "arena")
    public static void pedestalHoldsOneItem(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, RitualContent.PEDESTAL.get());
        PedestalBlockEntity pedestal = helper.getBlockEntity(pos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 3));
        helper.useBlock(pos, player);
        helper.assertTrue(pedestal.item().is(Items.DIAMOND) && pedestal.item().getCount() == 1, "the pedestal holds " + pedestal.item());
        helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "diamonds in hand");
        helper.assertValueEqual(helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos)), 15, "comparator signal");
        helper.useBlock(pos, player);
        helper.assertTrue(pedestal.item().isEmpty() && player.getInventory().countItem(Items.DIAMOND) == 3, "the item was not given back");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.WRENCH.get()));
        helper.useBlock(pos, player);
        helper.assertTrue(pedestal.item().isEmpty(), "the wrench was put on the pedestal");

        var handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), Direction.UP);
        helper.assertTrue(handler != null, "pipes cannot reach the pedestal");
        helper.assertValueEqual(handler.insertItem(0, new ItemStack(Items.EMERALD, 5), false).getCount(), 4, "emeralds refused");
        helper.destroyBlock(pos);
        helper.assertItemEntityPresent(Items.EMERALD, pos, 2);
        helper.succeed();
    }

    /** An altar without an owner for the effect says so. No feature may take the effect of another. */
    @GameTest(template = "arena")
    public static void everyRitualEffectHasOneOwner(GameTestHelper helper) {
        for (RitualRecipe.Effect kind : RitualRecipe.Effect.values()) {
            RitualEffects.RitualEffect effect = RitualEffects.of(kind);
            helper.assertTrue(effect != null, "nothing carries out " + kind);
            boolean refused = false;
            try {
                RitualEffects.register(kind, effect);
            } catch (IllegalStateException e) {
                refused = true;
            }
            helper.assertTrue(refused && RitualEffects.of(kind) == effect, kind + " can be taken over");
        }
        helper.succeed();
    }

    /** Someone builds over the altar while it calls the boss: the ritual stops at once and gives everything back. */
    @GameTest(template = "arena_large", batch = "ritual_summon_blocked", timeoutTicks = 200)
    public static void blockedSummoningGivesItemsBack(GameTestHelper helper) {
        AABB area = new AABB(helper.absolutePos(ALTAR_LARGE)).inflate(100);
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(Aetherworks.id("hollow_engineer"));
        helper.getLevel().getEntities(type, area, e -> true).forEach(Entity::discard);
        Scene scene = scene(helper, ALTAR_LARGE, "hollow_summoning", NodeType.STABLE, 1600, 1600);
        helper.startSequence().thenExecuteAfter(SETTLE, scene::start)
                .thenExecuteAfter(40, () -> helper.setBlock(ALTAR_LARGE.above(2), Blocks.STONE))
                .thenExecuteAfter(15, () -> {
                    helper.assertFalse(scene.altar().isActive(), "the ritual goes on without room for the boss");
                    int items = scene.offeringsLeft() + (scene.altar().item().isEmpty() ? 0 : 1);
                    items += helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).stream().mapToInt(e -> e.getItem().getCount()).sum();
                    helper.assertValueEqual(items, scene.recipe.pedestals().size() + 1, "items after the ritual stopped");
                    helper.assertTrue(helper.getLevel().getEntities(type, area, Entity::isAlive).isEmpty(), "a boss came all the same");
                    scene.clean();
                }).thenSucceed();
    }

    private RitualTests() {}
}
