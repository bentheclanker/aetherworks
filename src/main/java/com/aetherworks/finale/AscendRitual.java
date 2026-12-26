package com.aetherworks.finale;

import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.recipe.RitualRecipe;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.ritual.RitualEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;

/** Opens the way to the Crucible with the strength of a reactor that runs near by, and asks who wants to go. */
public final class AscendRitual implements RitualEffects.RitualEffect {
    public static final int REACTOR_RANGE = 48, ENERGY = 2_000_000;

    @Override
    public Component obstacle(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
        ServerLevel crucible = Crucible.level(level.getServer());
        if (crucible == null || crucible == level || CrucibleArena.plan(crucible).isEmpty()) return RitualEffects.message("ritual_no_answer");
        if (level.getDifficulty() == Difficulty.PEACEFUL) return RitualEffects.message("ritual_peaceful");
        if (CrucibleData.of(level.getServer()).askedAt(GlobalPos.of(level.dimension(), altar)) != null) return RitualEffects.message("crucible_asking");
        if (ReactorAccess.runningNear(level, altar, REACTOR_RANGE) == null) return RitualEffects.message("crucible_no_reactor", REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20);
        if (ReactorAccess.runningNear(level, altar, REACTOR_RANGE, ENERGY) == null) return RitualEffects.message("crucible_no_energy", String.format(java.util.Locale.ROOT, "%,d", ENERGY));
        return Crucible.near(level, altar).isEmpty() ? RitualEffects.message("crucible_nobody_near", Crucible.ASK_RANGE) : null;
    }

    /** The reactor may stop while the ritual runs. */
    @Override
    public boolean rechecks() {
        return true;
    }

    @Override
    public Component perform(ServerLevel level, BlockPos altar, RitualRecipe recipe) {
        Component obstacle = obstacle(level, altar, recipe);
        if (obstacle != null) return obstacle;
        ReactorAccess reactor = ReactorAccess.runningNear(level, altar, REACTOR_RANGE, ENERGY);
        if (reactor == null || !reactor.takeEnergy(ENERGY)) return RitualEffects.message("crucible_no_reactor", REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20);
        // The very key that lies there, with its name if it has one.
        ItemStack key = level.getBlockEntity(altar) instanceof AltarBlockEntity block && block.item().is(FinaleContent.CRUCIBLE_KEY) ? block.item() : FinaleContent.CRUCIBLE_KEY.toStack();
        Crucible.ask(level, altar, key);
        level.sendParticles(ParticleTypes.END_ROD, altar.getX() + 0.5, altar.getY() + 2, altar.getZ() + 0.5, 80, 0.4, 1.5, 0.4, 0.1);
        level.playSound(null, altar, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 0.6f, 1.3f);
        return null;
    }
}
