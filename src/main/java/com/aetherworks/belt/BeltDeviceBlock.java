package com.aetherworks.belt;

import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Splitter or sorter. Takes piles from behind and hands them on to the front, the left or the right. */
public class BeltDeviceBlock extends BeltBase {
    private static final VoxelShape OUTLINE = Shapes.or(LEVEL, Block.box(0, 5, 0, 3, 10, 3), Block.box(13, 5, 0, 16, 10, 3),
            Block.box(0, 5, 13, 3, 10, 16), Block.box(13, 5, 13, 16, 10, 16));

    /** Sorter instead of splitter. */
    public final boolean sorts;

    public BeltDeviceBlock(boolean sorts, Properties properties) {
        super(properties);
        this.sorts = sorts;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(p -> new BeltDeviceBlock(sorts, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection(), face = context.getClickedFace();
        if (face.getAxis().isHorizontal()) {
            BlockState there = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
            if (there.getBlock() instanceof BeltBase && there.getValue(FACING).getAxis() == face.getAxis()) facing = there.getValue(FACING);
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeviceBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    /** The posts do not stop creatures that are carried over it. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return LEVEL;
    }

    @Override
    int speed(BlockState state) {
        return BeltBlock.SPEED;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.WRENCH.get()) || !player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof DeviceBlockEntity device)) return ItemInteractionResult.SUCCESS;
        if (sorts || player.isSecondaryUseActive()) level.setBlockAndUpdate(pos, state.setValue(FACING, state.getValue(FACING).getClockWise()));
        else {
            device.frontFirst = !device.frontFirst;
            device.settingsChanged();
            player.displayClientMessage(Component.translatable("message.aetherworks.splitter." + (device.frontFirst ? "front" : "even")), true);
        }
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!sorts) return InteractionResult.PASS;
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DeviceBlockEntity sorter)
            player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new SorterMenu(id, inventory, sorter), getName()), pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
