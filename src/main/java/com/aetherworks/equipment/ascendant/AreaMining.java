package com.aetherworks.equipment.ascendant;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.ArrayList;
import java.util.List;

/**
 * Digs the eight blocks around one that a player breaks. Each goes the same way as if the player had broken it by hand, with the
 * game's own event, so whatever protects a block protects it here too, and drops, experience and enchantments are as usual.
 */
public final class AreaMining {
    /** Blocks this many times as hard as the one in the middle are left. Otherwise stone would be a quick way through obsidian. */
    private static final float HARDEST = 10;

    /** Set while the blocks around are broken, because each of them comes back here. Server thread only. */
    private static boolean busy;

    /** Breaks what lies around pos, as long as there is aether. State is the block in the middle. */
    static void around(ServerPlayer player, ItemStack tool, BlockState state, BlockPos pos) {
        if (busy) return;
        busy = true;
        try {
            for (BlockPos target : targets(player, tool, state, pos, face(player, pos))) {
                // Something that listens to the event may have taken the tool away.
                if (player.getMainHandItem() != tool || !AscendantToolItem.isPowered(tool, player)) return;
                BlockState there = player.level().getBlockState(target);
                if (!suits(player, tool, state.getDestroySpeed(player.level(), pos), there, target)) continue;
                if (player.gameMode.destroyBlock(target)) player.connection.send(new ClientboundLevelEventPacket(LevelEvent.PARTICLES_DESTROY_BLOCK, target, Block.getId(there), false));
            }
        } finally {
            busy = false;
        }
    }

    /** The blocks that would go with the one at pos. Also used to draw their outlines. */
    public static List<BlockPos> targets(Player player, ItemStack tool, BlockState state, BlockPos pos, Direction face) {
        List<BlockPos> found = new ArrayList<>();
        float hardness = state.getDestroySpeed(player.level(), pos);
        if (!AscendantToolItem.isWide(tool) || player.isShiftKeyDown() || hardness <= 0 || !AscendantToolItem.isPowered(tool, player) || !digs(player, tool, state, pos)) return found;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            if (a == 0 && b == 0) continue;
            BlockPos target = switch (face.getAxis()) {
                case X -> pos.offset(0, a, b);
                case Y -> pos.offset(a, 0, b);
                case Z -> pos.offset(a, b, 0);
            };
            if (isLoaded(player.level(), target) && suits(player, tool, hardness, player.level().getBlockState(target), target)) found.add(target);
        }
        return found;
    }

    private static boolean suits(Player player, ItemStack tool, float middle, BlockState state, BlockPos pos) {
        Level level = player.level();
        if (state.isAir() || level.isOutsideBuildHeight(pos)) return false;
        float hardness = state.getDestroySpeed(level, pos);
        // Below 0 is unbreakable. Machines, chests and the like are only broken on purpose.
        return hardness >= 0 && hardness <= middle * HARDEST && !state.hasBlockEntity() && digs(player, tool, state, pos) && level.mayInteract(player, pos);
    }

    /** Whether it is a block for this tool, which the player can break. */
    private static boolean digs(Player player, ItemStack tool, BlockState state, BlockPos pos) {
        return tool.getDestroySpeed(state) > 1 && tool.isCorrectToolForDrops(state) && state.getDestroyProgress(player, player.level(), pos) > 0;
    }

    /** Digging at the edge of the loaded land must not load more of it. */
    private static boolean isLoaded(Level level, BlockPos pos) {
        int x = SectionPos.blockToSectionCoord(pos.getX()), z = SectionPos.blockToSectionCoord(pos.getZ());
        return level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(x, z) != null : level.hasChunk(x, z);
    }

    /** The side of the block that the player looks at. */
    private static Direction face(Player player, BlockPos pos) {
        HitResult hit = player.pick(player.blockInteractionRange() + 1, 1, false);
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK && block.getBlockPos().equals(pos)) return block.getDirection();
        return Direction.getNearest(player.getViewVector(1)).getOpposite();
    }

    private AreaMining() {}
}
