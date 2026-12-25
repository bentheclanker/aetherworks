package com.aetherworks.network;

import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Aether conduit, item pipe or fluid pipe. */
public class PipeBlock extends BaseEntityBlock {
    public static final Map<Direction, BooleanProperty> SIDES = net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION;
    private static final VoxelShape[] SHAPES = makeShapes();
    public final PipeKind kind;

    public PipeBlock(PipeKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        BlockState state = stateDefinition.any();
        for (BooleanProperty side : SIDES.values()) state = state.setValue(side, false);
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new PipeBlock(kind, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
    }

    private static VoxelShape[] makeShapes() {
        VoxelShape[] shapes = new VoxelShape[64];
        for (int mask = 0; mask < 64; mask++) {
            VoxelShape shape = Block.box(5, 5, 5, 11, 11, 11);
            for (Direction d : Direction.values()) if ((mask & 1 << d.ordinal()) != 0) shape = Shapes.or(shape, arm(d));
            shapes[mask] = shape;
        }
        return shapes;
    }

    private static VoxelShape arm(Direction d) {
        return switch (d) {
            case DOWN -> Block.box(6, 0, 6, 10, 5, 10);
            case UP -> Block.box(6, 11, 6, 10, 16, 10);
            case NORTH -> Block.box(6, 6, 0, 10, 10, 5);
            case SOUTH -> Block.box(6, 6, 11, 10, 10, 16);
            case WEST -> Block.box(0, 6, 6, 5, 10, 10);
            case EAST -> Block.box(11, 6, 6, 16, 10, 10);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction d : Direction.values()) if (state.getValue(SIDES.get(d))) mask |= 1 << d.ordinal();
        return SHAPES[mask];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    private boolean connects(LevelAccessor accessor, BlockPos pos, BlockState state, Direction dir) {
        if (accessor.getBlockEntity(pos) instanceof PipeBlockEntity self && self.mode(dir) == PipeBlockEntity.Mode.OFF) return false;
        BlockPos other = pos.relative(dir);
        // Keep the arm as it was until the chunk it points into has loaded.
        if (accessor instanceof Level level && !PipeNetworks.isReady(level, other)) return state.getValue(SIDES.get(dir));
        if (accessor.getBlockState(other).getBlock() instanceof PipeBlock pipe)
            return pipe.kind == kind && !(accessor.getBlockEntity(other) instanceof PipeBlockEntity be && be.mode(dir.getOpposite()) == PipeBlockEntity.Mode.OFF);
        return accessor instanceof Level level && kind.canServe(level, other, dir.getOpposite());
    }

    BlockState withConnections(LevelAccessor level, BlockPos pos, BlockState state) {
        for (Direction d : Direction.values()) state = state.setValue(SIDES.get(d), connects(level, pos, state, d));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withConnections(context.getLevel(), context.getClickedPos(), defaultBlockState());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(SIDES.get(dir), connects(level, pos, state, dir));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide) refresh(state, level, pos);
    }

    /** Scheduled by the block entity when a neighbour changes what it offers without changing its block. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(state, level, pos);
    }

    private void refresh(BlockState state, Level level, BlockPos pos) {
        PipeNetworks.invalidate(level, pos);
        BlockState updated = withConnections(level, pos, state);
        if (updated != state) level.setBlock(pos, updated, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        PipeNetworks.invalidate(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        PipeNetworks.invalidate(level, pos);
    }

    /** The arm that was clicked, or the face of the core if no arm was hit. */
    private static Direction clickedSide(BlockHitResult hit, BlockPos pos) {
        Vec3 v = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        double x = Math.abs(v.x), y = Math.abs(v.y), z = Math.abs(v.z);
        if (Math.max(x, Math.max(y, z)) <= 3.01 / 16) return hit.getDirection();
        return Direction.getNearest(v.x, v.y, v.z);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean wrench = stack.is(ModItems.WRENCH.get());
        boolean filter = stack.is(ModItems.PIPE_FILTER.get()) && kind != PipeKind.AETHER;
        if (!wrench && !filter || !(level.getBlockEntity(pos) instanceof PipeBlockEntity pipe)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        Direction side = clickedSide(hit, pos);
        Component where = Component.translatable("message.aetherworks.direction." + side.getName());
        if (filter) {
            ItemStack sample = player.getOffhandItem();
            if (kind == PipeKind.FLUID && !sample.isEmpty() && FluidUtil.getFluidContained(sample).isEmpty()) {
                player.displayClientMessage(Component.translatable("message.aetherworks.filter_no_fluid", sample.getHoverName()), true);
                return ItemInteractionResult.CONSUME;
            }
            pipe.setFilter(side, sample.copyWithCount(sample.isEmpty() ? 0 : 1));
            player.displayClientMessage(sample.isEmpty() ? Component.translatable("message.aetherworks.filter_cleared", where)
                    : Component.translatable("message.aetherworks.filter_set", where, sample.getHoverName()), true);
        } else if (player.isSecondaryUseActive() && kind != PipeKind.AETHER) {
            player.displayClientMessage(Component.translatable("message.aetherworks.priority", where, pipe.cyclePriority(side)), true);
        } else {
            PipeBlockEntity.Mode mode = pipe.cycleMode(side);
            BlockState updated = withConnections(level, pos, state);
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            player.displayClientMessage(Component.translatable("message.aetherworks.side", where,
                    Component.translatable("message.aetherworks.pipe_mode." + mode.name().toLowerCase(java.util.Locale.ROOT))), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PipeBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Conduits only react to aether pushed into them, so they never need to tick.
        return level.isClientSide || kind == PipeKind.AETHER ? null : createTickerHelper(type, ModContent.PIPE_BE.get(), PipeBlockEntity::serverTick);
    }
}
