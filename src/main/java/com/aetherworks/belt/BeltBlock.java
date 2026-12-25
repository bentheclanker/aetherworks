package com.aetherworks.belt;

import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

/** Carries items. Corners form by themselves, slopes are chosen by the player. */
public class BeltBlock extends BeltBase {
    public static final EnumProperty<BeltShape> SHAPE = EnumProperty.create("shape", BeltShape.class);
    /** Units a tick, of 256 to a block: 1.25 and 2.5 blocks a second. */
    public static final int SPEED = 16, FAST = 32;
    /** Slopes that rise in that direction, as steps low enough to walk up. */
    private static final Map<Direction, VoxelShape> SLOPES = new EnumMap<>(Direction.class);

    static {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            VoxelShape slope = Shapes.empty();
            for (int i = 0; i < 4; i++) {
                int near = i * 4, far = near + 4, top = 8 + i * 4;
                slope = Shapes.or(slope, switch (dir) {
                    case NORTH -> Block.box(0, 0, 16 - far, 16, top, 16 - near);
                    case SOUTH -> Block.box(0, 0, near, 16, top, far);
                    case WEST -> Block.box(16 - far, 0, 0, 16 - near, top, 16);
                    default -> Block.box(near, 0, 0, far, top, 16);
                });
            }
            SLOPES.put(dir, slope);
        }
    }

    public final int speed;

    public BeltBlock(int speed, Properties properties) {
        super(properties);
        this.speed = speed;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHAPE, BeltShape.STRAIGHT));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new BeltBlock(speed, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHAPE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BeltBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(SHAPE)) {
            case UP -> SLOPES.get(state.getValue(FACING));
            case DOWN -> SLOPES.get(state.getValue(FACING).getOpposite());
            default -> LEVEL;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState turned = super.mirror(state, mirror);
        if (mirror == Mirror.NONE) return turned;
        return switch (state.getValue(SHAPE)) {
            case LEFT -> turned.setValue(SHAPE, BeltShape.RIGHT);
            case RIGHT -> turned.setValue(SHAPE, BeltShape.LEFT);
            default -> turned;
        };
    }

    @Override
    int speed(BlockState state) {
        return speed;
    }

    @Override
    Direction direction(BlockState state, double x, double z) {
        Direction facing = state.getValue(FACING), entry = BeltPath.entry(state.getValue(SHAPE), facing);
        // On a corner, first across to the middle and then out.
        return entry != facing && (x - 0.5) * entry.getStepX() + (z - 0.5) * entry.getStepZ() < 0 ? entry : facing;
    }

    // ---- Placing ----

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction facing = context.getHorizontalDirection(), face = context.getClickedFace();
        if (face.getAxis().isHorizontal()) {
            BlockPos beside = pos.relative(face.getOpposite());
            BlockState there = level.getBlockState(beside);
            if (!(there.getBlock() instanceof BeltBase)) there = level.getBlockState(beside.below());
            // Goes on with the line it is put in front of or behind.
            if (there.getBlock() instanceof BeltBase && there.getValue(FACING).getAxis() == face.getAxis()) facing = there.getValue(FACING);
        }
        return placed(level, pos, facing);
    }

    /** The state that joins a belt to what is already there: a slope if one end meets a belt that is higher, and neither is met at its own height. */
    BlockState placed(Level level, BlockPos pos, Direction facing) {
        BlockPos ahead = pos.relative(facing), behind = pos.relative(facing.getOpposite());
        BeltShape shape;
        if (leads(level.getBlockState(behind.above()), facing) && !leads(level.getBlockState(behind), facing)) shape = BeltShape.DOWN;
        else if (leads(level.getBlockState(ahead.above()), facing) && !(level.getBlockState(ahead).getBlock() instanceof BeltBase)) shape = BeltShape.UP;
        else shape = BeltLinks.flatShape(level, pos, facing);
        return defaultBlockState().setValue(FACING, facing).setValue(SHAPE, shape);
    }

    private static boolean leads(BlockState state, Direction facing) {
        return state.getBlock() instanceof BeltBase && state.getValue(FACING) == facing && !BeltLinks.leadsUp(state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        // A corner that forms changes nothing for its neighbours.
        if (old.getBlock() instanceof BeltBlock && old.getValue(FACING) == state.getValue(FACING) && !old.getValue(SHAPE).isSlope() && !state.getValue(SHAPE).isSlope()) return;
        super.onPlace(state, level, pos, old, moved);
    }

    /** A faster or slower belt in the same place keeps what is on it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!(now.getBlock() instanceof BeltBlock)) super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(ModItems.WRENCH.get())) {
            if (!level.isClientSide) level.setBlockAndUpdate(pos, turned(level, pos, state, player.isSecondaryUseActive()));
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.getItem() instanceof BlockItem item && item.getBlock() instanceof BeltBlock other && other != this) {
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            level.setBlockAndUpdate(pos, other.withPropertiesOf(state));
            level.playSound(null, pos, getSoundType(state, level, pos, player).getPlaceSound(), SoundSource.BLOCKS, 1, 1);
            stack.consume(1, player);
            if (!player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(new ItemStack(this));
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** What the wrench makes of it: the next slope, or the same belt turned to the right. */
    static BlockState turned(Level level, BlockPos pos, BlockState state, boolean slope) {
        BeltShape shape = state.getValue(SHAPE);
        if (slope) shape = shape.nextSlope();
        else state = state.setValue(FACING, state.getValue(FACING).getClockWise());
        return state.setValue(SHAPE, shape.isSlope() ? shape : BeltLinks.flatShape(level, pos, state.getValue(FACING)));
    }
}
