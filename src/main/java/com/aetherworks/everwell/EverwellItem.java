package com.aetherworks.everwell;

import com.aetherworks.registry.ModContent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

import java.util.List;

/** Neither breaks nor disappears while it lies on the ground. */
public class EverwellItem extends BlockItem {
    public EverwellItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return Integer.MAX_VALUE;
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.aetherworks.everwell", "%,d".formatted(EverwellBlockEntity.fullRate())).withStyle(ChatFormatting.GRAY));
        int output = stack.getOrDefault(EverwellContent.OUTPUT.get(), 100);
        if (output != 100) tooltip.add(Component.translatable("tooltip.aetherworks.everwell.output", output).withStyle(ChatFormatting.GRAY));
        int held = stack.getOrDefault(ModContent.FLUID.get(), SimpleFluidContent.EMPTY).getAmount();
        if (held > 0) tooltip.add(Component.translatable("tooltip.aetherworks.everwell.fluid", "%,d".formatted(held)).withStyle(ChatFormatting.GRAY));
    }
}
