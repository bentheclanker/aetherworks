package com.aetherworks.tarnish;

import com.aetherworks.ritual.RitualEffects;
import com.aetherworks.tarnish.world.LastWell;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Points to the nearest Last Well. The place follows from the seed, so finding it loads nothing. */
public class RiftCompassItem extends Item {
    /** How far it reaches, in chunks. */
    public static final int RANGE = 100;
    public static final int COOLDOWN = 600;

    public RiftCompassItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel server)) return InteractionResultHolder.success(stack);
        if (level.dimension() != TarnishKeys.LEVEL) {
            player.displayClientMessage(RitualEffects.message("compass_nowhere"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.getCooldowns().addCooldown(this, COOLDOWN);
        BlockPos well = LastWell.nearest(server, player.blockPosition(), RANGE);
        if (well == null) {
            stack.remove(TarnishContent.WELL_TARGET.get());
            player.displayClientMessage(RitualEffects.message("compass_none"), true);
        } else {
            stack.set(TarnishContent.WELL_TARGET.get(), GlobalPos.of(level.dimension(), well));
            double dx = well.getX() - player.getX(), dz = well.getZ() - player.getZ();
            player.displayClientMessage(RitualEffects.message("compass_found", Math.round(Math.sqrt(dx * dx + dz * dz))), true);
        }
        level.playSound(null, player, SoundEvents.LODESTONE_COMPASS_LOCK, SoundSource.PLAYERS, 1f, 0.7f);
        return InteractionResultHolder.success(stack);
    }

    @Nullable
    public static GlobalPos target(ItemStack stack) {
        return stack.get(TarnishContent.WELL_TARGET.get());
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return target(stack) != null;
    }
}
