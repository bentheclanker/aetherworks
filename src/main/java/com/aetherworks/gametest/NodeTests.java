package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeGenerator;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Nodes from tests running alongside can be close enough to form ley links, so tests allow for a changing number of them. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class NodeTests {
    private static final BlockPos CENTRE = new BlockPos(4, 3, 4);
    private static final List<Integer> MIX = List.of(1, 2, 3, 4, 5, 6);

    /** Every roll comes up 0, the worst luck a node can have. */
    private static RandomSource unlucky() {
        return new LegacyRandomSource(0) {
            @Override public int next(int bits) { return 0; }
        };
    }

    private static NodeBlockEntity place(GameTestHelper helper, BlockPos pos, NodeType type, int capacity, int aether) {
        helper.setBlock(pos, NodeFeatureContent.NODE.get());
        NodeBlockEntity node = helper.getBlockEntity(pos);
        node.setContents(new NodeContents(type, MIX, capacity, aether, false));
        return node;
    }

    /** Removes the node first, so it cannot affect tests that run later. */
    private static void finish(GameTestHelper helper, BlockPos... nodes) {
        for (BlockPos pos : nodes) helper.setBlock(pos, Blocks.AIR);
        helper.succeed();
    }

    /** Runs within one tick, so other tests never see the changed setting. */
    private static void with(ModConfigSpec.BooleanValue setting, boolean value, Runnable body) {
        boolean before = setting.get();
        setting.set(value);
        try {
            body.run();
        } finally {
            setting.set(before);
        }
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 200)
    public static void nodeRegainsAetherUpToCapacity(GameTestHelper helper) {
        BlockPos small = new BlockPos(2, 3, 2);
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 1600, 500);
        NodeBlockEntity nearlyFull = place(helper, small, NodeType.BRIGHT, 1600, 1598);
        helper.assertTrue(node.drain(200) == 200 && node.aether() == 300, "drain did not remove 200");
        helper.runAfterDelay(100, () -> {
            helper.assertTrue(node.aether() >= 308 && node.aether() <= 330, "node holds " + node.aether());
            helper.assertTrue(nearlyFull.aether() == 1600, "nearly full node holds " + nearlyFull.aether());
            finish(helper, CENTRE, small);
        });
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void drainStopsWhenEmpty(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 400, 30);
        with(AetherConfig.NODE_DEGRADES, false, () -> {
            helper.assertTrue(node.drain(-5) == 0 && node.drain(0) == 0, "drained nothing but got something");
            helper.assertTrue(node.drain(100) == 30 && node.aether() == 0, "should give exactly what it held");
            helper.assertTrue(node.drain(1) == 0, "an empty node gave aether");
        });
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void onlyDrawingBelowTenPercentIsRisky(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 800, 800);
        helper.assertTrue(node.safeLevel() == 80, "safe level is " + node.safeLevel());
        node.drain(720, unlucky());
        helper.assertTrue(node.capacity() == 800 && node.type() == NodeType.STABLE && !node.contents().degraded(), "harmed at the safe level");
        node.drain(1, unlucky());
        helper.assertTrue(node.contents().degraded(), "bad luck below the safe level did no harm");
        helper.assertTrue(node.type() != NodeType.STABLE || node.capacity() < 800, "degraded without losing anything");
        helper.assertTrue(NodeBlockEntity.degradationChance(80) > NodeBlockEntity.degradationChance(1), "drawing more should be riskier");
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void degradationCanBeSwitchedOff(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 800, 100);
        NodeContents before = node.contents();
        with(AetherConfig.NODE_DEGRADES, false, () -> node.drain(100, unlucky()));
        helper.assertTrue(node.contents().equals(before.withAether(0)), "node changed: " + node.contents());
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void stabilisingCalmsOnlyTroubledNodes(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 800, 700);
        for (NodeType type : NodeType.values()) {
            NodeContents before = new NodeContents(type, MIX, 800, 700, true);
            node.setContents(before);
            helper.assertTrue(node.stabilise() == type.troubled, type + " gave the wrong answer");
            helper.assertTrue(node.contents().equals(type.troubled ? before.withType(NodeType.STABLE) : before), type + " became " + node.contents());
        }
        helper.assertFalse(node.stabilise(), "a stable node was stabilised");
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes", setupTicks = 20)
    public static void nodeGivesOnlyItsStrongestEssence(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 1000, 1000);
        for (com.aetherworks.node.Essence e : com.aetherworks.node.Essence.values()) {
            List<Integer> mix = new java.util.ArrayList<>(java.util.Collections.nCopies(com.aetherworks.node.Essence.values().length, 40));
            mix.set(e.ordinal(), 41);
            node.setContents(new NodeContents(NodeType.STABLE, mix, 1000, 1000, false));
            helper.assertValueEqual(node.strongestEssence(), e, "the shard of " + mix);
        }
        helper.assertValueEqual(new NodeContents(NodeType.STABLE, List.of(0, 7, 0, 7, 0, 3), 10, 0, false).strongestEssence(), com.aetherworks.node.Essence.values()[1], "a draw");
        helper.assertValueEqual(new NodeContents(NodeType.STABLE, List.of(0, 0, 0, 0, 0, 0), 10, 0, false).strongestEssence(), com.aetherworks.node.Essence.TERRA, "an empty mix");
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "nodes", setupTicks = 20)
    public static void jarCarriesANodeWithItsData(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.VOLATILE, 1000, 640);
        node.setContents(new NodeContents(NodeType.VOLATILE, MIX, 1000, 640, true));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeFeatureContent.JAR.get()));
        helper.useBlock(CENTRE, player);
        helper.assertBlockPresent(Blocks.AIR, CENTRE);

        ItemStack filled = player.getMainHandItem();
        NodeContents held = NodeJarItem.contents(filled);
        helper.assertTrue(held != null, "jar is empty");
        helper.assertTrue(filled.getMaxStackSize() == 1, "filled jars stack");
        helper.assertTrue(held.capacity() < 1000 && held.capacity() >= 900, "capacity is " + held.capacity());
        helper.assertTrue(held.type() == NodeType.VOLATILE && held.aether() == 640 && held.degraded() && held.essences().equals(MIX), "data changed: " + held);

        RegistryAccess registries = helper.getLevel().registryAccess();
        ItemStack reloaded = ItemStack.parseOptional(registries, (CompoundTag) filled.save(registries));
        helper.assertTrue(held.equals(NodeJarItem.contents(reloaded)), "saving the jar lost its contents");

        BlockPos floor = new BlockPos(2, 1, 2), placed = floor.above();
        player.setItemInHand(InteractionHand.MAIN_HAND, reloaded);
        BlockPos clicked = helper.absolutePos(floor);
        helper.useBlock(floor, player, new BlockHitResult(Vec3.atCenterOf(clicked).add(0, 0.5, 0), Direction.UP, clicked, false));
        NodeBlockEntity moved = helper.getBlockEntity(placed);
        helper.assertTrue(moved.contents().equals(held), "placed node is " + moved.contents());
        helper.assertTrue(NodeJarItem.contents(player.getMainHandItem()) == null && player.getMainHandItem().is(NodeFeatureContent.JAR.get()), "no empty jar came back");
        finish(helper, placed);
    }

    /** Uses an item on top of a floor block and returns where a node would then be. */
    private static BlockPos useOnFloor(GameTestHelper helper, Player player, ItemStack stack, BlockPos floor) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos clicked = helper.absolutePos(floor);
        helper.useBlock(floor, player, new BlockHitResult(Vec3.atCenterOf(clicked).add(0, 0.5, 0), Direction.UP, clicked, false));
        return floor.above();
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void creativeItemsPlaceGoodAndBadNodes(GameTestHelper helper) {
        BlockPos floor = new BlockPos(2, 1, 2), above = floor.above();
        Player creative = helper.makeMockPlayer(GameType.CREATIVE), survival = helper.makeMockPlayer(GameType.SURVIVAL);
        // A mock player says it is creative but lacks the abilities that come with it.
        GameType.CREATIVE.updatePlayerAbilities(creative.getAbilities());
        for (var item : List.of(NodeFeatureContent.GOOD_NODE.get(), NodeFeatureContent.BAD_NODE.get())) {
            boolean bad = item == NodeFeatureContent.BAD_NODE.get();
            // Works in every game mode; only creative players keep the item.
            for (Player player : List.of(survival, creative)) {
                useOnFloor(helper, player, new ItemStack(item, 2), floor);
                NodeBlockEntity node = helper.getBlockEntity(above);
                helper.assertTrue(node.contents().type().troubled == bad, item + " placed " + node.contents().type());
                helper.assertTrue(node.contents().capacity() >= 400 && node.isPlaced(), "placed node is " + node.contents());
                helper.assertValueEqual(player.getMainHandItem().getCount(), player == creative ? 2 : 1, "items left");
                helper.setBlock(above, Blocks.AIR);
            }

            // Every matching type turns up, and nothing else.
            RandomSource random = RandomSource.create(7);
            Set<NodeType> seen = EnumSet.noneOf(NodeType.class);
            for (int i = 0; i < 500; i++) seen.add(item.pickType(random));
            Set<NodeType> wanted = EnumSet.allOf(NodeType.class);
            wanted.removeIf(t -> t.troubled != bad);
            helper.assertTrue(seen.equals(wanted), item + " picks " + seen);
        }
        with(AetherConfig.RAVENOUS_NODES, false, () -> {
            RandomSource random = RandomSource.create(7);
            for (int i = 0; i < 500; i++) helper.assertTrue(NodeFeatureContent.BAD_NODE.get().pickType(random) != NodeType.RAVENOUS, "picked a ravenous node while they are off");
        });
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void catalystImprovesANodeStepByStep(GameTestHelper helper) {
        for (NodeType type : NodeType.values()) {
            NodeContents better = new NodeContents(type, MIX, 1000, 10, true).improved();
            helper.assertTrue(better.equals(new NodeContents(type.troubled ? NodeType.STABLE : NodeType.BRIGHT, MIX, 1250, 1250, false)), type + " became " + better);
        }
        NodeBlockEntity node = place(helper, CENTRE, NodeType.TAINTED, 1000, 10);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NodeFeatureContent.CATALYST.get(), 16));
        helper.useBlock(CENTRE, player);
        helper.assertTrue(node.contents().type() == NodeType.STABLE && player.getMainHandItem().getCount() == 15, "after one use: " + node.contents());
        for (int i = 0; i < 9; i++) helper.useBlock(CENTRE, player);
        helper.assertTrue(node.contents().type() == NodeType.BRIGHT && node.contents().capacity() == NodeContents.CATALYST_MAX, "after ten uses: " + node.contents());
        // 1000 needs six steps to reach 3200. A perfect node uses nothing up, even when it is not full.
        node.setContents(node.contents().withAether(5));
        helper.useBlock(CENTRE, player);
        helper.assertTrue(player.getMainHandItem().getCount() == 10 && node.contents().aether() == 5, "wasted on a perfect node, " + player.getMainHandItem().getCount() + " left");
        // A larger node than the limit is never made smaller.
        helper.assertTrue(new NodeContents(NodeType.STABLE, MIX, 5000, 0, false).improved().capacity() == 5000, "a large node shrank");
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void lensScanSkipsPlacedNodes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        NodeBlockEntity natural = place(helper, CENTRE, NodeType.STABLE, 800, 800);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockPos home = useOnFloor(helper, player, NodeJarItem.filled(NodeContents.DEFAULT), new BlockPos(2, 1, 2));
        NodeBlockEntity placed = helper.getBlockEntity(home);
        BlockPos from = helper.absolutePos(home);
        helper.assertTrue(placed.isPlaced() && !natural.isPlaced(), "wrong node is marked as placed");
        RegistryAccess registries = level.registryAccess();
        NodeBlockEntity copy = new NodeBlockEntity(placed.getBlockPos(), placed.getBlockState());
        copy.loadWithComponents(placed.saveWithoutMetadata(registries), registries);
        helper.assertTrue(copy.isPlaced(), "saving lost the mark");
        // Nodes are listed from the tick after they appear.
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(AetherLensItem.findFor(level, from) == natural, "the scan did not skip the placed node");
            with(AetherConfig.LENS_FINDS_PLACED, true, () -> helper.assertTrue(AetherLensItem.findFor(level, from) == placed, "the setting does not bring placed nodes back"));
            finish(helper, CENTRE, home);
        });
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void nodeSurvivesSavingAndLoading(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.TAINTED, 1234, 567);
        node.setContents(new NodeContents(NodeType.TAINTED, MIX, 1234, 567, true));
        RegistryAccess registries = helper.getLevel().registryAccess();
        NodeBlockEntity copy = new NodeBlockEntity(node.getBlockPos(), node.getBlockState());
        copy.loadWithComponents(node.saveWithoutMetadata(registries), registries);
        helper.assertTrue(copy.contents().equals(node.contents()), "loaded " + copy.contents());
        NodeBlockEntity synced = new NodeBlockEntity(node.getBlockPos(), node.getBlockState());
        synced.loadWithComponents(node.getUpdateTag(registries), registries);
        helper.assertTrue(synced.contents().equals(node.contents()) && synced.links().equals(node.links()), "client copy differs");
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena_large", batch = "nodes", timeoutTicks = 200)
    public static void leyLinesRaiseRegeneration(GameTestHelper helper) {
        BlockPos a = new BlockPos(6, 3, 8), b = new BlockPos(9, 3, 8);
        NodeBlockEntity first = place(helper, a, NodeType.STABLE, 800, 100), second = place(helper, b, NodeType.STABLE, 800, 100);
        float alone = first.regeneration();
        helper.assertTrue(first.links().isEmpty(), "linked before being checked");
        helper.runAfterDelay(45, () -> {
            helper.assertTrue(first.links().contains(second.getBlockPos()) && second.links().contains(first.getBlockPos()), "nodes 3 blocks apart did not link");
            helper.assertTrue(first.links().size() <= NodeIndex.MAX_LINKS, "too many links");
            helper.assertTrue(first.regeneration() > alone * 1.4f, "link did not raise regeneration");
            helper.setBlock(b, Blocks.AIR);
            helper.runAfterDelay(45, () -> {
                helper.assertFalse(first.links().contains(second.getBlockPos()), "link outlived its node");
                finish(helper, a);
            });
        });
    }

    /** At three quarters of the speed, in figures and over real seconds, until it is mended. */
    @GameTest(template = "arena", batch = "degraded_node", timeoutTicks = 300)
    public static void degradedNodesRefillMoreSlowly(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 8000, 1000);
        float healthy = node.regeneration();
        node.setContents(node.contents().asDegraded());
        helper.assertTrue(Math.abs(node.regeneration() - healthy * 0.75f) < 0.001f && NodeContents.DEGRADED_REGENERATION == 0.75f, node.regeneration() + " a second, and " + healthy + " before");
        var line = (net.minecraft.network.chat.contents.TranslatableContents) NodeContents.degradedText().getContents();
        helper.assertTrue(line.getArgs().length == 1 && line.getArgs()[0].equals(75), "the tooltip says something else");
        float slow = node.regeneration();
        int[] first = {0};
        helper.runAfterDelay(5, () -> first[0] = node.aether());
        // Ten times it works, whenever the first is.
        helper.runAfterDelay(205, () -> {
            helper.assertTrue(Math.abs(node.aether() - first[0] - slow * 10) <= 1, "it regained " + (node.aether() - first[0]) + ", not " + slow * 10);
            node.setContents(node.contents().improved());
            helper.assertTrue(!node.contents().degraded(), "a catalyst does not mend it");
            finish(helper, CENTRE);
        });
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void indexFollowsNodes(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 800, 800);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(NodeIndex.nearest(level, node.getBlockPos().above(2), 2) == node, "node not found in range");
            helper.assertTrue(NodeIndex.within(level, node.getBlockPos(), 1).equals(List.of(node)), "node not listed");
            helper.assertTrue(NodeIndex.nearest(level, node.getBlockPos().above(3), 2) == null, "found a node out of range");
            helper.setBlock(CENTRE, Blocks.AIR);
            helper.assertTrue(NodeIndex.nearest(level, node.getBlockPos(), 1) == null, "removed node is still listed");
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 300)
    public static void tapStopsAtTenPercent(GameTestHelper helper) {
        BlockPos tapPos = new BlockPos(4, 2, 6);
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 100, 40);
        helper.setBlock(tapPos, ModBlocks.MACHINES.get(MachineType.NODE_TAP).get());
        helper.runAfterDelay(200, () -> {
            MachineBlockEntity tap = helper.getBlockEntity(tapPos);
            helper.assertTrue(tap.energy.stored() > 0, "tap made nothing");
            helper.assertTrue(node.aether() >= 10 && node.aether() <= 12, "node should rest at 10, holds " + node.aether());
            helper.assertTrue(node.capacity() == 100 && node.type() == NodeType.STABLE, "safe tapping harmed the node");
            finish(helper, CENTRE);
        });
    }

    @GameTest(template = "arena", batch = "nodes", timeoutTicks = 300)
    public static void poweredTapDrawsBelowTenPercent(GameTestHelper helper) {
        BlockPos tapPos = new BlockPos(4, 2, 6);
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 400, 60);
        helper.setBlock(tapPos, ModBlocks.MACHINES.get(MachineType.NODE_TAP).get());
        helper.setBlock(tapPos.east(), Blocks.REDSTONE_BLOCK);
        // Below 25 is out of reach of the safe level even if the node loses capacity on the way down.
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(node.aether() < 25, "node still holds " + node.aether()))
                .thenExecute(() -> helper.setBlock(CENTRE, Blocks.AIR)).thenSucceed();
    }

    @GameTest(template = "arena", batch = "nodes", setupTicks = 20)
    public static void volatileDischargeStrikesCreatures(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 1000, 1000);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 6));
        node.discharge(helper.getLevel());
        helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "discharge did not hurt the cow");
        helper.assertTrue(node.aether() == 950, "discharge left " + node.aether());
        node.setContents(node.contents().withAether(100));
        node.discharge(helper.getLevel());
        helper.assertTrue(node.aether() == 100, "discharged while nearly empty");
        cow.discard();
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes", setupTicks = 20)
    public static void ravenousPullRespectsSetting(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, 800, 800);
        LivingEntity cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(4, 2, 7));
        cow.setDeltaMovement(Vec3.ZERO);
        with(AetherConfig.RAVENOUS_NODES, false, () -> node.pullEntities(helper.getLevel()));
        helper.assertTrue(cow.getDeltaMovement().equals(Vec3.ZERO), "pulled while switched off");
        with(AetherConfig.RAVENOUS_NODES, true, () -> node.pullEntities(helper.getLevel()));
        Vec3 towards = Vec3.atCenterOf(node.getBlockPos()).subtract(cow.position());
        helper.assertTrue(cow.getDeltaMovement().dot(towards) > 0, "cow was not pulled towards the node");
        cow.discard();
        finish(helper, CENTRE);
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void generatedNodesAreSensible(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos spawn = level.getSharedSpawnPos(), far = spawn.offset(NodeGenerator.SAFE_SPAWN_DISTANCE + 20, 0, 0);
        RandomSource random = RandomSource.create(42);
        boolean ravenousFarAway = false;
        for (int i = 0; i < 2000; i++) {
            NodeContents near = NodeGenerator.roll(level, spawn, random);
            helper.assertTrue(near.type() != NodeType.RAVENOUS, "ravenous node at spawn");
            helper.assertTrue(near.capacity() >= 400 && near.capacity() <= 1600, "capacity is " + near.capacity());
            helper.assertTrue(near.aether() > near.capacity() / 10 && near.essences().size() == Essence.values().length, "bad node " + near);
        }
        // Loading a distant chunk only to read its biome is unnecessary: flat worlds have one biome everywhere.
        for (int i = 0; i < 2000 && !ravenousFarAway; i++) ravenousFarAway = NodeGenerator.roll(level, far, random).type() == NodeType.RAVENOUS;
        helper.assertTrue(ravenousFarAway, "ravenous nodes never appear");
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void featurePlacesAFloatingNode(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(CENTRE);
        boolean placed = NodeFeatureContent.NODE_FEATURE.get().place(new FeaturePlaceContext<>(Optional.empty(), level,
                level.getChunkSource().getGenerator(), RandomSource.create(7), origin.atY(level.getMinBuildHeight()), NoneFeatureConfiguration.INSTANCE));
        helper.assertTrue(placed, "nothing was placed");
        BlockPos found = null;
        for (int y = level.getMinBuildHeight(); y < origin.getY() + 30; y++)
            if (level.getBlockEntity(origin.atY(y)) instanceof NodeBlockEntity) found = origin.atY(y);
        helper.assertTrue(found != null, "placed node is missing");
        helper.assertTrue(level.isEmptyBlock(found.below()), "node does not float");
        level.setBlockAndUpdate(found, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "nodes")
    public static void lensWorksInHandAndOnHead(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertFalse(AetherLensItem.isActive(player), "active without a lens");
        ItemStack lens = new ItemStack(NodeFeatureContent.LENS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, lens.copy());
        helper.assertTrue(AetherLensItem.isActive(player), "not active in the off hand");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        helper.assertTrue(player.getEquipmentSlotForItem(lens) == EquipmentSlot.HEAD, "lens does not fit the head slot");
        player.setItemSlot(EquipmentSlot.HEAD, lens);
        helper.assertTrue(AetherLensItem.isActive(player), "not active when worn");
        helper.assertTrue(describesNorthEast(), "wrong direction");
        helper.succeed();
    }

    private static boolean describesNorthEast() {
        var text = (net.minecraft.network.chat.contents.TranslatableContents) AetherLensItem.describe(BlockPos.ZERO, new BlockPos(10, 9, -10)).getContents();
        var direction = (net.minecraft.network.chat.contents.TranslatableContents) ((net.minecraft.network.chat.Component) text.getArgs()[1]).getContents();
        return text.getKey().endsWith("found_above") && direction.getKey().endsWith("north_east");
    }
    /** A region replaces the odds of its biomes and makes their nodes larger. Added and taken away within one tick. */
    @GameTest(template = "arena")
    public static void regionsHaveNodesOfTheirOwn(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        var biome = helper.getLevel().getBiome(pos);
        var tag = biome.tags().findFirst().orElseThrow();
        double[] sum = new double[2];
        try {
            for (int round = 0; round < 2; round++) {
                if (round == 1) NodeGenerator.region(tag, java.util.Map.of(NodeType.TAINTED, 1), 200);
                RandomSource random = RandomSource.create(77);
                for (int i = 0; i < 300; i++) {
                    NodeContents node = round == 1 ? NodeGenerator.roll(helper.getLevel(), pos, random) : NodeGenerator.create(helper.getLevel(), pos, random, NodeType.TAINTED);
                    helper.assertTrue(node.type() == NodeType.TAINTED && node.aether() <= node.capacity() && node.capacity() <= NodeContents.ABSOLUTE_MAX, "made " + node);
                    sum[round] += node.capacity();
                }
            }
        } finally {
            NodeGenerator.removeRegion(tag);
        }
        helper.assertTrue(Math.abs(sum[1] / sum[0] - 2) < 0.15, "nodes are " + sum[1] / sum[0] + " times as large");
        boolean refused = false;
        try {
            NodeGenerator.region(tag, java.util.Map.of(NodeType.RAVENOUS, 1), 100);
        } catch (IllegalArgumentException e) {
            refused = true;
        }
        helper.assertTrue(refused, "only ravenous nodes are allowed");
        helper.succeed();
    }

}
