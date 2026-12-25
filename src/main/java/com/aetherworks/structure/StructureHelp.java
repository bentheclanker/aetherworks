package com.aetherworks.structure;

import com.aetherworks.Aetherworks;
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
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/** Sneak and use the controller of an unfinished structure, with a wrench or empty hands, to see what is missing. The Aether Forge has its own. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class StructureHelp {
    /** More would hide each other, and be a lot to send at once. The bottom layers come first. */
    private static final int MAX_GHOSTS = 200;

    @SubscribeEvent
    static void onUseController(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (event.getHand() != InteractionHand.MAIN_HAND || !player.isSecondaryUseActive()) return;
        boolean emptyHands = player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty();
        if (!emptyHands && !player.getMainHandItem().is(ModItems.WRENCH.get())) return;
        if (!(event.getLevel().getBlockEntity(event.getPos()) instanceof StructureController controller)) return;
        var missing = controller.missing();
        Component text = describe(controller, missing);
        if (text == null) return;
        if (player instanceof ServerPlayer server) {
            server.displayClientMessage(text, true);
            showGhosts(server, missing);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    /** For example "Refinery still needs: 12 x Plant Casing, 1 x Flare Stack". Null if nothing is wrong. */
    @Nullable
    public static Component describe(StructureController controller, Map<BlockPos, BlockState> missing) {
        if (missing.isEmpty()) return controller.problem();
        Map<Block, Integer> counts = new LinkedHashMap<>();
        boolean blocked = false;
        for (BlockState expected : missing.values()) {
            if (expected.isAir()) blocked = true;
            else counts.merge(expected.getBlock(), 1, Integer::sum);
        }
        MutableComponent list = Component.empty();
        counts.forEach((block, count) -> separate(list).append(Component.translatable("message.aetherworks.forge_count", count, block.getName())));
        if (blocked) separate(list).append(Component.translatable("message.aetherworks.structure_blocked"));
        return Component.translatable("message.aetherworks.structure_missing", controller.getBlockState().getBlock().getName(), list);
    }

    private static MutableComponent separate(MutableComponent list) {
        return list.getSiblings().isEmpty() ? list : list.append(", ");
    }

    /** Shows the wanted block in each free space, and red dust around anything that is in the way. */
    private static void showGhosts(ServerPlayer player, Map<BlockPos, BlockState> missing) {
        int shown = 0;
        for (var entry : missing.entrySet()) {
            if (++shown > MAX_GHOSTS) return;
            Vec3 at = Vec3.atCenterOf(entry.getKey());
            if (player.level().getBlockState(entry.getKey()).canBeReplaced() && !entry.getValue().isAir())
                player.serverLevel().sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK_MARKER, entry.getValue()), false, at.x, at.y, at.z, 1, 0, 0, 0, 0);
            else player.serverLevel().sendParticles(player, DustParticleOptions.REDSTONE, false, at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0);
        }
    }

    private StructureHelp() {}
}
