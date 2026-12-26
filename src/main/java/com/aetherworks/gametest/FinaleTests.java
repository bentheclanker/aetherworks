package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.entity.MobScaling;
import com.aetherworks.entity.finale.FallingPlate;
import com.aetherworks.entity.finale.FinaleMobContent;
import com.aetherworks.entity.finale.Unfinished;
import com.aetherworks.entity.finale.Unfinished.Attack;
import com.aetherworks.entity.finale.UnfinishedHand;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.finale.AscendRitual;
import com.aetherworks.finale.CoolantValveBlock;
import com.aetherworks.finale.Crucible;
import com.aetherworks.finale.CrucibleArena;
import com.aetherworks.finale.CrucibleData;
import com.aetherworks.finale.CrucibleGateBlock;
import com.aetherworks.finale.CrucibleTileBlock;
import com.aetherworks.finale.Fight;
import com.aetherworks.finale.FinaleContent;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.PartItems;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.structure.PlantControllerBlock;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Tests of the Crucible and the Unfinished, played by joined players through real blocks and ticks. Each has a batch of its
 * own, and ends only when no fight is left, which proves every time that no arena stays in use.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class FinaleTests {
    private static final BlockPos ALTAR = new BlockPos(8, 2, 8);
    private static final int[][] RING = {{-2, -2}, {0, -2}, {2, -2}, {2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}};
    /** Time to build an arena, and to clear one with nobody in it. */
    private static final int BUILT = 200, CLEARED = 1200;
    private static final int RISEN = Attack.RISE.windup + Attack.RISE.recovery + 5;
    private static final String SAVED = "aetherworks_crucible";

    // ---- Helpers ----

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = WellmawTests.player(helper, helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(at)));
        leaveOnFailure(helper, player.getUUID());
        return player;
    }

    /** Dying and coming back makes a new player, so this goes by id. */
    private static void leaveOnFailure(GameTestHelper helper, UUID id) {
        MinecraftServer server = helper.getLevel().getServer();
        helper.testInfo.addListener(new GameTestListener() {
            @Override
            public void testFailed(GameTestInfo info, GameTestRunner runner) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) WellmawTests.leave(player);
            }

            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
        });
    }

    /** The same player as before, with what was saved. */
    private static ServerPlayer comeBack(GameTestHelper helper, GameProfile profile) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer player = new ServerPlayer(server, server.overworld(), profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private static ServerPlayer respawn(ServerPlayer dead) {
        return dead.server.getPlayerList().respawn(dead, false, Entity.RemovalReason.KILLED);
    }

    private static ServerLevel crucible(GameTestHelper helper) {
        return TestCrucible.open(helper.getLevel().getServer());
    }

    /** Asks at an altar, as the ritual does. */
    private static Fight call(GameTestHelper helper, BlockPos altar) {
        crucible(helper);
        helper.setBlock(altar, RitualContent.ALTAR.get());
        return Crucible.ask(helper.getLevel(), helper.absolutePos(altar), FinaleContent.CRUCIBLE_KEY.toStack());
    }

    private static void go(Fight fight, ServerPlayer... players) {
        for (ServerPlayer player : players) Crucible.answer(player, fight.id, true);
    }

    /** Waits until all have arrived. */
    private static GameTestSequence arrive(GameTestHelper helper, Fight fight, ServerPlayer... players) {
        ServerLevel level = crucible(helper);
        return helper.startSequence().thenExecute(() -> go(fight, players)).thenWaitUntil(() -> {
            helper.assertTrue(fight.state() == Fight.State.FIGHTING, "nobody went");
            for (ServerPlayer player : players) helper.assertTrue(player.level() == level, "somebody was left behind");
        }).thenExecute(() -> {
            for (ServerPlayer player : players) player.hasChangedDimension();
        });
    }

    private static Unfinished boss(GameTestHelper helper, Fight fight) {
        Unfinished boss = Crucible.boss(crucible(helper), fight);
        helper.assertTrue(boss != null, "no boss");
        return boss;
    }

    private static boolean strike(Entity victim, ServerPlayer player, float amount) {
        victim.invulnerableTime = 0;
        return victim.hurt(player.damageSources().playerAttack(player), amount);
    }

    private static void limp(Unfinished boss, ServerPlayer player) {
        for (UnfinishedHand hand : boss.hands(player.serverLevel())) strike(hand, player, 100_000);
    }

    /** Kills it at once, however far the fight is. */
    private static void fell(Unfinished boss, ServerPlayer player) {
        boss.invulnerableTime = 0;
        boss.hurt(player.damageSources().source(DamageTypes.GENERIC_KILL, player), Float.MAX_VALUE);
    }

    private static void kill(ServerPlayer player) {
        player.hurt(player.damageSources().genericKill(), Float.MAX_VALUE);
    }

    /** From its rise into the second part of the fight, the way players do it. */
    private static GameTestSequence toSecond(GameTestHelper helper, GameTestSequence steps, Fight fight, ServerPlayer player) {
        return steps.thenExecuteAfter(RISEN + 5, () -> limp(boss(helper, fight), player)).thenExecuteAfter(3, () -> strike(boss(helper, fight), player, 100_000))
                .thenExecuteAfter(3, () -> helper.assertValueEqual(boss(helper, fight).phase(), 2, "part of the fight"));
    }

    private static void use(ServerPlayer player, BlockPos pos, ItemStack with) {
        // With an empty hand, but without throwing away what is in the first slot.
        if (with.isEmpty()) player.getInventory().selected = 8;
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        player.gameMode.useItemOn(player, player.serverLevel(), with, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void put(ServerPlayer player, Fight fight, double x, double y, double z) {
        BlockPos middle = fight.centre();
        player.teleportTo(player.serverLevel(), middle.getX() + 0.5 + x, middle.getY() + 1 + y, middle.getZ() + 0.5 + z, 0, 0);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static int count(List<ItemStack> stacks, Item item) {
        return stacks.stream().filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void assertShare(GameTestHelper helper, ServerPlayer player, int shares, String who) {
        helper.assertValueEqual(count(player, PartItems.UNFINISHED_PLATE.get()), 6 * shares, "plates of " + who);
        helper.assertValueEqual(count(player, PartItems.GODSPARK.get()), shares, "godsparks of " + who);
        helper.assertValueEqual(count(player, FinaleContent.UNFINISHED_TROPHY.asItem()), shares, "trophies of " + who);
    }

    private static List<BlockPos> chests(ServerLevel level, Fight fight) {
        return BlockPos.betweenClosedStream(fight.centre().offset(-9, 1, -9), fight.centre().offset(9, 1, 9)).filter(at -> level.getBlockState(at).is(FinaleContent.SPOILS_CHEST)).map(BlockPos::immutable).toList();
    }

    private static boolean isHome(GameTestHelper helper, ServerPlayer player, BlockPos altar) {
        return player.level() == helper.getLevel() && player.distanceToSqr(Vec3.atCenterOf(helper.absolutePos(altar))) < 64;
    }

    private static ItemStack onAltar(GameTestHelper helper, BlockPos altar) {
        AltarBlockEntity block = helper.getBlockEntity(altar);
        return block.item();
    }

    /** Every block of an arena, seen from the middle of its floor. */
    private static Map<BlockPos, BlockState> blocks(ServerLevel level, Fight fight) {
        Map<BlockPos, BlockState> found = new HashMap<>();
        BlockPos middle = fight.centre();
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-32, -16, -32), middle.offset(32, 20, 32)))
            if (!level.getBlockState(at).isAir()) found.put(at.subtract(middle).immutable(), level.getBlockState(at));
        return found;
    }

    private static BlockState at(ServerLevel level, Fight fight, BlockPos offset) {
        return level.getBlockState(fight.centre().offset(offset));
    }

    /** Sends everyone away and waits until the last arena is empty and given back. */
    private static void end(GameTestHelper helper, GameTestSequence steps, UUID... players) {
        MinecraftServer server = helper.getLevel().getServer();
        steps.thenExecute(() -> {
            for (UUID id : players) {
                ServerPlayer player = server.getPlayerList().getPlayer(id);
                if (player != null) WellmawTests.leave(player);
            }
        }).thenWaitUntil(() -> helper.assertTrue(Crucible.fights(server).isEmpty(), "still in use: " + Crucible.fights(server).values().stream().map(f -> f.slot + " " + f.state()).toList())).thenExecute(() -> {
            helper.killAllEntities();
            helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(ALTAR)).inflate(16)).forEach(Entity::discard);
        }).thenSucceed();
    }

    // ---- The arena ----

    /** The places in the code must be those in the template, and nobody may land below the floor. */
    @GameTest(template = "arena_large", batch = "finale_arena", timeoutTicks = BUILT + CLEARED)
    public static void theArenaIsWhereTheCodeExpectsIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            for (BlockPos valve : CrucibleArena.VALVES) helper.assertTrue(at(level, fight, valve).is(FinaleContent.COOLANT_VALVE), "no valve at " + valve + " but " + at(level, fight, valve));
            helper.assertTrue(at(level, fight, CrucibleArena.GATE).is(FinaleContent.CRUCIBLE_GATE), "no gate");
            Map<BlockPos, BlockState> blocks = blocks(level, fight);
            int floor = 0;
            for (var entry : blocks.entrySet()) {
                BlockPos at = entry.getKey();
                boolean falls = CrucibleArena.segment(at.getX(), at.getZ()) >= 0 && entry.getValue().getBlock() instanceof CrucibleTileBlock;
                if (at.getY() == 0) floor++;
                if (at.getY() >= 0) continue;
                BlockState above = blocks.get(at.above());
                helper.assertTrue(above != null && !(falls && at.getY() == -1) && !(above.getBlock() instanceof CrucibleTileBlock && CrucibleArena.segment(at.getX(), at.getZ()) >= 0), "somebody could land on " + at);
            }
            helper.assertTrue(floor > 2800 && blocks.keySet().stream().allMatch(at -> at.getX() * at.getX() + at.getZ() * at.getZ() < 31 * 31), floor + " blocks in the floor");
            helper.assertTrue(!CrucibleArena.isOutside(fight.centre(), player.position()) && at(level, fight, player.blockPosition().below().subtract(fight.centre())).isCollisionShapeFullBlock(level, player.blockPosition().below()), "arrived in the air");
            // A second time, from the template to the world, nothing is missing.
            helper.assertTrue(level.dimensionType().height() == 128 && level.dimensionType().minY() == 0 && !level.dimensionType().bedWorks() && !level.dimensionType().hasSkyLight(), "the dimension");
        });
        end(helper, steps, player.getUUID());
    }

    /** Neither hands nor buckets nor explosions change a block. */
    @GameTest(template = "arena_large", batch = "finale_blocks", timeoutTicks = BUILT + CLEARED)
    public static void nothingCanBeBuiltOrBroken(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            Map<BlockPos, BlockState> before = blocks(level, fight);
            BlockPos floor = player.blockPosition().below();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GearSet.MURKSTEEL.pickaxe.get()));
            helper.assertFalse(player.gameMode.destroyBlock(floor), "a block broke");
            ItemStack stone = new ItemStack(Items.STONE, 5);
            use(player, floor, stone);
            helper.assertValueEqual(stone.getCount(), 5, "stones left");
            ItemStack water = new ItemStack(Items.WATER_BUCKET);
            use(player, floor, water);
            player.setXRot(90);
            player.gameMode.useItem(player, level, water, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "the bucket was emptied");
            use(player, floor, new ItemStack(Items.FLINT_AND_STEEL));
            level.explode(null, floor.getX(), floor.getY() + 1, floor.getZ(), 6, true, Level.ExplosionInteraction.TNT);
            Map<BlockPos, BlockState> after = blocks(level, fight);
            helper.assertTrue(before.equals(after), "blocks changed: " + after.entrySet().stream().filter(e -> !e.getValue().equals(before.get(e.getKey()))).limit(5).toList());
            player.getInventory().clearContent();
        });
        end(helper, steps, player.getUUID());
    }

    @GameTest(template = "arena_large", batch = "finale_fall", timeoutTicks = BUILT + CLEARED)
    public static void whoeverFallsOffComesBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player);
        // Down, far out, and high up, while it still puts itself together and does no harm.
        for (Vec3 to : List.of(new Vec3(33, -25, 3), new Vec3(-60, 5, 0), new Vec3(0, 60, 1))) steps = steps.thenExecute(() -> {
            player.setHealth(1000);
            player.fallDistance = 40;
            put(player, fight, to.x, to.y, to.z);
        }).thenExecuteAfter(6, () -> {
            helper.assertValueEqual(player.getHealth(), 1000 - Crucible.FALL_DAMAGE, "health after a fall to " + to);
            helper.assertTrue(player.getY() == CrucibleArena.FLOOR + 1 && !CrucibleArena.isOutside(fight.centre(), player.position()) && player.fallDistance == 0
                    && !level.getBlockState(player.blockPosition().below()).isAir() && level.getBlockState(player.blockPosition()).isAir(), "stands at " + player.position());
        });
        // Things that fall come back too.
        ItemEntity[] item = new ItemEntity[1];
        steps = steps.thenExecute(() -> level.addFreshEntity(item[0] = new ItemEntity(level, fight.centre().getX() + 34, 30, fight.centre().getZ(), new ItemStack(Items.DIAMOND, 3))))
                .thenExecuteAfter(7, () -> helper.assertTrue(item[0].isAlive() && item[0].getY() > CrucibleArena.FLOOR, "the item is at " + item[0].position() + " after " + item[0].tickCount + " ticks, removed " + item[0].getRemovalReason()));
        end(helper, steps, player.getUUID());
    }

    /** Somebody without a fight does not belong there. */
    @GameTest(template = "arena_large", batch = "finale_stranger", timeoutTicks = 200)
    public static void strangersAreSentAway(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR);
        ServerLevel level = crucible(helper);
        player.teleportTo(level, 5000, 80, 0, 0, 0);
        end(helper, helper.startSequence().thenExecuteAfter(10, () -> helper.assertTrue(player.level() != level, "is still there")), player.getUUID());
    }

    /** What the player was last told about the border when they arrived somewhere or it changed. */
    private static double borderSeenBy(ServerPlayer player) {
        double size = -1;
        // The game holds packets back until the end of the tick.
        player.connection.getConnection().flushChannel();
        for (Object sent : ((EmbeddedChannel) player.connection.getConnection().channel()).outboundMessages()) if (sent instanceof ClientboundInitializeBorderPacket border) size = border.getNewSize();
        return size;
    }

    /** The border of the world may lie anywhere: the Crucible has its own. */
    @GameTest(template = "arena_large", batch = "finale_border", timeoutTicks = BUILT + CLEARED)
    public static void theBorderOfTheWorldDoesNotReachTheCrucible(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            WorldBorder border = helper.getLevel().getWorldBorder(), own = level.getWorldBorder();
            WorldBorder.Settings was = border.createSettings();
            try {
                helper.assertValueEqual(borderSeenBy(player), WorldBorder.MAX_SIZE, "border on arrival");
                border.setCenter(500_000, 500_000);
                border.lerpSizeBetween(1000, 500, 60_000);
                border.setDamagePerBlock(5);
                border.setSize(400);
                for (int slot = 0; slot < 3; slot++) helper.assertTrue(own.isWithinBounds(CrucibleArena.area(CrucibleArena.centre(slot))), "place " + slot + " is outside");
                helper.assertTrue(own.getSize() == WorldBorder.MAX_SIZE && own.getLerpRemainingTime() == 0, "the size is " + own.getSize());
                helper.assertValueEqual(borderSeenBy(player), WorldBorder.MAX_SIZE, "border after a change");
                for (int i = 0; i < 5; i++) player.doTick();
                helper.assertTrue(player.getHealth() == 1000 && level.mayInteract(player, fight.centre()), "the border hurts, health " + player.getHealth());
                // At home the border of the world counts again.
                BlockPos altar = helper.absolutePos(ALTAR);
                border.setCenter(altar.getX(), altar.getZ());
                player.setShiftKeyDown(true);
                use(player, fight.centre().offset(CrucibleArena.GATE), ItemStack.EMPTY);
                helper.assertTrue(isHome(helper, player, ALTAR), "not home");
                helper.assertValueEqual(borderSeenBy(player), 400.0, "border at home");
            } finally {
                border.applySettings(was);
            }
        });
        end(helper, steps, player.getUUID());
    }

    /** Whoever came through an altar is sent home when it is over, in creative mode too. Those who came by command are left alone. */
    @GameTest(template = "arena_large", batch = "finale_creative", timeoutTicks = BUILT + CLEARED)
    public static void creativePlayersAreNotLeftBehind(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2)), stranger = player(helper, ALTAR.west(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        player.setGameMode(GameType.CREATIVE);
        stranger.setGameMode(GameType.CREATIVE);
        stranger.teleportTo(level, 5000, 80, 0, 0, 0);
        var steps = arrive(helper, fight, player).thenExecute(() -> put(player, fight, 60, 5, 0)).thenExecuteAfter(12, () -> {
            helper.assertTrue(player.level() == level && player.getX() == fight.centre().getX() + 60.5, "moved during the fight to " + player.position());
            boss(helper, fight).discard();
        }).thenWaitUntil(() -> helper.assertTrue(isHome(helper, player, ALTAR), "left behind at " + player.position())).thenExecuteAfter(10,
                () -> helper.assertTrue(stranger.level() == level, "somebody who only looks was sent away"));
        end(helper, steps, player.getUUID(), stranger.getUUID());
    }

    /** Nobody can set their spawn there, and one that was set all the same traps nobody. */
    @GameTest(template = "arena_large", batch = "finale_spawn", timeoutTicks = BUILT + CLEARED)
    public static void nobodyWakesUpInTheCrucible(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        ServerPlayer[] again = new ServerPlayer[1];
        Consumer<PlayerSetSpawnEvent> force = event -> event.setCanceled(false);
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            BlockPos at = fight.centre().offset(4, 1, 20);
            player.setRespawnPosition(level.dimension(), at, 0, true, false);
            helper.assertTrue(player.getRespawnPosition() == null, "the spawn was set");
            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, true, PlayerSetSpawnEvent.class, force);
            try {
                player.setRespawnPosition(level.dimension(), at, 0, true, false);
            } finally {
                NeoForge.EVENT_BUS.unregister(force);
            }
            kill(player);
            again[0] = respawn(player);
            helper.assertTrue(again[0].level() == level, "woke up elsewhere, so this shows nothing");
        }).thenExecuteAfter(12, () -> helper.assertTrue(again[0].level() == level.getServer().overworld(), "trapped at " + again[0].position()));
        end(helper, steps, player.getUUID());
    }

    // ---- The way there ----

    private static void clearNodes(GameTestHelper helper) {
        for (NodeBlockEntity node : NodeIndex.within(helper.getLevel(), helper.absolutePos(ALTAR), 48)) helper.getLevel().setBlockAndUpdate(node.getBlockPos(), Blocks.AIR.defaultBlockState());
    }

    /** An altar with everything on it for the ritual, and a node above. */
    private static AltarBlockEntity altar(GameTestHelper helper, BlockPos pos) {
        crucible(helper);
        clearNodes(helper);
        RitualRecipe recipe = (RitualRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id("ascend")).orElseThrow().value();
        helper.setBlock(pos, RitualContent.ALTAR.get());
        AltarBlockEntity altar = helper.getBlockEntity(pos);
        altar.setItem(FinaleContent.CRUCIBLE_KEY.toStack());
        for (int i = 0; i < RING.length; i++) {
            BlockPos at = pos.offset(RING[i][0], 0, RING[i][1]);
            helper.setBlock(at, RitualContent.PEDESTAL.get());
            PedestalBlockEntity pedestal = helper.getBlockEntity(at);
            pedestal.setItem(recipe.pedestals().get(i).getItems()[0].copyWithCount(1));
        }
        BlockPos node = pos.offset(0, 3, -3);
        helper.setBlock(node, BuiltInRegistries.BLOCK.get(Aetherworks.id("aether_node")));
        helper.<NodeBlockEntity>getBlockEntity(node).setContents(new NodeContents(NodeType.STABLE, List.of(20, 20, 20, 20, 20, 20), 1600, 1600, false));
        return altar;
    }

    private static int offerings(GameTestHelper helper, BlockPos altar) {
        int left = 0;
        for (int[] at : RING) if (!helper.<PedestalBlockEntity>getBlockEntity(altar.offset(at[0], 0, at[1])).item().isEmpty()) left++;
        return left;
    }

    private static void takeAway(GameTestHelper helper, BlockPos altar) {
        clearNodes(helper);
        for (int[] at : RING) helper.setBlock(altar.offset(at[0], 0, at[1]), Blocks.AIR);
        helper.setBlock(altar, Blocks.AIR);
    }

    @GameTest(template = "arena_large", batch = "finale_ritual", timeoutTicks = 600 + CLEARED)
    public static void theRitualNeedsARunningReactor(GameTestHelper helper) {
        AltarBlockEntity altar = altar(helper, ALTAR);
        FakeReactor reactor = new FakeReactor(helper, new BlockPos(8, 2, -20), AscendRitual.ENERGY - 1);
        ServerPlayer[] player = new ServerPlayer[1];
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { reactor.close(); }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
        });
        Consumer<String> refused = why -> {
            altar.start();
            helper.assertTrue(!altar.isActive() && !altar.item().isEmpty() && offerings(helper, ALTAR) == RING.length, "it began " + why);
        };
        var steps = helper.startSequence().thenExecuteAfter(5, () -> {
            player[0] = player(helper, ALTAR.east(3));
            refused.accept("with too little aether");
            reactor.energy = AscendRitual.ENERGY + 5;
            reactor.steady = ReactorAccess.STEADY_TICKS - 1;
            refused.accept("with a reactor that has just started");
            reactor.steady = ReactorAccess.STEADY_TICKS;
            player[0].teleportTo(player[0].getX() + 20, player[0].getY(), player[0].getZ());
            refused.accept("with nobody near");
            player[0].teleportTo(player[0].getX() - 20, player[0].getY(), player[0].getZ());
            String message = altar.start().getString();
            helper.assertTrue(altar.isActive(), "it did not begin: " + message);
        }).thenWaitUntil(() -> helper.assertFalse(Crucible.fights(helper.getLevel().getServer()).isEmpty(), "no way opened")).thenExecute(() -> {
            helper.assertValueEqual(reactor.energy, 5, "aether left in the reactor");
            helper.assertTrue(altar.item().isEmpty() && offerings(helper, ALTAR) == 0, "the offerings are still there");
            // Nobody went yet, so the key is not lost.
            Crucible.answer(player[0], Crucible.fights(helper.getLevel().getServer()).values().iterator().next().id, false);
        }).thenWaitUntil(() -> helper.assertTrue(altar.item().is(FinaleContent.CRUCIBLE_KEY), "the key did not come back")).thenExecuteAfter(40, () -> {
            helper.assertTrue(altar.item().getCount() == 1 && helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(ALTAR)).inflate(8), e -> e.getItem().is(FinaleContent.CRUCIBLE_KEY)).isEmpty(), "it came back twice");
            reactor.close();
            takeAway(helper, ALTAR);
        });
        end(helper, steps.thenExecute(() -> WellmawTests.leave(player[0])));
    }

    /** The whole way with a real Aether Reactor: it must have run for 30 seconds, and pays with what it made. */
    @GameTest(template = "arena_large", batch = "finale_real_reactor", timeoutTicks = 800 + CLEARED)
    public static void aRealReactorOpensTheWay(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos core = new BlockPos(8, 5, 8), controller = core.relative(Direction.NORTH, 3).below(), top = new BlockPos(8, 12, 8);
        Map<Character, Block> parts = Map.of('C', ReactorContent.CASING.get(), 'W', ReactorContent.WINDOW.get(), 'M', ReactorContent.COIL.get(), 'O', ReactorContent.CORE.get(), 'V', ReactorContent.VENT.get(), '.', Blocks.AIR);
        parts.forEach((letter, block) -> ReactorBlockEntity.PATTERN.positions(controller, Direction.NORTH, 0, letter).forEach(at -> helper.setBlock(at, block)));
        helper.setBlock(controller, ReactorContent.REACTOR.get().defaultBlockState().setValue(PlantControllerBlock.FACING, Direction.NORTH));
        ReactorBlockEntity reactor = helper.getBlockEntity(controller);
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { reactor.clearContent(); }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
        });
        reactor.check();
        helper.assertTrue(reactor.formed(), "did not form: " + reactor.missing());
        AltarBlockEntity altar = altar(helper, top);
        ServerPlayer player = player(helper, top.east(3));
        int[] made = {0}, before = {0}, last = {0};
        Runnable supply = () -> {
            reactor.water.setFluid(new FluidStack(Fluids.WATER, ReactorBlockEntity.WATER));
            reactor.winterbreath.setFluid(ModFluids.of(AetherMaterial.WINTERBREATH).stack(ReactorBlockEntity.WINTERBREATH));
        };
        // A reactor is listed from its first tick on.
        var steps = helper.startSequence().thenExecuteAfter(5, () -> {
            for (int i = 0; i < 9; i++) reactor.items.setStackInSlot(i, new ItemStack(PartItems.FUEL_CELL.get()));
            supply.run();
            reactor.model.setSetting(100);
            helper.assertTrue(!altar.start().getString().isEmpty() && !altar.isActive(), "it began with a cold reactor");
            for (int i = 0; i < 3000 && reactor.steadyTicks() < ReactorAccess.STEADY_TICKS; i++) {
                supply.run();
                reactor.energy.set(0);
                reactor.work(level);
                made[0] = Math.max(made[0], reactor.storedEnergy());
            }
            helper.assertTrue(reactor.steadyTicks() >= ReactorAccess.STEADY_TICKS && made[0] > 0, "it does not run steadily: " + reactor.steadyTicks() + ", " + reactor.status());
            helper.assertTrue(ReactorAccess.runningNear(level, helper.absolutePos(top), AscendRitual.REACTOR_RANGE) == reactor, "not found");
            helper.assertTrue(!altar.start().getString().isEmpty() && !altar.isActive(), "it began without enough aether");
            // It fills up by itself; this only saves the time.
            reactor.energy.set(AscendRitual.ENERGY);
            String message = altar.start().getString();
            helper.assertTrue(altar.isActive(), "it did not begin: " + message);
        }).thenWaitUntil(() -> {
            supply.run();
            before[0] = last[0];
            last[0] = reactor.storedEnergy();
            helper.assertFalse(Crucible.fights(level.getServer()).isEmpty(), "no way opened, reactor " + reactor.status() + ", altar " + altar.isActive());
        }).thenExecute(() -> {
            int paid = before[0] - last[0];
            helper.assertTrue(before[0] >= AscendRitual.ENERGY && paid <= AscendRitual.ENERGY && paid >= AscendRitual.ENERGY - 2 * made[0], "it paid " + paid + " of " + before[0] + ", and makes " + made[0]);
            Crucible.answer(player, Crucible.fights(level.getServer()).values().iterator().next().id, true);
        }).thenWaitUntil(() -> {
            supply.run();
            helper.assertTrue(player.level() == crucible(helper), "did not go");
        }).thenExecute(() -> {
            helper.assertTrue(altar.item().isEmpty(), "the key is still there");
            reactor.clearContent();
            for (BlockPos at : BlockPos.betweenClosed(core.offset(-3, -3, -3), core.offset(3, 3, 3))) helper.setBlock(at, Blocks.AIR);
            takeAway(helper, top);
        });
        end(helper, steps, player.getUUID());
    }

    /** No answer, a no, and a yes from too far away all leave the key where it was. */
    @GameTest(template = "arena_large", batch = "finale_answers", timeoutTicks = 1000 + CLEARED)
    public static void theKeyComesBackIfNobodyGoes(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel home = helper.getLevel();
        AltarBlockEntity[] altar = new AltarBlockEntity[1];
        Fight silent = call(helper, ALTAR);
        altar[0] = helper.getBlockEntity(ALTAR);
        var steps = helper.startSequence().thenExecuteAfter(Crucible.ASK_TICKS - 20, () -> helper.assertTrue(altar[0].item().isEmpty() && CrucibleData.of(home.getServer()).get(silent.id) != null, "it did not wait"))
                .thenExecuteAfter(60, () -> {
                    helper.assertTrue(altar[0].item().is(FinaleContent.CRUCIBLE_KEY), "no key after silence");
                    altar[0].setItem(ItemStack.EMPTY);
                    Crucible.answer(player, silent.id, true);
                    helper.assertTrue(Crucible.fights(home.getServer()).isEmpty(), "too late an answer counted");
                    Fight far = call(helper, ALTAR);
                    player.teleportTo(player.getX() + Crucible.ASK_RANGE + 2, player.getY(), player.getZ());
                    go(far, player);
                    // Nor may somebody go who was never asked.
                    helper.assertTrue(far.state() == Fight.State.ASKING, "went from too far away");
                }).thenExecuteAfter(60, () -> {
                    helper.assertTrue(player.level() == home, "went from too far away");
                    Crucible.answer(player, Crucible.fights(home.getServer()).values().iterator().next().id, false);
                }).thenExecuteAfter(30, () -> helper.assertTrue(altar[0].item().is(FinaleContent.CRUCIBLE_KEY) && altar[0].item().getCount() == 1, "no key after a no"));
        end(helper, steps, player.getUUID());
    }

    // ---- Fights ----

    @GameTest(template = "arena_large", batch = "finale_two", timeoutTicks = 3 * CLEARED)
    public static void twoFightsAtOnceHaveTheirOwnPlaces(GameTestHelper helper) {
        BlockPos other = new BlockPos(15, 2, 15), one = new BlockPos(1, 2, 1);
        ServerPlayer first = player(helper, one.east()), second = player(helper, other.west());
        ServerLevel level = crucible(helper);
        Fight a = call(helper, one), b = call(helper, other);
        go(a, first);
        var steps = arrive(helper, b, second).thenWaitUntil(() -> helper.assertTrue(first.level() == level && a.state() == Fight.State.FIGHTING, "the first did not go")).thenExecute(() -> {
            first.hasChangedDimension();
            helper.assertTrue(a.slot != b.slot && a.centre().distManhattan(b.centre()) >= CrucibleArena.SPACING, "both in place " + a.slot);
            helper.assertTrue(CrucibleArena.slot(first.position()) == a.slot && CrucibleArena.slot(second.position()) == b.slot, "in the wrong place");
            helper.assertTrue(boss(helper, a) != boss(helper, b) && blocks(level, a).equals(blocks(level, b)), "the arenas differ");
        }).thenExecuteAfter(RISEN, () -> {
            limp(boss(helper, a), first);
            helper.assertTrue(boss(helper, b).hands(level).stream().noneMatch(UnfinishedHand::isLimp), "the other boss felt it");
            helper.assertFalse(strike(boss(helper, b).hands(level).getFirst(), first, 50), "hurt from the other arena");
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(boss(helper, a).attack() == Attack.OPEN && boss(helper, b).attack() != Attack.OPEN, "opened in the wrong place");
            fell(boss(helper, a), first);
            use(first, a.centre().offset(CrucibleArena.GATE), ItemStack.EMPTY);
            helper.assertTrue(isHome(helper, first, one), "not home but at " + first.position());
            assertShare(helper, first, 1, "the winner");
        }).thenWaitUntil(() -> helper.assertTrue(CrucibleData.of(level.getServer()).get(a.id) == null, "the first arena is still in use")).thenExecute(() -> {
            helper.assertTrue(blocks(level, a).isEmpty(), "blocks were left behind");
            helper.assertTrue(second.level() == level && blocks(level, b).size() > 2800 && boss(helper, b).isAlive(), "the other fight suffered");
            // Its place is free again.
            first.hasChangedDimension();
            Fight c = call(helper, one);
            helper.assertValueEqual(c.slot, a.slot, "place of the next fight");
            Crucible.answer(first, c.id, false);
        });
        end(helper, steps, first.getUUID(), second.getUUID());
    }

    /** The whole fight as it is meant to be: no part can be skipped, whatever the blow. */
    @GameTest(template = "arena_large", batch = "finale_whole", timeoutTicks = 1500 + CLEARED)
    public static void noPartOfTheFightCanBeSkipped(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        float huge = 100_000;
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            helper.assertTrue(boss(helper, fight).isClosed() && !strike(boss(helper, fight), player, huge), "hurt while it puts itself together");
        }).thenExecuteAfter(RISEN, () -> {
            Unfinished boss = boss(helper, fight);
            List<UnfinishedHand> hands = boss.hands(level);
            helper.assertTrue(hands.size() == 2 && hands.get(0).isLeft() != hands.get(1).isLeft(), "hands: " + hands.size());
            helper.assertTrue(!strike(boss, player, huge) && boss.getHealth() == boss.getMaxHealth(), "hurt while it is shut");
            strike(hands.getFirst(), player, huge);
            helper.assertTrue(hands.getFirst().isLimp() && hands.getFirst().isAlive() && !strike(hands.getFirst(), player, huge), "the first hand");
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(boss(helper, fight).isClosed(), "one hand was enough");
            limp(boss(helper, fight), player);
        }).thenExecuteAfter(2, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.attack() == Attack.OPEN && strike(boss, player, huge), "not open");
            near(helper, boss, Unfinished.SECOND);
            helper.assertTrue(strike(boss, player, huge), "no harm");
            near(helper, boss, Unfinished.SECOND);
        }).thenExecuteAfter(3, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.phase() == 2 && boss.essence() != null, "the second part did not begin");
            // Essences.
            boss.setEssence(Essence.EMBER);
            strike(boss, player, 100);
            float at = boss.getHealth();
            strike(boss, player, 10);
            float plain = at - boss.getHealth();
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.essenceShard(Unfinished.opposite(Essence.EMBER))));
            at = boss.getHealth();
            strike(boss, player, 10);
            float more = at - boss.getHealth();
            helper.assertTrue(plain > 0 && more > plain * 1.4f && more < plain * 1.8f, "the opposite essence does " + more + " instead of " + plain);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.essenceShard(Essence.EMBER)));
            at = boss.getHealth();
            helper.assertTrue(!strike(boss, player, 10) && boss.getHealth() > at && boss.getHealth() - at < 10, "the same essence did not heal it, " + at + " to " + boss.getHealth());
            strike(boss, player, huge);
            near(helper, boss, Unfinished.SECOND);
            for (Essence e : Essence.values()) helper.assertTrue(Unfinished.opposite(Unfinished.opposite(e)) == e && Unfinished.opposite(e) != e, "pairs");
            helper.assertTrue(Unfinished.opposite(Essence.EMBER) == Essence.TIDE && Unfinished.opposite(Essence.TERRA) == Essence.GALE && Unfinished.opposite(Essence.LUMEN) == Essence.UMBRA, "the wrong pairs");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            strike(boss, player, huge);
            near(helper, boss, Unfinished.THIRD);
        }).thenExecuteAfter(3, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.phase() == 3 && boss.isHeating() && boss.valvesLeft() == 4, "the third part did not begin");
            for (BlockPos valve : CrucibleArena.VALVES) helper.assertTrue(at(level, fight, valve).getValue(CoolantValveBlock.MODE) == CoolantValveBlock.Mode.HOT, "a valve is not hot");
            strike(boss, player, huge);
            near(helper, boss, Unfinished.LAST);
        }).thenExecuteAfter(20, () -> helper.assertTrue(boss(helper, fight).phase() == 3 && boss(helper, fight).isHeating(), "the heat was skipped"));
        // Somebody lets go of a valve too early.
        steps = hold(steps, fight, player, 24, 0).thenExecuteAfter(20, () -> {});
        steps = hold(steps, fight, player, 24, 0).thenExecute(() -> helper.assertValueEqual(boss(helper, fight).valvesLeft(), 4, "valves still shut"));
        steps = hold(steps, fight, player, Unfinished.VALVE_TICKS + 4, 0).thenExecute(() -> {
            helper.assertValueEqual(boss(helper, fight).valvesLeft(), 3, "valves still shut");
            helper.assertTrue(at(level, fight, CrucibleArena.VALVES.getFirst()).getValue(CoolantValveBlock.MODE) == CoolantValveBlock.Mode.OPEN, "it does not look open");
        });
        steps = hold(steps, fight, player, Unfinished.VALVE_TICKS + 4, 1, 2, 3).thenExecute(() -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.attack() == Attack.STUNNED && !boss.isHeating(), "it is not helpless but " + boss.attack());
            for (BlockPos valve : CrucibleArena.VALVES) helper.assertTrue(at(level, fight, valve).getValue(CoolantValveBlock.MODE) == CoolantValveBlock.Mode.SHUT, "a valve is not shut");
            strike(boss, player, huge);
            helper.assertTrue(boss.isAlive(), "the last part was skipped");
            near(helper, boss, Unfinished.LAST);
        }).thenWaitUntil(() -> helper.assertValueEqual(boss(helper, fight).phase(), 4, "part of the fight")).thenExecute(() -> {
            helper.assertValueEqual(boss(helper, fight).beams(), 2, "beams");
            limp(boss(helper, fight), player);
        }).thenExecuteAfter(HANDS_GONE, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.hands(level).isEmpty(), "it still has helpers");
            strike(boss, player, huge);
            helper.assertTrue(boss.isDeadOrDying() && fight.state() == Fight.State.WON, "it lives");
            var done = level.getServer().getAdvancements().get(Aetherworks.id("progress/unfinished"));
            helper.assertTrue(done != null && player.getAdvancements().getOrStartProgress(done).isDone(), "no advancement");
        });
        end(helper, steps, player.getUUID());
    }

    private static final int HANDS_GONE = 130;

    private static void near(GameTestHelper helper, Unfinished boss, float share) {
        helper.assertTrue(Math.abs(boss.getHealth() / boss.getMaxHealth() - share) < 0.002, "it has " + boss.getHealth() + " of " + boss.getMaxHealth() + " instead of " + share);
    }

    /** Holds on to valves as the game does it: one use every four ticks. */
    private static GameTestSequence hold(GameTestSequence steps, Fight fight, ServerPlayer player, int ticks, int... valves) {
        for (int i = 0; i < ticks; i += 4) steps = steps.thenExecuteAfter(4, () -> {
            for (int valve : valves) use(player, fight.centre().offset(CrucibleArena.VALVES.get(valve)), ItemStack.EMPTY);
        });
        return steps;
    }

    /** Nobody turns the valves. It boils over, hits everyone, and heats up again later. */
    @GameTest(template = "arena_large", batch = "finale_blast", timeoutTicks = 3000 + CLEARED)
    public static void shutValvesEndInABlast(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        Fight fight = call(helper, ALTAR);
        float[] health = new float[1];
        var steps = toSecond(helper, arrive(helper, fight, player), fight, player).thenExecute(() -> strike(boss(helper, fight), player, 100_000)).thenExecuteAfter(3, () -> {
            helper.assertTrue(boss(helper, fight).isHeating(), "it stays cool");
            // Behind a pillar, which does not help.
            put(player, fight, 16, 0, 16);
        }).thenExecuteAfter(Unfinished.HEAT_TICKS - Attack.BLAST.windup + 2, () -> {
            helper.assertTrue(boss(helper, fight).attack() == Attack.BLAST, "no warning but " + boss(helper, fight).attack());
            boss(helper, fight).hands(crucible(helper)).forEach(Entity::discard);
        }).thenExecuteAfter(Attack.BLAST.windup - 8, () -> {
            player.setHealth(1000);
            health[0] = player.getHealth();
        }).thenWaitUntil(() -> helper.assertFalse(boss(helper, fight).isHeating(), "it still heats up")).thenExecute(() -> {
            float lost = health[0] - player.getHealth();
            helper.assertTrue(lost >= Unfinished.BLAST_DAMAGE * Knob.BOSS_DAMAGE.get() * 0.49, "the blast did " + lost);
            helper.assertTrue(boss(helper, fight).phase() == 3 && boss(helper, fight).attack() != Attack.STUNNED, "it is helpless all the same");
        }).thenWaitUntil(() -> helper.assertTrue(boss(helper, fight).isHeating() && boss(helper, fight).valvesLeft() == 4, "it never heats up again"));
        end(helper, steps, player.getUUID());
    }

    /** Parts of the floor fall and come back as they were, also when the server stops in between or the boss dies. */
    @GameTest(template = "arena_large", batch = "finale_floor", timeoutTicks = 1200 + CLEARED)
    public static void theFloorFallsAndReturns(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        Map<BlockPos, BlockState> whole = new HashMap<>();
        Cow[] cow = new Cow[1];
        var steps = arrive(helper, fight, player).thenExecuteAfter(RISEN, () -> {
            whole.putAll(blocks(level, fight));
            boss(helper, fight).begin(Attack.COLLAPSE);
            Map<BlockPos, BlockState> now = blocks(level, fight);
            long cracked = now.values().stream().filter(s -> s.hasProperty(CrucibleTileBlock.CRACKED) && s.getValue(CrucibleTileBlock.CRACKED)).count();
            helper.assertTrue(now.size() == whole.size() && cracked > 300 && Integer.bitCount(boss(helper, fight).brokenFloor()) == CrucibleArena.SEGMENTS / 3, cracked + " tiles cracked");
        }).thenExecuteAfter(Attack.COLLAPSE.windup + 2, () -> {
            Map<BlockPos, BlockState> now = blocks(level, fight);
            helper.assertTrue(now.size() < whole.size() - 300, "nothing fell");
            whole.keySet().stream().filter(at -> !now.containsKey(at)).forEach(at -> helper.assertTrue(at.getY() == 0 && (boss(helper, fight).brokenFloor() >> CrucibleArena.segment(at.getX(), at.getZ()) & 1) == 1, "fell in the wrong place: " + at));
            // Somebody who hangs in the gap must not end up inside the floor.
            BlockPos gap = whole.keySet().stream().filter(at -> !now.containsKey(at)).findFirst().orElseThrow();
            cow[0] = EntityType.COW.create(level);
            cow[0].setNoAi(true);
            // The boss may strike it meanwhile.
            cow[0].setInvulnerable(true);
            cow[0].setNoGravity(true);
            cow[0].moveTo(Vec3.atBottomCenterOf(fight.centre().offset(gap)).add(0, -0.4, 0));
            level.addFreshEntity(cow[0]);
            restart(helper, fight);
        }).thenExecuteAfter(Unfinished.FALLEN_TICKS + 5, () -> {
            helper.assertTrue(blocks(level, fight).equals(whole), "the floor is not whole again");
            helper.assertTrue(cow[0].getY() >= CrucibleArena.FLOOR + 1, "somebody is stuck in the floor at " + cow[0].position() + " after " + cow[0].tickCount + " ticks, removed " + cow[0].getRemovalReason());
            cow[0].discard();
            boss(helper, fight).begin(Attack.COLLAPSE);
        }).thenExecuteAfter(Attack.COLLAPSE.windup + 5, () -> {
            helper.assertTrue(blocks(level, fight).size() < whole.size() - 300, "nothing fell the second time");
            fell(boss(helper, fight), player);
            helper.assertTrue(blocks(level, fight).keySet().containsAll(whole.keySet()), "the floor stays broken after its death");
        });
        end(helper, steps, player.getUUID());
    }

    /** Whatever the place, a plate comes down there. A beam and a ring can be jumped over, and a pillar stops the beam. */
    @GameTest(template = "arena_large", batch = "finale_nowhere", timeoutTicks = 1200 + CLEARED)
    public static void noPlaceIsSafeFromIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = toSecond(helper, arrive(helper, fight, player), fight, player);
        // In the open, on a pillar, high in the air, on its head, below it, on the rim, at a valve.
        for (Vec3 place : List.of(new Vec3(10, 0, -5), new Vec3(12, 15, 12), new Vec3(5, 40, 5), new Vec3(0, 9, 0), new Vec3(0, 0, 3), new Vec3(-29, 0, 2), new Vec3(0, 0, 26)))
            steps = steps.thenExecute(() -> {
                limp(boss(helper, fight), player);
                put(player, fight, place.x, place.y, place.z);
                player.setHealth(1000);
                player.invulnerableTime = 0;
                boss(helper, fight).begin(Attack.RAIN);
            }).thenExecuteAfter(FallingPlate.WARNING - 3, () -> helper.assertValueEqual(player.getHealth(), 1000f, "health before the plate lands")).thenExecuteAfter(5,
                    () -> helper.assertTrue(player.getHealth() < 1000, "nothing reaches " + place));
        record Case(Attack attack, Vec3 place, boolean hit) {}
        for (Case c : List.of(new Case(Attack.BEAM, new Vec3(16, 0, 0), true), new Case(Attack.BEAM, new Vec3(16, 0, 16), false), new Case(Attack.BEAM, new Vec3(16, 1.1, 0), false), new Case(Attack.BEAM, new Vec3(16, 0.75, 0), false),
                new Case(Attack.PULSE, new Vec3(12, 0, -3), true), new Case(Attack.PULSE, new Vec3(12, 1, -3), false)))
            steps = steps.thenExecute(() -> {
                Unfinished boss = boss(helper, fight);
                limp(boss, player);
                level.getEntitiesOfClass(FallingPlate.class, new AABB(fight.centre()).inflate(64)).forEach(Entity::discard);
                put(player, fight, c.place.x, c.place.y, c.place.z);
                player.setHealth(1000);
                player.invulnerableTime = 0;
                boss.setTarget(player);
                boss.begin(c.attack);
            }).thenExecuteAfter(c.attack.windup - 2, () -> helper.assertValueEqual(player.getHealth(), 1000f, "health while it gathers for " + c.attack)).thenExecuteAfter(c.attack.recovery + 1,
                    () -> helper.assertTrue(player.getHealth() < 1000 == c.hit, c + ", health " + player.getHealth()));
        steps = steps.thenExecute(() -> {
            // From too far away nothing counts, however strong.
            Unfinished boss = boss(helper, fight);
            put(player, fight, Unfinished.REACH + 2, 0, 0);
            float before = boss.getHealth();
            helper.assertTrue(!strike(boss, player, 500) && boss.getHealth() == before, "hurt from afar");
            boss.invulnerableTime = 0;
            put(player, fight, 10, 0, 0);
            helper.assertTrue(strike(boss, player, 5), "no harm from near");
        });
        end(helper, steps, player.getUUID());
    }

    /** A jump on the spot lasts longer than the beam needs to pass, from a little beyond the reach of a sword outwards. */
    @GameTest(template = "arena_large", batch = "finale_jump")
    public static void aJumpClearsTheBeam(GameTestHelper helper) {
        int clear = 0;
        for (double y = 0, speed = 0.42; y >= 0; speed = (speed - 0.08) * 0.98) {
            y += speed;
            if (y > Unfinished.BEAM_HIGH) clear++;
        }
        double turn = Math.toRadians(Unfinished.BEAM_ARC) / Unfinished.BEAM_TICKS, passes = 2 * (Unfinished.BEAM_WIDTH + 0.3) / (turn * 4.5) + 0.5;
        helper.assertTrue(passes <= clear, "the beam needs " + passes + " ticks, a jump lasts " + clear);
        helper.succeed();
    }

    private static void block(ServerPlayer player) {
        player.getCooldowns().removeCooldown(Items.SHIELD);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        // What was blocked before may still push. Towards the middle, from the east.
        player.setDeltaMovement(Vec3.ZERO);
        player.setYRot(90);
        player.startUsingItem(InteractionHand.OFF_HAND);
        for (int i = 0; i < 6; i++) player.doTick();
    }

    /** A shield stops a beam or a ring and is then of no use for a while. Plates and the blast go through it. */
    @GameTest(template = "arena_large", batch = "finale_shield", timeoutTicks = 1000 + CLEARED)
    public static void aShieldIsNoAnswerToEverything(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = toSecond(helper, arrive(helper, fight, player), fight, player);
        for (Attack attack : List.of(Attack.BEAM, Attack.PULSE, Attack.RAIN, Attack.BLAST)) {
            boolean stopped = attack == Attack.BEAM || attack == Attack.PULSE;
            steps = steps.thenExecute(() -> {
                Unfinished boss = boss(helper, fight);
                limp(boss, player);
                level.getEntitiesOfClass(FallingPlate.class, new AABB(fight.centre()).inflate(64)).forEach(Entity::discard);
                put(player, fight, 16, 0, 0);
                block(player);
                player.setHealth(1000);
                player.invulnerableTime = 0;
                helper.assertTrue(player.isBlocking(), "the shield is down");
                boss.setTarget(player);
                boss.begin(attack);
            }).thenExecuteAfter(attack.windup + attack.recovery - 1, () -> {
                helper.assertTrue(player.getHealth() == 1000 == stopped, attack + " against a shield, health " + player.getHealth());
                helper.assertTrue(player.getCooldowns().isOnCooldown(Items.SHIELD) == stopped, attack + ", the shield is " + (stopped ? "still up" : "down"));
            });
        }
        end(helper, steps, player.getUUID());
    }

    /** With full health and murksteel armour nobody dies of one blow, on Challenging and on hard. Each blow comes with a warning. */
    @GameTest(template = "arena_large", batch = "finale_armour", timeoutTicks = 100)
    public static void noBlowKillsAPlayerInMurksteel(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
        GearSet gear = GearSet.MURKSTEEL;
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(gear.helmet.get()));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(gear.chestplate.get()));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(gear.leggings.get()));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(gear.boots.get()));
        player.doTick();
        helper.assertTrue(player.getArmorValue() >= 20, "armour " + player.getArmorValue());
        for (float damage : new float[]{Unfinished.BEAM_DAMAGE, Unfinished.PLATE_DAMAGE, Unfinished.PULSE_DAMAGE, Unfinished.SLAM_DAMAGE, Unfinished.BLAST_DAMAGE}) {
            player.setHealth(20);
            player.invulnerableTime = 0;
            // Half as much again, as on hard. This kind of harm is not raised a second time.
            helper.assertTrue(player.hurt(player.damageSources().source(DamageTypes.FALLING_BLOCK), damage * 1.5f), "no harm");
            helper.assertTrue(player.isAlive() && player.getHealth() > 0, damage + " kills");
        }
        for (Attack attack : List.of(Attack.BEAM, Attack.PULSE, Attack.COLLAPSE, Attack.BLAST)) helper.assertTrue(attack.windup >= 14, attack + " comes without warning");
        helper.assertTrue(UnfinishedHand.LOCK_TICKS >= 14 && FallingPlate.WARNING >= 14, "too short a warning");
        WellmawTests.leave(player);
        helper.succeed();
    }

    /** Two come together, one follows and two come last: all count, and the boss gets more health than the game allows. */
    @GameTest(template = "arena_large", batch = "finale_shares", timeoutTicks = 1200 + CLEARED)
    public static void everyFighterGetsOneShare(GameTestHelper helper) {
        ServerPlayer[] p = new ServerPlayer[5];
        for (int i = 0; i < p.length; i++) p[i] = player(helper, ALTAR.offset(2, 0, i - 2));
        UUID[] ids = java.util.Arrays.stream(p).map(Entity::getUUID).toArray(UUID[]::new);
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        double one = Unfinished.HEALTH * Knob.BOSS_HEALTH.get();
        ServerPlayer[] again = new ServerPlayer[1];
        var steps = arrive(helper, fight, p[0], p[1]).thenExecute(() -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(Math.abs(boss.getMaxHealth() / MobScaling.damageTaken(boss) - 1.4 * one) < 1, "two face " + boss.getMaxHealth() / MobScaling.damageTaken(boss));
            go(fight, p[2], p[3], p[4]);
        }).thenWaitUntil(() -> helper.assertTrue(p[4].level() == level && p[3].level() == level && p[2].level() == level, "latecomers were left behind")).thenExecute(() -> {
            for (ServerPlayer player : p) player.hasChangedDimension();
            Unfinished boss = boss(helper, fight);
            double worth = boss.getMaxHealth() / MobScaling.damageTaken(boss);
            helper.assertTrue(boss.getMaxHealth() <= 1024 && Math.abs(worth - 2.6 * one) < 1, "five face " + worth);
            // One dies, one gives up.
            kill(p[1]);
            use(p[2], fight.centre().offset(CrucibleArena.GATE), ItemStack.EMPTY);
            helper.assertTrue(p[2].level() == level, "the gate is open too early");
            p[2].setShiftKeyDown(true);
            use(p[2], fight.centre().offset(CrucibleArena.GATE), new ItemStack(Items.STICK));
            helper.assertTrue(isHome(helper, p[2], ALTAR), "nobody can give up");
            fell(boss, p[0]);
            helper.assertTrue(fight.state() == Fight.State.WON, "not won");
            helper.assertValueEqual(chests(level, fight).size(), 3, "chests");
            helper.assertTrue(at(level, fight, CrucibleArena.GATE).getValue(CrucibleGateBlock.OPEN), "the gate is shut");
            helper.assertValueEqual(count(CrucibleData.of(level.getServer()).owedTo(ids[1]), PartItems.GODSPARK.get()), 1, "godsparks that wait for the dead");
            // Nobody opens the chest of another, and nobody opens their own twice.
            for (int round = 0; round < 2; round++) for (BlockPos chest : chests(level, fight)) use(p[0], chest, ItemStack.EMPTY);
            assertShare(helper, p[0], 1, "the first");
            assertShare(helper, p[3], 0, "one who has not opened a chest");
            for (BlockPos chest : chests(level, fight)) use(p[3], chest, ItemStack.EMPTY);
            assertShare(helper, p[3], 1, "a latecomer");
            // This one leaves without looking.
            use(p[4], fight.centre().offset(CrucibleArena.GATE), ItemStack.EMPTY);
            helper.assertTrue(isHome(helper, p[4], ALTAR), "the gate does not lead home");
            assertShare(helper, p[4], 1, "one who left the chest shut");
            again[0] = respawn(p[1]);
        }).thenExecuteAfter(30, () -> {
            assertShare(helper, again[0], 1, "the dead");
            assertShare(helper, p[2], 0, "one who gave up");
            assertShare(helper, p[0], 1, "the first, later");
        });
        end(helper, steps, ids);
    }

    /** Whether creatures drop anything in this world says nothing about who won. */
    @GameTest(template = "arena_large", batch = "finale_no_loot", timeoutTicks = BUILT + CLEARED)
    public static void theVictoryCountsWithoutMobLoot(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player).thenExecuteAfter(RISEN, () -> {
            var rule = level.getGameRules().getRule(GameRules.RULE_DOMOBLOOT);
            boolean was = rule.get();
            rule.set(false, level.getServer());
            try {
                fell(boss(helper, fight), player);
            } finally {
                rule.set(was, level.getServer());
            }
            helper.assertTrue(fight.state() == Fight.State.WON, "not won");
            helper.assertTrue(at(level, fight, CrucibleArena.GATE).getValue(CrucibleGateBlock.OPEN), "the gate is shut");
            for (BlockPos chest : chests(level, fight)) use(player, chest, ItemStack.EMPTY);
            assertShare(helper, player, 1, "the winner");
        });
        end(helper, steps, player.getUUID());
    }

    // ---- What people carry ----

    /** The dead get back everything, once, and cannot return to the same fight. */
    @GameTest(template = "arena_large", batch = "finale_death", timeoutTicks = 800 + CLEARED)
    public static void theDeadKeepTheirThings(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2)), friend = player(helper, ALTAR.west(2));
        UUID id = player.getUUID();
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        ServerPlayer[] again = new ServerPlayer[1];
        var steps = arrive(helper, fight, player, friend).thenExecute(() -> {
            player.getInventory().add(new ItemStack(Items.DIAMOND, 37));
            player.getInventory().add(new ItemStack(GearSet.MURKSTEEL.sword.get()));
            player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            player.giveExperienceLevels(5);
            kill(player);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(fight.centre()).inflate(64)).isEmpty(), "things lie on the floor");
            helper.assertValueEqual(count(CrucibleData.of(level.getServer()).owedTo(id), Items.DIAMOND), 37, "diamonds that wait");
        }).thenExecuteAfter(30, () -> {
            helper.assertValueEqual(count(CrucibleData.of(level.getServer()).owedTo(id), Items.DIAMOND), 37, "diamonds that wait for somebody who is still dead");
            again[0] = respawn(player);
        }).thenExecuteAfter(30, () -> {
            ServerPlayer back = again[0];
            helper.assertTrue(back.level() != level, "back in the Crucible");
            helper.assertTrue(count(back, Items.DIAMOND) == 37 && count(back, GearSet.MURKSTEEL.sword.get()) == 1 && count(back, Items.IRON_HELMET) == 1, "came back with " + back.getInventory().items);
            helper.assertTrue(back.totalExperience == 35 && CrucibleData.of(level.getServer()).owedTo(id).isEmpty(), "experience " + back.totalExperience);
            back.teleportTo(helper.getLevel(), friend.getX(), friend.getY(), friend.getZ(), 0, 0);
            BlockPos altar = helper.absolutePos(ALTAR);
            back.teleportTo(helper.getLevel(), altar.getX() + 2, altar.getY(), altar.getZ(), 0, 0);
            Crucible.answer(back, fight.id, true);
        }).thenExecuteAfter(40, () -> {
            helper.assertTrue(again[0].level() != level && friend.level() == level, "went back into the same fight");
            helper.assertValueEqual(count(again[0], Items.DIAMOND), 37, "diamonds in the end");
        });
        end(helper, steps, id, friend.getUUID());
    }

    /** With the switch off, or when a grave has taken them, nothing is given twice. What lies about goes to the altar when the fight is over. */
    @GameTest(template = "arena_large", batch = "finale_graves", timeoutTicks = 800 + 2 * CLEARED)
    public static void nothingIsGivenTwiceOrLost(GameTestHelper helper) {
        ServerPlayer first = player(helper, ALTAR.east(2)), second = player(helper, ALTAR.west(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        Consumer<LivingDropsEvent> grave = event -> {
            if (event.getEntity() == second) event.setCanceled(true);
        };
        boolean was = AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.get();
        var steps = arrive(helper, fight, first, second).thenExecute(() -> {
            second.getInventory().add(new ItemStack(Items.EMERALD, 9));
            first.getInventory().add(new ItemStack(Items.DIAMOND, 11));
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, LivingDropsEvent.class, grave);
            try {
                kill(second);
                AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.set(false);
                kill(first);
            } finally {
                AetherConfig.KEEP_ITEMS_IN_CRUCIBLE.set(was);
                NeoForge.EVENT_BUS.unregister(grave);
            }
            CrucibleData data = CrucibleData.of(level.getServer());
            List<ItemEntity> lie = level.getEntitiesOfClass(ItemEntity.class, CrucibleArena.area(fight.centre()));
            // This age never changes.
            helper.assertTrue(!lie.isEmpty() && lie.stream().allMatch(e -> e.getAge() == Short.MIN_VALUE), "what lies there vanishes after a while: " + lie);
            helper.assertTrue(data.owedTo(first.getUUID()).isEmpty() && data.owedTo(second.getUUID()).isEmpty(), "somebody else has these things already");
            Cow cow = EntityType.COW.create(level);
            cow.moveTo(Vec3.atBottomCenterOf(fight.centre().offset(4, 1, 20)));
            level.addFreshEntity(cow);
        }).thenWaitUntil(() -> helper.assertTrue(Crucible.fights(level.getServer()).isEmpty(), "still in use")).thenExecuteAfter(40, () -> {
            var box = new AABB(helper.absolutePos(ALTAR)).inflate(10);
            int diamonds = helper.getLevel().getEntitiesOfClass(ItemEntity.class, box, e -> e.getItem().is(Items.DIAMOND)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertValueEqual(diamonds, 11, "diamonds beside the altar");
            helper.assertValueEqual(helper.getLevel().getEntitiesOfClass(Cow.class, box).size(), 1, "cows beside the altar");
            helper.assertTrue(onAltar(helper, ALTAR).isEmpty(), "a fight that was lost gives the key back");
        });
        end(helper, steps, first.getUUID(), second.getUUID());
    }

    // ---- Coming and going ----

    /** Whoever loses the connection finds the fight as it was, or the way home when it is over. */
    @GameTest(template = "arena_large", batch = "finale_logout", timeoutTicks = 1000 + 2 * CLEARED)
    public static void loggingOutTrapsNobody(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        ServerPlayer[] now = {player};
        Vec3[] home = new Vec3[1];
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            player.getInventory().add(new ItemStack(Items.DIAMOND, 5));
            WellmawTests.leave(player);
        }).thenExecuteAfter(60, () -> now[0] = comeBack(helper, player.getGameProfile())).thenExecuteAfter(20, () -> {
            helper.assertTrue(now[0].level() == level && fight.has(now[0].getUUID()) && fight.state() == Fight.State.FIGHTING && boss(helper, fight).isAlive(), "the fight did not wait");
            WellmawTests.leave(now[0]);
        }).thenWaitUntil(() -> helper.assertTrue(Crucible.fights(level.getServer()).isEmpty(), "the fight goes on without anybody")).thenExecute(() -> now[0] = comeBack(helper, player.getGameProfile()))
                .thenExecuteAfter(15, () -> {
                    helper.assertTrue(isHome(helper, now[0], ALTAR), "not home but at " + now[0].position() + " in " + now[0].level().dimension().location());
                    helper.assertValueEqual(count(now[0], Items.DIAMOND), 5, "diamonds");
                });
        end(helper, steps, player.getUUID());
    }

    /** As if the server had stopped and started: everything is written and read again. */
    private static void restart(GameTestHelper helper, Fight fight) {
        ServerLevel level = crucible(helper);
        MinecraftServer server = level.getServer();
        CompoundTag data = CrucibleData.of(server).save(new CompoundTag(), server.registryAccess());
        CrucibleData loaded = CrucibleData.load(data, server.registryAccess());
        helper.assertTrue(loaded.save(new CompoundTag(), server.registryAccess()).equals(data), "saving and loading changes the fights");
        server.overworld().getDataStorage().set(SAVED, loaded);
        for (Entity e : java.util.stream.Stream.concat(boss(helper, fight).hands(level).stream(), java.util.stream.Stream.of(boss(helper, fight))).toList()) {
            CompoundTag tag = new CompoundTag();
            helper.assertTrue(e.save(tag), "it is not saved");
            e.discard();
            level.addFreshEntity(EntityType.loadEntityRecursive(tag, level, x -> x));
        }
    }

    private static Fight current(GameTestHelper helper, Fight fight) {
        return CrucibleData.of(helper.getLevel().getServer()).get(fight.id);
    }

    @GameTest(template = "arena_large", batch = "finale_restart", timeoutTicks = 1200 + CLEARED)
    public static void fightsSurviveARestart(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        float[] health = new float[1];
        var steps = toSecond(helper, arrive(helper, fight, player), fight, player).thenExecute(() -> {
            Unfinished boss = boss(helper, fight);
            boss.setEssence(Essence.TERRA);
            strike(boss, player, 80);
            health[0] = boss.getHealth();
            restart(helper, fight);
        }).thenExecuteAfter(3, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.phase() == 2 && boss.essence() == Essence.TERRA && boss.getHealth() == health[0] && boss.fighters().contains(player.getUUID()) && fight.centre().equals(boss.arena()), "it forgot the second part");
            helper.assertTrue(player.level() == level && current(helper, fight) != fight && current(helper, fight).has(player.getUUID()), "the player was forgotten");
            helper.assertValueEqual(boss.hands(level).size(), 2, "hands");
            strike(boss, player, 100_000);
        }).thenExecuteAfter(3, () -> {});
        steps = hold(steps, fight, player, Unfinished.VALVE_TICKS + 4, 2).thenExecute(() -> {
            helper.assertValueEqual(boss(helper, fight).valvesLeft(), 3, "valves before");
            restart(helper, fight);
        }).thenExecuteAfter(25, () -> {
            helper.assertTrue(boss(helper, fight).phase() == 3 && boss(helper, fight).isHeating() && boss(helper, fight).valvesLeft() == 3, "it forgot the valves");
            helper.assertTrue(at(level, fight, CrucibleArena.VALVES.get(2)).getValue(CoolantValveBlock.MODE) == CoolantValveBlock.Mode.OPEN, "the valve looks shut");
            fell(boss(helper, fight), player);
            // The spoils wait through a restart too, and still come once.
            MinecraftServer server = level.getServer();
            server.overworld().getDataStorage().set(SAVED, CrucibleData.load(CrucibleData.of(server).save(new CompoundTag(), server.registryAccess()), server.registryAccess()));
            helper.assertTrue(current(helper, fight).state() == Fight.State.WON, "it forgot who won");
            for (int i = 0; i < 2; i++) for (BlockPos chest : chests(level, fight)) use(player, chest, ItemStack.EMPTY);
            assertShare(helper, player, 1, "the winner");
        });
        end(helper, steps, player.getUUID());
    }

    /** After a restart the fight waits longer, and the key comes back if nobody does. For the dead it does not wait. */
    @GameTest(template = "arena_large", batch = "finale_resumed", timeoutTicks = 1500 + 3 * CLEARED)
    public static void aRestartDoesNotCostTheKey(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        MinecraftServer server = helper.getLevel().getServer();
        Fight fight = call(helper, ALTAR);
        ServerPlayer[] now = new ServerPlayer[1];
        Fight[] next = new Fight[1];
        var steps = arrive(helper, fight, player).thenExecute(() -> {
            WellmawTests.leave(player);
            restart(helper, fight);
        }).thenExecuteAfter(Crucible.EMPTY_TICKS + 60, () -> {
            helper.assertTrue(current(helper, fight) != null && current(helper, fight).state() == Fight.State.FIGHTING, "it did not wait");
            // The rest of the five minutes.
            try {
                var empty = Fight.class.getDeclaredField("empty");
                empty.setAccessible(true);
                empty.setInt(current(helper, fight), Crucible.RESUME_TICKS - 5);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }).thenWaitUntil(() -> helper.assertTrue(onAltar(helper, ALTAR).is(FinaleContent.CRUCIBLE_KEY), "no key")).thenWaitUntil(() -> helper.assertTrue(Crucible.fights(server).isEmpty(), "still in use"))
                .thenExecute(() -> now[0] = comeBack(helper, player.getGameProfile())).thenExecuteAfter(15, () -> {
                    helper.assertTrue(isHome(helper, now[0], ALTAR), "not home");
                    now[0].hasChangedDimension();
                    helper.<AltarBlockEntity>getBlockEntity(ALTAR).setItem(ItemStack.EMPTY);
                    next[0] = call(helper, ALTAR);
                    go(next[0], now[0]);
                }).thenWaitUntil(() -> helper.assertTrue(now[0].level() == crucible(helper), "did not go")).thenExecuteAfter(5, () -> {
                    now[0].hasChangedDimension();
                    kill(now[0]);
                    restart(helper, next[0]);
                }).thenExecuteAfter(Crucible.EMPTY_TICKS + 20, () -> helper.assertTrue(current(helper, next[0]) == null || current(helper, next[0]).state() == Fight.State.CLEARING, "it waits for the dead"))
                .thenWaitUntil(() -> helper.assertTrue(Crucible.fights(server).isEmpty(), "still in use")).thenExecuteAfter(30, () -> helper.assertTrue(onAltar(helper, ALTAR).isEmpty(), "a fight that was lost gives the key back"));
        end(helper, steps, player.getUUID());
    }

    /** If something takes the boss away, or the world turns peaceful, nobody is stuck and the key is not lost. */
    @GameTest(template = "arena_large", batch = "finale_vanished", timeoutTicks = 1000 + 2 * CLEARED)
    public static void aFightWithoutABossGivesTheKeyBack(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        MinecraftServer server = helper.getLevel().getServer();
        Difficulty was = helper.getLevel().getDifficulty();
        helper.testInfo.addListener(new GameTestListener() {
            @Override public void testFailed(GameTestInfo info, GameTestRunner runner) { server.setDifficulty(was, true); }
            @Override public void testStructureLoaded(GameTestInfo info) {}
            @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
            @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
        });
        Fight fight = call(helper, ALTAR);
        Fight[] next = new Fight[1];
        var steps = arrive(helper, fight, player).thenExecuteAfter(20, () -> boss(helper, fight).discard()).thenWaitUntil(() -> helper.assertTrue(onAltar(helper, ALTAR).is(FinaleContent.CRUCIBLE_KEY), "no key"))
                .thenExecute(() -> helper.assertTrue(isHome(helper, player, ALTAR), "still there")).thenWaitUntil(() -> helper.assertTrue(Crucible.fights(server).isEmpty(), "still in use")).thenExecute(() -> {
                    player.hasChangedDimension();
                    helper.<AltarBlockEntity>getBlockEntity(ALTAR).setItem(ItemStack.EMPTY);
                    next[0] = call(helper, ALTAR);
                    go(next[0], player);
                }).thenWaitUntil(() -> helper.assertTrue(player.level() == crucible(helper), "did not go")).thenExecuteAfter(10, () -> server.setDifficulty(Difficulty.PEACEFUL, true))
                .thenWaitUntil(() -> helper.assertTrue(onAltar(helper, ALTAR).is(FinaleContent.CRUCIBLE_KEY), "no key in peace")).thenExecute(() -> {
                    server.setDifficulty(was, true);
                    helper.assertTrue(isHome(helper, player, ALTAR), "still there in peace");
                });
        end(helper, steps, player.getUUID());
    }

    /** One that somebody calls with an egg changes no block, and its share lies there for whoever fought it. */
    @GameTest(template = "arena_large", batch = "finale_egg", timeoutTicks = 400)
    public static void outsideTheCrucibleItIsHarmlessToTheLand(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(4, 2, 4));
        ServerLevel level = helper.getLevel();
        Unfinished boss = FinaleMobContent.UNFINISHED.get().create(level);
        boss.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(ALTAR)));
        level.addFreshEntity(boss);
        Map<BlockPos, BlockState> before = new HashMap<>();
        BlockPos middle = helper.absolutePos(ALTAR);
        for (BlockPos at : BlockPos.betweenClosed(middle.offset(-24, -4, -24), middle.offset(24, 3, 24))) before.put(at.immutable(), level.getBlockState(at));
        helper.startSequence().thenExecuteAfter(5, () -> boss.begin(Attack.COLLAPSE)).thenExecuteAfter(Attack.COLLAPSE.windup + 10, () -> {
            before.forEach((at, state) -> helper.assertTrue(level.getBlockState(at) == state, "changed " + at));
            boss.joined(player);
            fell(boss, player);
            int plates = level.getEntitiesOfClass(ItemEntity.class, new AABB(middle).inflate(20), e -> e.getItem().is(PartItems.UNFINISHED_PLATE)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            helper.assertValueEqual(plates, 6, "plates");
            boss.hands(level).forEach(Entity::discard);
            boss.discard();
            WellmawTests.leave(player);
            level.getEntitiesOfClass(Entity.class, new AABB(middle).inflate(24), e -> e instanceof ItemEntity || e instanceof UnfinishedHand || e instanceof net.minecraft.world.entity.ExperienceOrb).forEach(Entity::discard);
        }).thenSucceed();
    }

    /** What effects of other mods do to creatures with little health left: no harm at all, only the end. */
    private static void finishOff(LivingEntity victim, ServerPlayer player) {
        victim.setHealth(0);
        victim.die(player.damageSources().playerAttack(player));
    }

    /** Neither the hands nor an unfinished fight can be ended by something that kills without harm. */
    @GameTest(template = "arena_large", batch = "finale_execute", timeoutTicks = 700 + CLEARED)
    public static void nothingFinishesItOffTooEarly(GameTestHelper helper) {
        ServerPlayer player = player(helper, ALTAR.east(2));
        ServerLevel level = crucible(helper);
        Fight fight = call(helper, ALTAR);
        var steps = arrive(helper, fight, player).thenExecuteAfter(RISEN + 5, () -> {
            Unfinished boss = boss(helper, fight);
            finishOff(boss, player);
            helper.assertTrue(boss.isAlive() && boss.getHealth() == boss.getMaxHealth(), "it was finished off while it is shut");
            UnfinishedHand hand = boss.hands(level).getFirst();
            strike(hand, player, 100_000);
            // A limp one has almost no health, so such effects always reach it.
            finishOff(hand, player);
            helper.assertTrue(hand.isLimp() && hand.isAlive(), "the limp hand died");
            finishOff(boss.hands(level).getLast(), player);
            helper.assertTrue(boss.hands(level).size() == 2 && boss.hands(level).stream().allMatch(UnfinishedHand::isLimp), "the other hand is not limp");
        }).thenExecuteAfter(3, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertTrue(boss.attack() == Attack.OPEN, "not open");
            finishOff(boss, player);
            helper.assertTrue(boss.isAlive() && boss.getHealth() == boss.getMaxHealth(), "it was finished off in the first part");
            strike(boss, player, 100_000);
        }).thenExecuteAfter(3, () -> {
            Unfinished boss = boss(helper, fight);
            helper.assertValueEqual(boss.phase(), 2, "part of the fight");
            finishOff(boss, player);
            near(helper, boss, Unfinished.SECOND);
            UnfinishedHand hand = boss.hands(level).getFirst();
            hand.kill();
            helper.assertTrue(hand.isDeadOrDying(), "the command does not kill a hand");
            boss.kill();
            helper.assertTrue(boss.isDeadOrDying() && fight.state() == Fight.State.WON, "the command does not kill it");
        });
        end(helper, steps, player.getUUID());
    }

    /** It leaves players in creative mode alone, but it does not heal while they strike it. */
    @GameTest(template = "arena_large", batch = "finale_egg_creative", timeoutTicks = 1300)
    public static void itDoesNotHealFromCreativePlayersWhoFightIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, new BlockPos(4, 2, 4));
        player.setGameMode(GameType.CREATIVE);
        ServerLevel level = helper.getLevel();
        Unfinished boss = FinaleMobContent.UNFINISHED.get().create(level);
        boss.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(ALTAR)));
        level.addFreshEntity(boss);
        float[] left = new float[1];
        helper.startSequence().thenExecuteAfter(Unfinished.RESET_TICKS + 40, () -> limp(boss, player)).thenExecuteAfter(3, () -> {
            helper.assertTrue(strike(boss, player, 50), "no harm");
            left[0] = boss.getHealth();
            helper.assertTrue(left[0] < boss.getMaxHealth(), "it has all its health");
        }).thenExecuteAfter(100, () -> helper.assertValueEqual(boss.getHealth(), left[0], "health while it is fought"))
        .thenExecuteAfter(Unfinished.RESET_TICKS, () -> {
            helper.assertValueEqual(boss.getHealth(), boss.getMaxHealth(), "health after it was left alone");
            boss.hands(level).forEach(Entity::discard);
            boss.discard();
            WellmawTests.leave(player);
        }).thenSucceed();
    }

    private FinaleTests() {}
}
