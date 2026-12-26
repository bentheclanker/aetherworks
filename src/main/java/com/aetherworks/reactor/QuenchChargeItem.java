package com.aetherworks.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

/** Used on any block of a hot reactor, it takes away {@link ReactorModel#QUENCHED} heat at once, and the fuel with it. */
public class QuenchChargeItem extends Item {
    public QuenchChargeItem(Properties properties) {
        super(properties);
    }

    static boolean isReactorBlock(BlockState state) {
        return Stream.of(ReactorContent.REACTOR, ReactorContent.CASING, ReactorContent.WINDOW, ReactorContent.CORE, ReactorContent.COIL, ReactorContent.VENT, ReactorContent.PORT, ReactorContent.RUINED_CORE)
                .anyMatch(state::is);
    }

    /** Before the block, or the controller would open its screen. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        BlockPos pos = context.getClickedPos();
        if (!isReactorBlock(context.getLevel().getBlockState(pos))) return InteractionResult.PASS;
        // Which reactor that is, only the server knows.
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        Player player = context.getPlayer();
        String said = quench(level, pos);
        if (said == null) return InteractionResult.PASS;
        if (player != null) player.displayClientMessage(Component.translatable("message.aetherworks.reactor." + said), true);
        if (!said.equals("quenched")) return InteractionResult.CONSUME;
        stack.consume(1, player);
        level.playSound(null, pos, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 2f, 0.6f);
        level.playSound(null, pos, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 1.5f, 0.6f);
        level.sendParticles(ParticleTypes.SNOWFLAKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 120, 1.5, 1.5, 1.5, 0.1);
        return InteractionResult.CONSUME;
    }

    /** The message to show: quenched if it worked. Null if there is no reactor. */
    @Nullable
    private static String quench(ServerLevel level, BlockPos pos) {
        if (Meltdowns.of(level).quench(level, pos)) return "quenched";
        // Reactors may share a wall. The hottest is meant.
        ReactorBlockEntity hottest = null;
        for (ReactorAccess reactor : ReactorIndex.all(level))
            if (reactor instanceof ReactorBlockEntity r && r.contains(pos) && (hottest == null || r.model.heat() > hottest.model.heat())) hottest = r;
        return hottest == null ? null : hottest.quench(level) ? "quenched" : "not_hot";
    }
}
