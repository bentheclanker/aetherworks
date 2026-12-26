package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.compat.farwritten.RiftBook;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.equipment.GearSet;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.fluid.ModFluids;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeGenerator;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.registry.ModItems;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.PedestalBlockEntity;
import com.aetherworks.ritual.RitualContent;
import com.aetherworks.tarnish.QuietLanternBlockEntity;
import com.aetherworks.tarnish.RiftGround;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishHazards;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.tarnish.Updraught;
import com.aetherworks.tarnish.world.LastWell;
import com.aetherworks.tarnish.world.TarnishWorld;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** The rift, the land of the Tarnish and its structures. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class TarnishTests {
    private static final BlockPos ALTAR = new BlockPos(8, 2, 8);
    private static final int[][] RING = {{-2, -2}, {0, -2}, {2, -2}, {2, 0}, {2, 2}, {0, 2}, {-2, 2}, {-2, 0}};
    private static final int SETTLE = 5, RITUAL = 110, SEARCH = 600;

    // ---- Help ----

    private static ServerLevel tarnish(GameTestHelper helper) {
        return TestTarnish.open(helper.getLevel().getServer());
    }

    private static BlockPos node(GameTestHelper helper, NodeType type) {
        BlockPos at = ALTAR.offset(0, 3, -3);
        helper.setBlock(at, NodeFeatureContent.NODE.get());
        helper.<NodeBlockEntity>getBlockEntity(at).setContents(new NodeContents(type, List.of(20, 20, 20, 20, 20, 20), 1200, 1200, false));
        return at;
    }

    private static void clear(GameTestHelper helper) {
        for (NodeBlockEntity node : NodeIndex.within(helper.getLevel(), helper.absolutePos(ALTAR), 48)) helper.getLevel().setBlockAndUpdate(node.getBlockPos(), Blocks.AIR.defaultBlockState());
        TarnishTesting.closeAll(helper.getLevel().getServer());
    }

    private static AltarBlockEntity altar(GameTestHelper helper) {
        RitualRecipe recipe = (RitualRecipe) helper.getLevel().getRecipeManager().byKey(Aetherworks.id("open_rift")).orElseThrow().value();
        helper.setBlock(ALTAR, RitualContent.ALTAR.get());
        AltarBlockEntity altar = helper.getBlockEntity(ALTAR);
        altar.setItem(recipe.center().getItems()[0].copyWithCount(1));
        for (int i = 0; i < recipe.pedestals().size(); i++) {
            BlockPos at = ALTAR.offset(RING[i][0], 0, RING[i][1]);
            helper.setBlock(at, RitualContent.PEDESTAL.get());
            helper.<PedestalBlockEntity>getBlockEntity(at).setItem(recipe.pedestals().get(i).getItems()[0].copyWithCount(1));
        }
        return altar;
    }

    /** As GameTestHelper.makeMockServerPlayerInLevel, but other mods may send this player their packets. */
    private static ServerPlayer player(GameTestHelper helper, ServerLevel level, BlockPos at) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "tarnish-tester"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        // As the client does once it has loaded, and a few seconds later.
        player.hasChangedDimension();
        try {
            var invulnerable = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            invulnerable.setAccessible(true);
            invulnerable.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return player;
    }

    private static void leave(ServerPlayer... players) {
        for (ServerPlayer player : players) player.server.getPlayerList().remove(player);
    }

    /**
     * The test world is kept between runs, so each run looks at land that was never made before. Otherwise the land of
     * an older version would be tested.
     */
    private static final ChunkPos START = new ChunkPos(ThreadLocalRandom.current().nextInt(-3000, 3000) * 4, ThreadLocalRandom.current().nextInt(-3000, 3000) * 4);

    /** Middle of a chunk of this biome, with nothing but it around. The land there is made if it is not yet. */
    private static BlockPos find(ServerLevel level, ResourceKey<Biome> biome) {
        BiomeSource source = level.getChunkSource().getGenerator().getBiomeSource();
        var sampler = level.getChunkSource().randomState().sampler();
        for (int radius = 0; radius < 200; radius++) for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
            int bx = START.getMinBlockX() + x * 64 + 8, bz = START.getMinBlockZ() + z * 64 + 8;
            boolean all = true;
            for (int dx = -24; dx <= 24 && all; dx += 12) for (int dz = -24; dz <= 24 && all; dz += 12) all = source.getNoiseBiome(bx + dx >> 2, 16, bz + dz >> 2, sampler).is(biome);
            if (!all) continue;
            level.getChunk(bx >> 4, bz >> 4);
            return new BlockPos(bx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz), bz);
        }
        throw new IllegalStateException("no " + biome.location() + " anywhere");
    }

    /** A bare floor high above the land, open to the sky. */
    private static BlockPos stage(ServerLevel level, ResourceKey<Biome> biome) {
        BlockPos at = find(level, biome).atY(180);
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, -1, 2))) level.setBlockAndUpdate(pos, TarnishContent.TARNSTONE_BRICKS.get().defaultBlockState());
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-2, 0, -2), at.offset(2, 8, 2))) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        return at;
    }

    private static Structure structure(ServerLevel level, String id) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(ResourceKey.create(Registries.STRUCTURE, Aetherworks.id(id)));
    }

    /** Puts a structure where it stands, as /place does. */
    private static StructureStart place(ServerLevel level, String id, ChunkPos chunk) {
        var generator = level.getChunkSource().getGenerator();
        StructureStart start = structure(level, id).generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(),
                level.getSeed(), chunk, 0, level, b -> true);
        if (!start.isValid()) return start;
        BoundingBox box = start.getBoundingBox();
        ChunkPos from = new ChunkPos(SectionPos.blockToSectionCoord(box.minX()), SectionPos.blockToSectionCoord(box.minZ())), to = new ChunkPos(SectionPos.blockToSectionCoord(box.maxX()), SectionPos.blockToSectionCoord(box.maxZ()));
        ChunkPos.rangeClosed(from, to).forEach(c -> level.getChunk(c.x, c.z));
        ChunkPos.rangeClosed(from, to).forEach(c -> start.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c));
        return start;
    }

    private static int count(ServerLevel level, BoundingBox box, Predicate<BlockState> which) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) if (which.test(level.getBlockState(pos))) count++;
        return count;
    }

    // ---- The rift ----

    /** The far end is made in the background, which takes real time, while tests run many ticks in a second. So the limit is high. */
    @GameTest(template = "arena_large", batch = "tarnish_ritual", timeoutTicks = 24_000)
    public static void ritualOpensAWayThereAndBack(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        clear(helper);
        AltarBlockEntity altar = altar(helper);
        BlockPos nodeAt = node(helper, NodeType.STABLE);
        helper.startSequence().thenExecuteAfter(SETTLE, () -> {
            altar.start();
            helper.assertFalse(altar.isActive(), "the ritual runs without a Tainted node");
            node(helper, NodeType.TAINTED);
            for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 16, 3, 16)) if (helper.getBlockState(pos).isAir() && (pos.getX() + pos.getZ()) % 2 == 0) helper.setBlock(pos, Blocks.STONE);
            altar.start();
            helper.assertFalse(altar.isActive(), "the ritual runs without room for a rift");
            for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 16, 3, 16)) if (helper.getBlockState(pos).is(Blocks.STONE)) helper.setBlock(pos, Blocks.AIR);
            String said = altar.start().getString();
            helper.assertTrue(altar.isActive(), "the ritual did not start: " + said);
        }).thenExecuteAfter(RITUAL, () -> {
            helper.assertFalse(altar.isActive(), "the ritual did not end");
            helper.assertTrue(altar.item().isEmpty(), "the anchor was not used up");
            helper.assertTrue(TarnishTesting.entrance(tarnish.getServer()) != null, "no rift was made");
        }).thenWaitUntil(() -> helper.assertTrue(TarnishTesting.isOpen(helper.getLevel(), TarnishTesting.entrance(tarnish.getServer())), "the rift is not open yet"))
                .thenExecute(() -> {
                    BlockPos entrance = TarnishTesting.entrance(tarnish.getServer()), exit = TarnishTesting.exit(tarnish.getServer());
                    double dx = exit.getX() - entrance.getX(), dz = exit.getZ() - entrance.getZ();
                    helper.assertTrue(Math.sqrt(dx * dx + dz * dz) <= 64 + 24, "the far end is " + dx + ", " + dz + " away");
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos out = exit.relative(side);
                        helper.assertTrue(RiftGround.canStand(tarnish, out) || RiftGround.canStand(tarnish, out.above()) || RiftGround.canStand(tarnish, out.below()), "no way out of the far end to the " + side);
                    }
                    for (BlockPos half : List.of(entrance, entrance.above())) helper.assertTrue(helper.getLevel().getBlockState(half).is(TarnishContent.RIFT.get()), "half of the rift is missing");

                    ServerPlayer player = player(helper, helper.getLevel(), entrance);
                    travel(helper, player, helper.getLevel(), entrance);
                    helper.assertTrue(player.level() == tarnish && player.blockPosition().equals(exit), "arrived at " + player.level().dimension().location() + " " + player.blockPosition());
                    helper.assertTrue(player.isOnPortalCooldown(), "the traveller would be sent straight back");
                    // The way back works even while the entrance sleeps.
                    helper.setBlock(nodeAt, Blocks.AIR);
                    TarnishTesting.checkNode(helper.getLevel(), entrance);
                    helper.assertFalse(TarnishTesting.isOpen(helper.getLevel(), entrance), "the rift is open without its node");
                    helper.assertTrue(TarnishTesting.destination(helper.getLevel(), entrance, player) == null, "a dormant rift can be passed");
                    travel(helper, player, tarnish, exit);
                    helper.assertTrue(player.level() == helper.getLevel() && player.blockPosition().equals(entrance), "came back to " + player.blockPosition());
                    leave(player);
                    node(helper, NodeType.TAINTED);
                }).thenExecuteAfter(SETTLE, () -> {
                    BlockPos entrance = TarnishTesting.entrance(tarnish.getServer());
                    TarnishTesting.checkNode(helper.getLevel(), entrance);
                    helper.assertTrue(TarnishTesting.isOpen(helper.getLevel(), entrance), "the rift does not wake up again");
                    clear(helper);
                }).thenSucceed();
    }

    private static void travel(GameTestHelper helper, ServerPlayer player, ServerLevel level, BlockPos rift) {
        DimensionTransition way = TarnishTesting.destination(level, rift, player);
        helper.assertTrue(way != null, "the rift at " + rift + " refuses a player");
        player.changeDimension(way);
    }

    /** Opens a rift without the ritual and waits for the far end. */
    private static void openRift(GameTestHelper helper, BiConsumer<BlockPos, BlockPos> then) {
        ServerLevel tarnish = tarnish(helper);
        clear(helper);
        BlockPos at = helper.absolutePos(new BlockPos(12, 2, 8));
        helper.startSequence().thenExecuteAfter(SETTLE, () -> {
            node(helper, NodeType.TAINTED);
            // Tests run faster than land is made, so the land is there before.
            ChunkPos.rangeClosed(new ChunkPos(at), 2).forEach(c -> tarnish.getChunk(c.x, c.z));
            TarnishTesting.open(helper.getLevel(), at);
        }).thenWaitUntil(() -> helper.assertTrue(TarnishTesting.isOpen(helper.getLevel(), at), "the rift is not open yet")).thenExecute(() -> {
            then.accept(at, TarnishTesting.exit(tarnish.getServer()));
            clear(helper);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "tarnish_gone", timeoutTicks = SEARCH)
    public static void nobodyIsTrappedWhenTheEntranceIsGone(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        openRift(helper, (entrance, exit) -> {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = player(helper, tarnish, exit);
            level.setBlockAndUpdate(entrance, Blocks.AIR.defaultBlockState());
            helper.assertTrue(level.getBlockState(entrance.above()).isAir(), "the upper half stayed");
            travel(helper, player, tarnish, exit);
            helper.assertTrue(player.level() == level && player.blockPosition().equals(entrance), "came back to " + player.blockPosition() + " instead of " + entrance);
            // Built over: somewhere beside it.
            for (BlockPos pos : BlockPos.betweenClosed(entrance.offset(-1, 0, -1), entrance.offset(1, 3, 1))) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
            player.teleportTo(tarnish, exit.getX() + 0.5, exit.getY(), exit.getZ() + 0.5, 0, 0);
            travel(helper, player, tarnish, exit);
            helper.assertTrue(player.level() == level && player.blockPosition().distSqr(entrance) < 200 && level.noCollision(player), "came back into a wall at " + player.blockPosition());
            // No place at all: to the spawn.
            DimensionTransition spawn = TarnishTesting.home(player, GlobalPos.of(level.dimension(), entrance.atY(level.getMaxBuildHeight() - 12)));
            helper.assertTrue(spawn != null, "there is no way home");
            leave(player);
        });
    }

    @GameTest(template = "arena_large", batch = "tarnish_washed", timeoutTicks = SEARCH)
    public static void fluidsDoNotWashARiftAway(GameTestHelper helper) {
        tarnish(helper);
        openRift(helper, (entrance, exit) -> {
            ServerLevel level = helper.getLevel();
            for (Fluid fluid : List.of(Fluids.WATER, Fluids.LAVA)) {
                String name = BuiltInRegistries.FLUID.getKey(fluid).toString();
                for (BlockPos half : List.of(entrance, entrance.above())) {
                    helper.assertFalse(((BucketItem) fluid.getBucket()).emptyContents(null, level, half, null), "a bucket of " + name + " can be emptied into a rift");
                    assertWhole(helper, level, entrance, "a bucket of " + name);
                    // As dispensers and the tools of other mods do.
                    FluidTank tank = new FluidTank(1000);
                    tank.setFluid(new FluidStack(fluid, 1000));
                    helper.assertFalse(FluidUtil.tryPlaceFluid(null, level, InteractionHand.MAIN_HAND, half, tank, tank.getFluid().copy()), name + " can be poured into a rift");
                    helper.assertValueEqual(tank.getFluidAmount(), 1000, "fluid that is left");
                    assertWhole(helper, level, entrance, "poured " + name);
                }
                for (BlockPos from : List.of(entrance.above(2), entrance.above().west(), entrance.west())) {
                    level.setBlockAndUpdate(from, fluid.defaultFluidState().createLegacyBlock());
                    level.getFluidState(from).tick(level, from);
                    assertWhole(helper, level, entrance, "flowing " + name);
                }
                for (BlockPos pos : BlockPos.betweenClosed(entrance.offset(-3, 0, -3), entrance.offset(3, 3, 3))) if (level.getBlockState(pos).liquid()) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        });
    }

    private static void assertWhole(GameTestHelper helper, ServerLevel level, BlockPos rift, String what) {
        for (BlockPos half : List.of(rift, rift.above())) helper.assertTrue(level.getBlockState(half).is(TarnishContent.RIFT.get()), what + " took a rift away");
    }

    @GameTest(template = "arena_large", batch = "tarnish_corner", timeoutTicks = RITUAL + 200)
    public static void theRitualFindsRoomInACorner(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        clear(helper);
        AltarBlockEntity altar = altar(helper);
        node(helper, NodeType.TAINTED);
        BlockPos room = ALTAR.offset(-5, 0, 4);
        for (BlockPos pos : BlockPos.betweenClosed(0, 2, 0, 16, 3, 16)) {
            boolean free = Math.abs(pos.getX() - room.getX()) <= 1 && Math.abs(pos.getZ() - room.getZ()) <= 1;
            if (!free && helper.getBlockState(pos).isAir()) helper.setBlock(pos, Blocks.STONE);
        }
        helper.startSequence().thenExecuteAfter(SETTLE, () -> {
            String said = altar.start().getString();
            helper.assertTrue(altar.isActive(), "the ritual did not start: " + said);
        }).thenExecuteAfter(RITUAL, () -> {
            helper.assertTrue(helper.absolutePos(room).equals(TarnishTesting.entrance(tarnish.getServer())), "the rift is at " + TarnishTesting.entrance(tarnish.getServer()));
            clear(helper);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "tarnish_close", timeoutTicks = SEARCH)
    public static void closingTakesTwoUsesAndLeavesTheWayBackForAWhile(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        openRift(helper, (entrance, exit) -> {
            ServerPlayer first = player(helper, helper.getLevel(), entrance), second = player(helper, helper.getLevel(), entrance);
            TarnishTesting.wrench(helper.getLevel(), entrance, first);
            TarnishTesting.wrench(helper.getLevel(), entrance, second);
            helper.assertTrue(TarnishTesting.isOpen(helper.getLevel(), entrance), "one use each closed the rift");
            TarnishTesting.wrench(tarnish, exit, first);
            TarnishTesting.wrench(tarnish, exit, first);
            helper.assertTrue(TarnishTesting.isOpen(tarnish, exit), "the rift was closed from inside");
            TarnishTesting.wrench(helper.getLevel(), entrance, second);
            helper.assertTrue(helper.getLevel().getBlockState(entrance).isAir() && helper.getLevel().getBlockState(entrance.above()).isAir(), "the rift is still there");
            first.teleportTo(tarnish, exit.getX() + 0.5, exit.getY(), exit.getZ() + 0.5, 0, 0);
            travel(helper, first, tarnish, exit);
            helper.assertTrue(first.level() == helper.getLevel(), "the way back closed at once");
            TarnishTesting.fade(tarnish, exit);
            helper.assertTrue(tarnish.getBlockState(exit).isAir() && tarnish.getBlockState(exit.above()).isAir(), "the far end never vanishes");
            helper.assertTrue(TarnishTesting.entrance(tarnish.getServer()) == null, "the pair was not forgotten");
            leave(first, second);
        });
    }

    @GameTest(template = "arena_large", batch = "tarnish_travellers", timeoutTicks = SEARCH)
    public static void eachTravellerHasAHomeAndTheBellKnowsIt(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        openRift(helper, (entrance, exit) -> {
            ServerPlayer one = player(helper, helper.getLevel(), entrance), two = player(helper, helper.getLevel(), entrance);
            travel(helper, one, helper.getLevel(), entrance);
            travel(helper, two, helper.getLevel(), entrance);
            helper.assertTrue(one.level() == tarnish && two.level() == tarnish, "one of two players stayed behind");
            ItemStack bell = new ItemStack(TarnishContent.HOMEWARD_BELL.get());
            one.setItemInHand(InteractionHand.MAIN_HAND, bell);
            helper.assertTrue(bell.use(tarnish, one, InteractionHand.MAIN_HAND).getResult().consumesAction() && one.isUsingItem(), "the bell does not ring in the Tarnish");
            one.stopUsingItem();
            bell.finishUsingItem(tarnish, one);
            helper.assertTrue(one.level() == helper.getLevel() && one.blockPosition().equals(entrance), "the bell led to " + one.blockPosition());
            helper.assertTrue(two.level() == tarnish, "the bell took someone else along");
            helper.assertTrue(one.getMainHandItem().is(TarnishContent.HOMEWARD_BELL), "the bell was used up");
            helper.assertFalse(bell.use(helper.getLevel(), one, InteractionHand.MAIN_HAND).getResult().consumesAction(), "the bell rings at home");

            var boss = EntityType.WITHER.create(helper.getLevel());
            helper.assertTrue(TarnishTesting.destination(helper.getLevel(), entrance, boss) == null, "a boss may pass");
            var cart = EntityType.BOAT.create(helper.getLevel());
            var cow = EntityType.COW.create(helper.getLevel());
            helper.assertTrue(TarnishTesting.destination(helper.getLevel(), entrance, cow) != null, "a cow is refused");
            cow.startRiding(cart, true);
            helper.assertTrue(TarnishTesting.destination(helper.getLevel(), entrance, cart) == null && TarnishTesting.destination(helper.getLevel(), entrance, cow) == null, "a boat with a passenger may pass");

            // The far end was taken away: it comes back when it is needed.
            tarnish.setBlockAndUpdate(exit, Blocks.AIR.defaultBlockState());
            helper.assertTrue(TarnishTesting.destination(helper.getLevel(), entrance, one) != null && tarnish.getBlockState(exit).is(TarnishContent.RIFT.get()), "the way back was not put back");
            leave(one, two);
        });
    }

    @GameTest(template = "arena_large", batch = "tarnish_saving", timeoutTicks = SEARCH)
    public static void riftsAreSavedAndCopiesVanish(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        openRift(helper, (entrance, exit) -> {
            ServerPlayer player = player(helper, helper.getLevel(), entrance);
            travel(helper, player, helper.getLevel(), entrance);
            helper.assertTrue(TarnishTesting.savesAndLoads(tarnish.getServer(), player.getUUID()), "saving changed the rifts");
            ServerLevel level = helper.getLevel();
            var saved = level.getBlockEntity(entrance).saveWithFullMetadata(level.registryAccess());
            BlockPos copy = entrance.offset(0, 0, 5);
            level.setBlockAndUpdate(copy, level.getBlockState(entrance));
            level.setBlockAndUpdate(copy.above(), level.getBlockState(entrance.above()));
            level.getBlockEntity(copy).loadWithComponents(saved, level.registryAccess());
            TarnishTesting.tick(level, copy, 20);
            helper.assertTrue(level.getBlockState(copy).isAir() && level.getBlockState(copy.above()).isAir(), "a copied rift stays");
            helper.assertTrue(TarnishTesting.isOpen(level, entrance), "the copy took the real rift with it");
            leave(player);
        });
    }

    @GameTest(template = "arena", batch = "tarnish_platform", timeoutTicks = SEARCH)
    public static void aPlatformIsBuiltWhereNoGroundIsSafe(GameTestHelper helper) {
        ServerLevel tarnish = tarnish(helper);
        BlockPos at = START.getBlockAt(8, 0, 8).offset(-8000, 0, 0);
        LevelChunk chunk = tarnish.getChunk(at.getX() >> 4, at.getZ() >> 4);
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) tarnish.setBlock(chunk.getPos().getBlockAt(x, 170, z), Blocks.MAGMA_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
        // Something of a player's in the way.
        BlockPos chest = at.offset(2, 171, 2);
        tarnish.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        var search = TarnishTesting.search(tarnish, at, 0);
        BlockPos[] found = new BlockPos[1];
        helper.onEachTick(() -> {
            if (found[0] == null) found[0] = search.get();
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(found[0] != null, "nothing was found yet");
            helper.assertTrue(found[0].getX() == at.getX() && found[0].getZ() == at.getZ(), "the platform is at " + found[0]);
            helper.assertTrue(TarnishTesting.isSafe(tarnish, found[0]), "the platform is not safe");
            helper.assertTrue(tarnish.getBlockState(chest).is(Blocks.CHEST), "a chest was replaced");
            int bricks = count(tarnish, new BoundingBox(found[0].getX() - 2, found[0].getY() - 1, found[0].getZ() - 2, found[0].getX() + 2, found[0].getY() - 1, found[0].getZ() + 2), s -> s.is(TarnishContent.TARNSTONE_BRICKS.get()));
            helper.assertTrue(bricks == 25, "the platform has " + bricks + " blocks");
        });
    }

    @GameTest(template = "arena")
    public static void aWaybookNeedsFarwritten(GameTestHelper helper) {
        ItemStack book = RiftBook.create(helper.getLevel(), GlobalPos.of(TarnishKeys.LEVEL, new BlockPos(10, 70, -20)));
        helper.assertTrue(book.isEmpty() == !RiftBook.isLoaded(), "the book is " + book);
        if (RiftBook.isLoaded()) {
            String target = String.valueOf(book.get(BuiltInRegistries.DATA_COMPONENT_TYPE.get(net.minecraft.resources.ResourceLocation.parse("farwritten:target"))));
            helper.assertTrue(target.contains("tarnish") && target.contains("10.5") && target.contains("-19.5"), "the book leads to " + target);
        }
        helper.succeed();
    }

    // ---- The land ----

    @GameTest(template = "arena", batch = "tarnish_land", timeoutTicks = 400)
    public static void everyLandHasItsGroundAndCorruption(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos home = helper.absolutePos(new BlockPos(4, 2, 4));
        float before = Corruption.get(helper.getLevel(), home);
        Map<ResourceKey<Biome>, Float> corruption = Map.of(TarnishKeys.RUST_FLATS, 250f, TarnishKeys.WEEPING_SPIRES, 200f, TarnishKeys.DROWNED_WORKS, 420f, TarnishKeys.QUIET_WOOD, 350f);
        for (ResourceKey<Biome> biome : TarnishKeys.BIOMES) {
            BlockPos at = find(level, biome);
            String name = biome.location().getPath();
            helper.assertTrue(level.getBiome(at).is(TarnishKeys.IS_TARNISH), name + " is not tagged");
            helper.assertValueEqual(Corruption.get(level, at), corruption.get(biome), "corruption of " + name);
            Corruption.cleanse(level, at, 0, 1000);
            helper.assertValueEqual(Corruption.get(level, at), corruption.get(biome) - Corruption.BELOW_BASE, "corruption of cleansed " + name);
            Corruption.cleanse(level, at, 0, 1000);
            helper.assertValueEqual(Corruption.get(level, at), corruption.get(biome) - Corruption.BELOW_BASE, "corruption of " + name + " cleansed twice");
            helper.assertTrue(at.getY() > 5 && at.getY() < 200, name + " has its ground at " + at.getY());
        }
        helper.assertValueEqual(Corruption.get(helper.getLevel(), home), before, "corruption of the overworld");
        helper.succeed();
    }

    /** Looks at the land itself: what it is made of and where its ores lie. */
    @GameTest(template = "arena", batch = "tarnish_ores", timeoutTicks = 400)
    public static void oresLieInTheRockAndSludgeInTheLowLand(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        Set<String> ores = new HashSet<>(), wrong = new HashSet<>();
        int sludge = 0;
        for (ResourceKey<Biome> biome : List.of(TarnishKeys.DROWNED_WORKS, TarnishKeys.QUIET_WOOD)) {
            ChunkPos middle = new ChunkPos(find(level, biome));
            for (ChunkPos chunk : ChunkPos.rangeClosed(middle, 5).toList()) {
                LevelChunk made = level.getChunk(chunk.x, chunk.z);
                for (BlockPos pos : BlockPos.betweenClosed(chunk.getMinBlockX(), 0, chunk.getMinBlockZ(), chunk.getMaxBlockX(), 200, chunk.getMaxBlockZ())) {
                    BlockState state = made.getBlockState(pos);
                    if (state.isAir()) continue;
                    String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
                    if (id.endsWith("_ore")) (id.startsWith("tarnished_") ? ores : wrong).add(id);
                    if (state.is(TarnishContent.TARN_SLUDGE.get())) {
                        sludge++;
                        if (pos.getY() >= TarnishWorld.SLUDGE_LEVEL) wrong.add("sludge at " + pos.getY());
                    }
                    if (state.is(Blocks.STONE) || state.is(Blocks.WATER) || state.is(Blocks.LAVA) || state.is(Blocks.DEEPSLATE)) wrong.add(id);
                }
            }
        }
        helper.assertTrue(wrong.isEmpty(), "found in the Tarnish: " + wrong);
        helper.assertTrue(ores.containsAll(Set.of("tarnished_murkite_ore", "tarnished_dusksilver_ore")), "only these ores were found: " + ores);
        helper.assertTrue(sludge > 1000, "only " + sludge + " sludge");
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void sludgeStaysInTheTarnish(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos chunk = new ChunkPos(START.x + 200_000, START.z);
        level.getChunk(chunk.x, chunk.z);
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.WORLD_SURFACE, chunk.getMiddleBlockPosition(0));
        helper.assertTrue(ground.getY() < TarnishWorld.SLUDGE_LEVEL, "the land of the test is too high: " + ground.getY());
        boolean placed = TarnishWorld.SLUDGE.get().place(NoneFeatureConfiguration.INSTANCE, level, level.getChunkSource().getGenerator(), level.getRandom(), chunk.getWorldPosition());
        helper.assertTrue(!placed && level.getBlockState(ground).isAir(), "low land of another dimension is buried in " + level.getBlockState(ground));
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "tarnish_nodes", timeoutTicks = 400)
    public static void nodesOfTheTarnishAreMostlyTainted(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos at = find(level, TarnishKeys.RUST_FLATS);
        var random = new WorldgenRandom(new LegacyRandomSource(5));
        int tainted = 0;
        for (int i = 0; i < 1000; i++) if (NodeGenerator.roll(level, at, random).type() == NodeType.TAINTED) tainted++;
        helper.assertTrue(tainted > 520 && tainted < 680, tainted + " of 1000 nodes are Tainted");
        helper.succeed();
    }

    // ---- Blocks ----

    @GameTest(template = "arena")
    public static void sludgeHurtsWithoutTheRightBoots(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 2, 4);
        helper.setBlock(at, TarnishContent.TARN_SLUDGE.get());
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockState sludge = helper.getBlockState(at);
        player.tickCount = 80;
        sludge.entityInside(helper.getLevel(), helper.absolutePos(at), player);
        helper.assertTrue(player.getHealth() == player.getMaxHealth() - 1, "health is " + player.getHealth());
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.tickCount = 81;
        sludge.entityInside(helper.getLevel(), helper.absolutePos(at), player);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the sludge hurts all the time");
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(GearSet.MURKSTEEL.boots.get()));
        player.tickCount = 120;
        sludge.entityInside(helper.getLevel(), helper.absolutePos(at), player);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "murksteel boots do not help");
        player.setItemSlot(EquipmentSlot.FEET, AscendantContent.BOOTS.toStack());
        player.tickCount = 160;
        sludge.entityInside(helper.getLevel(), helper.absolutePos(at), player);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "ascendant boots do not help");
        helper.succeed();
    }

    @GameTest(template = "arena", timeoutTicks = 100)
    public static void ichorStaysWhereItIsAndFillsABucket(GameTestHelper helper) {
        BlockPos at = new BlockPos(4, 4, 4);
        helper.setBlock(at.below(), Blocks.STONE);
        helper.setBlock(at, TarnishContent.ICHOR.get());
        helper.setBlock(at.east(), TarnishContent.ICHOR.get());
        helper.setBlock(at.above(), Blocks.STONE);
        helper.setBlock(at.above(), Blocks.AIR);
        helper.runAfterDelay(60, () -> {
            BlockPos origin = helper.absolutePos(at);
            int ichor = count(helper.getLevel(), new BoundingBox(origin.getX() - 3, origin.getY() - 2, origin.getZ() - 3, origin.getX() + 3, origin.getY() + 1, origin.getZ() + 3), s -> !s.getFluidState().isEmpty());
            helper.assertValueEqual(ichor, 2, "blocks of ichor");
            ItemStack bucket = TarnishContent.ICHOR.get().pickupBlock(null, helper.getLevel(), origin, helper.getBlockState(at));
            helper.assertTrue(bucket.is(ModFluids.of(AetherMaterial.ICHOR).bucket().get()) && helper.getBlockState(at).isAir(), "the bucket holds " + bucket);
            helper.succeed();
        });
    }

    @GameTest(template = "arena_large")
    public static void hushwoodGrowsOnAsh(GameTestHelper helper) {
        BlockPos at = new BlockPos(8, 3, 8);
        helper.setBlock(at.below(), TarnishContent.ASH_SOIL.get());
        helper.setBlock(at, TarnishContent.HUSHWOOD_SAPLING.get());
        var random = helper.getLevel().random;
        for (int i = 0; i < 40 && helper.getBlockState(at).getBlock() instanceof SaplingBlock sapling; i++) sapling.advanceTree(helper.getLevel(), helper.absolutePos(at), helper.getBlockState(at), random);
        helper.assertTrue(helper.getBlockState(at).is(TarnishContent.HUSHWOOD_LOG.get()), "the sapling is still " + helper.getBlockState(at));
        helper.assertTrue(helper.getBlockState(at.below()).is(TarnishContent.ASH_SOIL.get()), "the ground changed");
        helper.succeed();
    }

    // ---- Dangers ----

    @GameTest(template = "arena", batch = "tarnish_storm", timeoutTicks = 400)
    public static void stormsSpareTheCoveredAndTheArmoured(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos at = stage(level, TarnishKeys.RUST_FLATS);
        ServerPlayer player = player(helper, level, at);
        float hurt = (float) (double) Knob.TARNISH_HAZARDS.get();
        TarnishTesting.storm(level, player);
        helper.assertValueEqual(player.getHealth(), player.getMaxHealth() - hurt, "health after a storm");

        level.setBlockAndUpdate(at.above(6), TarnishContent.TARNSTONE_BRICKS.get().defaultBlockState());
        assertSpared(helper, level, player, "under a roof");
        level.setBlockAndUpdate(at.above(6), Blocks.AIR.defaultBlockState());
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(GearSet.MURKSTEEL.boots.get()));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(GearSet.VOIDSTEEL.helmet.get()));
        assertSpared(helper, level, player, "in two pieces of the right armour");
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        level.setBlockAndUpdate(at.east(2), TarnishContent.QUIET_LANTERN.get().defaultBlockState());
        lanternWorks(helper, level, at).thenExecute(() -> {
            assertSpared(helper, level, player, "near a Quiet Lantern");
            level.setBlockAndUpdate(at.east(2), Blocks.AIR.defaultBlockState());
            reset(player);
            TarnishTesting.storm(level, player);
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "one piece of armour or a lantern that is gone still protects");
            leave(player);
        }).thenSucceed();
    }

    /** Nobody was there for a while, so the time of the next storm has passed. */
    @GameTest(template = "arena", batch = "tarnish_storm_pause", timeoutTicks = 400)
    public static void noStormWaitsForWhoeverArrives(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        ServerPlayer player = player(helper, level, stage(level, TarnishKeys.RUST_FLATS));
        double often = Knob.TARNISH_HAZARDS.get();
        long now = level.getGameTime(), arrival = now + 10 * (long) (TarnishHazards.STORM_PAUSE_MAX / often);
        try {
            TarnishTesting.calm(level, now);
            TarnishTesting.run(level, arrival);
            helper.assertFalse(TarnishHazards.isStormy(level), "a storm waited for the player");
            long pause = 0;
            while (!TarnishHazards.isStormy(level) && pause <= TarnishHazards.STORM_PAUSE_MAX / often) TarnishTesting.run(level, arrival + ++pause);
            helper.assertTrue(TarnishHazards.isStormy(level), "no storm comes at all");
            helper.assertTrue(pause >= (long) (TarnishHazards.STORM_PAUSE_MIN / often), "the storm came after " + pause + " ticks");
        } finally {
            TarnishTesting.calm(level, now);
            leave(player);
        }
        helper.succeed();
    }

    /** Moves as a client does that is carried up, on a server that forbids flying. */
    @GameTest(template = "arena", batch = "tarnish_updraught", timeoutTicks = 400)
    public static void nobodyIsThrownOutOfRisingAir(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos near = find(level, TarnishKeys.WEEPING_SPIRES), column = null;
        int ground = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos at = Updraught.column(near.getX() + dx * Updraught.CELL, near.getZ() + dz * Updraught.CELL);
            level.getChunk(at);
            int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ());
            if (column == null && Updraught.isIn(level, Vec3.atBottomCenterOf(at.atY(height))) && Updraught.isIn(level, Vec3.atBottomCenterOf(at.atY(height + Updraught.HEIGHT - 1)))) {
                column = at;
                ground = height;
            }
        }
        helper.assertTrue(column != null, "there is no rising air near " + near);
        helper.assertFalse(level.getServer().isFlightAllowed(), "the test server allows flying");
        ServerPlayer player = player(helper, level, column.atY(ground + 3));
        // The client answers that it has arrived. Only one of these numbers is the right one.
        for (int id = 0; id < 20; id++) player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(id));
        for (int tick = 1; tick <= 100; tick++) {
            double y = ground + 3 + tick * 0.4;
            player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(column.getX() + 0.5, y, column.getZ() + 0.5, false));
            helper.assertTrue(player.getY() == y, "the player hangs at " + player.getY() + " instead of " + y);
            player.connection.tick();
            helper.assertTrue(player.connection.aboveGroundTickCount <= 1, "the server counts " + player.connection.aboveGroundTickCount + " ticks of flying");
        }
        helper.assertValueEqual(player.connection.aboveGroundTickCount, 1, "ticks of flying, which must begin again outside");
        helper.assertTrue(level.getServer().getPlayerList().getPlayers().contains(player), "the player was thrown out");
        leave(player);
        helper.succeed();
    }

    /** A lantern counts from the next tick of its chunk, which may first have to load again around the player. */
    private static GameTestSequence lanternWorks(GameTestHelper helper, ServerLevel level, BlockPos at) {
        return helper.startSequence().thenWaitUntil(() -> helper.assertTrue(QuietLanternBlockEntity.isNear(level, at), "the lantern does not work"));
    }

    private static void reset(LivingEntity entity) {
        entity.setHealth(entity.getMaxHealth());
        entity.invulnerableTime = 0;
    }

    private static void assertSpared(GameTestHelper helper, ServerLevel level, ServerPlayer player, String where) {
        reset(player);
        TarnishTesting.storm(level, player);
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "a storm hurts " + where);
    }

    @GameTest(template = "arena", batch = "tarnish_crystal", timeoutTicks = 400)
    public static void crystalsFallAfterAWarning(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos at = stage(level, TarnishKeys.WEEPING_SPIRES);
        ServerPlayer player = player(helper, level, at);
        player.setOnGround(true);
        level.setBlockAndUpdate(at.above(5), TarnishContent.TARNSTONE_BRICKS.get().defaultBlockState());
        helper.assertFalse(TarnishTesting.aim(level, player), "a crystal falls through a roof");
        level.setBlockAndUpdate(at.above(5), Blocks.AIR.defaultBlockState());
        helper.assertTrue(TarnishTesting.aim(level, player), "no crystal falls");
        helper.assertTrue(player.getHealth() == player.getMaxHealth(), "the crystal came without a warning");
        // Creatures can only be found once their chunk ticks.
        helper.startSequence().thenWaitUntil(() -> helper.assertFalse(level.getEntitiesOfClass(ServerPlayer.class, new AABB(player.blockPosition())).isEmpty(), "the land does not tick")).thenExecute(() -> {
            reset(player);
            TarnishTesting.land(level, player.blockPosition());
            helper.assertTrue(player.getHealth() < player.getMaxHealth(), "the crystal does not hurt");
            reset(player);
            TarnishTesting.land(level, player.blockPosition().east(5));
            helper.assertTrue(player.getHealth() == player.getMaxHealth(), "stepping aside does not help");
            leave(player);
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "tarnish_quiet", timeoutTicks = 400)
    public static void theQuietWoodIsDarkAndDeaf(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos at = stage(level, TarnishKeys.QUIET_WOOD);
        helper.assertTrue(TarnishTesting.isTooBright(level, at, 10) && !TarnishTesting.isTooBright(level, at, 9), "the limit is not at 9");
        ServerPlayer player = player(helper, level, at);
        double walking = player.getVisibilityPercent(null);
        player.setSprinting(true);
        double running = player.getVisibilityPercent(null);
        helper.assertTrue(Math.abs(walking * 2 - running) < 1e-6, "noticed from " + walking + " and " + running);
        level.setBlockAndUpdate(at, TarnishContent.QUIET_LANTERN.get().defaultBlockState());
        lanternWorks(helper, level, at).thenExecute(() -> {
            helper.assertFalse(TarnishTesting.isTooBright(level, at.above(3), 15), "the lantern does not help");
            level.setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
            helper.assertTrue(TarnishTesting.isTooBright(level, at.above(3), 15), "a lantern that is gone still helps");
            leave(player);
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "tarnish_lantern", timeoutTicks = 400)
    public static void aQuietLanternCanBeSetUpInTheQuietWood(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos at = stage(level, TarnishKeys.QUIET_WOOD), beside = at.east(2);
        ServerPlayer player = player(helper, level, at);
        ItemStack lamp = new ItemStack(Items.GLOWSTONE), lantern = new ItemStack(TarnishContent.QUIET_LANTERN.get());
        use(level, player, lamp, beside);
        helper.assertTrue(level.getBlockState(beside).isAir() && lamp.getCount() == 1, "a bright lamp can be set up");
        use(level, player, lantern, beside);
        helper.assertTrue(level.getBlockState(beside).is(TarnishContent.QUIET_LANTERN.get()) && lantern.isEmpty(), "a Quiet Lantern cannot be set up");
        lanternWorks(helper, level, at).thenExecute(() -> {
            use(level, player, lamp, at.west(2));
            helper.assertTrue(level.getBlockState(at.west(2)).is(Blocks.GLOWSTONE), "the lantern allows no lamps");
            level.setBlockAndUpdate(beside, Blocks.AIR.defaultBlockState());
            leave(player);
        }).thenSucceed();
    }

    /** Clicks on the ground below this place. */
    private static void use(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(at), Direction.UP, at.below(), false)));
    }

    // ---- Structures ----

    @GameTest(template = "arena", batch = "tarnish_well", timeoutTicks = 600)
    public static void theStairOfTheLastWellReachesTheArena(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        ChunkPos chunk = new ChunkPos(START.x + 500, START.z);
        StructureStart start = place(level, "last_well", chunk);
        helper.assertTrue(start.isValid(), "there is no well");
        BoundingBox arena = start.getPieces().getFirst().getBoundingBox();
        helper.assertTrue(arena.getXSpan() == LastWell.WIDTH && arena.getZSpan() == LastWell.WIDTH && arena.getYSpan() == LastWell.HEIGHT, "the arena measures " + arena);
        helper.assertTrue(arena.minY() >= 8, "the arena lies in the bedrock: " + arena.minY());
        BlockPos corner = new BlockPos(arena.minX(), arena.minY(), arena.minZ()), seal = corner.offset(LastWell.SEAL);

        // Walks from the middle of the hall to the open ground above, as a player could: one block up at most, two blocks of room.
        BoundingBox head = start.getPieces().getLast().getBoundingBox();
        Set<BlockPos> seen = new HashSet<>(Set.of(seal.east()));
        List<BlockPos> next = new ArrayList<>(seen);
        boolean out = false;
        for (int i = 0; i < next.size() && !out; i++) {
            BlockPos at = next.get(i);
            out = at.getY() > head.minY() && (at.getX() == head.minX() || at.getX() == head.maxX());
            for (Direction side : Direction.Plane.HORIZONTAL) for (int up = 1; up >= -1; up--) {
                BlockPos to = at.relative(side).above(up);
                if (free(level, to) && free(level, to.above()) && (isStair(level, to) || !free(level, to.below())) && (up < 1 || free(level, at.above(2))) && (up > -1 || free(level, to.above(2)))
                        && seen.add(to)) next.add(to);
            }
        }
        helper.assertTrue(out, "nobody can get out. Reached " + seen.size() + " places, the highest at " + seen.stream().mapToInt(BlockPos::getY).max().orElse(0) + " of " + head.minY());
        for (int i = 1; i < LastWell.RADIUS; i++) helper.assertTrue(level.getBlockState(seal.offset(0, 3, i)).isAir(), "something hangs in the arena at " + i);
        assertChests(helper, level, arena, 2);
        helper.succeed();
    }

    /** Stairs count as free where one stands on them, because they are only half as high there. */
    private static boolean free(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() || isStair(level, pos);
    }

    private static boolean isStair(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(TarnishContent.TARNSTONE_BRICK_STAIRS.get());
    }

    private static void assertChests(GameTestHelper helper, ServerLevel level, BoundingBox box, int least) {
        int chests = 0;
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ())) {
            if (!level.getBlockState(pos).is(Blocks.CHEST)) continue;
            chests++;
            var chest = (RandomizableContainerBlockEntity) level.getBlockEntity(pos);
            helper.assertTrue(chest.getLootTable() != null, "a chest is empty at " + pos);
            LootTable table = level.getServer().reloadableRegistries().getLootTable(chest.getLootTable());
            helper.assertTrue(table != LootTable.EMPTY, "there is no loot table " + chest.getLootTable().location());
            for (int i = 0; i < 20; i++) {
                List<ItemStack> loot = table.getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).create(LootContextParamSets.CHEST));
                helper.assertTrue(loot.stream().anyMatch(s -> s.is(TarnishContent.HOMEWARD_BELL)), "a chest without a Homeward Bell");
                helper.assertTrue(loot.size() >= 3, "a chest with only " + loot);
            }
        }
        helper.assertTrue(chests >= least, "only " + chests + " chests");
    }

    @GameTest(template = "arena", batch = "tarnish_ruins", timeoutTicks = 600)
    public static void outpostAndFoundryAreComplete(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        ChunkPos flats = new ChunkPos(find(level, TarnishKeys.RUST_FLATS)), works = new ChunkPos(find(level, TarnishKeys.DROWNED_WORKS));
        StructureStart outpost = place(level, "rusted_outpost", flats);
        int pieces = outpost.getPieces().size();
        helper.assertTrue(pieces >= 3 && pieces <= 6, "the outpost has " + pieces + " pieces");
        outpost.getPieces().forEach(p -> helper.assertTrue(count(level, p.getBoundingBox(), s -> s.is(Blocks.JIGSAW)) == 0, "a jigsaw block is left"));
        assertChests(helper, level, outpost.getBoundingBox(), 1);

        StructureStart foundry = place(level, "drowned_foundry", works);
        helper.assertTrue(foundry.isValid(), "there is no foundry");
        BoundingBox box = foundry.getPieces().getFirst().getBoundingBox();
        helper.assertTrue(box.getXSpan() == 25 && box.getYSpan() == 14 && box.getZSpan() == 25, "the foundry measures " + box);
        helper.assertValueEqual(count(level, box, s -> s.is(com.aetherworks.multiblock.ForgeContent.CASING.get())), 4, "forge casings");
        assertChests(helper, level, box, 2);
        helper.succeed();
    }

    @GameTest(template = "arena", batch = "tarnish_compass")
    public static void theCompassFindsWellsWithoutLoadingLand(GameTestHelper helper) {
        ServerLevel level = tarnish(helper);
        BlockPos from = new BlockPos(-70_000, 70, 90_000);
        int loaded = level.getChunkSource().getLoadedChunksCount();
        BlockPos well = TarnishTesting.nearestWell(level, from);
        helper.assertTrue(well != null, "no well within 100 chunks");
        double distance = Math.sqrt(well.distSqr(from.atY(0)));
        helper.assertTrue(distance < 48 * 16 * 1.5, "the nearest well is " + distance + " blocks away");
        helper.assertValueEqual(level.getChunkSource().getLoadedChunksCount(), loaded, "loaded chunks");
        var spread = level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getOrThrow(LastWell.SET).placement();
        ChunkPos chunk = new ChunkPos(well);
        helper.assertTrue(spread.isStructureChunk(level.getChunkSource().getGeneratorState(), chunk.x, chunk.z), "no well can stand at " + chunk);
        helper.succeed();
    }

    @GameTest(template = "arena")
    public static void itemsOfTheTarnishHaveNamesOfTheirOwn(GameTestHelper helper) {
        Set<Item> items = new HashSet<>();
        TarnishContent.building().forEach(b -> items.add(b.asItem()));
        helper.assertValueEqual(items.size(), TarnishContent.building().size(), "building blocks with an item");
        helper.assertTrue(TarnishContent.TARN_SLUDGE.asItem() == Items.AIR && TarnishContent.RIFT.asItem() == Items.AIR, "sludge or a rift can be carried");
        helper.assertTrue(TarnishContent.RIFT.get().defaultDestroyTime() < 0, "a rift can be broken");
        helper.succeed();
    }

    /** No recipe gives the stripped log, so this is the only way to it. */
    @GameTest(template = "arena")
    public static void anAxeStripsHushwood(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 2, 4);
        helper.setBlock(pos, TarnishContent.HUSHWOOD_LOG.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
        helper.useBlock(pos, player);
        BlockState now = helper.getBlockState(pos);
        helper.assertTrue(now.is(TarnishContent.STRIPPED_HUSHWOOD_LOG) && now.getValue(RotatedPillarBlock.AXIS) == Direction.Axis.X, "the log became " + now);
        helper.succeed();
    }

    private TarnishTests() {}
}
