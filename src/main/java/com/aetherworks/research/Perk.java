package com.aetherworks.research;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Lasting bonuses. A player has one while the entry that gives it is finished in their own book. */
public enum Perk {
    /** Share by which blocks break faster. */
    DEFT_HANDS(0.05, 100),
    /** Blocks added to the reach. */
    LONG_ARM(0.5, 1),
    /** Blocks added to a safe fall. */
    SURE_FOOT(1, 1),
    /** Share of its capacity that a node loses when it is moved in a jar. */
    GENTLE_HANDS(0.03, 100),
    /** Range of the lens in blocks. */
    FAR_SIGHT(96, 1),
    /** Ticks that studying takes. */
    QUICK_STUDY(10, 1 / 20.0),
    /** Share by which harmful node effects are weaker. */
    THICK_SKIN(0.25, 100),
    /** Share by which corruption hurts less. */
    CLEAN_LUNGS(0.1, 100),
    /** Share by which creatures notice the player from less far. */
    SOFT_STEP(0.1, 100);

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    public final double value;
    private final double shown;

    /** @param shown what to multiply the value by to get the number in the text */
    Perk(double value, double shown) {
        this.value = value;
        this.shown = shown;
    }

    /** What it does, from the key perk.aetherworks.(id), which has one %s for the number. */
    public MutableComponent text() {
        double number = Math.round(value * shown * 10) / 10.0;
        return Component.translatable("perk.aetherworks." + id, number == Math.rint(number) ? Integer.toString((int) number) : Double.toString(number));
    }
}
