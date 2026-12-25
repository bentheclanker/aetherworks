package com.aetherworks.node;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/** Used up to improve a node for good. See {@link NodeContents#improved()}. */
public final class NodeCatalystItem extends Item {
    public NodeCatalystItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player == null || !(level.getBlockEntity(pos) instanceof NodeBlockEntity node) || !NodeJarItem.mayChange(context, player, pos)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        NodeContents before = node.contents(), after = before.improved();
        if (after.type() == before.type() && after.capacity() == before.capacity() && !before.degraded()) {
            player.displayClientMessage(Component.translatable("message.aetherworks.catalyst.perfect").withStyle(ChatFormatting.GRAY), true);
            return InteractionResult.CONSUME;
        }
        node.setContents(after);
        context.getItemInHand().consume(1, player);
        double x = pos.getX() + 0.5, y = pos.getY() + 0.5, z = pos.getZ() + 0.5;
        server.sendParticles(ParticleTypes.END_ROD, x, y, z, 60, 0.3, 0.3, 0.3, 0.15);
        server.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1f, 1.4f);
        player.displayClientMessage(Component.translatable("message.aetherworks.catalyst.improved", after.type().label(), after.capacity()).withStyle(ChatFormatting.AQUA), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.aetherworks.node_catalyst").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aetherworks.node_catalyst.steps").withStyle(ChatFormatting.GRAY));
    }
}
