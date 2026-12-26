package com.aetherworks.tarnish;

import com.aetherworks.Aetherworks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/** Lets loaded lanterns be found without looking at blocks. It never ticks and saves nothing. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public class QuietLanternBlockEntity extends BlockEntity {
    public static final int RANGE = 16;
    /** Touched only by the server thread. */
    private static final Map<ServerLevel, Set<BlockPos>> LANTERNS = new IdentityHashMap<>();

    public QuietLanternBlockEntity(BlockPos pos, BlockState state) {
        super(TarnishContent.QUIET_LANTERN_BE.get(), pos, state);
    }

    /** Whether a loaded lantern within {@link #RANGE} blocks keeps this place quiet. */
    public static boolean isNear(ServerLevel level, BlockPos pos) {
        Set<BlockPos> lanterns = LANTERNS.get(level);
        if (lanterns == null) return false;
        for (BlockPos lantern : lanterns) if (lantern.distSqr(pos) <= RANGE * RANGE) return true;
        return false;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel server) LANTERNS.computeIfAbsent(server, l -> new HashSet<>()).add(worldPosition);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        Set<BlockPos> lanterns = level instanceof ServerLevel server ? LANTERNS.get(server) : null;
        if (lanterns != null) lanterns.remove(worldPosition);
    }

    @SubscribeEvent
    static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LANTERNS.remove(level);
    }
}
