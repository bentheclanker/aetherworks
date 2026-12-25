package com.aetherworks.belt;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicInteger;

/** Up to 16 items that travel together. */
public final class Pile {
    public static final int MAX = 16;
    private static final AtomicInteger IDS = new AtomicInteger();

    /** Tells piles apart between server and client. New after each start of the game. */
    public final int id;
    public ItemStack stack;
    /** The belt that holds it. */
    BeltBlockEntity belt;
    int pos;

    /** When it last moved and how far, to draw it between two ticks. */
    long movedAt = -1;
    int step;
    /** The belt it was on before, if its last step crossed the border. */
    @Nullable BeltBlockEntity before;
    /** The side it is still sliding in from. */
    @Nullable Direction from;
    long since;
    /** Only while a client compares a belt with the server's list. */
    boolean unconfirmed;

    Pile(int id, ItemStack stack, int pos) {
        this.id = id;
        this.stack = stack;
        this.pos = pos;
    }

    Pile(ItemStack stack) {
        this(IDS.incrementAndGet(), stack, 0);
    }

    public int pos() {
        return pos;
    }

    @Nullable
    public BeltBlockEntity before() {
        return before;
    }

    @Nullable
    public Direction from() {
        return from;
    }

    /** Position between two ticks. Below 0 it is still on the belt {@link #before}. */
    public float drawnAt(long time, float partialTick) {
        return movedAt == time ? pos - step * (1 - partialTick) : pos;
    }

    /** How far it still is from its line, in blocks. */
    public float aside(long time, float partialTick, int speed) {
        return from == null ? 0 : Math.max(0, 0.5f - (time - since + partialTick) * speed / BeltPath.LENGTH);
    }

    static int limit(ItemStack stack) {
        return Math.min(MAX, stack.getMaxStackSize());
    }
}
