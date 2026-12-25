package com.aetherworks.oil;

import com.aetherworks.Aetherworks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.function.Consumer;

/**
 * What a Ley Sounder found. The client never works fields out by itself, so it knows no more than this.
 *
 * @param centre    chunk in the middle of the map
 * @param fields    fields on the map
 * @param distance  blocks to the nearest field if there is none on the map, or -1 if that is too far as well
 * @param direction where that is, an index into AetherLensItem.DIRECTIONS
 */
public record SurveyPayload(ChunkPos centre, List<Found> fields, int distance, int direction) implements CustomPacketPayload {
    /** One field. Oil is in whole buckets. */
    public record Found(int x, int z, int radius, OilField.Kind kind, int reserve, int left, float flow, int depth, int wells) {
        private static final StreamCodec<FriendlyByteBuf, Found> CODEC = StreamCodec.of((buf, f) -> {
            buf.writeVarInt(f.x).writeVarInt(f.z).writeVarInt(f.radius);
            buf.writeEnum(f.kind);
            buf.writeVarInt(f.reserve).writeVarInt(f.left).writeFloat(f.flow);
            buf.writeVarInt(f.depth).writeVarInt(f.wells);
        }, buf -> new Found(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readEnum(OilField.Kind.class), buf.readVarInt(), buf.readVarInt(),
                buf.readFloat(), buf.readVarInt(), buf.readVarInt()));

        public boolean contains(int chunkX, int chunkZ) {
            return new OilField(x, z, radius, kind, 0, 0, 0).contains(chunkX, chunkZ);
        }

        /** Share of the oil that is still there. */
        public float pressure() {
            return reserve <= 0 ? 0 : Math.min(1, (float) left / reserve);
        }
    }

    public static final Type<SurveyPayload> TYPE = new Type<>(Aetherworks.id("oil_survey"));
    public static final StreamCodec<FriendlyByteBuf, SurveyPayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeChunkPos(p.centre);
        buf.writeCollection(p.fields, Found.CODEC);
        buf.writeVarInt(p.distance).writeVarInt(p.direction);
    }, buf -> new SurveyPayload(buf.readChunkPos(), buf.readList(Found.CODEC), buf.readVarInt(), buf.readVarInt()));

    /** Opens the map. Set by the client, so that this class needs none of its classes. */
    public static Consumer<SurveyPayload> show = payload -> {};

    static void handle(SurveyPayload payload, IPayloadContext context) {
        show.accept(payload);
    }

    @Override
    public Type<SurveyPayload> type() {
        return TYPE;
    }
}
