package com.aetherworks.finale;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

/** One of the four valves at the edge of the arena. While it is hot it must be held for a while to open it. */
public class CoolantValveBlock extends Block {
    public enum Mode implements StringRepresentable {
        SHUT, HOT, OPEN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

    public CoolantValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(MODE, Mode.SHUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MODE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(MODE) != Mode.HOT) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && player instanceof ServerPlayer p) Crucible.turnValve(server, pos, p);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(MODE) == Mode.SHUT) return;
        // A column of steam that is seen from the other side of the arena.
        boolean hot = state.getValue(MODE) == Mode.HOT;
        for (int i = 0; i < 3; i++)
            level.addAlwaysVisibleParticle(hot ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.SNOWFLAKE, true, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.1, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, hot ? 0.12 : 0.3, 0);
        if (hot) level.addParticle(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 0, 0, 0);
    }
}
