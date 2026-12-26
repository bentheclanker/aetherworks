package com.aetherworks.reactor;

import com.aetherworks.structure.PlantControllerBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** The controller of an Aether Reactor. Its lamps show how hot it is. */
public class ReactorBlock extends PlantControllerBlock {
    /** 0 while all is well, then yellow, orange and red. */
    public static final IntegerProperty ALERT = IntegerProperty.create("alert", 0, 3);

    public ReactorBlock(Properties properties) {
        super(() -> ReactorContent.REACTOR_BE.get(), properties);
        registerDefaultState(defaultBlockState().setValue(ALERT, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(ReactorBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ALERT);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof ReactorBlockEntity reactor) reactor.controllerLost(server);
        super.onRemove(state, level, pos, newState, moved);
    }
}
