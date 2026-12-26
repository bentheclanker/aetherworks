package com.aetherworks.research;

import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/** What a player wants to study. From a client, so nothing in it can be trusted. */
public sealed interface Target {
    record Node(BlockPos pos) implements Target {}
    /** @param id of the entity in its level, as in {@link net.minecraft.world.entity.Entity#getId} */
    record Creature(int id) implements Target {}
    record Block(BlockPos pos) implements Target {}
    /** The item in the hand that does not hold the lens. */
    record Hand() implements Target {}

    StreamCodec<FriendlyByteBuf, Target> STREAM_CODEC = StreamCodec.of(Target::write, Target::read);

    private static void write(FriendlyByteBuf buffer, Target target) {
        switch (target) {
            case Node node -> buffer.writeByte(0).writeLong(node.pos.asLong());
            case Creature creature -> {
                buffer.writeByte(1);
                buffer.writeVarInt(creature.id);
            }
            case Block block -> buffer.writeByte(2).writeLong(block.pos.asLong());
            case Hand hand -> buffer.writeByte(3);
        }
    }

    private static Target read(FriendlyByteBuf buffer) {
        int kind = buffer.readByte();
        return switch (kind) {
            case 0 -> new Node(BlockPos.of(buffer.readLong()));
            case 1 -> new Creature(buffer.readVarInt());
            case 2 -> new Block(BlockPos.of(buffer.readLong()));
            case 3 -> new Hand();
            default -> throw new DecoderException("unknown target " + kind);
        };
    }
}
