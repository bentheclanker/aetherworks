package com.aetherworks.node;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** STUB: the node feature fills this in. Finds loaded nodes without scanning blocks. */
public final class NodeIndex {
    /** Closest loaded node whose centre is within range blocks, or null. */
    @Nullable public static NodeBlockEntity nearest(ServerLevel level, BlockPos pos, double range) { return null; }
    /** Every loaded node within range blocks, nearest first. */
    public static List<NodeBlockEntity> within(ServerLevel level, BlockPos pos, double range) { return List.of(); }
    private NodeIndex() {}
}
