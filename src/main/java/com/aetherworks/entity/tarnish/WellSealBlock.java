package com.aetherworks.entity.tarnish;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** The lid of a Last Well. A {@link TarnishMobContent#WELL_OFFERING} wakes what sleeps below. It cannot be broken, so every group gets its turn. */
public class WellSealBlock extends BaseEntityBlock {
    /** What it looks like. {@link WellSealBlockEntity} decides. */
    public enum State implements StringRepresentable {
        READY, OFFERED, AWAKE, SPENT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<WellSealBlock> CODEC = simpleCodec(WellSealBlock::new);
    public static final EnumProperty<State> STATE = EnumProperty.create("state", State.class);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 6, 16);

    public WellSealBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STATE, State.READY));
    }

    @Override
    protected MapCodec<WellSealBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STATE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WellSealBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, TarnishMobContent.WELL_SEAL_BE.get(), WellSealBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(TarnishMobContent.WELL_OFFERING.get())) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WellSealBlockEntity seal) seal.use(player, stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WellSealBlockEntity seal) seal.use(player, ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean isMoving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof WellSealBlockEntity seal) seal.dropAll();
        super.onRemove(state, level, pos, next, isMoving);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        State now = state.getValue(STATE);
        if (now == State.AWAKE || random.nextInt(now == State.OFFERED ? 1 : 3) != 0) return;
        double x = pos.getX() + 0.2 + random.nextDouble() * 0.6, z = pos.getZ() + 0.2 + random.nextDouble() * 0.6;
        if (now == State.SPENT) level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 0.4, z, 0, 0.01, 0);
        else level.addParticle(Wellmaw.LIGHT, x, pos.getY() + 0.45, z, 0, 0, 0);
    }
}
