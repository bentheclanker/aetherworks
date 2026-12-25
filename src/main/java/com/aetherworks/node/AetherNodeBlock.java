package com.aetherworks.node;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A floating aether node, drawn entirely by its renderer. Being waterloggable lets it sit in oceans and also stops
 * flowing water and lava from washing it away, which would happen to any other block without collision.
 */
public final class AetherNodeBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
    public static final MapCodec<AetherNodeBlock> CODEC = simpleCodec(AetherNodeBlock::new);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE = Block.box(4, 4, 4, 12, 12, 12);

    public AetherNodeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    protected MapCodec<AetherNodeBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return false;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NodeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, NodeFeatureContent.NODE_BE.get(), NodeBlockEntity::serverTick);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof NodeBlockEntity node)) return;
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        double dx = random.nextGaussian(), dy = random.nextGaussian(), dz = random.nextGaussian();
        switch (node.type()) {
            case VOLATILE -> level.addParticle(ParticleTypes.ELECTRIC_SPARK, x + dx * 0.2, y + dy * 0.2, z + dz * 0.2, dx * 0.4, dy * 0.4, dz * 0.4);
            case TAINTED -> level.addParticle(ParticleTypes.MYCELIUM, x + dx * 0.4, y + dy * 0.3, z + dz * 0.4, 0, 0, 0);
            // Portal particles fly from their offset to the position, so these fall into the node.
            case RAVENOUS -> level.addParticle(ParticleTypes.PORTAL, x, y - 0.5, z, dx, dy, dz);
            default -> {
                if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.END_ROD, x + dx * 0.2, y + dy * 0.2, z + dz * 0.2, 0, 0.01, 0);
            }
        }
    }
}
