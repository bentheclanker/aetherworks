package com.aetherworks.archive.craft;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Blank, or with one recipe. Sneaking and right-clicking makes it blank again. */
public class BlueprintItem extends Item {
    public BlueprintItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || Blueprints.data(stack) == null) return InteractionResultHolder.pass(stack);
        ItemStack blank = stack.copy();
        blank.remove(CraftContent.BLUEPRINT_DATA.get());
        return InteractionResultHolder.sidedSuccess(blank, level.isClientSide);
    }
}
