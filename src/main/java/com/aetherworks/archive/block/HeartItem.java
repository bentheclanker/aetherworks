package com.aetherworks.archive.block;

import com.aetherworks.archive.ArchiveContent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** One that stood somewhere may have jobs, so it neither breaks nor disappears while it lies on the ground. */
public class HeartItem extends BlockItem {
    public HeartItem(Block block, Properties properties) {
        super(block, properties);
    }

    private static boolean isUsed(ItemStack stack) {
        return stack.has(ArchiveContent.HEART_ID.get());
    }

    @Override
    public int getEntityLifespan(ItemStack stack, Level level) {
        return isUsed(stack) ? Integer.MAX_VALUE : super.getEntityLifespan(stack, level);
    }

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !isUsed(stack) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }
}
