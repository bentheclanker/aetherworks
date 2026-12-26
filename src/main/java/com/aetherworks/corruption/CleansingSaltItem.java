package com.aetherworks.corruption;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

import java.util.List;

/** Scattered on the ground to remove a little corruption from one chunk. */
public class CleansingSaltItem extends Item {
    public static final float AMOUNT = 25f;

    public CleansingSaltItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        if (!Corruption.canCleanse(level, pos)) {
            if (context.getPlayer() != null) context.getPlayer().displayClientMessage(Component.translatable("item.aetherworks.cleansing_salt.clean"), true);
            return InteractionResult.CONSUME;
        }
        Corruption.cleanse(level, pos, 0, AMOUNT);
        context.getItemInHand().consume(1, context.getPlayer());
        level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 12, 0.6, 0.1, 0.6, 0.02);
        level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.8f, 1.5f);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.aetherworks.cleansing_salt.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
