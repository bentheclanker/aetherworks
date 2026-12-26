package com.aetherworks.finale;

import com.aetherworks.Aetherworks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.function.Consumer;

/** The question whether somebody wants to go to the Crucible, and the answer. */
public final class CruciblePayloads {
    /** Set by the client, so that this class needs none of its classes. */
    public static Consumer<Ask> show = ask -> {};

    /** Ticks are those that are left to decide. */
    public record Ask(int fight, int ticks) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Aetherworks.id("crucible_ask"));
        public static final StreamCodec<FriendlyByteBuf, Ask> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.fight).writeVarInt(p.ticks), buf -> new Ask(buf.readVarInt(), buf.readVarInt()));

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    public record Answer(int fight, boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(Aetherworks.id("crucible_answer"));
        public static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of((buf, p) -> buf.writeVarInt(p.fight).writeBoolean(p.yes), buf -> new Answer(buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<Answer> type() {
            return TYPE;
        }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(Ask.TYPE, Ask.CODEC, (payload, context) -> show.accept(payload))
                .playToServer(Answer.TYPE, Answer.CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) Crucible.answer(player, payload.fight, payload.yes);
                });
    }

    private CruciblePayloads() {}
}
