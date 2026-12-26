package com.aetherworks.tarnish;

import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A tear between a world and the Tarnish, two blocks tall. Only the lower half has a block entity, and that decides everything. */
public class RiftBlock extends BaseEntityBlock implements Portal {
    public static final MapCodec<RiftBlock> CODEC = simpleCodec(RiftBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Whether it can be passed. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Ticks that a traveller stays inside before the journey, and ticks before the same traveller can use a rift again. */
    public static final int WAIT = 40, COOLDOWN = 100;
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 16, 14);

    public RiftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HALF, DoubleBlockHalf.LOWER).setValue(OPEN, false));
    }

    @Override
    protected MapCodec<RiftBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF, OPEN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new RiftBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, TarnishContent.RIFT_BE.get(), RiftBlockEntity::serverTick);
    }

    @Nullable
    static RiftBlockEntity rift(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RiftBlock)) return null;
        return level.getBlockEntity(state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below()) instanceof RiftBlockEntity rift ? rift : null;
    }

    /** Puts both halves in the world. The caller has made sure that nothing is lost. */
    static RiftBlockEntity place(ServerLevel level, BlockPos pos, boolean open) {
        BlockState lower = TarnishContent.RIFT.get().defaultBlockState().setValue(OPEN, open);
        level.setBlock(pos, lower, UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        level.setBlock(pos.above(), lower.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
        return (RiftBlockEntity) level.getBlockEntity(pos);
    }

    static void remove(ServerLevel level, BlockPos pos) {
        // The upper half goes with it.
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1f, 0.6f);
    }

    static void setOpen(ServerLevel level, BlockPos pos, boolean open) {
        for (BlockPos half : new BlockPos[]{pos, pos.above()}) {
            BlockState state = level.getBlockState(half);
            if (state.getBlock() instanceof RiftBlock && state.getValue(OPEN) != open) level.setBlock(half, state.setValue(OPEN, open), UPDATE_ALL);
        }
    }

    /** One half cannot be without the other. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState beside, LevelAccessor level, BlockPos pos, BlockPos besidePos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (side == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN) && !(beside.is(this) && beside.getValue(HALF) != half)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, side, beside, level, pos, besidePos);
    }

    // ---- Travel ----

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        // The lower half is always the one that is entered, so that stepping between them does not count as leaving.
        if (state.getValue(OPEN) && entity.canUsePortal(false)) entity.setAsInsidePortal(this, state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below());
    }

    @Override
    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return WAIT;
    }

    @Nullable
    @Override
    public DimensionTransition getPortalDestination(ServerLevel level, Entity entity, BlockPos pos) {
        RiftBlockEntity rift = rift(level, pos);
        return rift == null ? null : rift.destination(entity);
    }

    @Override
    public Transition getLocalTransition() {
        return Transition.CONFUSION;
    }

    // ---- Handling ----

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.WRENCH.get()) || !player.isSecondaryUseActive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide && rift(level, pos) instanceof RiftBlockEntity rift) player.displayClientMessage(rift.wrench(player), true);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && rift(level, pos) instanceof RiftBlockEntity rift) player.displayClientMessage(rift.status(), true);
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        boolean open = state.getValue(OPEN);
        if (!open && random.nextInt(4) != 0) return;
        var dust = new DustParticleOptions(Vec3.fromRGB24(open ? 0xD9622B : 0x5A4A4E).toVector3f(), 1f);
        for (int i = 0; i < 2; i++)
            level.addParticle(dust, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0, 0);
        if (open && random.nextInt(100) == 0)
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.4f, 0.5f + random.nextFloat() * 0.2f, false);
    }
}
