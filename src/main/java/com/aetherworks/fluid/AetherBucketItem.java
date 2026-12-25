package com.aetherworks.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

/** These fluids only exist in tanks. Pouring out one that corrupts the land is possible, and does just that. */
public class AetherBucketItem extends BucketItem {
    private final Fluid fluid;

    public AetherBucketItem(Fluid fluid, Properties properties) {
        super(fluid, properties);
        this.fluid = fluid;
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
