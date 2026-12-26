package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.fluid.OilFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeJarItem;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.research.Facts;
import com.aetherworks.research.Research;
import com.aetherworks.research.Study;
import com.aetherworks.research.Target;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** Studying with the lens, as the server judges it. What the client shows is not tested. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class StudyTests {
    private static final BlockPos STAND = new BlockPos(1, 2, 4), NODE = new BlockPos(6, 3, 4), WALL = new BlockPos(4, 3, 4), ORE = new BlockPos(6, 2, 6), MOB = new BlockPos(6, 2, 2);
    private static final int NEXT = Study.PAUSE + 1;

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = ResearchTests.join(helper);
        stand(helper, player, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(NodeFeatureContent.LENS.get()));
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player, double above) {
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(STAND)).add(0, above, 0);
        player.moveTo(at.x, at.y, at.z, -90, 0);
    }

    private static NodeBlockEntity node(GameTestHelper helper, NodeType type) {
        helper.setBlock(NODE, NodeFeatureContent.NODE.get());
        NodeBlockEntity node = helper.getBlockEntity(NODE);
        node.setContents(new NodeContents(type, List.of(0, 50, 0, 0, 10, 0), 800, 800, false));
        return node;
    }

    private static void expect(GameTestHelper helper, ServerPlayer player, boolean known, String... facts) {
        for (String fact : facts) helper.assertTrue(Research.book(player).facts().contains(fact) == known, fact + (known ? " was not learned" : " was learned"));
    }

    @GameTest(template = "arena", batch = "study", timeoutTicks = 200)
    public static void everythingCanBeStudied(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        node(helper, NodeType.STABLE);
        helper.setBlock(ORE, Block.byItem(MaterialItems.item(AetherMaterial.TIN, Form.ORE)));
        Mob mob = (Mob) helper.spawn(BuiltInRegistries.ENTITY_TYPE.get(Aetherworks.id("shardling")), MOB);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            Study.study(player, new Target.Node(helper.absolutePos(NODE)));
            expect(helper, player, true, Facts.NODE, Facts.nodeType("stable"), Facts.essence("tide"));
            expect(helper, player, false, Facts.GREAT_NODE, Facts.essence("lumen"));
            Study.study(player, new Target.Block(helper.absolutePos(ORE)));
            expect(helper, player, false, Facts.ore("tin"));
        }).thenIdle(NEXT).thenExecute(() -> {
            Study.study(player, new Target.Block(helper.absolutePos(ORE)));
            expect(helper, player, true, Facts.ore("tin"));
        }).thenIdle(NEXT).thenExecute(() -> {
            Study.study(player, new Target.Creature(mob.getId()));
            expect(helper, player, true, Facts.entity("shardling"));
        }).thenIdle(NEXT).thenExecute(() -> {
            ItemStack oil = new ItemStack(OilFluids.CRUDE_OIL.bucket().get());
            player.setItemSlot(EquipmentSlot.OFFHAND, oil);
            Study.study(player, new Target.Hand());
            expect(helper, player, true, Facts.study(BuiltInRegistries.ITEM.getKey(oil.getItem()).toString()));
        }).thenIdle(NEXT).thenExecute(() -> {
            player.setItemSlot(EquipmentSlot.OFFHAND, NodeJarItem.filled(new NodeContents(NodeType.BRIGHT, List.of(0, 0, 0, 0, 9, 0), 12_000, 100, false)));
            Study.study(player, new Target.Hand());
            expect(helper, player, true, Facts.GREAT_NODE, Facts.nodeType("bright"), Facts.essence("lumen"));
        }).thenIdle(NEXT).thenExecute(() -> {
            // What an ore leaves, for whoever mined it before the lens was made. Here the lens is worn.
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(NodeFeatureContent.LENS.get()));
            player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(MaterialItems.item(AetherMaterial.SULFUR, Form.DUST)));
            Study.study(player, new Target.Hand());
            expect(helper, player, true, Facts.ore("sulfur"));
        }).thenExecute(() -> {
            mob.discard();
            helper.setBlock(NODE, Blocks.AIR);
            ResearchTests.leave(player);
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "study", timeoutTicks = 200)
    public static void studyingNeedsALensAndAClearView(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        node(helper, NodeType.FADING);
        Target target = new Target.Node(helper.absolutePos(NODE));
        String fact = Facts.nodeType("fading");
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            Study.study(player, target);
            expect(helper, player, false, fact);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(NodeFeatureContent.LENS.get()));
            helper.setBlock(WALL, Blocks.STONE);
            Study.study(player, target);
            expect(helper, player, false, fact);
            helper.setBlock(WALL, Blocks.AIR);
        }).thenIdle(NEXT).thenExecute(() -> {
            stand(helper, player, Study.NODE_RANGE + 6);
            Study.study(player, target);
            expect(helper, player, false, fact);
            stand(helper, player, 0);
        }).thenIdle(NEXT).thenExecute(() -> {
            float health = player.getHealth();
            player.setHealth(0);
            Study.study(player, target);
            player.setHealth(health);
            expect(helper, player, false, fact);
            player.setGameMode(GameType.SPECTATOR);
            Study.study(player, target);
            player.setGameMode(GameType.SURVIVAL);
            expect(helper, player, false, fact);
            // Somewhere that is not loaded, or that is no node.
            Study.study(player, new Target.Node(new BlockPos(20_000_000, 64, 20_000_000)));
            Study.study(player, new Target.Creature(Integer.MAX_VALUE));
            expect(helper, player, false, Facts.NODE);
        }).thenIdle(NEXT).thenExecute(() -> {
            // Using the lens as before teaches nothing by itself, and still points to nodes.
            ItemStack lens = player.getMainHandItem();
            helper.assertTrue(lens.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult().consumesAction() && player.getCooldowns().isOnCooldown(lens.getItem()), "the lens does not point to nodes any more");
            expect(helper, player, false, Facts.NODE);
            Study.study(player, target);
            expect(helper, player, true, fact);
            helper.setBlock(NODE, Blocks.AIR);
            ResearchTests.leave(player);
        }).thenSucceed();
    }

    private StudyTests() {}
}
