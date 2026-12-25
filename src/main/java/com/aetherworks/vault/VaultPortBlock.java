package com.aetherworks.vault;

import com.aetherworks.structure.PortBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** The valve of a giant tank or the terminal of a giant battery. */
public class VaultPortBlock extends PortBlock {
    public VaultPortBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(VaultPortBlock::new);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VaultPortBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide || type != VaultContent.PORT_BE.get() ? null : (l, pos, s, be) -> ((VaultPortBlockEntity) be).serverTick();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemInteractionResult result = super.useItemOn(stack, state, level, pos, player, hand, hit);
        return result.consumesAction() || state.is(VaultContent.BATTERY_TERMINAL) || !(level.getBlockEntity(pos) instanceof VaultPortBlockEntity port) ? result
                : bucket(stack, level, player, hand, () -> port.fluids(null));
    }

    /** Fills or empties a held bucket or tank. A handler of null, as while the walls are open, leaves both alone. */
    static ItemInteractionResult bucket(ItemStack stack, Level level, Player player, InteractionHand hand, Supplier<IFluidHandler> to) {
        if (stack.getCount() == 0 || FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            IFluidHandler tank = to.get();
            if (tank != null) FluidUtil.interactWithFluidHandler(player, hand, tank);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof VaultPortBlockEntity port ? port.signal() : 0;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (!newState.is(this)) level.updateNeighbourForOutputSignal(pos, this);
    }
}
