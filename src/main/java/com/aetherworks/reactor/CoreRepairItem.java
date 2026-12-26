package com.aetherworks.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Makes a ruined core whole again. Used on the core, or on the controller, so that the shell can stay closed. */
public class CoreRepairItem extends Item {
    public CoreRepairItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos core = ruined(level, context.getClickedPos());
        if (core == null || context.getPlayer() != null && !context.getPlayer().mayUseItemAt(core, context.getClickedFace(), stack)) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            server.setBlockAndUpdate(core, ReactorContent.CORE.get().defaultBlockState());
            stack.consume(1, context.getPlayer());
            server.playSound(null, core, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 1.2f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    private static BlockPos ruined(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ReactorBlockEntity reactor) return reactor.coreRuined() ? reactor.core() : null;
        return level.getBlockState(pos).is(ReactorContent.RUINED_CORE) ? pos : null;
    }
}
