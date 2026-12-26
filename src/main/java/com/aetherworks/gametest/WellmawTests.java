package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.entity.AetherBolt;
import com.aetherworks.entity.EntityContent;
import com.aetherworks.entity.MobScaling;
import com.aetherworks.entity.tarnish.Hushling;
import com.aetherworks.entity.tarnish.Lampback;
import com.aetherworks.entity.tarnish.Rustling;
import com.aetherworks.entity.tarnish.Slagwalker;
import com.aetherworks.entity.tarnish.TarnBolt;
import com.aetherworks.entity.tarnish.TarnishMobContent;
import com.aetherworks.entity.tarnish.Weeper;
import com.aetherworks.entity.tarnish.WellAnchor;
import com.aetherworks.entity.tarnish.WellGuard;
import com.aetherworks.entity.tarnish.WellSealBlock;
import com.aetherworks.entity.tarnish.WellSealBlockEntity;
import com.aetherworks.entity.tarnish.Wellmaw;
import com.aetherworks.tarnish.world.LastWell;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Creatures of the Tarnish and the Wellmaw. Fights guard a wide area, so each test with a boss has a batch of its own. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class WellmawTests {
    private static final BlockPos SEAL = new BlockPos(8, 2, 8), NEAR = new BlockPos(13, 2, 8);
    private static final int RISEN = Wellmaw.Attack.EMERGE.windup + Wellmaw.Attack.EMERGE.recovery + 5, SETTLE = 5;
    private static final float HUGE = 100_000;

    // ---- Help ----

    /** As GameTestHelper.makeMockServerPlayerInLevel, but other mods may send this player their packets. It can take a lot. */
    static ServerPlayer player(GameTestHelper helper, ServerLevel level, Vec3 at) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "well-tester"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level.getServer().overworld(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        player.hasChangedDimension();
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        player.setHealth(1000);
        // Some mods hand out a book.
        player.getInventory().clearContent();
        try {
            var invulnerable = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            invulnerable.setAccessible(true);
            invulnerable.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        helper.testInfo.addListener(new Leaver(player));
        return player;
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        return player(helper, helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(at)));
    }

    /** Sends a player away when a test fails. One that stayed would let the game remove creatures of all later tests, as too far from any player. */
    private record Leaver(ServerPlayer player) implements GameTestListener {
        @Override
        public void testFailed(GameTestInfo info, GameTestRunner runner) {
            if (isOnline(player)) leave(player);
        }

        @Override public void testStructureLoaded(GameTestInfo info) {}
        @Override public void testPassed(GameTestInfo info, GameTestRunner runner) {}
        @Override public void testAddedForRerun(GameTestInfo info, GameTestInfo next, GameTestRunner runner) {}
    }

    static boolean isOnline(ServerPlayer player) {
        return player.server.getPlayerList().getPlayer(player.getUUID()) == player;
    }

    static void leave(ServerPlayer... players) {
        for (ServerPlayer player : players) player.server.getPlayerList().remove(player);
    }

    /** Removes whatever a fight left behind, so that the next batch starts clean. */
    private static void end(GameTestHelper helper, ServerPlayer... players) {
        leave(players);
        AABB box = new AABB(helper.absolutePos(SEAL)).inflate(48);
        helper.getLevel().getEntitiesOfClass(Entity.class, box, e -> e instanceof Mob || e instanceof ItemEntity || e instanceof TarnBolt).forEach(Entity::discard);
        helper.setBlock(SEAL, Blocks.AIR);
    }

    private static WellSealBlockEntity seal(GameTestHelper helper) {
        helper.setBlock(SEAL, TarnishMobContent.WELL_SEAL.get());
        return helper.getBlockEntity(SEAL);
    }

    private static void use(ServerLevel level, BlockPos pos, ServerPlayer player, ItemStack with) {
        player.setItemInHand(InteractionHand.MAIN_HAND, with);
        player.gameMode.useItemOn(player, level, with, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
    }

    private static void use(GameTestHelper helper, ServerPlayer player, ItemStack with) {
        use(helper.getLevel(), helper.absolutePos(SEAL), player, with);
    }

    private static List<Wellmaw> bosses(GameTestHelper helper) {
        return helper.getLevel().getEntitiesOfClass(Wellmaw.class, new AABB(helper.absolutePos(SEAL)).inflate(4), Entity::isAlive);
    }

    private static Wellmaw boss(GameTestHelper helper) {
        List<Wellmaw> bosses = bosses(helper);
        helper.assertValueEqual(bosses.size(), 1, "bosses");
        return bosses.getFirst();
    }

    /** Puts a seal and wakes the boss with an offering. */
    private static ServerPlayer wake(GameTestHelper helper) {
        seal(helper);
        ServerPlayer player = player(helper, NEAR);
        use(helper, player, TarnishMobContent.WELL_OFFERING.toStack());
        helper.assertTrue(player.getMainHandItem().isEmpty(), "the offering was not taken");
        boss(helper);
        return player;
    }

    private static boolean strike(LivingEntity victim, ServerPlayer by, float amount) {
        victim.invulnerableTime = 0;
        return victim.hurt(victim.damageSources().playerAttack(by), amount);
    }

    private static int items(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(SEAL)).inflate(20), e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static WellSealBlock.State state(GameTestHelper helper) {
        return helper.getBlockState(SEAL).getValue(WellSealBlock.STATE);
    }

    // ---- The fight ----

    @GameTest(template = "arena_large", batch = "wellmaw_phases", timeoutTicks = 600)
    public static void noPartOfTheFightCanBeSkipped(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        BlockPos at = boss.blockPosition();
        float corrupted = Corruption.get(level, at);
        helper.assertFalse(strike(boss, player, HUGE), "it can be hurt while it climbs out");
        helper.startSequence().thenExecuteAfter(RISEN, () -> {
            helper.assertValueEqual(boss.phase(), 1, "phase");
            strike(boss, player, HUGE);
            helper.assertTrue(boss.isAlive() && Math.abs(boss.getHealth() / boss.getMaxHealth() - Wellmaw.SECOND) < 0.01, "one blow left " + boss.getHealth());
            // Effects of other mods that finish off creatures with little health do not harm them.
            boss.setHealth(0);
            boss.die(boss.damageSources().generic());
            helper.assertTrue(boss.isAlive() && Math.abs(boss.getHealth() / boss.getMaxHealth() - Wellmaw.SECOND) < 0.01, "it was finished off, " + boss.getHealth());
        }).thenExecuteAfter(SETTLE, () -> {
            helper.assertValueEqual(boss.phase(), 2, "phase");
            helper.assertTrue(boss.isPowered(), "there is no shield");
            helper.assertValueEqual(boss.anchors(level).size(), Wellmaw.ANCHORS, "anchors");
            helper.assertFalse(strike(boss, player, HUGE), "the shield let a blow through");
            List<WellAnchor> anchors = boss.anchors(level);
            for (int i = 0; i < anchors.size(); i++) {
                helper.assertTrue(boss.isPowered(), "the shield fell with anchors left");
                strike(anchors.get(i), player, HUGE);
            }
            helper.assertFalse(boss.isPowered(), "the shield holds without anchors");
            helper.assertValueEqual(boss.attack(), Wellmaw.Attack.STUNNED, "what it does without its shield");
            strike(boss, player, HUGE);
        }).thenExecuteAfter(SETTLE, () -> {
            helper.assertValueEqual(boss.phase(), 3, "phase");
            helper.assertTrue(Math.abs(boss.getHealth() / boss.getMaxHealth() - Wellmaw.THIRD) < 0.01, "the second blow left " + boss.getHealth());
        }).thenExecuteAfter(45, () -> {
            helper.assertTrue(!Corruption.enabled() || Corruption.get(level, at) > corrupted, "its hunger does not corrupt the land");
            helper.assertTrue(strike(boss, player, HUGE) && !boss.isAlive(), "it does not die");
            helper.assertTrue(Math.abs(Corruption.get(level, at) - corrupted) < 1, "corruption stays: " + Corruption.get(level, at) + " after " + corrupted);
            helper.assertValueEqual(state(helper), WellSealBlock.State.SPENT, "seal");
            int bones = items(helper, TarnishMobContent.WELLBONE.get());
            helper.assertTrue(bones >= 4 && bones <= 6, bones + " wellbones for one player");
            helper.assertValueEqual(items(helper, TarnishMobContent.WELLMAW_TROPHY.asItem()), 1, "trophies");
            var step = level.getServer().getAdvancements().get(Aetherworks.id("progress/wellmaw"));
            helper.assertTrue(step != null && player.getAdvancements().getOrStartProgress(step).isDone(), "no advancement");
            use(helper, player, TarnishMobContent.WELL_OFFERING.toStack());
            helper.assertTrue(bosses(helper).isEmpty() && player.getMainHandItem().getCount() == 1, "the well can be woken again at once");
            // Twenty minutes later.
            WellSealBlockEntity seal = helper.getBlockEntity(SEAL);
            CompoundTag tag = seal.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(tag.getLong("ReadyAt") - level.getGameTime() == WellSealBlockEntity.REST, "it rests until " + tag.getLong("ReadyAt"));
            tag.putLong("ReadyAt", level.getGameTime());
            seal.loadWithComponents(tag, level.registryAccess());
        }).thenExecuteAfter(Wellmaw.DEATH_TICKS + 5, () -> {
            helper.assertTrue(boss.isRemoved(), "the body stays");
            use(helper, player, player.getMainHandItem());
            boss(helper);
            end(helper, player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_anchors", timeoutTicks = 1500)
    public static void brokenAnchorsReturnOnce(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        helper.startSequence().thenExecuteAfter(RISEN, () -> strike(boss, player, HUGE)).thenExecuteAfter(SETTLE, () -> {
            WellAnchor first = boss.anchors(level).getFirst();
            float full = first.getHealth();
            AetherBolt bolt = EntityContent.AETHER_BOLT.get().create(level);
            first.hurt(level.damageSources().source(EntityContent.AETHER_BOLT_DAMAGE, bolt, player), 5);
            helper.assertTrue(Math.abs(full - first.getHealth() - 5 * WellAnchor.DRAIN) < 0.01, "a bolt drained " + (full - first.getHealth()));
            strike(first, player, HUGE);
            helper.assertValueEqual(boss.anchorsLeft(), Wellmaw.ANCHORS - 1, "anchors left");
            // One that is taken away without a fight does not count as broken.
            // Those far out may stand in land that rests during tests, and there nobody looks for them.
            boss.anchors(level).stream().filter(a -> level.isPositionEntityTicking(a.blockPosition())).findFirst().ifPresent(Entity::discard);
        }).thenExecuteAfter(Wellmaw.ANCHOR_RETURN + 5, () -> {
            helper.assertValueEqual(boss.anchorsLeft(), Wellmaw.ANCHORS, "anchors after the return");
            helper.assertValueEqual(boss.anchors(level).size(), Wellmaw.ANCHORS, "anchors that stand after the return");
            strike(boss.anchors(level).getFirst(), player, HUGE);
        }).thenExecuteAfter(Wellmaw.ANCHOR_RETURN + 5, () -> {
            helper.assertValueEqual(boss.anchorsLeft(), Wellmaw.ANCHORS - 1, "anchors after the second time");
            end(helper, player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_reset", timeoutTicks = 1500)
    public static void leftAloneItGivesTheOfferingBack(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        helper.startSequence().thenExecuteAfter(RISEN, () -> strike(boss, player, HUGE)).thenExecuteAfter(SETTLE, () -> {
            helper.assertTrue(boss.callRustlings(level) > 0, "no rustling came");
            helper.assertValueEqual(boss.anchors(level).size(), Wellmaw.ANCHORS, "anchors");
            // Spectators do not keep it awake.
            player.setGameMode(GameType.SPECTATOR);
        }).thenExecuteAfter(Wellmaw.RESET_TICKS + 45, () -> {
            helper.assertTrue(bosses(helper).isEmpty(), "it is still awake");
            helper.assertValueEqual(state(helper), WellSealBlock.State.OFFERED, "seal");
            helper.assertTrue(level.getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(SEAL)).inflate(30), e -> e instanceof Rustling || e instanceof WellAnchor).isEmpty(), "something stayed");
            helper.assertTrue(items(helper, TarnishMobContent.WELLBONE.get()) == 0, "a sleeping boss dropped something");
            player.setGameMode(GameType.SURVIVAL);
            // What was given can be used again, for free.
            use(helper, player, ItemStack.EMPTY);
            boss(helper).discard();
        }).thenExecuteAfter(260, () -> {
            helper.assertValueEqual(state(helper), WellSealBlock.State.OFFERED, "seal of a boss that vanished");
            player.setShiftKeyDown(true);
            use(helper, player, ItemStack.EMPTY);
            helper.assertValueEqual(player.getInventory().countItem(TarnishMobContent.WELL_OFFERING.get()), 1, "offerings");
            helper.assertValueEqual(state(helper), WellSealBlock.State.READY, "seal");
            player.getInventory().selected = 5;
            use(helper, player, ItemStack.EMPTY);
            helper.assertValueEqual(player.getInventory().countItem(TarnishMobContent.WELL_OFFERING.get()), 1, "offerings after a second try");
            end(helper, player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_reload", timeoutTicks = 600)
    public static void aFightSurvivesAReload(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw before = boss(helper);
        helper.startSequence().thenExecuteAfter(RISEN, () -> strike(before, player, HUGE)).thenExecuteAfter(SETTLE, () -> {
            strike(before.anchors(level).getFirst(), player, HUGE);
            before.begin(Wellmaw.Attack.RING);
            List<Entity> all = new java.util.ArrayList<>(before.anchors(level));
            all.add(before);
            List<CompoundTag> saved = all.stream().map(e -> { CompoundTag tag = new CompoundTag(); e.save(tag); return tag; }).toList();
            all.forEach(e -> e.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK));
            helper.assertFalse(WellGuard.isGuarded(level, helper.absolutePos(NEAR)), "the arena is guarded without a boss");
            // Anchors come first here, so they stand a while without their boss.
            for (CompoundTag tag : saved) level.addFreshEntity(EntityType.loadEntityRecursive(tag, level, e -> e));
            Wellmaw after = boss(helper);
            helper.assertTrue(after != before && after.getUUID().equals(before.getUUID()), "it was not loaded again");
            helper.assertTrue(after.phase() == 2 && after.isPowered() && after.anchorsLeft() == Wellmaw.ANCHORS - 1, "phase " + after.phase() + ", anchors " + after.anchorsLeft());
            helper.assertValueEqual(after.attack(), Wellmaw.Attack.NONE, "attack after loading");
            helper.assertValueEqual(after.getHealth(), before.getHealth(), "health");
            helper.assertValueEqual(after.getMaxHealth(), before.getMaxHealth(), "greatest health, which must not grow with each loading");
            helper.assertTrue(WellGuard.isGuarded(level, helper.absolutePos(NEAR)), "the arena is not guarded");
        }).thenExecuteAfter(30, () -> {
            Wellmaw boss = boss(helper);
            helper.assertValueEqual(boss.anchors(level).size(), Wellmaw.ANCHORS - 1, "anchors that stand");
            helper.assertValueEqual(state(helper), WellSealBlock.State.AWAKE, "seal");
            boss.anchors(level).forEach(a -> strike(a, player, HUGE));
            helper.assertFalse(boss.isPowered(), "the shield holds");
            strike(boss, player, HUGE);
        }).thenExecuteAfter(SETTLE, () -> {
            helper.assertTrue(strike(boss(helper), player, HUGE), "it does not die");
            helper.assertValueEqual(items(helper, TarnishMobContent.WELLMAW_TROPHY.asItem()), 1, "trophies");
            end(helper, player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_shares", timeoutTicks = 400)
    public static void everyFighterGetsAShare(GameTestHelper helper) {
        ServerPlayer first = wake(helper), second = player(helper, NEAR.north()), watcher = player(helper, NEAR.south());
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        helper.startSequence().thenExecuteAfter(RISEN, () -> {
            helper.assertTrue(strike(boss, second, 5), "no harm");
            // Gone before the end.
            second.teleportTo(level, second.getX() + 200, second.getY() + 100, second.getZ(), 0, 0);
            strike(boss, first, HUGE);
        }).thenExecuteAfter(SETTLE, () -> {
            boss.anchors(level).forEach(a -> strike(a, first, HUGE));
            strike(boss, first, HUGE);
        }).thenExecuteAfter(SETTLE, () -> {
            strike(boss, first, HUGE);
            helper.assertValueEqual(items(helper, TarnishMobContent.WELLMAW_TROPHY.asItem()), 1, "trophies on the ground");
            ItemEntity trophy = level.getEntitiesOfClass(ItemEntity.class, boss.getBoundingBox().inflate(8), e -> e.getItem().is(TarnishMobContent.WELLMAW_TROPHY.asItem())).getFirst();
            trophy.setNoPickUpDelay();
            trophy.playerTouch(watcher);
            helper.assertTrue(trophy.isAlive() && watcher.getInventory().isEmpty(), "somebody took the share of another");
            trophy.playerTouch(first);
            helper.assertValueEqual(first.getInventory().countItem(TarnishMobContent.WELLMAW_TROPHY.asItem()), 1, "trophies of the first");
            // The rest is in the seal, also after a reload.
            WellSealBlockEntity seal = helper.getBlockEntity(SEAL);
            CompoundTag tag = seal.saveWithoutMetadata(level.registryAccess());
            seal.clearContent();
            seal.loadWithComponents(tag, level.registryAccess());
            use(helper, watcher, ItemStack.EMPTY);
            helper.assertTrue(watcher.getInventory().isEmpty(), "a watcher got a share");
            second.teleportTo(level, first.getX(), first.getY(), first.getZ(), 0, 0);
            use(helper, second, ItemStack.EMPTY);
            second.getInventory().selected = 8;
            use(helper, second, ItemStack.EMPTY);
            helper.assertValueEqual(second.getInventory().countItem(TarnishMobContent.WELLMAW_TROPHY.asItem()), 1, "trophies of the second");
            int bones = second.getInventory().countItem(TarnishMobContent.WELLBONE.get());
            helper.assertTrue(bones >= 4 && bones <= 6, bones + " wellbones for the second");
            end(helper, first, second, watcher);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_guard", timeoutTicks = 400)
    public static void theArenaStaysWhole(GameTestHelper helper) {
        BlockPos stone = NEAR.south(3);
        helper.setBlock(stone, Blocks.DIRT);
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        helper.assertFalse(player.gameMode.destroyBlock(helper.absolutePos(stone)), "a block broke");
        level.explode(null, helper.absoluteVec(Vec3.atCenterOf(stone)).x, helper.absoluteVec(Vec3.atCenterOf(stone)).y + 1, helper.absoluteVec(Vec3.atCenterOf(stone)).z, 3, Level.ExplosionInteraction.TNT);
        helper.assertBlockPresent(Blocks.DIRT, stone);
        ItemStack dirt = new ItemStack(Items.DIRT);
        use(level, helper.absolutePos(stone), player, dirt);
        helper.assertTrue(helper.getBlockState(stone.above()).isAir() && dirt.getCount() == 1, "a block was placed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        player.setXRot(90);
        player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
        helper.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET), "a bucket was emptied");
        helper.startSequence().thenExecuteAfter(RISEN, () -> {
            boss.discard();
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(stone)), "the arena stays locked without a boss");
            end(helper, player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_refusals")
    public static void theSealRefuses(GameTestHelper helper) {
        seal(helper);
        ServerPlayer player = player(helper, NEAR);
        ServerLevel level = helper.getLevel();
        ItemStack offering = TarnishMobContent.WELL_OFFERING.toStack(2);
        helper.setBlock(SEAL.offset(1, 3, 1), Blocks.STONE);
        use(helper, player, offering);
        helper.assertTrue(bosses(helper).isEmpty() && offering.getCount() == 2, "it woke without room");
        helper.setBlock(SEAL.offset(1, 3, 1), Blocks.AIR);
        Difficulty before = level.getDifficulty();
        try {
            level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
            use(helper, player, offering);
            helper.assertTrue(bosses(helper).isEmpty() && offering.getCount() == 2, "it woke in a peaceful world");
        } finally {
            level.getServer().setDifficulty(before, true);
        }
        use(helper, player, offering);
        boss(helper);
        use(helper, player, offering);
        helper.assertTrue(offering.getCount() == 1 && bosses(helper).size() == 1, "a second offering was taken");
        helper.assertTrue(helper.getBlockState(SEAL).getDestroySpeed(level, helper.absolutePos(SEAL)) < 0, "the seal can be broken");
        end(helper, player);
        helper.succeed();
    }

    // ---- Attacks ----

    @GameTest(template = "arena_large", batch = "wellmaw_attacks", timeoutTicks = 600)
    public static void attacksCanBeDodged(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Wellmaw boss = new Wellmaw(TarnishMobContent.WELLMAW.get(), level);
        Vec3 middle = helper.absoluteVec(Vec3.atBottomCenterOf(SEAL));
        boss.moveTo(middle.x, middle.y, middle.z, 0, 0);
        level.addFreshEntity(boss);
        ServerPlayer low = player(helper, level, middle.add(5, 0, 0)), high = player(helper, level, middle.add(0, 1.2, 5)), far = player(helper, level, middle.add(60, 0, 0));
        high.setNoGravity(true);
        for (Wellmaw.Attack attack : Wellmaw.Attack.values()) if (attack != Wellmaw.Attack.NONE && attack != Wellmaw.Attack.STUNNED) helper.assertTrue(attack.windup >= 14, attack + " comes without a warning");
        helper.assertFalse(strike(boss, far, 50), "it was hurt from far away");
        helper.startSequence().thenExecute(() -> {
            boss.begin(Wellmaw.Attack.RING);
        }).thenExecuteAfter(Wellmaw.Attack.RING.windup - 2, () -> helper.assertTrue(low.getHealth() == 1000, "the ring hurt during its warning"))
                .thenExecuteAfter(Wellmaw.Attack.RING.recovery, () -> {
            float lost = 1000 - low.getHealth();
            helper.assertTrue(lost > 0 && lost <= Wellmaw.RING_DAMAGE * Knob.BOSS_DAMAGE.get() + 0.01, "the ring did " + lost);
            helper.assertTrue(high.getHealth() == 1000, "the ring hit somebody above it");
            // Aims at the only one left, so that the lines are known.
            leave(high);
            low.setHealth(1000);
            low.invulnerableTime = 0;
            low.teleportTo(level, middle.x + 6, middle.y, middle.z, 0, 0);
            boss.setTarget(low);
            boss.begin(Wellmaw.Attack.ROOTS);
            helper.assertTrue(Math.abs(net.minecraft.util.Mth.wrapDegrees(boss.rootAngle(0) + 90)) < 1, "the roots go towards " + boss.rootAngle(0));
        }).thenExecuteAfter(Wellmaw.Attack.ROOTS.windup - 4, () -> low.teleportTo(level, middle.x + 6, middle.y, middle.z + 4, 0, 0)).thenExecuteAfter(8, () -> {
            helper.assertTrue(low.getHealth() == 1000, "the roots followed somebody who stepped aside");
            low.teleportTo(level, middle.x + 6, middle.y, middle.z, 0, 0);
            boss.setTarget(low);
            boss.begin(Wellmaw.Attack.ROOTS);
        }).thenExecuteAfter(Wellmaw.Attack.ROOTS.windup + 2, () -> {
            helper.assertTrue(low.getHealth() < 1000, "the roots missed");
            low.setHealth(1000);
            low.invulnerableTime = 0;
            low.teleportTo(level, middle.x + 8, middle.y, middle.z, 0, 0);
            helper.assertTrue(boss.isDrawn(low), "nothing draws somebody in the open");
            for (BlockPos pos : BlockPos.betweenClosed(SEAL.offset(5, 0, -1), SEAL.offset(5, 6, 1))) helper.setBlock(pos, Blocks.STONE);
            helper.assertFalse(boss.isDrawn(low), "the pull goes through a wall");
            boss.begin(Wellmaw.Attack.BITE);
        }).thenExecuteAfter(Wellmaw.Attack.BITE.windup + 2, () -> {
            helper.assertTrue(low.getHealth() == 1000, "the bite reached 8 blocks");
            leave(low, far);
            for (BlockPos pos : BlockPos.betweenClosed(SEAL.offset(5, 0, -1), SEAL.offset(5, 6, 1))) helper.setBlock(pos, Blocks.AIR);
            end(helper);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_scaling")
    public static void moreHealthThanTheGameAllows(GameTestHelper helper) {
        ServerPlayer[] players = new ServerPlayer[5];
        for (int i = 0; i < players.length; i++) players[i] = player(helper, NEAR.offset(0, 0, i - 2));
        Wellmaw boss = Wellmaw.rise(helper.getLevel(), helper.absolutePos(SEAL));
        double wanted = Wellmaw.HEALTH * Knob.BOSS_HEALTH.get() * 2.6, is = boss.getMaxHealth() / MobScaling.damageTaken(boss);
        helper.assertTrue(boss.getMaxHealth() <= 1024 && Math.abs(is - wanted) < 1, "five players face " + is + " health instead of " + wanted);
        helper.assertTrue(Math.abs(boss.getAttributeValue(Attributes.ATTACK_DAMAGE) - Wellmaw.DAMAGE * Knob.BOSS_DAMAGE.get()) < 0.01, "damage");
        Vec3 at = boss.position();
        boss.push(3, 3, 3);
        boss.knockback(5, 1, 1);
        helper.assertTrue(boss.position().equals(at) && boss.getDeltaMovement().lengthSqr() < 1e-6, "it can be moved");
        end(helper, players);
        helper.succeed();
    }

    /** Whoever comes down after it has risen counts too. */
    @GameTest(template = "arena_large", batch = "wellmaw_latecomers", timeoutTicks = 400)
    public static void latecomersMakeItStronger(GameTestHelper helper) {
        ServerPlayer first = wake(helper);
        Wellmaw boss = boss(helper);
        double one = Wellmaw.HEALTH * Knob.BOSS_HEALTH.get();
        helper.assertTrue(Math.abs(boss.getMaxHealth() / MobScaling.damageTaken(boss) - one) < 1, "one player faces " + boss.getMaxHealth());
        helper.startSequence().thenExecuteAfter(RISEN, () -> {
            strike(boss, first, 60);
            float left = boss.getHealth() / boss.getMaxHealth();
            helper.assertTrue(left < 1, "no harm");
            ServerPlayer[] late = new ServerPlayer[4];
            for (int i = 0; i < late.length; i++) {
                late[i] = player(helper, NEAR.offset(0, 0, i - 2));
                boss.joined(late[i]);
                boss.joined(late[i]);
            }
            double worth = boss.getMaxHealth() / MobScaling.damageTaken(boss);
            helper.assertTrue(boss.getMaxHealth() <= 1024 && Math.abs(worth - 2.6 * one) < 1, "five players face " + worth + " health instead of " + 2.6 * one);
            helper.assertTrue(Math.abs(boss.getHealth() / boss.getMaxHealth() - left) < 0.001, "it had " + left + " left and now has " + boss.getHealth() / boss.getMaxHealth());
            CompoundTag tag = new CompoundTag();
            boss.save(tag);
            Wellmaw loaded = TarnishMobContent.WELLMAW.get().create(helper.getLevel());
            loaded.load(tag);
            helper.assertTrue(loaded.getMaxHealth() == boss.getMaxHealth() && MobScaling.damageTaken(loaded) == MobScaling.damageTaken(boss) && Math.abs(loaded.getHealth() - boss.getHealth()) < 0.01, "saving changed it");
            MobScaling.growBoss(boss, Wellmaw.HEALTH, Knob.BOSS_HEALTH, 2);
            helper.assertTrue(Math.abs(boss.getMaxHealth() / MobScaling.damageTaken(boss) - worth) < 1, "it shrank");
            leave(late);
            end(helper, first);
        }).thenSucceed();
    }

    /** Nobody can hurt it from a place where nothing reaches them, however they prepared it. */
    @GameTest(template = "arena_large", batch = "wellmaw_no_shelter", timeoutTicks = 1400)
    public static void noPlaceIsSafeFromIt(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        Vec3 middle = boss.position();
        player.setNoGravity(true);
        // In the passage of a real well, on a broken pillar, on its own head, in a pit, high in the air, and at the end of a tunnel.
        Vec3[] places = {new Vec3(-10, 0, -16), new Vec3(8, 5, 8), new Vec3(0.5, boss.getBbHeight(), 0.5), new Vec3(6, -3, 0), new Vec3(6, -6, 0), new Vec3(0, 20, 5), new Vec3(31, 0, 0)};
        var sequence = helper.startSequence().thenIdle(RISEN);
        for (Vec3 place : places) {
            sequence.thenExecute(() -> {
                boss.joined(player);
                boss.setHealth(boss.getMaxHealth());
                Vec3 at = middle.add(place);
                player.teleportTo(level, at.x, at.y, at.z, 0, 0);
                // Walls all round do not help.
                if (place.y == 5) for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-1, -1, -1), player.blockPosition().offset(1, 2, 1)))
                    if (!pos.equals(player.blockPosition()) && !pos.equals(player.blockPosition().above())) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                player.setDeltaMovement(Vec3.ZERO);
                player.setHealth(1000);
                player.invulnerableTime = 0;
                helper.assertTrue(strike(boss, player, 1), "it cannot be hurt from " + place);
            }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000 && player.getLastDamageSource() != null && player.getLastDamageSource().getEntity() == boss, "nothing reaches a player at " + place));
        }
        sequence.thenExecute(() -> {
            BlockPos at = BlockPos.containing(middle.add(8, 5, 8));
            for (BlockPos pos : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 2, 1))) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            end(helper, player);
        }).thenSucceed();
    }

    /** The answer to a safe place is fair: it is announced, and a few steps are enough. */
    @GameTest(template = "arena_large", batch = "wellmaw_seek", timeoutTicks = 400)
    public static void seekingRootsCanBeDodged(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        Vec3 spot = boss.position().add(8, 4, 0);
        player.setNoGravity(true);
        Runnable begin = () -> {
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            player.setHealth(1000);
            player.invulnerableTime = 0;
            boss.setTarget(player);
            boss.begin(Wellmaw.Attack.SEEK);
            helper.assertTrue(boss.position().add(boss.seekSpot()).distanceTo(spot) < 0.01, "it aims at " + boss.seekSpot());
        };
        helper.assertTrue(boss.isInReachOfRoots(player), "it seeks somebody who stands in the open");
        helper.startSequence().thenExecuteAfter(RISEN, begin).thenExecuteAfter(Wellmaw.Attack.SEEK.windup - 2, () -> {
            helper.assertTrue(player.getHealth() == 1000, "it hurt during its warning");
            player.teleportTo(level, spot.x, spot.y, spot.z + Wellmaw.SEEK_RADIUS + 0.4, 0, 0);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(player.getHealth() == 1000, "it hit somebody who stepped aside");
            begin.run();
        }).thenExecuteAfter(Wellmaw.Attack.SEEK.windup + 2, () -> {
            float lost = 1000 - player.getHealth();
            helper.assertTrue(lost > 0 && lost <= Wellmaw.ROOT_DAMAGE * Knob.BOSS_DAMAGE.get() + 0.01, "it did " + lost);
            end(helper, player);
        }).thenSucceed();
    }

    /** Whoever hurts it, or lets something hurt it, must be where it can hit back. */
    @GameTest(template = "arena_large", batch = "wellmaw_far_harm", timeoutTicks = 400)
    public static void harmFromOutsideDoesNothing(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        ServerLevel level = helper.getLevel();
        Wellmaw boss = boss(helper);
        Vec3 middle = boss.position();
        net.minecraft.world.entity.animal.Wolf wolf = spawn(helper, EntityType.WOLF, NEAR);
        wolf.setNoAi(true);
        wolf.tame(player);
        LivingEntity golem = spawn(helper, EntityType.IRON_GOLEM, NEAR.north(2));
        ((Mob) golem).setNoAi(true);
        net.minecraft.world.entity.projectile.Arrow arrow = new net.minecraft.world.entity.projectile.Arrow(level, middle.x + 4, middle.y + 2, middle.z, new ItemStack(Items.ARROW), null);
        var sources = List.of(boss.damageSources().playerAttack(player), boss.damageSources().mobAttack(wolf), boss.damageSources().mobAttack(golem), boss.damageSources().arrow(arrow, arrow), boss.damageSources().explosion(null, null));
        helper.startSequence().thenExecuteAfter(RISEN, () -> {
            for (var source : sources) {
                boss.invulnerableTime = 0;
                helper.assertTrue(boss.hurt(source, 5), source + " does nothing with a player near");
            }
            player.setNoGravity(true);
            player.teleportTo(level, middle.x + Wellmaw.REACH + 1, middle.y, middle.z, 0, 0);
            for (var source : sources) {
                boss.invulnerableTime = 0;
                helper.assertFalse(boss.hurt(source, 5), source + " hurts it with nobody near");
            }
            player.teleportTo(level, middle.x + 5, middle.y, middle.z, 0, 0);
            strike(boss, player, HUGE);
        }).thenExecuteAfter(SETTLE, () -> {
            // Close to an anchor by the wall, but too far from the boss.
            WellAnchor anchor = boss.anchors(level).stream().max(java.util.Comparator.comparingDouble(a -> a.distanceToSqr(boss))).orElseThrow();
            Vec3 out = anchor.position().subtract(middle).multiply(1, 0, 1).normalize().scale(Wellmaw.REACH + 1).add(middle);
            player.teleportTo(level, out.x, out.y, out.z, 0, 0);
            helper.assertTrue(player.distanceToSqr(anchor) < Wellmaw.REACH * Wellmaw.REACH, "the anchor is too far");
            helper.assertFalse(strike(anchor, player, 5), "an anchor can be hurt by somebody whom the boss cannot reach");
            player.teleportTo(level, middle.x + 5, middle.y, middle.z, 0, 0);
            helper.assertTrue(strike(anchor, player, 5), "an anchor cannot be hurt");
            end(helper, player);
        }).thenSucceed();
    }

    /** Somebody on the land above did not ask for a fight. */
    @GameTest(template = "arena_large", batch = "wellmaw_passer", timeoutTicks = 600)
    public static void passersByAreLeftAlone(GameTestHelper helper) {
        ServerPlayer player = wake(helper);
        Wellmaw boss = boss(helper);
        player.setNoGravity(true);
        player.teleportTo(helper.getLevel(), boss.getX() + 26, boss.getY(), boss.getZ(), 0, 0);
        helper.startSequence().thenExecuteAfter(RISEN + 160, () -> {
            helper.assertTrue(boss.getTarget() == null && player.getHealth() == 1000, "it attacks somebody outside who did nothing");
            helper.assertTrue(strike(boss, player, 5), "it cannot be hurt from there");
        }).thenWaitUntil(() -> helper.assertTrue(player.getHealth() < 1000, "it does not strike back")).thenExecute(() -> end(helper, player)).thenSucceed();
    }

    /** The client starts to draw an attack when it hears of it, so the same one again must be sent again. */
    @GameTest(template = "arena_large", batch = "wellmaw_twice")
    public static void theSameAttackTwiceIsSentTwice(GameTestHelper helper) {
        Wellmaw boss = TarnishMobContent.WELLMAW.get().create(helper.getLevel());
        boss.begin(Wellmaw.Attack.RING);
        helper.assertTrue(boss.getEntityData().packDirty() != null, "the first ring is not sent");
        boss.begin(Wellmaw.Attack.RING);
        helper.assertTrue(boss.getEntityData().packDirty() != null, "the second ring is not sent");
        helper.succeed();
    }

    /** A failed test must not leave its player behind for all others. */
    @GameTest(template = "arena_large", batch = "wellmaw_leaver")
    public static void testPlayersLeaveAfterAFailure(GameTestHelper helper) {
        ServerPlayer player = player(helper, NEAR);
        helper.assertTrue(isOnline(player), "the player did not join");
        Leaver leaver = new Leaver(player);
        leaver.testFailed(helper.testInfo, null);
        helper.assertFalse(isOnline(player), "the player stays");
        leaver.testFailed(helper.testInfo, null);
        helper.succeed();
    }

    /** The real place, in the real Tarnish. */
    @GameTest(template = "arena", batch = "wellmaw_last_well", timeoutTicks = 400)
    public static void itFitsIntoALastWell(GameTestHelper helper) {
        ServerLevel level = TestTarnish.open(helper.getLevel().getServer());
        var generator = level.getChunkSource().getGenerator();
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(LastWell.KEY);
        StructureStart start = StructureStart.INVALID_START;
        for (int i = 0; i < 40 && !start.isValid(); i++) {
            ChunkPos chunk = new ChunkPos(ThreadLocalRandom.current().nextInt(-9000, 9000), ThreadLocalRandom.current().nextInt(-9000, 9000));
            start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(), level.getChunkSource().randomState(), level.getStructureManager(), level.getSeed(), chunk, 0, level, b -> true);
        }
        helper.assertTrue(start.isValid(), "there is no well anywhere");
        StructureStart well = start;
        BoundingBox all = well.getBoundingBox(), hall = well.getPieces().getFirst().getBoundingBox();
        ChunkPos from = new ChunkPos(SectionPos.blockToSectionCoord(all.minX()), SectionPos.blockToSectionCoord(all.minZ())), to = new ChunkPos(SectionPos.blockToSectionCoord(all.maxX()), SectionPos.blockToSectionCoord(all.maxZ()));
        ChunkPos.rangeClosed(from, to).forEach(c -> level.getChunk(c.x, c.z));
        ChunkPos.rangeClosed(from, to).forEach(c -> well.placeInChunk(level, level.structureManager(), generator, level.getRandom(),
                new BoundingBox(c.getMinBlockX(), level.getMinBuildHeight(), c.getMinBlockZ(), c.getMaxBlockX(), level.getMaxBuildHeight(), c.getMaxBlockZ()), c));
        BlockPos seal = new BlockPos(hall.minX(), hall.minY(), hall.minZ()).offset(LastWell.SEAL);
        helper.assertTrue(level.getBlockState(seal).is(TarnishMobContent.WELL_SEAL) && level.getBlockEntity(seal) instanceof WellSealBlockEntity, "there is no working seal, but " + level.getBlockState(seal));
        ServerPlayer player = player(helper, level, Vec3.atBottomCenterOf(seal.offset(6, 0, 0)));
        use(level, seal, player, TarnishMobContent.WELL_OFFERING.toStack());
        List<Wellmaw> found = level.getEntitiesOfClass(Wellmaw.class, new AABB(seal).inflate(3));
        helper.assertValueEqual(found.size(), 1, "bosses");
        Wellmaw boss = found.getFirst();
        helper.assertTrue(level.noBlockCollision(boss, boss.getBoundingBox().deflate(0.01).setMinY(seal.getY() + 0.5)), "it stands in a wall");
        helper.assertTrue(boss.arena() != null && boss.arena().isInside(seal.offset(LastWell.RADIUS, 3, 0)) && boss.arena().isInside(seal.offset(0, 3, -LastWell.RADIUS)), "arena " + boss.arena());
        boss.setHealth(boss.getMaxHealth() * 0.5f);
        // The land around is not made yet, so the game does not move anything here.
        for (int i = 0; i < RISEN + 10; i++) {
            boss.tickCount++;
            boss.tick();
        }
        helper.assertTrue(boss.isPowered(), "there is no shield in phase " + boss.phase());
        helper.startSequence().thenExecute(() -> {
            for (WellAnchor anchor : boss.anchors(level)) {
                double out = Math.sqrt(anchor.distanceToSqr(boss));
                helper.assertTrue(out > 8 && out <= 16 && level.noBlockCollision(anchor, anchor.getBoundingBox()), "an anchor stands " + out + " blocks out");
            }
            helper.assertValueEqual(boss.anchors(level).size(), Wellmaw.ANCHORS, "anchors");
            helper.assertTrue(boss.callRustlings(level) >= Wellmaw.CALLED, "too few rustlings found a place");
            level.getEntitiesOfClass(Mob.class, new AABB(seal).inflate(30)).forEach(Entity::discard);
            leave(player);
        }).thenSucceed();
    }

    // ---- Creatures ----

    private static <T extends Mob> T spawn(GameTestHelper helper, EntityType<T> type, BlockPos at) {
        T mob = helper.spawn(type, at);
        mob.setPersistenceRequired();
        return mob;
    }

    @GameTest(template = "arena")
    public static void slagwalkerIsWeakBehind(GameTestHelper helper) {
        Slagwalker walker = spawn(helper, TarnishMobContent.SLAGWALKER.get(), new BlockPos(4, 2, 4));
        walker.setNoAi(true);
        walker.setYBodyRot(0);
        LivingEntity ahead = spawn(helper, EntityType.PIG, new BlockPos(4, 2, 6)), behind = spawn(helper, EntityType.PIG, new BlockPos(4, 2, 2)), beside = spawn(helper, EntityType.PIG, new BlockPos(6, 2, 4));
        helper.assertValueEqual(walker.exposure(walker.damageSources().mobAttack(ahead)), Slagwalker.FRONT, "from the front");
        helper.assertValueEqual(walker.exposure(walker.damageSources().mobAttack(behind)), Slagwalker.BACK, "from behind");
        helper.assertValueEqual(walker.exposure(walker.damageSources().mobAttack(beside)), 1f, "from the side");
        helper.assertValueEqual(walker.exposure(walker.damageSources().magic()), 1f, "from nowhere");
        for (LivingEntity pig : List.of(ahead, behind, beside)) pig.discard();
        helper.succeed();
    }

    /** Embers set fire to creatures, but never to blocks. */
    @GameTest(template = "arena", timeoutTicks = 200)
    public static void embersBurnNothingDown(GameTestHelper helper) {
        for (int x = 1; x < 8; x++) for (int z = 1; z < 8; z++) helper.setBlock(new BlockPos(x, 1, z), Blocks.OAK_PLANKS);
        Slagwalker walker = spawn(helper, TarnishMobContent.SLAGWALKER.get(), new BlockPos(4, 2, 4));
        LivingEntity pig = spawn(helper, EntityType.PIG, new BlockPos(4, 2, 4));
        walker.setNoAi(false);
        helper.succeedWhen(() -> {
            helper.assertTrue(pig.getRemainingFireTicks() > 0, "the pig does not burn");
            for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) for (int y = 1; y < 4; y++) helper.assertFalse(helper.getBlockState(new BlockPos(x, y, z)).is(Blocks.FIRE), "there is fire");
            walker.discard();
            pig.discard();
        });
    }

    @GameTest(template = "arena", batch = "wellmaw_metal")
    public static void rustlingsEatOnlyWhenAllowed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Rustling rustling = spawn(helper, TarnishMobContent.RUSTLING.get(), new BlockPos(4, 2, 4));
        Vec3 at = rustling.position();
        ItemEntity iron = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT, 2)), bread = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.BREAD));
        level.addFreshEntity(iron);
        level.addFreshEntity(bread);
        boolean before = AetherConfig.RUSTLINGS_EAT_METAL.get();
        try {
            AetherConfig.RUSTLINGS_EAT_METAL.set(false);
            helper.assertFalse(rustling.eat(iron), "it ate although the settings forbid it");
            AetherConfig.RUSTLINGS_EAT_METAL.set(true);
            helper.assertTrue(rustling.eat(iron) && iron.getItem().getCount() == 1 && iron.isAlive(), "it did not eat one ingot");
            helper.assertTrue(rustling.eat(iron) && !iron.isAlive(), "it did not finish");
            helper.assertFalse(rustling.eat(iron) || rustling.eat(bread), "it ate something that it should not");
        } finally {
            AetherConfig.RUSTLINGS_EAT_METAL.set(before);
        }
        bread.discard();
        rustling.discard();
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_crowd")
    public static void rustlingsDoNotFillTheLand(GameTestHelper helper) {
        BlockPos at = helper.absolutePos(new BlockPos(8, 2, 8));
        helper.assertFalse(Rustling.isCrowded(helper.getLevel(), at), "it is crowded already");
        List<Rustling> swarm = new java.util.ArrayList<>();
        for (int i = 0; i < Rustling.CROWD; i++) swarm.add(spawn(helper, TarnishMobContent.RUSTLING.get(), new BlockPos(2 + i, 2, 3)));
        helper.assertTrue(Rustling.isCrowded(helper.getLevel(), at), "there is no limit");
        swarm.forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_hushling", timeoutTicks = 900)
    public static void hushlingsHearButDoNotSee(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(new BlockPos(14, 2, 14), Blocks.DIRT);
        Hushling hushling = spawn(helper, TarnishMobContent.HUSHLING.get(), new BlockPos(8, 2, 8));
        ServerPlayer player = player(helper, new BlockPos(12, 2, 8));
        helper.startSequence().thenExecuteAfter(40, () -> {
            helper.assertTrue(hushling.isHiding() && hushling.getTarget() == null, "it noticed somebody who stood still");
            helper.assertTrue(hushling.getBbHeight() < 1.2, "a stump is " + hushling.getBbHeight() + " high");
            helper.assertTrue(player.gameMode.destroyBlock(helper.absolutePos(new BlockPos(14, 2, 14))), "the block did not break");
            helper.assertTrue(!hushling.isHiding() && hushling.getTarget() == player, "it did not hear a block break");
            helper.assertTrue(hushling.getBbHeight() > 2, "it did not stand up");
            player.teleportTo(level, player.getX(), player.getY() + 9, player.getZ() + 9, 0, 0);
            player.setNoGravity(true);
        }).thenWaitUntil(() -> helper.assertTrue(hushling.isHiding(), "it does not hide again")).thenExecute(() -> {
            CompoundTag tag = new CompoundTag();
            hushling.save(tag);
            Hushling copy = TarnishMobContent.HUSHLING.get().create(level);
            copy.load(tag);
            helper.assertTrue(copy.isHiding(), "hiding is not saved");
            Vec3 near = hushling.position().add(6, 0, 0);
            player.teleportTo(level, near.x, near.y, near.z, 0, 0);
            player.setSprinting(true);
        }).thenWaitUntil(() -> helper.assertTrue(hushling.getTarget() == player, "it did not hear somebody run")).thenExecute(() -> {
            hushling.discard();
            leave(player);
        }).thenSucceed();
    }

    @GameTest(template = "arena_large", batch = "wellmaw_weeper", timeoutTicks = 400)
    public static void weepersShootThree(GameTestHelper helper) {
        Weeper weeper = spawn(helper, TarnishMobContent.WEEPER.get(), new BlockPos(3, 4, 8));
        LivingEntity shardling = spawn(helper, EntityContent.SHARDLING.get(), new BlockPos(8, 2, 8));
        shardling.setInvulnerable(false);
        ((Mob) shardling).setNoAi(true);
        ServerPlayer player = player(helper, new BlockPos(13, 2, 8));
        AABB arena = new AABB(helper.absolutePos(SEAL)).inflate(24);
        java.util.Set<UUID> bolts = new java.util.HashSet<>();
        int[] first = {-1};
        helper.onEachTick(() -> {
            for (TarnBolt bolt : helper.getLevel().getEntitiesOfClass(TarnBolt.class, arena)) if (bolts.add(bolt.getUUID()) && first[0] < 0) first[0] = weeper.tickCount;
        });
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(first[0] >= 0, "no shot")).thenExecuteAfter(30, () -> {
            helper.assertValueEqual(bolts.size(), Weeper.SHOTS, "shots of one volley");
            helper.assertTrue(first[0] >= 20, "it shot without a warning");
            // Through one of its own kind.
            TarnBolt bolt = new TarnBolt(helper.getLevel(), weeper, 5);
            Vec3 from = shardling.position().add(-1.5, 0.3, 0);
            bolt.setPos(from);
            bolt.shoot(1, 0, 0, 1, 0);
            helper.getLevel().addFreshEntity(bolt);
        }).thenExecuteAfter(6, () -> {
            helper.assertTrue(shardling.getHealth() == shardling.getMaxHealth(), "a splinter hit one of its own kind");
            weeper.discard();
            shardling.discard();
            leave(player);
        }).thenSucceed();
    }

    @GameTest(template = "arena", batch = "wellmaw_lampback")
    public static void fourLampbacksCleanseAChunk(GameTestHelper helper) {
        if (!Corruption.enabled()) {
            helper.succeed();
            return;
        }
        ServerLevel level = helper.getLevel();
        // All in one chunk, wherever the test stands.
        BlockPos inside = helper.absolutePos(new BlockPos(4, 2, 4));
        ChunkPos chunk = new ChunkPos(inside);
        List<Lampback> herd = new java.util.ArrayList<>();
        for (int i = 0; i < Lampback.MOST_IN_CHUNK + 2; i++) {
            Lampback lampback = spawn(helper, TarnishMobContent.LAMPBACK.get(), new BlockPos(4, 2, 4));
            lampback.setNoAi(true);
            herd.add(lampback);
        }
        float before = Corruption.get(level, inside);
        Corruption.add(level, inside, 100);
        float dirty = Corruption.get(level, inside);
        long counted = herd.stream().filter(l -> l.cleanse(level)).count();
        helper.assertValueEqual((int) counted, Lampback.MOST_IN_CHUNK, "lampbacks that count in " + chunk);
        helper.assertTrue(Math.abs(dirty - Corruption.get(level, inside) - Lampback.MOST_IN_CHUNK * Lampback.CLEANSED) < 0.01, "they took " + (dirty - Corruption.get(level, inside)));
        Corruption.set(level, inside, before);
        helper.assertTrue(herd.getFirst().isFood(new ItemStack(com.aetherworks.tarnish.TarnishContent.HUSHWOOD_LEAVES)), "they do not eat hushwood leaves");
        Lampback young = (Lampback) herd.getFirst().getBreedOffspring(level, herd.getLast());
        helper.assertTrue(young != null, "they have no young");
        herd.forEach(Entity::discard);
        helper.succeed();
    }

    /** They keep what they are through saving, and grow with the settings only once. */
    @GameTest(template = "arena")
    public static void creaturesAreScaledOnce(GameTestHelper helper) {
        for (EntityType<? extends net.minecraft.world.entity.monster.Monster> type : TarnishMobContent.hostile()) {
            Mob mob = spawn(helper, type, new BlockPos(4, 2, 4));
            double base = mob.getAttributeBaseValue(Attributes.MAX_HEALTH);
            helper.assertTrue(Math.abs(mob.getMaxHealth() - base * Knob.MOB_HEALTH.get()) < 0.01, type + " has " + mob.getMaxHealth());
            helper.assertTrue(mob.getType().is(EntityContent.CORRUPTED), type + " is not corrupted");
            CompoundTag tag = new CompoundTag();
            mob.save(tag);
            mob.discard();
            Entity again = EntityType.loadEntityRecursive(tag, helper.getLevel(), e -> e);
            helper.getLevel().addFreshEntity(again);
            helper.assertTrue(Math.abs(((Mob) again).getMaxHealth() - base * Knob.MOB_HEALTH.get()) < 0.01, type + " grew to " + ((Mob) again).getMaxHealth());
            again.discard();
            helper.assertTrue(helper.getLevel().getServer().reloadableRegistries().getLootTable(type.getDefaultLootTable()) != net.minecraft.world.level.storage.loot.LootTable.EMPTY, type + " drops nothing");
        }
        Slagwalker guard = TarnishMobContent.SLAGWALKER.get().create(helper.getLevel());
        guard.moveTo(helper.absoluteVec(new Vec3(4, 2, 4)));
        guard.finalizeSpawn(helper.getLevel(), helper.getLevel().getCurrentDifficultyAt(guard.blockPosition()), MobSpawnType.STRUCTURE, null);
        helper.assertTrue(guard.isPersistenceRequired(), "the guards of a ruin vanish");
        helper.succeed();
    }

    private WellmawTests() {}
}
