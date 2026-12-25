package com.aetherworks.network;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * Where the parts of a conduit are, in pixels. Used both for what can be clicked and for what is drawn.
 * A conduit alone in its block is thick and runs through the middle. In a shared block each kind has its own place.
 */
public final class ConduitShape {
    private static double centre(PipeKind kind, boolean alone, Direction.Axis axis) {
        return alone ? 8 : axis.choose(kind.x, kind.y, kind.z);
    }

    public static AABB core(PipeKind kind, boolean alone) {
        double x = centre(kind, alone, Direction.Axis.X), y = centre(kind, alone, Direction.Axis.Y), z = centre(kind, alone, Direction.Axis.Z);
        double half = alone ? 3 : 1.5;
        return new AABB(x - half, y - half, z - half, x + half, y + half, z + half);
    }

    /** From the core to the edge of the block. */
    public static AABB arm(PipeKind kind, boolean alone, Direction side) {
        double half = alone ? 2 : 1.3, core = alone ? 3 : 1.5, middle = centre(kind, alone, side.getAxis());
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return slab(kind, alone, side, half, positive ? middle + core : 0, positive ? 16 : middle - core);
    }

    /** Joins the middle of the block to the place that this kind has in the shared block next to it. */
    public static AABB plate(PipeKind kind, Direction side) {
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double from = positive ? 15 : 0, to = from + 1;
        return slab(kind, true, side, 2, from, to).minmax(slab(kind, false, side, 1.3, from, to));
    }

    private static AABB slab(PipeKind kind, boolean alone, Direction side, double half, double from, double to) {
        double x = centre(kind, alone, Direction.Axis.X), y = centre(kind, alone, Direction.Axis.Y), z = centre(kind, alone, Direction.Axis.Z);
        return switch (side.getAxis()) {
            case X -> new AABB(from, y - half, z - half, to, y + half, z + half);
            case Y -> new AABB(x - half, from, z - half, x + half, to, z + half);
            case Z -> new AABB(x - half, y - half, from, x + half, y + half, to);
        };
    }

    private ConduitShape() {}
}
