package com.aetherworks.chamber;

import com.aetherworks.config.Knob;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeType;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * An operation with everything there is to choose. All of it can be worked out on both sides, so the screen shows just what
 * the chamber will do.
 *
 * @param type    what a node is reshaped into; other operations ignore it
 * @param essence what a node is shifted towards; other operations ignore it
 */
public record Order(Operation operation, NodeType type, Essence essence) {
    /** A merged node has the larger capacity and this much of the smaller. */
    public static final int MERGE_PERCENT = 60;
    /** A merged node holds this much of the aether of both. */
    public static final int AETHER_PERCENT = 90;
    /** Merging takes one aetherium plate for each of this much capacity of the second node. */
    public static final int CAPACITY_PER_PLATE = 400;
    public static final int GROWTH = 200, SHIFT = 10;
    /** Large results are riskier: this many points for each full step above the first. */
    public static final int RISK_STEP = 1_600, RISK_PER_STEP = 3;
    public static final int RISK_TROUBLED = 5, RISK_ESSENCE = 5, MAX_RISK = 60;

    public static final Order DEFAULT = new Order(Operation.MERGE, NodeType.STABLE, Essence.EMBER);

    /** Why this cannot be done with these nodes, or null if it can. Null stands for a missing node. */
    @Nullable
    public Status problem(@Nullable NodeContents a, @Nullable NodeContents b) {
        if (a == null) return Status.NO_NODE;
        return switch (operation) {
            case MERGE -> b == null ? Status.NO_SECOND : b.type() == NodeType.RAVENOUS ? Status.RAVENOUS
                    : Math.max(a.capacity(), b.capacity()) >= NodeContents.ABSOLUTE_MAX ? Status.LARGEST : null;
            case GROW -> a.capacity() >= NodeContents.ABSOLUTE_MAX ? Status.LARGEST : null;
            case RESHAPE -> a.type() == type ? Status.SAME_TYPE : null;
            case SHIFT -> others(a) <= 0 ? Status.ONE_ESSENCE : null;
            case MEND -> a.degraded() ? null : Status.NOT_DEGRADED;
        };
    }

    private long others(NodeContents node) {
        return node.essences().stream().mapToLong(Integer::longValue).sum() - node.essence(essence);
    }

    /** What the node becomes if all goes well. Only for nodes without a {@link #problem}. */
    public NodeContents result(NodeContents a, @Nullable NodeContents b) {
        return switch (operation) {
            case MERGE -> merged(a, b);
            case GROW -> new NodeContents(a.type(), a.essences(), Math.max(a.capacity(), Math.min(NodeContents.ABSOLUTE_MAX, a.capacity() + GROWTH)), a.aether(), a.degraded());
            case RESHAPE -> a.withType(type);
            case SHIFT -> new NodeContents(a.type(), shifted(a), a.capacity(), a.aether(), a.degraded());
            case MEND -> new NodeContents(a.type(), a.essences(), a.capacity(), a.aether(), false);
        };
    }

    private static NodeContents merged(NodeContents a, NodeContents b) {
        long larger = Math.max(a.capacity(), b.capacity()), smaller = Math.min(a.capacity(), b.capacity()), both = larger + smaller;
        int capacity = (int) Math.max(larger, Math.min(NodeContents.ABSOLUTE_MAX, larger + smaller * MERGE_PERCENT / 100));
        List<Integer> essences = new ArrayList<>();
        for (Essence e : Essence.values()) essences.add((int) Math.round(((double) a.essence(e) * a.capacity() + (double) b.essence(e) * b.capacity()) / both));
        long aether = ((long) a.aether() + b.aether()) * AETHER_PERCENT / 100;
        return new NodeContents(a.type(), essences, capacity, (int) Math.min(capacity, aether), a.degraded() || b.degraded());
    }

    /** Takes from all other essences in proportion. What does not come out even goes to the largest fractions, so the sum stays exact. */
    private List<Integer> shifted(NodeContents node) {
        int kinds = Essence.values().length;
        long others = others(node);
        // The sum of a node made by command could be too much for one essence.
        long moved = Math.min(Math.min(SHIFT, others), Integer.MAX_VALUE - (long) node.essence(essence));
        long[] amounts = node.essences().stream().mapToLong(Integer::longValue).toArray(), rest = new long[kinds];
        long left = moved;
        for (int i = 0; i < kinds; i++) {
            if (i == essence.ordinal()) continue;
            long share = moved * node.essences().get(i);
            rest[i] = share % others;
            amounts[i] -= share / others;
            left -= share / others;
        }
        for (; left > 0; left--) {
            int most = 0;
            for (int i = 1; i < kinds; i++) if (rest[i] > rest[most]) most = i;
            amounts[most]--;
            rest[most] = 0;
        }
        amounts[essence.ordinal()] += moved;
        return Arrays.stream(amounts).mapToObj(n -> (int) n).toList();
    }

