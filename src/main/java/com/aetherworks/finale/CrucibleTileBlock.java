package com.aetherworks.finale;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Floor of the Crucible. Cracks show that this part of it is about to fall. */
public class CrucibleTileBlock extends Block {
    public static final BooleanProperty CRACKED = BooleanProperty.create("cracked");

    public CrucibleTileBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRACKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACKED);
    }
}
