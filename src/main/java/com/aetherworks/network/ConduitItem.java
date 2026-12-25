package com.aetherworks.network;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Places a conduit, or adds it to a block that already holds conduits of other kinds. */
public class ConduitItem extends BlockItem {
    private final PipeBlock conduit;

    public ConduitItem(PipeBlock block, Properties properties) {
        super(block, properties);
        conduit = block;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        Player player = context.getPlayer();
        PipeBlockEntity there = PipeBlock.bundle(level, clicked);
        if (there != null && player != null && player.isSecondaryUseActive()) {
            Conduit old = there.conduit(conduit.kind);
            if (old != null && old.tier != conduit.tier) return add(context, there, old.asItem());
        }
        if (there != null && there.conduit(conduit.kind) == null) return add(context, there, ItemStack.EMPTY);
        PipeBlockEntity beside = PipeBlock.bundle(level, clicked.relative(context.getClickedFace()));
        if (beside != null && beside.conduit(conduit.kind) == null) return add(context, beside, ItemStack.EMPTY);
        return super.useOn(context);
    }

    private InteractionResult add(UseOnContext context, PipeBlockEntity bundle, ItemStack replaced) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = bundle.getBlockPos();
        if (player != null && !level.mayInteract(player, pos)) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        bundle.add(conduit.kind, conduit.tier);
        level.playSound(null, pos, conduit.defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 1);
        context.getItemInHand().consume(1, player);
        if (player != null && !replaced.isEmpty() && !player.hasInfiniteMaterials()) player.getInventory().placeItemBackInInventory(replaced);
        return InteractionResult.CONSUME;
    }
}
