package com.aetherworks.reactor;

import com.aetherworks.structure.PortBlock;
import com.aetherworks.structure.PortBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;

/** A port that also speaks redstone: it can give the alarm, and comparators read from it what suits its mode. */
public class ReactorPortBlock extends PortBlock {
    public ReactorPortBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(ReactorPortBlock::new);
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof PortBlockEntity port && port.controller() instanceof ReactorBlockEntity reactor && port.mode() == ReactorBlockEntity.ALARM
                ? reactor.alarmSignal() : 0;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PortBlockEntity port && port.controller() instanceof ReactorBlockEntity reactor ? reactor.comparator(port.mode()) : 0;
    }
}
