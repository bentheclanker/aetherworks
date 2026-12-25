package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Used on top of the last belt of a line, it adds the next one. */
public class BeltItem extends BlockItem {
    public BeltItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        if (context.getClickedFace() != Direction.UP || context.isSecondaryUseActive()) return context;
        BlockPos under = context.getClickedPos().below();
        BlockState state = context.getLevel().getBlockState(under);
        if (!(state.getBlock() instanceof BeltBase)) return context;
        Direction facing = state.getValue(BeltBase.FACING);
        BlockPos next = under.relative(facing).above(BeltLinks.leadsUp(state) ? 1 : 0);
        BlockPlaceContext ahead = BlockPlaceContext.at(context, next, facing);
        return context.getLevel().isLoaded(next) && ahead.canPlace() ? ahead : context;
    }
}
