package com.aetherworks.machine;

import com.aetherworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Raises a machine that stands in the world to the next level. What is in the machine stays there. */
public class MachineKitItem extends Item {
    /** The level it leads to, as {@link MachineBlock#LEVEL} counts them: from 0. */
    public final int level;

    public MachineKitItem(int level, Properties properties) {
        super(properties);
        this.level = level;
    }

    /** Reached by sneaking players. For others {@link MachineBlock} asks first, or its screen would open. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level world = context.getLevel();
        if (!(world.getBlockState(context.getClickedPos()).getBlock() instanceof MachineBlock)) return InteractionResult.PASS;
        if (!world.isClientSide && context.getPlayer() != null) use(context.getItemInHand(), world, context.getClickedPos(), context.getPlayer());
        return InteractionResult.sidedSuccess(world.isClientSide);
    }

    /** Returns whether the machine was raised. Otherwise the player is told why not. */
    boolean use(ItemStack stack, Level world, BlockPos pos, Player player) {
        if (!player.mayBuild()) return false;
        BlockState state = world.getBlockState(pos);
        int now = state.getValue(MachineBlock.LEVEL);
        if (now >= level) {
            tell(player, "message.aetherworks.kit.done", now + 1);
            return false;
        }
        if (now < level - 1) {
            tell(player, "message.aetherworks.kit.early", ModItems.MACHINE_KITS.get(now).get().getDescription());
            return false;
        }
        world.setBlock(pos, state.setValue(MachineBlock.LEVEL, level), Block.UPDATE_ALL);
        world.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1, 1);
        stack.consume(1, player);
        tell(player, "message.aetherworks.kit.raised", level + 1);
        return true;
    }

    private static void tell(Player player, String key, Object value) {
        player.displayClientMessage(Component.translatable(key, value), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.aetherworks.machine_kit", level, level + 1).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.aetherworks.machine_kit.gives", MachineType.UPGRADES + level, 1 + level, MachineType.SPEED_PER_LEVEL * level).withStyle(ChatFormatting.DARK_GRAY));
    }
}
