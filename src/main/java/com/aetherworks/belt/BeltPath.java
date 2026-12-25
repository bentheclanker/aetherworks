package com.aetherworks.belt;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Where things on a belt are. Positions run from 0 at the start of a belt to 256 at its end. */
public final class BeltPath {
    public static final int LENGTH = 256, MIDDLE = LENGTH / 2;
    /** Height of the surface of a level belt. */
    public static final double SURFACE = 5 / 16.0;

    /** The point on the surface, measured from the lower north-west corner of the block. */
    public static Vec3 point(BeltShape shape, Direction facing, double pos) {
        double t = pos / LENGTH, fx = facing.getStepX(), fz = facing.getStepZ();
        if (!shape.isCorner()) {
            double y = SURFACE + (shape == BeltShape.UP ? t : shape == BeltShape.DOWN ? 1 - t : 0);
            return new Vec3(0.5 + fx * (t - 0.5), y, 0.5 + fz * (t - 0.5));
        }
        // A quarter circle around the corner between the side it comes from and the front.
        Direction side = shape == BeltShape.LEFT ? facing.getCounterClockWise() : facing.getClockWise();
        double ahead = 0.5 * (1 - Math.cos(t * Mth.HALF_PI)), aside = 0.5 * (1 - Math.sin(t * Mth.HALF_PI));
        return new Vec3(0.5 + fx * ahead + side.getStepX() * aside, SURFACE, 0.5 + fz * ahead + side.getStepZ() * aside);
    }

    /** Direction of travel in degrees, as in {@link Direction#toYRot}. */
    public static float yaw(BeltShape shape, Direction facing, double pos) {
        float yaw = facing.toYRot();
        return shape.isCorner() ? yaw + (shape == BeltShape.LEFT ? 90 : -90) * (float) (1 - pos / LENGTH) : yaw;
    }

    /** The way in which things move when they come onto the belt. */
    public static Direction entry(BeltShape shape, Direction facing) {
        return switch (shape) {
            case LEFT -> facing.getClockWise();
            case RIGHT -> facing.getCounterClockWise();
            default -> facing;
        };
    }

    private BeltPath() {}
}
