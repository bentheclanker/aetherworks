package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.config.AetherConfig;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeFeatureContent;
import com.aetherworks.node.NodeType;
import com.aetherworks.node.aura.AuraEffects;
import com.aetherworks.node.aura.AuraLevel;
import com.aetherworks.node.aura.AuraRules;
import com.aetherworks.node.aura.AuraState;
import com.aetherworks.node.aura.NodeAuras;
import com.aetherworks.research.Journal;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Research;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * What nodes do to players, crops and monsters nearby. A node reaches into the arenas beside its own, so each test has a batch
 * of its own and takes its nodes away. Harmful nodes are volatile ones without aether, which can neither strike nor corrupt.
 */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class AuraTests {
    private static final BlockPos CENTRE = new BlockPos(4, 3, 4), BESIDE = new BlockPos(6, 2, 4);
    /** Nodes are listed from the tick after they appear, and light needs a moment. */
    private static final int LISTED = 5;

    // ---- Help ----

    private static NodeContents contents(NodeType type, Essence essence, int capacity, int aether) {
        List<Integer> mix = new ArrayList<>(Collections.nCopies(Essence.values().length, 1));
        mix.set(essence.ordinal(), 50);
        return new NodeContents(type, mix, capacity, aether, false);
    }

    private static NodeBlockEntity place(GameTestHelper helper, BlockPos pos, NodeType type, Essence essence, int capacity) {
        helper.setBlock(pos, NodeFeatureContent.NODE.get());
        NodeBlockEntity node = helper.getBlockEntity(pos);
        node.setContents(contents(type, essence, capacity, 0));
        return node;
    }

    private static ServerPlayer player(GameTestHelper helper, BlockPos at) {
        return WellmawTests.player(helper, helper.getLevel(), Vec3.atBottomCenterOf(helper.absolutePos(at)));
    }

    private static NodeType typeOf(AuraLevel level) {
        return switch (level) {
            case HELP -> NodeType.STABLE;
            case WEAK -> NodeType.FADING;
            case HARM, NONE -> NodeType.VOLATILE;
        };
    }

    /** Lets enough seconds pass for harm to start. Returns the second after. */
    private static long pass(ServerLevel level, ServerPlayer player, long second) {
        for (int i = 0; i <= AuraRules.HARM_DELAY; i++) NodeAuras.apply(level, player, second++);
        return second;
    }

    private static void with(ModConfigSpec.BooleanValue setting, boolean value, Runnable body) {
        boolean before = setting.get();
        setting.set(value);
        try {
            body.run();
        } finally {
            setting.set(before);
        }
    }

    private static void near(GameTestHelper helper, double actual, double expected, String what) {
        helper.assertTrue(Math.abs(actual - expected) < 0.01, what + " is " + actual + ", expected " + expected);
    }

    private static int modifiers(ServerPlayer player) {
        int found = 0;
        for (Holder<Attribute> attribute : List.of(Attributes.BURNING_TIME, NeoForgeMod.SWIM_SPEED, Attributes.OXYGEN_BONUS, Attributes.BLOCK_BREAK_SPEED, Attributes.MOVEMENT_SPEED, Attributes.SAFE_FALL_DISTANCE))
            for (Essence essence : Essence.values()) if (player.getAttribute(attribute).hasModifier(AuraEffects.modifier(essence))) found++;
        return found;
    }

    /** Removes the nodes, so that they cannot affect tests that run later. */
    private static void clear(GameTestHelper helper, BlockPos... nodes) {
        for (BlockPos pos : nodes) helper.setBlock(pos, Blocks.AIR);
    }

    // ---- Which node, and how far ----

    @GameTest(template = "arena", batch = "aura_levels")
    public static void nodeTypesHelpOrHarm(GameTestHelper helper) {
        for (NodeType type : NodeType.values()) {
            AuraLevel wanted = switch (type) {
                case STABLE, BRIGHT -> AuraLevel.HELP;
                case FADING -> AuraLevel.WEAK;
                case VOLATILE, TAINTED, RAVENOUS -> AuraLevel.HARM;
            };
            helper.assertValueEqual(AuraLevel.of(type), wanted, type + "");
            helper.assertValueEqual(NodeAuras.active(type), wanted, type + " with the normal settings");
        }
        int[][] ranges = {{400, 9, 13}, {800, 10, 14}, {1600, 12, 16}, {3200, 16, 16}, {12_800, 16, 16}};
        for (int[] range : ranges) {
            near(helper, NodeAuras.range(contents(NodeType.STABLE, Essence.EMBER, range[0], 0)), range[1], "range with a capacity of " + range[0]);
            near(helper, NodeAuras.range(contents(NodeType.BRIGHT, Essence.EMBER, range[0], 0)), range[2], "range of a bright one with " + range[0]);
        }
        AuraState state = AuraState.EMPTY.with(Essence.UMBRA, AuraLevel.HARM).with(Essence.TIDE, AuraLevel.WEAK).with(Essence.UMBRA, AuraLevel.HELP);
        helper.assertTrue(state.level(Essence.UMBRA) == AuraLevel.HELP && state.level(Essence.TIDE) == AuraLevel.WEAK && state.level(Essence.EMBER) == AuraLevel.NONE, "packed as " + state);
        for (Essence essence : Essence.values()) for (AuraLevel level : List.of(AuraLevel.HELP, AuraLevel.WEAK, AuraLevel.HARM))
            for (Object number : ((TranslatableContents) NodeAuras.describe(essence, level).getContents()).getArgs())
                helper.assertTrue(number instanceof Integer i && i > 0, essence + " " + level + " says " + number);
        helper.succeed();
    }

    @GameTest(template = "arena_large", batch = "aura_nearest")
    public static void theNearestNodeOfAnEssenceDecides(GameTestHelper helper) {
        BlockPos a = new BlockPos(4, 3, 8), b = new BlockPos(12, 3, 8), nearA = new BlockPos(6, 2, 8), nearB = new BlockPos(10, 2, 8), between = new BlockPos(8, 2, 8);
        NodeBlockEntity calm = place(helper, a, NodeType.STABLE, Essence.GALE, 1600), wild = place(helper, b, NodeType.VOLATILE, Essence.GALE, 1600);
        ServerPlayer player = player(helper, nearA);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            helper.assertTrue(NodeAuras.source(level, helper.absolutePos(nearA), Essence.GALE) == calm, "the far node decides beside the calm one");
            helper.assertTrue(NodeAuras.source(level, helper.absolutePos(nearB), Essence.GALE) == wild, "the far node decides beside the wild one");
            helper.assertValueEqual(NodeAuras.around(level, helper.absolutePos(nearA)), AuraState.EMPTY.with(Essence.GALE, AuraLevel.HELP), "beside the calm one");
            helper.assertValueEqual(NodeAuras.around(level, helper.absolutePos(nearB)), AuraState.EMPTY.with(Essence.GALE, AuraLevel.HARM), "beside the wild one");
            NodeBlockEntity first = calm.getBlockPos().asLong() < wild.getBlockPos().asLong() ? calm : wild;
            helper.assertTrue(NodeAuras.source(level, helper.absolutePos(between), Essence.GALE) == first, "a draw is not settled by position");
            // A node that may not harm does not block the calm one behind it either.
            with(AetherConfig.HARMFUL_NODE_EFFECTS, false, () -> helper.assertTrue(NodeAuras.source(level, helper.absolutePos(nearB), Essence.GALE) == calm, "a node without effects still counts"));
            with(AetherConfig.NODE_EFFECTS, false, () -> helper.assertValueEqual(NodeAuras.around(level, helper.absolutePos(nearA)), AuraState.EMPTY, "effects while switched off"));

            wild.setContents(calm.contents());
            NodeAuras.apply(level, player, level.getGameTime() / 20);
            near(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.1 * 1.15, "speed near two calm nodes");
            // Other essences work side by side.
            wild.setContents(contents(NodeType.FADING, Essence.LUMEN, 1600, 0));
            helper.assertValueEqual(NodeAuras.around(level, helper.absolutePos(nearA)), AuraState.EMPTY.with(Essence.GALE, AuraLevel.HELP).with(Essence.LUMEN, AuraLevel.WEAK), "two essences");
            WellmawTests.leave(player);
            clear(helper, a, b);
            helper.succeed();
        });
    }

    // ---- Players ----

    @GameTest(template = "arena", batch = "aura_cells")
    public static void everyEffectDoesWhatTheTableSays(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, Essence.EMBER, 800);
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            Mob zombie = EntityType.ZOMBIE.create(level);
            near(helper, NodeAuras.harmStrength(false), 1, "strength of harm in the test world");
            long second = level.getGameTime() / 20;
            for (Essence essence : Essence.values()) for (AuraLevel kind : List.of(AuraLevel.HELP, AuraLevel.WEAK, AuraLevel.HARM)) {
                player.removeAllEffects();
                node.setContents(contents(typeOf(kind), essence, 800, 0));
                second = pass(level, player, second);
                helper.assertValueEqual(NodeAuras.of(player), AuraState.EMPTY.with(essence, kind), "state");
                int i = kind.ordinal() - 1;
                String what = essence + " " + kind + ": ";
                double[] burning = {1, 0.5, 2}, fire = {0, 10, 12.5}, swim = {1.2, 1, 0.8}, digging = {1, 1, 0.8}, speed = {1.15, 1.05, 0.85}, healing = {1.25, 1.1, 0.7}, notice = {0.6, 0.85, 1.5};
                near(helper, player.getAttributeValue(Attributes.BURNING_TIME), essence == Essence.EMBER ? burning[i] : 1, what + "burning time");
                near(helper, player.getAttributeValue(NeoForgeMod.SWIM_SPEED), essence == Essence.TIDE ? swim[i] : 1, what + "swim speed");
                near(helper, player.getAttributeValue(Attributes.OXYGEN_BONUS), essence == Essence.TIDE && kind == AuraLevel.WEAK ? 1 : 0, what + "oxygen");
                near(helper, player.getAttributeValue(Attributes.BLOCK_BREAK_SPEED), essence == Essence.TERRA ? digging[i] : 1, what + "digging");
                near(helper, player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 10, essence == Essence.GALE ? speed[i] : 1, what + "speed");
                near(helper, player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), essence == Essence.GALE && kind == AuraLevel.HELP ? 6 : 3, what + "safe fall");
                near(helper, player.getVisibilityPercent(zombie), essence == Essence.UMBRA ? notice[i] : 1, what + "visibility");
                helper.assertTrue(player.hasEffect(MobEffects.FIRE_RESISTANCE) == (essence == Essence.EMBER && kind == AuraLevel.HELP), what + "fire resistance");
                helper.assertTrue(player.hasEffect(MobEffects.WATER_BREATHING) == (essence == Essence.TIDE && kind == AuraLevel.HELP), what + "water breathing");
                player.setHealth(500);
                player.heal(10);
                near(helper, player.getHealth() - 500, 10 * (essence == Essence.LUMEN ? healing[i] : 1), what + "healing");
                player.setHealth(500);
                player.invulnerableTime = 0;
                player.hurt(player.damageSources().onFire(), 10);
                near(helper, 500 - player.getHealth(), essence == Essence.EMBER ? fire[i] : 10, what + "fire damage");
            }

            // Everything ends at once with the reason for it.
            node.setContents(contents(NodeType.STABLE, Essence.GALE, 800, 0));
            NodeAuras.apply(level, player, second++);
            helper.assertValueEqual(modifiers(player), 2, "modifiers of a calm Gale node");
            Vec3 at = player.position();
            player.setPos(at.add(0, 40, 0));
            NodeAuras.apply(level, player, second++);
            helper.assertTrue(modifiers(player) == 0 && NodeAuras.of(player).equals(AuraState.EMPTY), "effects out of range");
            player.setPos(at);
            NodeAuras.apply(level, player, second++);
            long later = second;
            with(AetherConfig.NODE_EFFECTS, false, () -> {
                NodeAuras.apply(level, player, later);
                helper.assertTrue(modifiers(player) == 0 && NodeAuras.of(player).equals(AuraState.EMPTY), "effects after switching them off");
            });
            node.setContents(contents(NodeType.VOLATILE, Essence.GALE, 800, 0));
            pass(level, player, later + 1);
            helper.assertValueEqual(modifiers(player), 1, "modifiers of a wild Gale node");
            with(AetherConfig.HARMFUL_NODE_EFFECTS, false, () -> {
                NodeAuras.apply(level, player, later + 10);
                helper.assertValueEqual(modifiers(player), 0, "modifiers after switching harm off");
            });
            pass(level, player, later + 11);
            helper.assertValueEqual(modifiers(player), 1, "modifiers before logging out");
            WellmawTests.leave(player);
            helper.assertTrue(modifiers(player) == 0 && NodeAuras.of(player).equals(AuraState.EMPTY), "effects after logging out");
            zombie.discard();
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "aura_harm")
    public static void harmWaitsAndNeverHurts(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.VOLATILE, Essence.TERRA, 800);
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            NodeAuras.refresh(player);
            long second = level.getGameTime() / 20 + 100;
            // Away and back, so that the time counts from here.
            with(AetherConfig.NODE_EFFECTS, false, () -> NodeAuras.apply(level, player, second - 1));
            for (int i = 0; i < 3; i++) {
                NodeAuras.apply(level, player, second + i);
                helper.assertValueEqual(NodeAuras.of(player), AuraState.EMPTY, "after " + i + " seconds");
            }
            NodeAuras.apply(level, player, second + 3);
            helper.assertValueEqual(NodeAuras.of(player).level(Essence.TERRA), AuraLevel.HARM, "after 3 seconds");
            node.setContents(contents(NodeType.STABLE, Essence.TERRA, 800, 0));
            NodeAuras.apply(level, player, second + 4);
            helper.assertValueEqual(NodeAuras.of(player).level(Essence.TERRA), AuraLevel.HELP, "at once after calming the node");

            float health = player.getHealth();
            int food = player.getFoodData().getFoodLevel();
            long time = second + 5;
            for (Essence essence : Essence.values()) {
                node.setContents(contents(NodeType.VOLATILE, essence, 800, 0));
                for (int i = 0; i < 200; i++) NodeAuras.apply(level, player, time++);
                helper.assertValueEqual(NodeAuras.of(player).level(essence), AuraLevel.HARM, essence + "");
                helper.assertTrue(player.getHealth() == health && player.getFoodData().getFoodLevel() == food && player.getActiveEffects().isEmpty(), essence + " hurts by itself");
            }
            for (GameType mode : List.of(GameType.CREATIVE, GameType.SPECTATOR)) {
                player.setGameMode(mode);
                for (int i = 0; i < 5; i++) NodeAuras.apply(level, player, time++);
                helper.assertTrue(NodeAuras.of(player).equals(AuraState.EMPTY) && modifiers(player) == 0, "effects in " + mode);
            }
            WellmawTests.leave(player);
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "aura_potion")
    public static void ownPotionsKeepTheirTimeAndIcon(GameTestHelper helper) {
        place(helper, CENTRE, NodeType.STABLE, Essence.EMBER, 800);
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            long second = level.getGameTime() / 20;
            for (int ticks : new int[]{6000, 40}) {
                player.removeAllEffects();
                player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, ticks));
                for (int i = 0; i < 5; i++) NodeAuras.apply(level, player, second++);
                MobEffectInstance own = player.getEffect(MobEffects.FIRE_RESISTANCE);
                helper.assertTrue(own.getDuration() == ticks && own.showIcon() && own.isVisible() && !own.isAmbient(), "a potion of " + ticks + " ticks became " + own);
            }
            // A potion drunk under the effect shows as usual.
            player.removeAllEffects();
            NodeAuras.apply(level, player, second++);
            MobEffectInstance given = player.getEffect(MobEffects.FIRE_RESISTANCE);
            helper.assertTrue(given != null && given.isAmbient() && !given.showIcon() && !given.isVisible(), "the node gives " + given);
            player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 6000));
            NodeAuras.apply(level, player, second);
            MobEffectInstance drunk = player.getEffect(MobEffects.FIRE_RESISTANCE);
            helper.assertTrue(drunk.getDuration() == 6000 && drunk.showIcon(), "a potion under the effect became " + drunk);
            WellmawTests.leave(player);
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    // ---- Crops and spawns ----

    /** Grows wheat for many seconds within one tick. Returns the ticks it got and how often it grew. */
    private static int[] grow(ServerLevel level, NodeBlockEntity node, List<BlockPos> field, int seconds) {
        RandomSource random = RandomSource.create(42);
        int picks = NodeAuras.picks(level, node), ticks = 0, grown = 0;
        for (int i = 0; i < seconds; i++) {
            int now = NodeAuras.growCrops(level, node, random, picks);
            ticks += now;
            if (now == 0) continue;
            for (BlockPos pos : field) {
                int age = level.getBlockState(pos).getValue(CropBlock.AGE);
                if (age == 0) continue;
                grown += age;
                level.setBlock(pos, Blocks.WHEAT.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return new int[]{ticks, grown};
    }

    @GameTest(template = "arena", batch = "aura_crops")
    public static void calmTerraNodesGrowCrops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<BlockPos> field = new ArrayList<>();
        for (int x = 2; x <= 6; x++) for (int z = 2; z <= 6; z++) {
            helper.setBlock(new BlockPos(x, 1, z), Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, 7));
            helper.setBlock(new BlockPos(x, 2, z), Blocks.WHEAT);
            field.add(helper.absolutePos(new BlockPos(x, 2, z)));
        }
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, Essence.TERRA, 800);
        helper.runAfterDelay(LISTED, () -> {
            GameRules.IntegerValue rule = level.getGameRules().getRule(GameRules.RULE_RANDOMTICKING);
            int before = rule.get(), seconds = 5000;
            float corruption = Corruption.get(level, field.getFirst());
            try {
                rule.set(0, null);
                helper.assertValueEqual(NodeAuras.picks(level, node), 0, "picks without random ticks");
                rule.set(3, null);
                helper.assertValueEqual(NodeAuras.picks(level, node), 29, "picks at range 10");
                node.setContents(contents(NodeType.STABLE, Essence.TERRA, 3200, 0));
                helper.assertValueEqual(NodeAuras.picks(level, node), 72, "picks at range 16");
                node.setContents(contents(NodeType.STABLE, Essence.TERRA, 800, 0));

                for (BlockPos pos : field) Corruption.set(level, pos, 0);
                // What the game gives the field in the same time.
                double normal = 3 / 4096.0 * 20 * field.size() * seconds;
                int[] calm = grow(level, node, field, seconds);
                helper.assertTrue(Math.abs(calm[0] / normal - 0.5) < 0.06, "extra ticks are " + calm[0] / normal + " of the normal ones");
                helper.assertTrue(calm[1] > 60, "the wheat grew " + calm[1] + " times");

                for (BlockPos pos : field) Corruption.set(level, pos, Corruption.MAX);
                int[] corrupted = grow(level, node, field, seconds);
                helper.assertTrue(corrupted[0] > 0 && corrupted[1] * 3 < calm[1], "on corrupted land it grew " + corrupted[1] + " times, and " + calm[1] + " on clean land");
                for (BlockPos pos : field) Corruption.set(level, pos, 0);

                node.setContents(contents(NodeType.FADING, Essence.TERRA, 800, 0));
                double weak = grow(level, node, field, seconds)[0] / normal;
                helper.assertTrue(Math.abs(weak - 0.15) < 0.05, "a fading node gives " + weak);
                for (NodeType type : List.of(NodeType.VOLATILE, NodeType.TAINTED, NodeType.RAVENOUS)) {
                    node.setContents(contents(type, Essence.TERRA, 800, 0));
                    helper.assertTrue(NodeAuras.picks(level, node) == 0 && NodeAuras.growCrops(level, node, RandomSource.create(1), 5000) == 0, type + " ticks crops");
                }
                node.setContents(contents(NodeType.STABLE, Essence.EMBER, 800, 0));
                helper.assertValueEqual(NodeAuras.picks(level, node), 0, "picks of an Ember node");
            } finally {
                rule.set(before, null);
                for (BlockPos pos : field) {
                    Corruption.set(level, pos, corruption);
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.setBlock(pos.below(), Blocks.SMOOTH_STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                clear(helper, CENTRE);
            }
            helper.succeed();
        });
    }

    private static boolean isStopped(ServerLevel level, BlockPos pos, EntityType<? extends Mob> type, MobSpawnType reason) {
        Mob mob = type.create(level);
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        var event = NeoForge.EVENT_BUS.post(new MobSpawnEvent.PositionCheck(mob, level, reason, null));
        mob.discard();
        return event.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL;
    }

    @GameTest(template = "arena", batch = "aura_spawns", timeoutTicks = 200)
    public static void calmLumenNodesStopMonstersUnderOpenSky(GameTestHelper helper) {
        BlockPos open = new BlockPos(7, 2, 7), roofed = new BlockPos(2, 2, 2);
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) helper.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
        NodeBlockEntity node = place(helper, new BlockPos(6, 3, 6), NodeType.STABLE, Essence.LUMEN, 800);
        ServerLevel level = helper.getLevel();
        BlockPos sky = helper.absolutePos(open), roof = helper.absolutePos(roofed);
        // The game works light out in the background, which takes longer on a busy computer.
        helper.startSequence().thenIdle(20).thenWaitUntil(() -> helper.assertTrue(level.canSeeSky(sky) && !level.canSeeSky(roof), "the light is not as this test needs it")).thenExecute(() -> {
            helper.assertTrue(isStopped(level, sky, EntityType.ZOMBIE, MobSpawnType.NATURAL), "a monster appears under open sky");
            helper.assertFalse(isStopped(level, roof, EntityType.ZOMBIE, MobSpawnType.NATURAL), "a monster under a roof is stopped");
            helper.assertFalse(isStopped(level, sky, EntityType.ZOMBIE, MobSpawnType.SPAWNER), "a monster from a spawner is stopped");
            helper.assertFalse(isStopped(level, sky, EntityType.COW, MobSpawnType.NATURAL), "a cow is stopped");
            node.setContents(contents(NodeType.FADING, Essence.LUMEN, 800, 0));
            int stopped = 0;
            for (int i = 0; i < 1000; i++) if (isStopped(level, sky, EntityType.ZOMBIE, MobSpawnType.NATURAL)) stopped++;
            helper.assertTrue(stopped > 400 && stopped < 600, "a fading node stops " + stopped + " of 1000");
            node.setContents(contents(NodeType.VOLATILE, Essence.LUMEN, 800, 0));
            helper.assertFalse(isStopped(level, sky, EntityType.ZOMBIE, MobSpawnType.NATURAL), "a wild node stops monsters");
            clear(helper, new BlockPos(6, 3, 6));
            helper.succeed();
        });
    }

    // ---- Limits ----

    @GameTest(template = "arena", batch = "aura_boss")
    public static void bossesEndEffectsAndNodesPayNothing(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.STABLE, Essence.GALE, 800);
        node.setContents(contents(NodeType.STABLE, Essence.GALE, 800, 800));
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            NodeContents before = node.contents();
            long second = level.getGameTime() / 20;
            for (int i = 0; i < 100; i++) NodeAuras.apply(level, player, second++);
            helper.assertTrue(node.contents().equals(before), "the node became " + node.contents());
            helper.assertValueEqual(modifiers(player), 2, "modifiers without a boss");

            Mob boss = EntityType.WITHER.create(level);
            boss.setNoAi(true);
            boss.setPos(player.position().add(0, AuraRules.BOSS_RANGE - 2, 0));
            level.addFreshEntity(boss);
            NodeAuras.apply(level, player, second++);
            helper.assertTrue(NodeAuras.of(player).equals(AuraState.EMPTY) && modifiers(player) == 0, "effects near a boss");
            boss.setPos(player.position().add(0, AuraRules.BOSS_RANGE + 2, 0));
            NodeAuras.apply(level, player, second++);
            helper.assertValueEqual(modifiers(player), 2, "modifiers with a boss far away");
            boss.setPos(player.position().add(0, 10, 0));
            boss.discard();
            NodeAuras.apply(level, player, second++);
            helper.assertValueEqual(modifiers(player), 2, "modifiers after the boss is gone");

            // A boss sees through it.
            node.setContents(contents(NodeType.STABLE, Essence.UMBRA, 800, 800));
            NodeAuras.apply(level, player, second);
            near(helper, player.getVisibilityPercent(boss), 1, "visibility for a boss");
            WellmawTests.leave(player);
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    /** A skeleton notices players from 16 blocks away, and this one stands 20.5 away. It can turn, but not walk. */
    @GameTest(template = "arena_large", batch = "aura_hunt", timeoutTicks = 800)
    public static void wildUmbraNodesLetMonstersHuntFromFarther(GameTestHelper helper) {
        BlockPos nest = new BlockPos(1, 2, 1), prey = new BlockPos(16, 2, 15), at = new BlockPos(16, 3, 9);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = player(helper, prey);
        Mob skeleton = EntityType.SKELETON.create(level);
        skeleton.setPos(Vec3.atBottomCenterOf(helper.absolutePos(nest)));
        skeleton.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        skeleton.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        skeleton.setPersistenceRequired();
        level.addFreshEntity(skeleton);
        helper.assertTrue(skeleton.distanceTo(player) > 1.25 * skeleton.getAttributeBaseValue(Attributes.FOLLOW_RANGE), "it stands too near");
        helper.startSequence().thenExecuteFor(80, () -> helper.assertTrue(skeleton.getTarget() == null, "it notices the player without the effect"))
                .thenExecute(() -> place(helper, at, NodeType.VOLATILE, Essence.UMBRA, 800))
                .thenWaitUntil(() -> helper.assertTrue(skeleton.getTarget() == player, "it does not notice the player"))
                .thenExecute(() -> helper.assertTrue(skeleton.getAttribute(Attributes.FOLLOW_RANGE).hasModifier(AuraEffects.HUNT), "its range did not grow"))
                .thenExecuteFor(40, () -> helper.assertTrue(skeleton.getTarget() == player, "it lost the player"))
                .thenExecute(() -> clear(helper, at))
                .thenWaitUntil(() -> helper.assertTrue(skeleton.getTarget() == null, "it still hunts after the effect"))
                .thenExecute(() -> {
                    helper.assertFalse(skeleton.getAttribute(Attributes.FOLLOW_RANGE).hasModifier(AuraEffects.HUNT), "its range stayed larger");
                    skeleton.discard();
                    WellmawTests.leave(player);
                }).thenSucceed();
    }

    /** Ticks the player's body this often within one tick of the game. Returns the damage taken. */
    private static float hold(ServerPlayer player, int ticks) {
        float health = player.getHealth();
        for (int i = 0; i < ticks; i++) {
            player.invulnerableTime = 0;
            player.baseTick();
        }
        return health - player.getHealth();
    }

    @GameTest(template = "arena", batch = "aura_air")
    public static void wildTideNodesUseUpAirButDrownNoFaster(GameTestHelper helper) {
        NodeBlockEntity node = place(helper, CENTRE, NodeType.VOLATILE, Essence.EMBER, 800);
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        helper.runAfterDelay(LISTED, () -> {
            helper.setBlock(BESIDE, Blocks.WATER);
            helper.setBlock(BESIDE.above(), Blocks.WATER);
            player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BESIDE)));
            // The first tick finds out that the eyes are under water.
            hold(player, 2);
            long second = level.getGameTime() / 20;
            int[] lost = new int[2];
            float[] drowned = new float[2];
            for (int run = 0; run < 2; run++) {
                node.setContents(contents(NodeType.VOLATILE, run == 0 ? Essence.EMBER : Essence.TIDE, 800, 0));
                second = pass(level, player, second);
                player.setAirSupply(300);
                hold(player, 100);
                lost[run] = 300 - player.getAirSupply();
                player.setAirSupply(0);
                drowned[run] = hold(player, 200);
            }
            helper.assertValueEqual(lost[0], 100, "air used without the effect");
            helper.assertValueEqual(lost[1], 200, "air used with the effect");
            helper.assertTrue(drowned[0] > 0 && drowned[1] == drowned[0], "drowning took " + drowned[1] + " with the effect and " + drowned[0] + " without");
            // The last breath does not run into the time before the first damage.
            player.setAirSupply(1);
            hold(player, 1);
            helper.assertValueEqual(player.getAirSupply(), 0, "air after the last breath");
            WellmawTests.leave(player);
            helper.setBlock(BESIDE.above(), Blocks.AIR);
            helper.setBlock(BESIDE, Blocks.AIR);
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    @GameTest(template = "arena", batch = "aura_body")
    public static void newBodiesGetTheirEffectsBack(GameTestHelper helper) {
        place(helper, CENTRE, NodeType.STABLE, Essence.GALE, 800);
        ServerPlayer player = player(helper, BESIDE);
        ServerLevel level = helper.getLevel();
        // Long enough for the regular check to come by itself.
        helper.runAfterDelay(30, () -> {
            helper.assertValueEqual(modifiers(player), 2, "modifiers after a second");
            var giver = Journal.giving(Perk.DEFT_HANDS);
            helper.assertTrue(giver != null, "no entry gives " + Perk.DEFT_HANDS);
            Research.grant(level.getServer(), player.getUUID(), giver.id());
            player.setRespawnPosition(level.dimension(), helper.absolutePos(BESIDE), 0, true, false);
            ServerPlayer again = level.getServer().getPlayerList().respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
            helper.assertTrue(again != player && again.blockPosition().equals(helper.absolutePos(BESIDE)), "the new body is at " + again.blockPosition());
            helper.assertValueEqual(modifiers(again), 2, "modifiers of the new body");
            near(helper, again.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.115, "speed of the new body");
            near(helper, again.getAttributeValue(Attributes.BLOCK_BREAK_SPEED), 1 + Perk.DEFT_HANDS.value, "digging speed of the new body");
            WellmawTests.leave(again);
            clear(helper, CENTRE);
            helper.succeed();
        });
    }

    private AuraTests() {}
}
