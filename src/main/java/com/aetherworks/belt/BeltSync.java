package com.aetherworks.belt;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Collects events and sends them once a tick to the players who have the chunk. */
final class BeltSync implements BeltEngine.Listener {
    private static final int MOST_IN_ONE = 1000;

    private final ServerLevel level;
    private final Long2ObjectLinkedOpenHashMap<List<BeltEvent>> events = new Long2ObjectLinkedOpenHashMap<>();

    BeltSync(ServerLevel level) {
        this.level = level;
    }

    @Override
    public boolean listens() {
        return !level.players().isEmpty();
    }

    @Override
    public void on(BeltEvent event, BlockPos pos, @Nullable BlockPos also) {
        long chunk = ChunkPos.asLong(pos), other = also == null ? chunk : ChunkPos.asLong(also);
        events.computeIfAbsent(chunk, c -> new ArrayList<>()).add(event);
        // A player may have only one of the two chunks. Hearing it twice does no harm.
        if (other != chunk) events.computeIfAbsent(other, c -> new ArrayList<>()).add(event);
    }

    @Override
    public void flush() {
        if (events.isEmpty()) return;
        events.long2ObjectEntrySet().forEach(entry -> {
            List<BeltEvent> all = entry.getValue();
            for (int i = 0; i < all.size(); i += MOST_IN_ONE)
                PacketDistributor.sendToPlayersTrackingChunk(level, new ChunkPos(entry.getLongKey()), new BeltEventsPayload(List.copyOf(all.subList(i, Math.min(all.size(), i + MOST_IN_ONE)))));
        });
        events.clear();
    }
}
