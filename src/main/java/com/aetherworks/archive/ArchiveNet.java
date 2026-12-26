package com.aetherworks.archive;

import com.aetherworks.Aetherworks;
import com.aetherworks.api.ConduitLinks;
import com.aetherworks.api.ConduitLinks.Link;
import com.aetherworks.api.ConduitLinks.Place;
import com.aetherworks.archive.block.AnnexBlockEntity;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.network.NetworkNode;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.network.PipeNetworks;
import com.aetherworks.network.PipeNetworks.Endpoint;
import com.aetherworks.network.PipeNetworks.Network;
import com.aetherworks.network.PipeNetworks.Spot;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Finds the devices of an archive over conduits. Server thread only. */
@EventBusSubscriber(modid = Aetherworks.MODID)
public final class ArchiveNet {
    /** Most devices of one archive. */
    public static final int MAX_DEVICES = 4096;

    private static final Set<HeartBlockEntity> HEARTS = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Where devices came or went in this tick. */
    private static final Set<Spot> CHANGES = new HashSet<>();
    /** The Heart that each device was last found by. */
    private static final Map<ArchiveDevice, HeartBlockEntity> OWNERS = new IdentityHashMap<>();
    /** Blocks that an Annex shows, each as one block for all that share an inventory. */
    private static final Map<Spot, AnnexBlockEntity> ANNEXED = new HashMap<>();

    /**
     * What a Heart reaches.
     *
     * @param devices  every device, with the Heart itself
     * @param networks conduit networks on the way, each with one of its members to ask for it again
     * @param places   where the devices are
     * @param other    a second Heart, or null
     * @param tooMany  the search was given up
     */
    public record Found(Set<ArchiveDevice> devices, Map<Network, NetworkNode> networks, Set<Spot> places, @Nullable HeartBlockEntity other, boolean tooMany) {}

    /** Call when a device was placed, removed, loaded or unloaded at pos. The Heart that it belongs to looks again. */
    public static void changed(ServerLevel level, BlockPos pos) {
        CHANGES.add(new Spot(level, pos.immutable()));
    }

    public static void add(HeartBlockEntity heart) {
        HEARTS.add(heart);
    }

    /** For a Heart that is gone or unloaded. Its devices no longer have an archive. */
    public static void remove(HeartBlockEntity heart) {
        HEARTS.remove(heart);
    }

    /** The loaded Hearts. */
    public static List<HeartBlockEntity> hearts() {
        return List.copyOf(HEARTS);
    }

    // ---- Searching ----

    /** The conduit, or tap with a Conduit Upgrade, that carries aether there. */
    @Nullable
    private static NetworkNode node(@Nullable BlockEntity be) {
        if (be instanceof PipeBlockEntity bundle) return bundle.conduit(PipeKind.POWER);
        return be instanceof NetworkNode node && node.carries() == PipeKind.POWER ? node : null;
    }

    /** What a side of a device meets, through a link of another mod if there is one. Null if it is not loaded. */
    @Nullable
    private static Place neighbour(ServerLevel level, BlockPos pos, Direction side) {
        Link link = ConduitLinks.find(level, pos, side);
        Place next = link == null ? new Place(level, pos.relative(side), side.getOpposite()) : link.far();
        return next == null || !PipeNetworks.isReady(next) ? null : next;
    }

