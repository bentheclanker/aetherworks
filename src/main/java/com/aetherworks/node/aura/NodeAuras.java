package com.aetherworks.node.aura;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.config.Knob;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeBlockEntity;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.node.NodeType;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Research;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What nodes do to players and crops nearby. Server thread only, except {@link #range}, {@link #active}, {@link #harmStrength(boolean)}
 * and {@link #describe}. Nothing here takes aether from a node or changes it. The effects themselves are in {@link AuraEffects}.
 */
public final class NodeAuras {
    public static final double MIN_RANGE = 8, MAX_RANGE = 16, BRIGHT_BONUS = 4;
    /** Capacity that adds one block of range. */
    private static final double CAPACITY_PER_BLOCK = 400;
    /** Crops only grow faster while somebody is this near, as with the game's own random ticks. */
    private static final double PLAYER_RANGE = 128;
    private static final Essence[] ESSENCES = Essence.values();
    private static final long NEVER = Long.MIN_VALUE;

    private static final class Seen {
        AuraState state = AuraState.EMPTY;
        boolean sent;
        /** For each essence the second in which the player came into range of harm. */
        final long[] since = new long[ESSENCES.length];
        /** For each essence the second of the last warning. */
        final long[] warned = new long[ESSENCES.length];

        Seen() {
            Arrays.fill(since, NEVER);
            Arrays.fill(warned, NEVER);
        }
    }

    /** Touched only by the server thread. */
    private static final Map<UUID, Seen> SEEN = new HashMap<>();

    // ---- Rules ----

    /** How far the effects of this node reach, in blocks. */
    public static double range(NodeContents contents) {
        double range = Math.clamp(MIN_RANGE + contents.capacity() / CAPACITY_PER_BLOCK, MIN_RANGE, MAX_RANGE);
        return contents.type() == NodeType.BRIGHT ? Math.min(MAX_RANGE, range + BRIGHT_BONUS) : range;
    }

    /** What nodes of this type do under the current settings. */
    public static AuraLevel active(NodeType type) {
        if (!AetherConfig.NODE_EFFECTS.get()) return AuraLevel.NONE;
        AuraLevel level = AuraLevel.of(type);
        return level == AuraLevel.HARM && !AetherConfig.HARMFUL_NODE_EFFECTS.get() ? AuraLevel.NONE : level;
    }

    /** How strong harmful effects are, see {@link AuraRules}. */
    public static double harmStrength(boolean thickSkin) {
        return Knob.NODE_HARM.get() * (thickSkin ? 1 - Perk.THICK_SKIN.value : 1);
    }

    static double harmStrength(ServerPlayer player) {
        return harmStrength(Research.hasPerk(player, Perk.THICK_SKIN));
    }

    /** What this effect does, with its numbers under the current settings. For the screen, the lens and the guide, so clients call it too. */
    public static MutableComponent describe(Essence essence, AuraLevel level) {
        return describe(essence, level, harmStrength(false));
    }

    /** As above, for harm of this strength. */
    public static MutableComponent describe(Essence essence, AuraLevel level, double strength) {
        if (level == AuraLevel.NONE) return Component.empty();
        Object[] numbers = switch (essence) {
            case EMBER -> switch (level) {
                case WEAK -> new Object[]{percent(AuraRules.burningTime(level, strength))};
                case HARM -> new Object[]{percent(AuraRules.burningTime(level, strength)), percent(AuraRules.fireDamage(level, strength))};
                default -> new Object[0];
            };
            case TIDE -> switch (level) {
                case HELP -> new Object[]{percent(AuraRules.swimSpeed(level, strength))};
                case WEAK -> new Object[]{(int) (1 + AuraRules.oxygen(level))};
                default -> new Object[]{percent(AuraRules.airUse(level, strength) - 1), percent(AuraRules.swimSpeed(level, strength))};
            };
            case TERRA -> new Object[]{percent(level == AuraLevel.HARM ? AuraRules.breakSpeed(level, strength) : AuraRules.cropGrowth(level))};
            case GALE -> level == AuraLevel.HELP ? new Object[]{percent(AuraRules.speed(level, strength)), (int) AuraRules.safeFall(level)}
                    : new Object[]{percent(AuraRules.speed(level, strength))};
            case LUMEN -> level == AuraLevel.WEAK ? new Object[]{percent(AuraRules.healing(level, strength)), percent(AuraRules.spawnsStopped(level))}
                    : new Object[]{percent(AuraRules.healing(level, strength))};
            case UMBRA -> new Object[]{percent(AuraRules.notice(level, strength) - 1)};
        };
        return Component.translatable("node_effect.aetherworks." + essence.id + "." + level.id, numbers);
    }

    private static int percent(double share) {
        return (int) Math.round(Math.abs(share) * 100);
    }

    // ---- Finding nodes ----

    /**
     * For each essence the nearest node that reaches this position, or null. The position breaks ties. Nodes that do nothing under
     * the current settings do not count, so they do not keep others from working either.
     */
    private static NodeBlockEntity[] sources(ServerLevel level, BlockPos pos) {
        NodeBlockEntity[] best = new NodeBlockEntity[ESSENCES.length];
        if (!AetherConfig.NODE_EFFECTS.get()) return best;
        NodeIndex.forEach(level, node -> {
            double distance = node.getBlockPos().distSqr(pos);
            if (distance > MAX_RANGE * MAX_RANGE || distance > Mth.square(range(node.contents())) || active(node.type()) == AuraLevel.NONE) return;
            int essence = node.strongestEssence().ordinal();
            NodeBlockEntity other = best[essence];
            if (other != null) {
                double otherDistance = other.getBlockPos().distSqr(pos);
                if (otherDistance < distance || otherDistance == distance && other.getBlockPos().asLong() < node.getBlockPos().asLong()) return;
            }
            best[essence] = node;
        });
        return best;
    }

    private static AuraState state(NodeBlockEntity[] sources) {
        AuraState state = AuraState.EMPTY;
        for (Essence essence : ESSENCES) {
            NodeBlockEntity node = sources[essence.ordinal()];
            if (node != null) state = state.with(essence, active(node.type()));
        }
        return state;
    }

    /** The node that decides about this essence here: the nearest in range, or null. */
    @Nullable
    public static NodeBlockEntity source(ServerLevel level, BlockPos pos, Essence essence) {
        return sources(level, pos)[essence.ordinal()];
    }

    /** What the nodes around this position would do, without regard to who stands there. */
    public static AuraState around(ServerLevel level, BlockPos pos) {
        return state(sources(level, pos));
    }

    // ---- Players ----

    /** What was last applied to this player. */
    public static AuraState of(ServerPlayer player) {
        Seen seen = SEEN.get(player.getUUID());
        return seen == null ? AuraState.EMPTY : seen.state;
    }

    /** Players that nodes affect at all. */
    private static boolean isAffected(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    /** The check of one player, once a second. */
    public static void apply(ServerLevel level, ServerPlayer player, long second) {
        if (player.isFakePlayer()) return;
        Seen seen = SEEN.computeIfAbsent(player.getUUID(), id -> new Seen());
        NodeBlockEntity[] sources = isAffected(player) && !BossIndex.isNear(level, player.position(), AuraRules.BOSS_RANGE)
                ? sources(level, player.blockPosition()) : new NodeBlockEntity[ESSENCES.length];
        AuraState before = seen.state, now = withDelay(seen, state(sources), second);
        seen.state = now;
        AuraEffects.give(player, now);
        if (!seen.sent || !now.equals(before)) {
            seen.sent = true;
            if (player.connection.hasChannel(AuraPayload.TYPE)) PacketDistributor.sendToPlayer(player, new AuraPayload(now.packed()));
        }
        warn(player, seen, before, sources, second);
    }

    /** Takes out harm that the player has not been near for long enough. */
    private static AuraState withDelay(Seen seen, AuraState state, long second) {
        for (Essence essence : ESSENCES) {
            int i = essence.ordinal();
            if (state.level(essence) != AuraLevel.HARM) {
                seen.since[i] = NEVER;
                continue;
            }
            // Time can be set back by a command or a test.
            if (seen.since[i] == NEVER || second < seen.since[i]) seen.since[i] = second;
            if (second - seen.since[i] < AuraRules.HARM_DELAY) state = state.with(essence, AuraLevel.NONE);
        }
        return state;
    }

    /** One line for the first new harm. There is only room for one, and the screen shows the others. */
    private static void warn(ServerPlayer player, Seen seen, AuraState before, NodeBlockEntity[] sources, long second) {
        for (Essence essence : ESSENCES) {
            int i = essence.ordinal();
            if (seen.state.level(essence) != AuraLevel.HARM || before.level(essence) == AuraLevel.HARM) continue;
            if (seen.warned[i] != NEVER && second >= seen.warned[i] && second - seen.warned[i] < AuraRules.WARNING_PAUSE) continue;
            seen.warned[i] = second;
            player.displayClientMessage(Component.translatable("message.aetherworks.node_effect.harm", sources[i].type().label(),
                    Component.translatable("essence.aetherworks." + essence.id), Component.translatable("node_effect.aetherworks." + essence.id + ".warning")).withStyle(ChatFormatting.GOLD), true);
            return;
        }
    }

    /** Applies everything again after a login, in a new body or in another dimension. */
    public static void refresh(ServerPlayer player) {
        Seen fresh = new Seen(), old = SEEN.put(player.getUUID(), fresh);
        if (old != null) System.arraycopy(old.warned, 0, fresh.warned, 0, fresh.warned.length);
        apply(player.serverLevel(), player, time(player) / AuraEffects.INTERVAL);
    }

    /** Game time, shifted so that players are not all checked in the same tick. */
    static long time(ServerPlayer player) {
        return player.level().getGameTime() + Math.floorMod(player.getUUID().hashCode(), AuraEffects.INTERVAL);
    }

    /** On logout. */
    static void forget(ServerPlayer player) {
        SEEN.remove(player.getUUID());
        AuraEffects.give(player, AuraState.EMPTY);
    }

    static void forgetAll() {
        SEEN.clear();
    }

    // ---- Crops ----

    /** Once a second for each node. Does nothing unless it helps crops and somebody is around. */
    public static void tend(ServerLevel level, NodeBlockEntity node) {
        int picks = picks(level, node);
        BlockPos pos = node.getBlockPos();
        if (picks > 0 && level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, PLAYER_RANGE)) growCrops(level, node, level.random, picks);
    }

    /** Gives random ticks to crops around a Terra node. Returns how many crops got one. */
    public static int growCrops(ServerLevel level, NodeBlockEntity node, RandomSource random, int picks) {
        if (AuraRules.cropGrowth(active(node.type())) <= 0) return 0;
        int range = (int) range(node.contents()), ticked = 0;
        for (int i = 0; i < picks; i++) {
            BlockPos pos = node.getBlockPos().offset(Mth.nextInt(random, -range, range), Mth.nextInt(random, -AuraRules.CROP_HEIGHT, AuraRules.CROP_HEIGHT), Mth.nextInt(random, -range, range));
            if (!level.isLoaded(pos) || !level.shouldTickBlocksAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            // The corners of the box are out of range, and another Terra node may be nearer.
            if (!state.is(BlockTags.CROPS) || !state.isRandomlyTicking() || source(level, pos, Essence.TERRA) != node) continue;
            state.randomTick(level, pos, random);
            ticked++;
        }
        return ticked;
    }

    /** How many positions {@link #growCrops} should try in one second. */
    public static int picks(ServerLevel level, NodeBlockEntity node) {
        AuraLevel help = active(node.type());
        if (AuraRules.cropGrowth(help) <= 0 || node.strongestEssence() != Essence.TERRA) return 0;
        return AuraRules.cropPicks(help, (int) range(node.contents()), level.getGameRules().getInt(GameRules.RULE_RANDOMTICKING));
    }

    private NodeAuras() {}
}
