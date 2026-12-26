package com.aetherworks.finale;

import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The way back. It opens when the boss falls. Before that it lets only those through who sneak, which means to give up. */
public class CrucibleGateBlock extends Block {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 16, 15);

    public CrucibleGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p && CrucibleArena.isHere(level)) {
            if (state.getValue(OPEN) || p.isShiftKeyDown()) Crucible.leave(p);
            else p.displayClientMessage(RitualEffects.message("crucible_gate"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) return;
        for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.PORTAL, pos.getX() + random.nextDouble(), pos.getY() + 1 + random.nextDouble() * 1.5, pos.getZ() + random.nextDouble(), 0, 0.2, 0);
        level.addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0.15, 0);
    }
}
