package com.aetherworks.tarnish;

import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

/** Rung for a while in the Tarnish, it takes one back to the rift by which one came, even if that is closed by now. */
public class HomewardBellItem extends Item {
    public static final int TIME = 200, COOLDOWN = 1200;

    public HomewardBellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.dimension() != TarnishKeys.LEVEL || player.isPassenger()) {
            if (!level.isClientSide) player.displayClientMessage(RitualEffects.message("bell_nowhere"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!level.isClientSide && left % 25 == 0) level.playSound(null, user, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6f, 1.4f - 0.8f * left / TIME);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (level.dimension() != TarnishKeys.LEVEL || !(user instanceof ServerPlayer player) || player.isPassenger()) return stack;
        DimensionTransition way = RiftBlockEntity.home(player, home(player));
        if (way != null && player.changeDimension(way) != null) player.getCooldowns().addCooldown(this, COOLDOWN);
        return stack;
    }

    /** The entrance used last, or else that of the nearest rift. */
    @Nullable
    static GlobalPos home(ServerPlayer player) {
        RiftData data = RiftData.of(player.server);
        GlobalPos home = data.home(player.getUUID());
        if (home != null) return home;
        return data.all().stream().filter(p -> p.exit() != null).min(Comparator.comparingDouble(p -> p.exit().distSqr(player.blockPosition()))).map(p -> p.entrance).orElse(null);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return TIME;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }
}
