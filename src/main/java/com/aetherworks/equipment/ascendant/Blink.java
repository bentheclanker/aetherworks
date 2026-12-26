package com.aetherworks.equipment.ascendant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import org.jetbrains.annotations.Nullable;

/** A short jump in the direction the player looks. It never goes through anything, and never ends in a wall, in lava or over an abyss. */
public final class Blink {
    public static final double RANGE = 12;
    private static final double SHORTEST = 1.5, STEP = 0.5;
    /** There must be ground this far below, unless the player can fly. Whoever need not fear a fall may be higher up, but not over an abyss. */
    private static final int FLOOR = 4;
    /** How far the end may be raised, to get onto a ledge. */
    private static final double[] LIFTS = {0, 0.5, 1};

    /** Where the look meets a block, or its end. Stops before land that is not loaded. */
    static Vec3 reach(Entity user, double range) {
        Vec3 from = user.getEyePosition(), look = user.getViewVector(1);
        if (user.level() instanceof ServerLevel level) {
            double loaded = 0;
            while (loaded < range && isLoaded(level, from.add(look.scale(Math.min(range, loaded + 1))))) loaded++;
            range = Math.min(range, loaded);
        }
        Vec3 to = from.add(look.scale(range));
        HitResult hit = user.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    private static boolean isLoaded(ServerLevel level, Vec3 at) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(at.x), SectionPos.blockToSectionCoord(at.z)) != null;
    }

    /** Returns false if there is no good place, or another mod is against it. */
    static boolean go(ServerPlayer player) {
        Vec3 to = player.isPassenger() ? null : target(player);
        if (to == null) return false;
        var event = NeoForge.EVENT_BUS.post(new EntityTeleportEvent(player, to.x, to.y, to.z));
        if (event.isCanceled()) return false;
        ServerLevel level = player.serverLevel();
        Vec3 from = player.position();
        for (Vec3 at : new Vec3[]{from, event.getTarget()}) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y + 1, at.z, 24, 0.3, 0.6, 0.3, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.PLAYER_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.4f);
        }
        player.teleportTo(event.getTargetX(), event.getTargetY(), event.getTargetZ());
        player.resetFallDistance();
        return true;
    }

    /** The farthest safe place for the player's feet, or null. */
    @Nullable
    static Vec3 target(ServerPlayer player) {
        Vec3 look = player.getViewVector(1), eye = player.getEyePosition();
        double most = reach(player, RANGE).distanceTo(eye);
        for (double distance = most; distance >= SHORTEST; distance -= STEP) {
            Vec3 feet = player.position().add(look.scale(distance));
            for (double lift : LIFTS) {
                Vec3 to = feet.add(0, lift, 0);
                if (isSafe(player, to) && isClear(player, eye, eye.add(to.subtract(player.position())))) return to;
            }
        }
        return null;
    }

    private static boolean isClear(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    static boolean isSafe(ServerPlayer player, Vec3 to) {
        ServerLevel level = player.serverLevel();
        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(to);
        for (double x : new double[]{box.minX, box.maxX}) for (double z : new double[]{box.minZ, box.maxZ}) if (!isLoaded(level, new Vec3(x, to.y, z))) return false;
        if (box.minY < level.getMinBuildHeight() || !level.getWorldBorder().isWithinBounds(box) || !level.noCollision(player, box)) return false;
        boolean flies = player.mayFly();
        double depth = Power.FEATHER.isActive(player) ? Math.max(FLOOR, box.minY - level.getMinBuildHeight()) : FLOOR;
        AABB below = flies ? box : box.expandTowards(0, -depth, 0);
        // A floor ends the way down, and what is under it does no harm.
        for (int y = Mth.floor(box.maxY); y >= Mth.floor(below.minY); y--) {
            AABB layer = new AABB(box.minX, y, box.minZ, box.maxX, y + 1, box.maxZ);
            if (hurts(level, layer)) return false;
            if (y < Mth.floor(box.minY + 1.0E-4) && !level.noBlockCollision(player, layer)) return true;
        }
        return flies || !level.noBlockCollision(player, below);
    }

    private static boolean hurts(Level level, AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY - 1.0E-4, box.maxZ))) {
            BlockState state = level.getBlockState(pos);
            if (state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES) || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH)
                    || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.MAGMA_BLOCK)) return true;
        }
        return false;
    }

    private Blink() {}
}
