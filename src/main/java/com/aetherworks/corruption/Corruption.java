package com.aetherworks.corruption;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** STUB: the corruption feature fills this in. Corruption is a value from 0 to MAX held by each chunk. */
public final class Corruption {
    public static final float MAX = 1000f;
    /** At or above these, the matching effect begins. */
    public static final float HAZE = 150f, CROPS = 300f, MUTATION = 450f, DAMAGE = 750f;
    public static final float PER_SLUDGE_BUCKET = 40f;

    /** Adds corruption to the chunk at pos, scaled by Knob.CORRUPTION_GAIN. Does nothing when corruption is switched off. */
    public static void add(ServerLevel level, BlockPos pos, float amount) {}
    public static float get(ServerLevel level, BlockPos pos) { return 0; }
    /** Removes amount from every chunk within chunkRadius of pos. Not scaled. */
    public static void cleanse(ServerLevel level, BlockPos pos, int chunkRadius, float amount) {}
    private Corruption() {}
}
