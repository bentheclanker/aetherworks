package com.aetherworks.belt;

import com.aetherworks.config.AetherConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** What belts, splitters and sorters have in common. Facing is the direction of travel. */
public abstract class BeltBase extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    protected static final VoxelShape LEVEL = Block.box(0, 0, 0, 16, 5, 16);
    /** What is left of a creature's or item's speed after a tick of sliding over an ordinary block. */
    private static final double CREATURE_SLIDE = 0.6 * 0.91, ITEM_SLIDE = 0.6 * 0.98;

    BeltBase(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LEVEL;
    }

    /** Level belts beside each other hide their touching sides. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState beside, Direction side) {
        return side.getAxis().isHorizontal() && beside.getBlock() instanceof BeltBase && !isSlope(state) && !isSlope(beside) || super.skipRendering(state, beside, side);
    }

    private static boolean isSlope(BlockState state) {
        return state.getOptionalValue(BeltBlock.SHAPE).orElse(BeltShape.STRAIGHT).isSlope();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    // ---- Things on top ----

    /** Units a tick, of 256 to a block. */
    abstract int speed(BlockState state);

    /** The way a thing at that place on the belt is carried. */
    Direction direction(BlockState state, double x, double z) {
        return state.getValue(FACING);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof ItemEntity item && !level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof BeltBlockEntity belt) BeltEngine.of(level).pickUp(belt, item);
            if (item.isRemoved()) return;
        }
        if (!entity.onGround() || entity.isSuppressingBounce() || entity.isPassenger() || !AetherConfig.BELTS_MOVE_CREATURES.get()) return;
        double slide = entity instanceof LivingEntity ? CREATURE_SLIDE : ITEM_SLIDE, wanted = (double) speed(state) / BeltPath.LENGTH / slide;
        Direction dir = direction(state, entity.getX() - pos.getX(), entity.getZ() - pos.getZ());
        Vec3 motion = entity.getDeltaMovement();
        // Brings it up to the speed of the belt, however many belts it touches.
        double missing = wanted - (motion.x * dir.getStepX() + motion.z * dir.getStepZ());
        if (missing > 0) entity.setDeltaMovement(motion.add(dir.getStepX() * Math.min(missing, wanted), 0, dir.getStepZ() * Math.min(missing, wanted)));
    }

    // ---- Changes around it ----

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moved) {
        super.neighborChanged(state, level, pos, block, from, moved);
        if (!level.isClientSide) BeltEngine.of(level).nudge(pos);
    }

    /** The contents of an inventory beside it changed. */
    @Override
    public void onNeighborChange(BlockState state, LevelReader level, BlockPos pos, BlockPos neighbour) {
        if (level instanceof Level l && !l.isClientSide) BeltEngine.of(l).nudge(pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        BeltLinks.refresh(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof BeltBlockEntity belt) belt.dropContents();
        super.onRemove(state, level, pos, now, moved);
        if (!state.is(now.getBlock())) BeltLinks.refresh(level, pos);
    }
}
