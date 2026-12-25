package com.aetherworks.equipment;

import com.aetherworks.entity.AetherBolt;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/** Holds aether, charged in an Aether Battery, and spends it to fire bolts. */
public class AetherStaffItem extends Item {
    public static final int CAPACITY = 40_000;
    public static final int CHARGE_RATE = 1000;
    public static final int COST = 800;
    public static final int COOLDOWN = 12;
    public static final float DAMAGE = 7f;
    private static final float BOLT_SPEED = 2f;

    public AetherStaffItem(Properties properties) {
        super(properties);
    }

    public static int stored(ItemStack stack) {
        return stack.getOrDefault(EquipmentContent.STORED_AETHER.get(), 0);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean free = player.hasInfiniteMaterials();
        int stored = stored(stack);
        if (!free && stored < COST) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.aetherworks.staff_empty"), true);
                level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.4f);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!level.isClientSide) {
            AetherBolt bolt = new AetherBolt(level, player, DAMAGE);
            bolt.shootFromRotation(player, player.getXRot(), player.getYRot(), 0f, BOLT_SPEED, 0f);
            level.addFreshEntity(bolt);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.6f);
            level.playSound(null, player.blockPosition(), SoundEvents.SHULKER_SHOOT, SoundSource.PLAYERS, 0.5f, 1.7f);
            if (!free) stack.set(EquipmentContent.STORED_AETHER.get(), stored - COST);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13f * Math.min(stored(stack), CAPACITY) / CAPACITY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FE3D0;
    }

    /** Spending aether changes the stack, which would otherwise replay the equip animation after every shot. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.aetherworks.staff_aether", String.format("%,d", stored(stack)), String.format("%,d", CAPACITY))
                .withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.aetherworks.staff_use", COST).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.aetherworks.staff_charge").withStyle(ChatFormatting.GRAY));
    }
}
