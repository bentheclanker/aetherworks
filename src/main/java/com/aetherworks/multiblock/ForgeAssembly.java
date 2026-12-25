package com.aetherworks.multiblock;

import com.aetherworks.Aetherworks;
import com.aetherworks.machine.MachineBlock;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/** Sneak and use an unfinished forge controller, with a wrench or empty hands, to see what is missing. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ForgeAssembly {
    @SubscribeEvent
    static void onUseController(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()) return;
        boolean emptyHands = player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
        if (!emptyHands && !player.getMainHandItem().is(ModItems.WRENCH.get())) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!ForgePattern.isController(state)) return;
        var missing = ForgePattern.mismatches(event.getLevel(), event.getPos(), state.getValue(MachineBlock.FACING));
        if (missing.isEmpty()) return;
        if (player instanceof ServerPlayer server) {
            server.displayClientMessage(describe(missing), true);
            showGhosts(server, missing);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    /** For example "The forge still needs: 12 x Forge Casing, 1 x Forge Vent". */
    public static Component describe(Map<BlockPos, BlockState> missing) {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        boolean blocked = false;
        for (BlockState expected : missing.values()) {
            if (expected.isAir()) blocked = true;
            else counts.merge(expected.getBlock(), 1, Integer::sum);
        }
        MutableComponent list = Component.empty();
        counts.forEach((block, count) -> separate(list).append(Component.translatable("message.aetherworks.forge_count", count, block.getName())));
        if (blocked) separate(list).append(Component.translatable("message.aetherworks.forge_blocked"));
        return Component.translatable("message.aetherworks.forge_missing", list);
    }

    private static MutableComponent separate(MutableComponent list) {
        return list.getSiblings().isEmpty() ? list : list.append(", ");
    }

    /** Shows the wanted block in each free space, and red dust around anything that is in the way. */
    private static void showGhosts(ServerPlayer player, Map<BlockPos, BlockState> missing) {
        missing.forEach((pos, expected) -> {
            Vec3 at = Vec3.atCenterOf(pos);
            if (player.level().getBlockState(pos).canBeReplaced() && !expected.isAir())
                player.serverLevel().sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK_MARKER, expected), false,
                        at.x, at.y, at.z, 1, 0, 0, 0, 0);
            else
                player.serverLevel().sendParticles(player, DustParticleOptions.REDSTONE, false, at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0);
        });
    }

    private ForgeAssembly() {}
}
