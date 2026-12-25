package com.aetherworks.oil.refinery;

import com.aetherworks.structure.StructureBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The chimney on top of a refinery that burns gas nobody takes. Its refinery lights it and puts it out. */
public class FlareBlock extends StructureBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(3, 0, 3, 13, 3, 13), Block.box(5, 3, 5, 11, 12, 11), Block.box(4, 12, 4, 12, 16, 12));

    public FlareBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Lights a flare or puts it out. Does nothing if there is none, or if it is not loaded. */
    static void light(Level level, BlockPos pos, boolean lit) {
        if (!level.isLoaded(pos)) return;
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof FlareBlock && state.getValue(LIT) != lit) level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_CLIENTS);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        double x = pos.getX() + 0.5, y = pos.getY() + 1, z = pos.getZ() + 0.5;
        for (int i = 0; i < 5; i++)
            level.addParticle(ParticleTypes.FLAME, x + random.nextGaussian() * 0.1, y + random.nextDouble() * 0.5, z + random.nextGaussian() * 0.1, 0, 0.05 + 0.05 * random.nextDouble(), 0);
        level.addParticle(ParticleTypes.LARGE_SMOKE, x, y + 0.9, z, 0, 0.06, 0);
        if (random.nextInt(6) == 0) level.playLocalSound(x, y, z, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.8f, 0.7f + random.nextFloat() * 0.3f, false);
    }
}
