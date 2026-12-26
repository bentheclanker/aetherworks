package com.aetherworks.node;

import com.aetherworks.config.Knob;
import com.aetherworks.research.Perk;
import com.aetherworks.research.Research;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiFunction;

/** Carries a node. Each trip costs the node a little of its capacity. */
public final class NodeJarItem extends Item {
    private static final double CAPACITY_LOSS = 0.05;

    public NodeJarItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static NodeContents contents(ItemStack stack) {
        return stack.get(NodeFeatureContent.NODE_CONTENTS.get());
    }

    public static ItemStack filled(NodeContents contents) {
        ItemStack stack = new ItemStack(NodeFeatureContent.JAR.get());
        stack.set(NodeFeatureContent.NODE_CONTENTS.get(), contents);
        stack.set(DataComponents.MAX_STACK_SIZE, 1);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        NodeContents held = contents(context.getItemInHand());
        return held == null ? pickUp(context, player) : release(context, player, held);
    }

    private static InteractionResult pickUp(UseOnContext context, Player player) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (!(level.getBlockEntity(pos) instanceof NodeBlockEntity node) || !mayChange(context, player, pos)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            NodeContents taken = node.contents();
            double share = player instanceof ServerPlayer server && Research.hasPerk(server, Perk.GENTLE_HANDS) ? Perk.GENTLE_HANDS.value : CAPACITY_LOSS;
            int lost = Math.max(1, (int) Math.round(taken.capacity() * share * Knob.NODE_DEGRADATION.get()));
            ItemStack filled = filled(taken.withLessCapacity(lost));
            // The node's own fluid state leaves water behind when it was under water.
            level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL_DRAGONBREATH, SoundSource.BLOCKS, 1f, 0.8f);
            player.setItemInHand(context.getHand(), ItemUtils.createFilledResult(context.getItemInHand(), player, filled));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static InteractionResult release(UseOnContext context, Player player, NodeContents held) {
        InteractionResult result = placeNode(context, player, (level, pos) -> held);
        if (result.consumesAction() && !context.getLevel().isClientSide && !player.hasInfiniteMaterials())
            player.setItemInHand(context.getHand(), new ItemStack(NodeFeatureContent.JAR.get()));
        return result;
    }

    /** Places a node on behalf of a player, where a block would go. The contents are only asked for on the server. */
    static InteractionResult placeNode(UseOnContext context, Player player, BiFunction<ServerLevel, BlockPos, NodeContents> contents) {
        Level level = context.getLevel();
        BlockPlaceContext place = new BlockPlaceContext(context);
        BlockPos pos = place.getClickedPos();
        if (!place.canPlace() || level.isOutsideBuildHeight(pos) || !mayChange(context, player, pos)) return InteractionResult.FAIL;
        if (level instanceof ServerLevel server) {
            FluidState fluid = level.getFluidState(pos);
            BlockState state = NodeFeatureContent.NODE.get().defaultBlockState().setValue(AetherNodeBlock.WATERLOGGED, fluid.getType() == Fluids.WATER);
            if (!level.setBlock(pos, state, Block.UPDATE_ALL) || !(level.getBlockEntity(pos) instanceof NodeBlockEntity node)) return InteractionResult.FAIL;
            node.setContents(contents.apply(server, pos));
            node.markPlaced();
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1f, 0.8f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    static boolean mayChange(UseOnContext context, Player player, BlockPos pos) {
        return context.getLevel().mayInteract(player, pos) && player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand());
    }

    @Override
    public String getDescriptionId(ItemStack stack) {
        return contents(stack) == null ? super.getDescriptionId(stack) : getDescriptionId() + ".filled";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        NodeContents held = contents(stack);
        if (held == null) {
            tooltip.add(Component.translatable("tooltip.aetherworks.node_jar").withStyle(ChatFormatting.GRAY));
            return;
        }
        tooltip.add(held.type().label());
        if (held.degraded()) tooltip.add(NodeContents.degradedText().withStyle(ChatFormatting.RED));
        tooltip.add(Component.translatable("tooltip.aetherworks.node.aether", held.aether(), held.capacity()).withStyle(ChatFormatting.GRAY));
        for (Essence e : Essence.values())
            if (held.essence(e) > 0) tooltip.add(Component.translatable("tooltip.aetherworks.node.essence",
                    Component.translatable("essence.aetherworks." + e.id), held.essence(e)).withColor(e.color));
    }
}