    /** Devices that touch belong together, and so do those at sides of the same colour on one network. */
    public static Found search(HeartBlockEntity heart) {
        record Colour(Network network, int colour) {}
        // In the order in which they are found, so that shelves always fill in the same order.
        Set<ArchiveDevice> devices = new ReferenceLinkedOpenHashSet<>();
        Map<Network, NetworkNode> networks = new IdentityHashMap<>();
        Set<Spot> places = new HashSet<>();
        Set<Colour> searched = new HashSet<>();
        HeartBlockEntity other = null;
        var queue = new ArrayDeque<ArchiveDevice>();
        queue.add(heart);
        devices.add(heart);
        while (!queue.isEmpty()) {
            ArchiveDevice device = queue.poll();
            if (devices.size() > MAX_DEVICES) return new Found(devices, networks, places, other, true);
            if (other == null && device instanceof HeartBlockEntity second && second != heart) other = second;
            ServerLevel level = (ServerLevel) device.getLevel();
            places.add(new Spot(level, device.getBlockPos()));
            for (Direction side : Direction.values()) {
                Place next = neighbour(level, device.getBlockPos(), side);
                if (next == null) continue;
                BlockEntity be = next.level().getBlockEntity(next.pos());
                if (be instanceof ArchiveDevice near) {
                    if (!near.isRemoved() && devices.add(near)) queue.add(near);
                    continue;
                }
                NetworkNode node = node(be);
                if (node == null || !node.joins(next.face()) && !node.delivers(next.face())) continue;
                Network network = PipeNetworks.get(node);
                networks.putIfAbsent(network, node);
                int colour = node.channel(next.face());
                if (!searched.add(new Colour(network, colour))) continue;
                for (Endpoint end : network.endpoints)
                    if (end.colour() == colour && PipeNetworks.isReady(end.target()) && end.target().level().getBlockEntity(end.target().pos()) instanceof ArchiveDevice far
                            && !far.isRemoved() && devices.add(far)) queue.add(far);
            }
        }
        return new Found(devices, networks, places, other, false);
    }

    /** Tells a device which archive it belongs to. */
    public static void connect(ArchiveDevice device, HeartBlockEntity heart) {
        OWNERS.put(device, heart);
        device.connect(heart);
    }

    /** Whether that Heart was the last to find the device. */
    public static boolean belongs(ArchiveDevice device, HeartBlockEntity heart) {
        return OWNERS.get(device) == heart;
    }

    /** Takes a device out of an archive, if no other Heart has found it since. */
    public static void disconnect(ArchiveDevice device, HeartBlockEntity heart) {
        if (OWNERS.remove(device, heart)) device.connect(null);
    }

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (CHANGES.isEmpty()) return;
        List<Spot> changes = List.copyOf(CHANGES);
        CHANGES.clear();
        if (HEARTS.isEmpty()) return;
        // Whatever is next to them now. A network that was built anew is noticed by the Heart itself.
        Set<Spot> near = new HashSet<>();
        Set<Network> networks = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Spot spot : changes) {
            near.add(spot);
            if (!(spot.level() instanceof ServerLevel level)) continue;
            for (Direction side : Direction.values()) {
                Place next = neighbour(level, spot.pos(), side);
                if (next == null) continue;
                near.add(new Spot(next.level(), next.pos()));
                NetworkNode node = node(next.level().getBlockEntity(next.pos()));
                if (node != null) networks.add(PipeNetworks.get(node));
            }
        }
        for (HeartBlockEntity heart : HEARTS) if (heart.reaches(near, networks)) heart.look();
    }

    // ---- Blocks behind Annexes ----

    /** Lets an Annex show the inventory of a block. False if another one does. */
    public static boolean annex(Spot block, AnnexBlockEntity annex) {
        AnnexBlockEntity before = ANNEXED.get(block);
        if (before == annex) return true;
        if (before != null && !before.isRemoved()) return false;
        release(annex);
        ANNEXED.put(block, annex);
        return true;
    }

    public static void release(AnnexBlockEntity annex) {
        ANNEXED.values().removeIf(a -> a == annex);
    }

    /** Whether some archive already counts what is in that block. */
    public static boolean isAnnexed(@Nullable Spot block) {
        AnnexBlockEntity annex = block == null ? null : ANNEXED.get(block);
        return annex != null && !annex.isRemoved();
    }

    /** Everything here holds block entities, which would otherwise keep a closed world in memory. */
    @SubscribeEvent
    static void onUnload(LevelEvent.Unload event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) return;
        HEARTS.removeIf(heart -> heart.getLevel() == level);
        CHANGES.removeIf(spot -> spot.level() == level);
        OWNERS.entrySet().removeIf(e -> e.getKey().getLevel() == level || e.getValue().getLevel() == level);
        ANNEXED.keySet().removeIf(spot -> spot.level() == level);
    }

    private ArchiveNet() {}
}
