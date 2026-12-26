package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;
import java.util.UUID;

/**
 * What the player wants to do in the window of a terminal. The server does it as far as it is allowed, and shows the result.
 *
 * @param entry  the number of a kind that the server has sent, or 0. A client cannot name anything that is not in the list
 * @param amount only for some actions
 * @param job    only for actions on a job
 */
public record DeskAction(int menu, Op op, int entry, long amount, Optional<UUID> job) implements CustomPacketPayload {
    /** Sent by position. */
    public enum Op {
        NONE,
        /** Into the hand: a stack, half a stack or one. */
        TAKE_STACK, TAKE_HALF, TAKE_ONE,
        /** A stack into the inventory. */
        TAKE_TO_INVENTORY,
        /** What is in the hand: all of it, or one. */
        STORE_ALL, STORE_ONE,
        /** The held container is filled with a fluid of the list, or emptied into the archive. */
        FILL, EMPTY,
        /** Works out how to make amount of a kind, then begins with it or drops it. */
        PLAN, START, DISCARD,
        /** With amount 1 the jobs are sent until it is 0 again. */
        WATCH, CANCEL, ABANDON,
        /** Keeps amount of a kind in stock. */
        KEEP,
        /** Stops keeping what has the number amount in the list of stock. */
        STOP_KEEPING,
        /** Only at a Crafting Archive Desk. */
        CLEAR_GRID, SUBSTITUTES
    }

    public static final Type<DeskAction> TYPE = new Type<>(Aetherworks.id("desk_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DeskAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeskAction::menu,
            ByteBufCodecs.idMapper(ByIdMap.continuous(Op::ordinal, Op.values(), ByIdMap.OutOfBoundsStrategy.ZERO), Op::ordinal), DeskAction::op,
            ByteBufCodecs.VAR_INT, DeskAction::entry, ByteBufCodecs.VAR_LONG, DeskAction::amount,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), DeskAction::job, DeskAction::new);

    static void handle(DeskAction action, IPayloadContext context) {
        if (context.player().containerMenu instanceof TerminalMenu menu && menu.containerId == action.menu) menu.act(action);
    }

    @Override
    public Type<DeskAction> type() {
        return TYPE;
    }
}
