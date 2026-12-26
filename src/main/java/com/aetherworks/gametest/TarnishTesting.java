package com.aetherworks.gametest;

import com.aetherworks.tarnish.RiftBlock;
import com.aetherworks.tarnish.RiftBlockEntity;
import com.aetherworks.tarnish.RiftCompassItem;
import com.aetherworks.tarnish.RiftData;
import com.aetherworks.tarnish.RiftGround;
import com.aetherworks.tarnish.RiftSearch;
import com.aetherworks.tarnish.TarnishHazards;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.tarnish.world.LastWell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Short ways for tests to reach the rifts and dangers of the Tarnish. */
final class TarnishTesting {
    /** Tests of rifts run alone in their batch, so there is one pair at most. */
    @Nullable
    private static RiftData.Pair pair(MinecraftServer server) {
        return RiftData.of(server).all().stream().findFirst().orElse(null);
    }

    static void closeAll(MinecraftServer server) {
        RiftData data = RiftData.of(server);
        for (RiftData.Pair pair : List.copyOf(data.all())) {
            data.remove(pair);
            ServerLevel level = server.getLevel(pair.entrance.dimension()), tarnish = server.getLevel(TarnishKeys.LEVEL);
            remove(level, pair.entrance.pos());
            if (pair.exit() != null) remove(tarnish, pair.exit());
        }
    }

    private static void remove(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof RiftBlock) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    @Nullable
    static BlockPos entrance(MinecraftServer server) {
        RiftData.Pair pair = pair(server);
        return pair == null ? null : pair.entrance.pos();
    }

    @Nullable
    static BlockPos exit(MinecraftServer server) {
        RiftData.Pair pair = pair(server);
        return pair == null ? null : pair.exit();
    }

    private static RiftBlockEntity rift(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof RiftBlockEntity rift) return rift;
        throw new GameTestAssertException("there is no rift at " + pos);
    }

    static boolean isOpen(ServerLevel level, @Nullable BlockPos pos) {
        return pos != null && level.getBlockState(pos).getBlock() instanceof RiftBlock && level.getBlockState(pos).getValue(RiftBlock.OPEN);
    }

    static void open(ServerLevel level, BlockPos pos) {
        RiftBlockEntity.open(level, pos);
    }

    static void checkNode(ServerLevel level, BlockPos pos) {
        rift(level, pos).checkNode(level);
    }

    @Nullable
    static DimensionTransition destination(ServerLevel level, BlockPos pos, Entity entity) {
        return rift(level, pos).destination(entity);
    }

    @Nullable
    static DimensionTransition home(ServerPlayer player, GlobalPos entrance) {
        return RiftBlockEntity.home(player, entrance);
    }

    static void wrench(ServerLevel level, BlockPos pos, ServerPlayer player) {
        rift(level, pos).wrench(player);
    }

    /** Runs the rift for this many ticks of game time, so its regular checks come up as they would. */
    static void tick(ServerLevel level, BlockPos pos, int ticks) {
        long time = level.getGameTime();
        for (int i = 0; i < ticks && level.getBlockEntity(pos) instanceof RiftBlockEntity rift; i++) {
            RiftBlockEntity.serverTick(level, pos, level.getBlockState(pos), rift);
            setTime(level, time + i + 1);
        }
        setTime(level, time);
    }

    private static void setTime(ServerLevel level, long time) {
        level.getServer().getWorldData().overworldData().setGameTime(time);
    }

    /** Lets a closed far end run out. */
    static void fade(ServerLevel level, BlockPos pos) {
        RiftBlockEntity rift = rift(level, pos);
        CompoundTag tag = rift.saveWithoutMetadata(level.registryAccess());
        tag.putInt("Faded", RiftBlockEntity.FADING - 40);
        rift.loadWithComponents(tag, level.registryAccess());
        tick(level, pos, 60);
    }

    static boolean isSafe(ServerLevel level, BlockPos pos) {
        return RiftGround.isSafe(level, pos);
    }

    static Supplier<BlockPos> search(ServerLevel level, BlockPos at, int radius) {
        return new RiftSearch(level, at, radius)::step;
    }

    /** Whether the same rifts and homes come back from what is saved. */
    static boolean savesAndLoads(MinecraftServer server, UUID traveller) {
        var registries = server.registryAccess();
        RiftData data = RiftData.of(server);
        CompoundTag saved = data.save(new CompoundTag(), registries);
        RiftData loaded = RiftData.load(saved, registries);
        return data.home(traveller) != null && data.home(traveller).equals(loaded.home(traveller)) && loaded.all().size() == data.all().size()
                && loaded.save(new CompoundTag(), registries).equals(saved);
    }

    /** Runs the dangers of the Tarnish at this game time. */
    static void run(ServerLevel level, long time) {
        setTime(level, time);
        TarnishHazards.run(level);
    }

    /** Back to this game time, and to a storm that is long gone. */
    static void calm(ServerLevel level, long time) {
        setTime(level, time);
        TarnishHazards.startStorm(level, 0);
    }

    static void storm(ServerLevel level, ServerPlayer player) {
        TarnishHazards.storm(level, player, true);
    }

    /** Whether a crystal was let loose. */
    static boolean aim(ServerLevel level, ServerPlayer player) {
        return TarnishHazards.aim(level, player);
    }

    static void land(ServerLevel level, BlockPos pos) {
        TarnishHazards.land(level, pos);
    }

    static boolean isTooBright(ServerLevel level, BlockPos pos, int light) {
        return TarnishHazards.isTooBright(level, pos, light);
    }

    @Nullable
    static BlockPos nearestWell(ServerLevel level, BlockPos from) {
        return LastWell.planned(level, from, RiftCompassItem.RANGE);
    }

    private TarnishTesting() {}
}
