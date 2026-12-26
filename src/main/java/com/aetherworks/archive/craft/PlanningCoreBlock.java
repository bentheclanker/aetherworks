package com.aetherworks.archive.craft;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** It has no window. The Heart counts it. */
public class PlanningCoreBlock extends BaseEntityBlock {
    public static final MapCodec<PlanningCoreBlock> CODEC = simpleCodec(PlanningCoreBlock::new);

    public PlanningCoreBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<PlanningCoreBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlanningCoreBlockEntity(pos, state);
    }
}
