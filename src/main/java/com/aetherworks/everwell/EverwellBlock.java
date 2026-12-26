package com.aetherworks.everwell;

import com.aetherworks.registry.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** A golden cage around a small star. */
public class EverwellBlock extends BaseEntityBlock {
    public static final MapCodec<EverwellBlock> CODEC = simpleCodec(EverwellBlock::new);

    public EverwellBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<EverwellBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EverwellBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, EverwellContent.EVERWELL_BE.get(), level.isClientSide ? (l, p, s, well) -> well.clientTick() : (l, p, s, well) -> well.serverTick());
    }

    /** A sneaking player picks it up with the wrench. Otherwise it opens. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof EverwellBlockEntity well)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(ModItems.WRENCH.get())) {
            if (!player.isSecondaryUseActive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) pickUp(level, pos, state, player, well);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (FluidUtil.getFluidHandler(stack).isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) FluidUtil.interactWithFluidHandler(player, hand, well.fluid);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Asks whoever protects land first, as for breaking it. */
    private void pickUp(Level level, BlockPos pos, BlockState state, Player player, EverwellBlockEntity well) {
        if (!player.mayBuild() || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return;
        ItemStack item = new ItemStack(this);
        item.applyComponents(well.collectComponents());
        if (!level.removeBlock(pos, false)) return;
        level.playSound(null, pos, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 0.8f, 1.4f);
        ItemHandlerHelper.giveItemToPlayer(player, item);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof EverwellBlockEntity well) player.openMenu(well);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Sparks drift out of the cage, and it hums. Clients only. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.END_ROD, x + random.nextGaussian() * 0.25, y + random.nextGaussian() * 0.25, z + random.nextGaussian() * 0.25,
                random.nextGaussian() * 0.015, 0.02 + random.nextDouble() * 0.03, random.nextGaussian() * 0.015);
        if (random.nextInt(120) == 0) level.playLocalSound(x, y, z, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 0.6f, 1.5f, false);
    }
}
