package com.aetherworks.tarnish;

import com.aetherworks.node.NodeType;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.RitualEffects;
import com.aetherworks.structure.StructureIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.jetbrains.annotations.Nullable;

/** Tears a rift open beside the altar. */
final class RiftRitual implements RitualEffects.RitualEffect {
    /** Blocks from the altar to the rift, counted along the longer side. The nearest free place counts. */
    static final int NEAREST = 3, FURTHEST = 6;
    private static final int HEIGHT = 4;

    @Override
    public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
        if (level.dimension() == TarnishKeys.LEVEL) return RitualEffects.message("rift_here");
        if (level.getServer().getLevel(TarnishKeys.LEVEL) == null) return RitualEffects.message("ritual_no_answer");
        if (RitualEffects.nodes(level, altar).stream().noneMatch(node -> node.type() == NodeType.TAINTED)) return RitualEffects.message("rift_no_node", AltarBlockEntity.NODE_RANGE);
        return place(level, altar) == null ? RitualEffects.message("rift_no_space", FURTHEST) : null;
    }

    /** Someone may build in the way or take the node while the ritual runs. */
    @Override
    public boolean rechecks() {
        return true;
    }

    @Override
    public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
        Component obstacle = obstacle(level, altar, recipe);
        if (obstacle != null) return obstacle;
        BlockPos at = place(level, altar);
        RiftBlockEntity.open(level, at);
        level.sendParticles(ParticleTypes.EXPLOSION, at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, 1, 0, 0, 0, 0);
        return null;
    }

    /** Three by three blocks that are free up to a height of four, with ground in the middle. */
    @Nullable
    static BlockPos place(ServerLevel level, BlockPos altar) {
        for (int distance = NEAREST; distance <= FURTHEST; distance++)
            // Straight ahead first, then further and further to both sides.
            for (int aside = 0; aside <= distance; aside++)
                for (Direction side : Direction.Plane.HORIZONTAL)
                    for (int turn = -1; turn <= 1; turn += 2)
                        for (int up : new int[]{0, -1, 1}) {
                            BlockPos at = altar.relative(side, distance).relative(side.getClockWise(), aside * turn).above(up);
                            if (isFree(level, at)) return at;
                        }
        return null;
    }

    private static boolean isFree(ServerLevel level, BlockPos at) {
        BlockPos from = at.offset(-1, 0, -1), to = at.offset(1, HEIGHT - 1, 1);
        if (!StructureIndex.isReady(level, BoundingBox.fromCorners(from, to)) || !RiftGround.canStand(level, at)) return false;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) if (!RiftGround.gives(level.getBlockState(pos))) return false;
        return true;
    }
}
