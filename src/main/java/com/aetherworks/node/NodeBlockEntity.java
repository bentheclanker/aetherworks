package com.aetherworks.node;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** STUB: the node feature fills this in. The public methods below are used by other features. */
public class NodeBlockEntity extends BlockEntity {
    public NodeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }
    /** Aether held right now. */
    public int aether() { return 0; }
    public int capacity() { return 1; }
    /** Removes up to amount and returns what was removed. Taking a node below 10% may permanently weaken it. */
    public int drain(int amount) { return 0; }
    /** Random essence, weighted by this node's mix. */
    public Essence pickEssence(RandomSource random) { return Essence.TERRA; }
    /** Turns a troubled node into a stable one. Returns false if it already is. */
    public boolean stabilise() { return false; }
}
