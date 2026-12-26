package com.aetherworks.equipment.ascendant;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import java.util.List;

/** Pickaxe, axe and shovel in one. With aether it is fast and digs 3 by 3 blocks; without, it digs one at a time and slowly. */
public final class AscendantToolItem extends Item implements Charge.Holder {
    public static final int CAPACITY = 2_000_000, COST = 200;
    public static final float SPEED = 14, EMPTY_SPEED = 4;
    private static final float DAMAGE = 5, ATTACK_SPEED = -2.8f;

    public AscendantToolItem(Properties properties) {
        super(properties.component(net.minecraft.core.component.DataComponents.TOOL, new Tool(List.of(Tool.Rule.deniesDrops(BlockTags.INCORRECT_FOR_NETHERITE_TOOL),
                Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_PICKAXE, SPEED), Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_AXE, SPEED),
                Tool.Rule.minesAndDrops(BlockTags.MINEABLE_WITH_SHOVEL, SPEED)), 1, 0)).attributes(DiggerItem.createAttributes(Tiers.NETHERITE, DAMAGE, ATTACK_SPEED)));
    }

    @Override
    public int capacity() {
        return CAPACITY;
    }

    /** Whether it digs 3 by 3 blocks when there is aether. */
    public static boolean isWide(ItemStack stack) {
        return !AscendantContent.isAlternate(stack);
    }

    public static boolean isPowered(ItemStack stack, Player player) {
        return player.hasInfiniteMaterials() || Charge.stored(stack) >= COST;
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        float speed = super.getDestroySpeed(stack, state);
        return Charge.stored(stack) >= COST ? speed : Math.min(speed, EMPTY_SPEED);
    }

    /** Called just before the block goes, after every check has passed. */
    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity miner) {
        if (miner instanceof ServerPlayer player && state.getDestroySpeed(level, pos) != 0 && pay(stack, player)) AreaMining.around(player, stack, state, pos);
        return true;
    }

    private static boolean pay(ItemStack stack, Player player) {
        return player.hasInfiniteMaterials() || Charge.take(stack, COST);
    }

    // ---- Axe and shovel ----

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ItemAbilities.DEFAULT_PICKAXE_ACTIONS.contains(ability) || ItemAbilities.DEFAULT_AXE_ACTIONS.contains(ability) || ItemAbilities.DEFAULT_SHOVEL_ACTIONS.contains(ability);
    }

    /** Strips logs, scrapes copper, makes paths and puts out campfires. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || !isPowered(context.getItemInHand(), player)) return InteractionResult.PASS;
        InteractionResult result = Items.NETHERITE_AXE.useOn(context);
        if (!result.consumesAction()) result = Items.NETHERITE_SHOVEL.useOn(context);
        if (result.consumesAction() && !context.getLevel().isClientSide) pay(context.getItemInHand(), player);
        return result;
    }

    // ---- Looks and enchanting ----

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        Charge.tooltip(stack, lines);
        lines.add(AscendantContent.tooltip(isWide(stack) ? "tool.wide" : "tool.single").withStyle(ChatFormatting.GRAY));
        lines.add(AscendantContent.tooltip("tool", COST).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return AscendantContent.isEnchantable(stack);
    }

    @Override
    public int getEnchantmentValue() {
        return AscendantContent.ENCHANTABILITY;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return super.supportsEnchantment(stack, enchantment) && AscendantContent.isUseful(enchantment);
    }

    /** Paying changes the stack, which would otherwise replay the equip animation and start the digging again. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override public boolean isBarVisible(ItemStack stack) { return true; }
    @Override public int getBarWidth(ItemStack stack) { return Charge.barWidth(stack); }
    @Override public int getBarColor(ItemStack stack) { return Charge.barColour(stack); }
}