    /** Chance from 0 to 100 that it goes wrong, with the world's settings but without an essence. */
    public double risk(NodeContents a, @Nullable NodeContents b) {
        int steps = Math.max(0, result(a, b).capacity() - RISK_STEP) / RISK_STEP;
        double risk = (operation.risk + RISK_PER_STEP * steps + (a.type().troubled ? RISK_TROUBLED : 0)) * Knob.CHAMBER_RISK.get();
        return Mth.clamp(risk, 0, MAX_RISK);
    }

    // ---- Reagents ----

    /** One stack for each kind of item that it uses up. Without a second node, merging asks for a single plate. */
    public List<ItemStack> reagents(@Nullable NodeContents b) {
        return switch (operation) {
            case MERGE -> List.of(new ItemStack(plate(), b == null ? 1 : Math.ceilDiv(b.capacity(), CAPACITY_PER_PLATE)));
            case GROW -> List.of(new ItemStack(crystal(AetherMaterial.VEXALITE)), new ItemStack(mote(Essence.TERRA)));
            case RESHAPE -> switch (type) {
                case STABLE -> List.of(new ItemStack(mote(Essence.TERRA)));
                case BRIGHT -> List.of(new ItemStack(mote(Essence.LUMEN), 2));
                case VOLATILE -> List.of(new ItemStack(mote(Essence.EMBER)));
                case FADING -> List.of(new ItemStack(mote(Essence.TIDE)));
                case TAINTED -> List.of(new ItemStack(mote(Essence.UMBRA)));
                case RAVENOUS -> List.of(new ItemStack(mote(Essence.UMBRA)), new ItemStack(crystal(AetherMaterial.HOLLOWITE)));
            };
            case SHIFT -> List.of(new ItemStack(mote(essence)));
            case MEND -> List.of(new ItemStack(plate()));
        };
    }

    public static Item mote(Essence essence) {
        return MaterialItems.item(switch (essence) {
            case EMBER -> AetherMaterial.EMBER;
            case TIDE -> AetherMaterial.TIDE;
            case TERRA -> AetherMaterial.TERRA;
            case GALE -> AetherMaterial.GALE;
            case LUMEN -> AetherMaterial.LUMEN;
            case UMBRA -> AetherMaterial.UMBRA;
        }, Form.MOTE);
    }

    private static Item plate() {
        return MaterialItems.item(AetherMaterial.AETHERIUM, Form.PLATE);
    }

    private static Item crystal(AetherMaterial material) {
        return MaterialItems.item(material, Form.CRYSTAL);
    }

    /** Whether any operation uses this item. */
    public static boolean isReagent(ItemStack stack) {
        return stack.is(plate()) || stack.is(crystal(AetherMaterial.VEXALITE)) || stack.is(crystal(AetherMaterial.HOLLOWITE))
                || Stream.of(Essence.values()).anyMatch(e -> stack.is(mote(e)));
    }

    /** Every order that differs from the others in what it takes or does. */
    public static List<Order> all() {
        List<Order> all = new ArrayList<>();
        for (Operation operation : Operation.values()) switch (operation) {
            case RESHAPE -> Stream.of(NodeType.values()).forEach(t -> all.add(new Order(operation, t, DEFAULT.essence)));
            case SHIFT -> Stream.of(Essence.values()).forEach(e -> all.add(new Order(operation, DEFAULT.type, e)));
            default -> all.add(new Order(operation, DEFAULT.type, DEFAULT.essence));
        }
        return all;
    }

    // ---- Saving ----

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Operation", operation.id);
        tag.putString("Type", type.id);
        tag.putString("Essence", essence.id);
        return tag;
    }

    /** Null if the operation is not known. */
    @Nullable
    static Order load(CompoundTag tag) {
        for (Operation operation : Operation.values()) if (operation.id.equals(tag.getString("Operation")))
            return new Order(operation, Stream.of(NodeType.values()).filter(t -> t.id.equals(tag.getString("Type"))).findFirst().orElse(DEFAULT.type),
                    Stream.of(Essence.values()).filter(e -> e.id.equals(tag.getString("Essence"))).findFirst().orElse(DEFAULT.essence));
        return null;
    }
}
