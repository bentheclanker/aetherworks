package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Locale;
import java.util.function.IntFunction;

/** How a player likes the list of an archive. Saved with the player, and sent back when it is changed. */
public record DeskSettings(Sort sort, boolean descending, Show show) implements CustomPacketPayload {
    /** Sent by position. Add new ones at the end. */
    public enum Sort implements StringRepresentable {
        NAME, AMOUNT, MOD;
        static final IntFunction<Sort> BY_ID = ByIdMap.continuous(Sort::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public Sort next() { return BY_ID.apply((ordinal() + 1) % values().length); }
    }

    /** Sent by position. Add new ones at the end. */
    public enum Show implements StringRepresentable {
        ALL, ITEMS, FLUIDS, CRAFTABLE;
        static final IntFunction<Show> BY_ID = ByIdMap.continuous(Show::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
        public Show next() { return BY_ID.apply((ordinal() + 1) % values().length); }
    }

    public static final DeskSettings DEFAULT = new DeskSettings(Sort.NAME, false, Show.ALL);
    public static final Codec<DeskSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            StringRepresentable.fromEnum(Sort::values).optionalFieldOf("sort", Sort.NAME).forGetter(DeskSettings::sort),
            Codec.BOOL.optionalFieldOf("descending", false).forGetter(DeskSettings::descending),
            StringRepresentable.fromEnum(Show::values).optionalFieldOf("show", Show.ALL).forGetter(DeskSettings::show)).apply(i, DeskSettings::new));
    public static final StreamCodec<ByteBuf, DeskSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(Sort.BY_ID, Sort::ordinal), DeskSettings::sort, ByteBufCodecs.BOOL, DeskSettings::descending,
            ByteBufCodecs.idMapper(Show.BY_ID, Show::ordinal), DeskSettings::show, DeskSettings::new);
    public static final Type<DeskSettings> TYPE = new Type<>(Aetherworks.id("desk_settings"));

    static void handle(DeskSettings settings, IPayloadContext context) {
        context.player().setData(DeskContent.SETTINGS.get(), settings);
    }

    @Override
    public Type<DeskSettings> type() {
        return TYPE;
    }
}
