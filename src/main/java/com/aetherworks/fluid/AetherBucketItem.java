package com.aetherworks.fluid;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** These fluids only exist in tanks. Pouring out one that corrupts the land is possible, and does just that. Panacea does the opposite. */
public class AetherBucketItem extends BucketItem {
    private final Fluid fluid;

    public AetherBucketItem(Fluid fluid, Properties properties) {
        super(fluid, properties);
        this.fluid = fluid;
    }

    /** Panacea is used up where the player stands. Without anything to cleanse, the bucket stays full. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!Hazards.cleanses(fluid)) return super.use(level, player, hand);
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        BlockPos pos = player.blockPosition();
        if (!Hazards.cleanse(server, pos)) {
            player.displayClientMessage(Component.translatable("item.aetherworks.cleansing_salt.clean"), true);
            return InteractionResultHolder.consume(stack);
        }
        server.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.5, player.getZ(), 60, 3, 0.6, 3, 0.05);
        level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1f, 1.4f);
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.consume(ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (!Hazards.cleanses(fluid)) return;
        int side = 2 * Hazards.CLEANSE_RADIUS + 1;
        tooltip.add(Component.translatable("item.aetherworks.panacea_bucket.tooltip", (int) Hazards.CLEANSE_AMOUNT, side * side).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable BlockHitResult hit, @Nullable ItemStack container) {
        if (Hazards.corruptionPerBucket(fluid) <= 0) return false;
        if (level instanceof ServerLevel server) {
            Hazards.spill(server, pos, new FluidStack(fluid, FluidType.BUCKET_VOLUME));
            level.playSound(null, pos, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 1f, 0.6f);
        }
        return true;
    }
}
