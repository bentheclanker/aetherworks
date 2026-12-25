package com.aetherworks.structure;

import com.aetherworks.machine.EssenceBonus;
import com.aetherworks.machine.EssenceBonus.Effect;
import com.aetherworks.node.Essence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.function.Predicate;

/**
 * The essence of a plant: takes shards from a slot and turns each into a number of uses, as single machines do. At the start
 * of a job ask {@link #next} whether its effect would help, then {@link #use}; at the end {@link #endJob}.
 */
public final class EssenceCharge {
    private final Plant plant;
    private final ItemStackHandler items;
    private final int slot;
    private final Runnable changed;
    /** The essence taken from the last shard, and how often it can still be used. */
    @Nullable private Essence essence;
    private int uses;
    @Nullable private Effect bonus;

    public EssenceCharge(Plant plant, ItemStackHandler items, int slot, Runnable changed) {
        this.plant = plant;
        this.items = items;
        this.slot = slot;
        this.changed = changed;
    }

    public boolean accepts(ItemStack stack) {
        return plant.effect(EssenceBonus.shard(stack)) != null;
    }

    /** What the essence in use does, or the next shard if there is none. Null without either. */
    @Nullable
    public Effect next() {
        return plant.effect(uses > 0 ? essence : EssenceBonus.shard(items.getStackInSlot(slot)));
    }

    /**
     * What {@link #use} would do now, or null if that does not help. If only the shard in the slot helps, what is left of the
     * one in use is given up for it, or it would be in the way for as long as it does not help.
     */
    @Nullable
    public Effect next(Predicate<Effect> helps) {
        Effect now = next();
        if (now != null && helps.test(now)) return now;
        Effect waiting = plant.effect(EssenceBonus.shard(items.getStackInSlot(slot)));
        if (uses <= 0 || waiting == null || !helps.test(waiting)) return null;
        uses = 0;
        changed.run();
        return waiting;
    }

    /** Spends one use and sets the bonus. Returns false if there is no essence. */
    public boolean use() {
        Effect next = next();
        if (next == null) return false;
        if (uses <= 0) {
            essence = EssenceBonus.shard(items.extractItem(slot, 1, false));
            uses = plant.uses();
        }
        uses--;
        bonus = next;
        changed.run();
        return true;
    }

    /** Whether the current job has this bonus. */
    public boolean has(Effect effect) {
        return bonus == effect;
    }

    public void endJob() {
        bonus = null;
    }

    /** Null if none is in use. */
    @Nullable
    public Essence essence() {
        return uses > 0 || bonus != null ? essence : null;
    }

    public int uses() {
        return uses;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (essence != null) tag.putString("Essence", essence.id);
        tag.putInt("Uses", uses);
        if (bonus != null) tag.putString("Bonus", bonus.name());
        return tag;
    }

    public void load(CompoundTag tag) {
        essence = Arrays.stream(Essence.values()).filter(e -> e.id.equals(tag.getString("Essence"))).findFirst().orElse(null);
        uses = essence == null ? 0 : tag.getInt("Uses");
        bonus = Arrays.stream(Effect.values()).filter(e -> e.name().equals(tag.getString("Bonus"))).findFirst().orElse(null);
    }
}
