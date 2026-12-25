package com.aetherworks.oil;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ChunkPos;

import java.util.stream.Stream;

/**
 * One oil field as it was when nobody had touched it.
 *
 * @param x       chunk in the middle
 * @param radius  1 or 2 chunks. 0 is only made by command
 * @param reserve oil in mB, before the world's settings
 * @param flow    liquid that a fresh well gives, in mB for each tick, before the world's settings
 * @param depth   metres to drill
 */
public record OilField(int x, int z, int radius, Kind kind, long reserve, float flow, int depth) {
    public enum Kind implements StringRepresentable {
        PLAIN(0.1f, 0), GASSY(0.4f, 0), BRINY(0.1f, 0.3f);

        /** Gas that comes on top of the oil, as a share of it. */
        public final float gas;
        /** Share of the liquid that is brine from the start. */
        public final float brine;

        Kind(float gas, float brine) {
            this.gas = gas;
            this.brine = brine;
        }

        public Component text() {
            return Component.translatable("oil_field.aetherworks." + getSerializedName());
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    public static final Codec<OilField> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("x").forGetter(OilField::x),
            Codec.INT.fieldOf("z").forGetter(OilField::z),
            Codec.intRange(0, 2).fieldOf("radius").forGetter(OilField::radius),
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(OilField::kind),
            Codec.LONG.fieldOf("reserve").forGetter(OilField::reserve),
            Codec.FLOAT.fieldOf("flow").forGetter(OilField::flow),
            Codec.INT.fieldOf("depth").forGetter(OilField::depth)
    ).apply(i, OilField::new));

    public boolean contains(int chunkX, int chunkZ) {
        int dx = chunkX - x, dz = chunkZ - z;
        // The radius and half a chunk, squared, in whole numbers.
        return dx * dx + dz * dz <= radius * radius + radius;
    }

    /** Names the field: no two have the same middle. */
    public long key() {
        return ChunkPos.asLong(x, z);
    }

    /** Every chunk that belongs to it. */
    public Stream<ChunkPos> chunks() {
        return ChunkPos.rangeClosed(new ChunkPos(x, z), radius).filter(c -> contains(c.x, c.z));
    }
}
