package com.aetherworks.belt;

import java.util.function.BooleanSupplier;

/** Work that sleeps until something wakes it. */
final class Task {
    /** Returns whether it has to run again on the next tick. */
    final BooleanSupplier work;
    boolean queued, ended;
    /** Tick on which its timer runs out, if that is still to come. */
    long due;
    /** Ticks until the next attempt, which grow while nothing happens. */
    int delay;

    Task(BooleanSupplier work) {
        this.work = work;
    }
}
