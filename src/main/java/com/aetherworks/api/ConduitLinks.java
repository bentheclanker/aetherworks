package com.aetherworks.api;

import com.aetherworks.Aetherworks;
import com.aetherworks.network.PipeNetworks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lets another mod, such as one with portals, join conduits that are far apart or in different dimensions.
 *
 * <p>A conduit touches a block of the other mod, for example a portal frame. The {@link Resolver} says which far block that
 * side leads to, and from then on the conduit treats this far block as its neighbour. Two conduits become one network, with
 * colours, priorities, power limits and redstone as usual. A chest, tank or machine becomes an endpoint, as if it were next
 * to the conduit. Node Taps with a Conduit Upgrade can use links too.
 *
 * <p>What the other mod has to do:
 * <ul>
 *   <li>{@link #register} a resolver once, during common setup.</li>
 *   <li>Call {@link #changed} whenever a link is made, broken, or becomes available or unavailable, for every block that
 *       touches either end, after its resolver has started to give the new answer. Chunks that load and unload need no call.</li>
 *   <li>A change of the far block is noticed if the block is a conduit or has capabilities. For any other block, such as a
 *       lever or lamp, relay it by calling {@code nearLevel.neighborChanged(nearPos, frameBlock, framePos)}, best one tick later.</li>
 *   <li>A far block that wants to receive redstone from a conduit asks the frame next to it. The frame can forward the question
 *       with {@code state.getSignal(level, pos, place.face().getOpposite())}, where place is what the asking block's side leads to.
 *       When the link breaks, update the neighbours of both frames, so that such a block notices that the signal ended.</li>
 * </ul>
 *
 * <p>Everything here belongs on the server thread, except {@link #register} and {@link #unregister}.
 */
public final class ConduitLinks {
    /** A block, and the side of it that is touched. */
    public record Place(ServerLevel level, BlockPos pos, Direction face) {
        public Place {
            pos = pos.immutable();
        }
    }

    /** Where a side leads. A far of null means that there is a link, but that its other end is not available now: nothing moves, and the conduit still shows its arm. */
    public record Link(@Nullable Place far) {
        public static final Link UNAVAILABLE = new Link(null);

        public static Link to(ServerLevel level, BlockPos pos, Direction face) {
            return new Link(new Place(level, pos, face));
        }
    }

    /** Asked often, so it should only look something up in a map. It must never load a chunk. */
    @FunctionalInterface
    public interface Resolver {
        /**
         * Where a side of the block at pos leads. That block may be a conduit, anything else or air, and its chunk may be unloaded.
         *
         * <p>Links must work both ways: if (level, pos, side) leads to a place, then that place's level, pos and face must lead
         * back to (level, pos, side). A link that does not is ignored.
         *
         * @return null if there is no link on that side, so that the block there is an ordinary neighbour
         */
        @Nullable
        Link resolve(ServerLevel level, BlockPos pos, Direction side);
    }

    /** Replaced as a whole, because mods are set up on several threads. */
    private static volatile Map<ResourceLocation, Resolver> resolvers = Map.of();
    private static volatile List<Resolver> asked = List.of();
    private static boolean warned;

    /** Adds a resolver, or replaces the one with that id. If several know a link on the same side, the one added first wins. */
    public static synchronized void register(ResourceLocation id, Resolver resolver) {
        Map<ResourceLocation, Resolver> next = new LinkedHashMap<>(resolvers);
        next.put(id, resolver);
        set(next);
    }

    /** Takes a resolver away again. Call {@link #changed} for its links afterwards. */
    public static synchronized void unregister(ResourceLocation id) {
        Map<ResourceLocation, Resolver> next = new LinkedHashMap<>(resolvers);
        next.remove(id);
        set(next);
    }

    private static void set(Map<ResourceLocation, Resolver> next) {
        resolvers = next;
        asked = List.copyOf(next.values());
    }

    /**
     * Tells whatever is at pos that a link on one of its sides was made or broken, or that its far end came or went.
     * Harmless if there is no conduit, or if the chunk is not loaded.
     */
    public static void changed(ServerLevel level, BlockPos pos) {
        PipeNetworks.linkChanged(level, pos);
    }

    /** The checked answer of the resolvers for that side, or null if there is no usable link. Never loads a chunk. */
    @Nullable
    public static Link find(ServerLevel level, BlockPos pos, Direction side) {
        // Nearly always the case without such a mod.
        if (asked.isEmpty()) return null;
        Link link = ask(level, pos, side);
        if (link == null || link.far == null) return link;
        Place far = link.far;
        // A dimension that was closed must not be kept in memory, or written to.
        if (far.level.getServer().getLevel(far.level.dimension()) != far.level) return Link.UNAVAILABLE;
        Link back = ask(far.level, far.pos, far.face);
        if (back != null && back.far == null) return back;
        if (back != null && back.far.level == level && back.far.face == side && back.far.pos.equals(pos)) return link;
        if (!warned) Aetherworks.LOGGER.warn("Ignoring a conduit link from {} {} {} to {}, because it does not lead back. Others like it are not reported.", level.dimension().location(), pos.toShortString(), side, far);
        warned = true;
        return null;
    }

    @Nullable
    private static Link ask(ServerLevel level, BlockPos pos, Direction side) {
        for (Resolver resolver : asked) {
            Link link = resolver.resolve(level, pos, side);
            if (link != null) return link;
        }
        return null;
    }

    private ConduitLinks() {}
}
