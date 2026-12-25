package com.aetherworks.gametest;

/** A way to get things that is not a recipe the game knows, such as pumping oil. Implementations are listed in {@link GuideTests}. */
interface ProgressRule {
    /** Adds whatever can be had with what was reached so far. Called again and again until nothing new turns up. */
    void apply(Progress progress);
}
