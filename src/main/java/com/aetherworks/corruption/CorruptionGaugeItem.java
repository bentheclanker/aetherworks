package com.aetherworks.corruption;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Reports the corruption of the chunk its user stands in. */
public class CorruptionGaugeItem extends Item {
    public CorruptionGaugeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level instanceof ServerLevel server) {
            player.displayClientMessage(report(server, player.blockPosition()), true);
            level.playSound(null, player.blockPosition(), SoundEvents.COPPER_BULB_TURN_ON, SoundSource.PLAYERS, 0.6f, 1.2f);
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    /** Example: "Corruption: 320 of 1000 (crops fail)". */
    public static Component report(ServerLevel level, BlockPos pos) {
        if (!Corruption.enabled()) return Component.translatable("corruption.aetherworks.off");
        float value = Corruption.get(level, pos);
        return Component.translatable("corruption.aetherworks.report", (int) Math.ceil(value), (int) Corruption.MAX, CorruptionStage.of(value).displayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.aetherworks.corruption_gauge.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
