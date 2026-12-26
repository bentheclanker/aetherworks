package com.aetherworks.tarnish;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A lantern that keeps the dangers of the Tarnish away. Its block entity only tells {@link QuietLanternBlockEntity} where it is. */
public class QuietLanternBlock extends LanternBlock implements EntityBlock {
    private static final MapCodec<LanternBlock> CODEC = simpleCodec(QuietLanternBlock::new);

    public QuietLanternBlock(Properties properties) {
        super(properties);
    }

    @Override
    public MapCodec<LanternBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new QuietLanternBlockEntity(pos, state);
    }
}
