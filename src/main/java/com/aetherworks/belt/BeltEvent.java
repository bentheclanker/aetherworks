package com.aetherworks.belt;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a client cannot work out by itself. PUT says where a pile is and what is in it, REMOVE that it is gone, and LIST
 * that all piles on a belt follow, so that any others there are wrong.
 */
public record BeltEvent(Kind kind, BlockPos pos, int id, int at, ItemStack stack, @Nullable Direction from) {
    public enum Kind { PUT, REMOVE, LIST }

    static final StreamCodec<RegistryFriendlyByteBuf, BeltEvent> CODEC = StreamCodec.of(BeltEvent::write, BeltEvent::read);

    static BeltEvent put(Pile pile, @Nullable Direction from) {
        // Packets are written on another thread, when the pile may have changed.
        return new BeltEvent(Kind.PUT, pile.belt.getBlockPos(), pile.id, pile.pos, pile.stack.copy(), from);
    }

    static BeltEvent remove(BlockPos pos, Pile pile) {
        return new BeltEvent(Kind.REMOVE, pos, pile.id, 0, ItemStack.EMPTY, null);
    }

    static BeltEvent list(BlockPos pos) {
        return new BeltEvent(Kind.LIST, pos, 0, 0, ItemStack.EMPTY, null);
    }

    private static void write(RegistryFriendlyByteBuf buf, BeltEvent event) {
        buf.writeByte(event.kind.ordinal() | (event.from == null ? 0 : event.from.ordinal() + 1 << 2));
        if (event.kind != Kind.REMOVE) buf.writeBlockPos(event.pos);
        if (event.kind != Kind.LIST) buf.writeVarInt(event.id);
        if (event.kind != Kind.PUT) return;
        buf.writeByte(event.at);
        ItemStack.STREAM_CODEC.encode(buf, event.stack);
    }

    private static BeltEvent read(RegistryFriendlyByteBuf buf) {
        int head = buf.readUnsignedByte(), side = head >> 2;
        Kind kind = Kind.values()[head & 3];
        BlockPos pos = kind == Kind.REMOVE ? BlockPos.ZERO : buf.readBlockPos();
        int id = kind == Kind.LIST ? 0 : buf.readVarInt();
        if (kind != Kind.PUT) return new BeltEvent(kind, pos, id, 0, ItemStack.EMPTY, null);
        int at = buf.readUnsignedByte();
        return new BeltEvent(kind, pos, id, at, ItemStack.STREAM_CODEC.decode(buf), side == 0 ? null : Direction.values()[side - 1]);
    }
}
