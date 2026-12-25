package com.aetherworks.belt;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/** LEFT and RIGHT are corners, fed from that side only. */
public enum BeltShape implements StringRepresentable {
    STRAIGHT, LEFT, RIGHT, UP, DOWN;

    public boolean isSlope() {
        return this == UP || this == DOWN;
    }

    public boolean isCorner() {
        return this == LEFT || this == RIGHT;
    }

    /** What the wrench chooses between. */
    BeltShape nextSlope() {
        return this == UP ? DOWN : this == DOWN ? STRAIGHT : UP;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
