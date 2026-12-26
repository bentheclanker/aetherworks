package com.aetherworks.machine;

import com.aetherworks.config.Knob;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

import static com.aetherworks.node.Essence.*;

/** What an essence does for a machine or a plant. Each can use two essences, and only those. */
public record EssenceBonus(Essence essence, Effect effect) {
    public enum Effect {
        FAST("Works 50% faster"),
        THRIFTY("Uses 30% less aether"),
        CLEAN("Causes 75% less corruption"),
        RICH_ORE("Has a 25% chance to give one more, except from ingots and stone"),
        RICH_SPIN("Has a 25% chance to give one more of its first product"),
        RICH_CRYSTAL("Has a 25% chance to give one more dust"),
        MORE_SLURRY("Makes 15% more slurry"),
        LESS_SLUDGE("Leaves half as much sludge"),
        SPARING("Has a 25% chance to use no Liquid Aether"),
        LONG_BURN("Fuel lasts 50% longer"),
        SLOW_CHARGE("Slowly charges the battery"),
        DARK_CHARGE("Charges the battery three times as fast as Lumen, but causes corruption"),
        DEEP_DRAW("Draws twice as much from the node"),
        MORE_LIQUID("Makes 50% more Liquid Aether"),
        CLEANSING("Cleans the land twice as well"),
        PANNING("Finds aetherium dust in sludge twice as often"),
        SPARING_FIELD("Uses up the oil field 25% slower"),
        RICH_LOAD("Gives 10% more dust"),
        SAFER("Goes wrong less often, by 5 in 100"),
        CHEAP_RISK("Uses 25% less of everything but the reagents, but goes wrong more often, by 5 in 100");

        public final String text;

        Effect(String text) {
            this.text = text;
        }

        public String translationKey() {
            return "essence_bonus.aetherworks." + name().toLowerCase(Locale.ROOT);
        }
    }

    public static List<EssenceBonus> of(MachineType type) {
        return switch (type) {
            case AETHER_BURNER -> two(EMBER, Effect.LONG_BURN, GALE, Effect.CLEAN);
            case CRUSHER -> two(TERRA, Effect.RICH_ORE, GALE, Effect.FAST);
            case ALLOY_KILN -> two(EMBER, Effect.FAST, LUMEN, Effect.THRIFTY);
            case PRESS -> two(GALE, Effect.FAST, EMBER, Effect.THRIFTY);
            case BATTERY -> two(LUMEN, Effect.SLOW_CHARGE, UMBRA, Effect.DARK_CHARGE);
            case NODE_TAP -> two(TIDE, Effect.MORE_LIQUID, GALE, Effect.DEEP_DRAW);
            case INFUSER -> two(TIDE, Effect.SPARING, LUMEN, Effect.CLEAN);
            case SLURRY_MIXER -> two(TIDE, Effect.MORE_SLURRY, GALE, Effect.FAST);
            case SLURRY_WASHER -> two(TIDE, Effect.MORE_SLURRY, LUMEN, Effect.LESS_SLUDGE);
            case CRYSTALLISER -> two(TERRA, Effect.RICH_CRYSTAL, LUMEN, Effect.THRIFTY);
            case PURIFIER -> two(LUMEN, Effect.CLEANSING, UMBRA, Effect.PANNING);
            case AETHER_FORGE -> two(EMBER, Effect.FAST, UMBRA, Effect.CLEAN);
            case LEACHING_VAT -> two(TIDE, Effect.MORE_SLURRY, EMBER, Effect.FAST);
            case CENTRIFUGE -> two(GALE, Effect.FAST, TERRA, Effect.RICH_SPIN);
            case CHEMICAL_REACTOR -> two(EMBER, Effect.FAST, LUMEN, Effect.THRIFTY);
            case ELECTROLYSER -> two(LUMEN, Effect.THRIFTY, GALE, Effect.FAST);
            case AIR_SEPARATOR -> two(GALE, Effect.FAST, TIDE, Effect.THRIFTY);
            case FUEL_ENGINE -> two(EMBER, Effect.LONG_BURN, GALE, Effect.CLEAN);
            case AETHER_FURNACE -> two(EMBER, Effect.FAST, LUMEN, Effect.THRIFTY);
        };
    }

    public static List<EssenceBonus> two(Essence a, Effect first, Essence b, Effect second) {
        return List.of(new EssenceBonus(a, first), new EssenceBonus(b, second));
    }

    /** What that essence does for the machine, or null if it is of no use to it. */
    @Nullable
    public static Effect effect(MachineType type, @Nullable Essence essence) {
        return effect(of(type), essence);
    }

    @Nullable
    public static Effect effect(List<EssenceBonus> bonuses, @Nullable Essence essence) {
        for (EssenceBonus bonus : bonuses) if (bonus.essence == essence) return bonus.effect;
        return null;
    }

    /** The essence of a shard, or null for any other item. */
    @Nullable
    public static Essence shard(ItemStack stack) {
        for (Essence essence : Essence.values()) if (stack.is(ModItems.essenceShard(essence))) return essence;
        return null;
    }

    /** How often one shard can be used: for jobs, pieces of fuel, or short spells of work. */
    public static int uses(MachineType type) {
        return Knob.ESSENCE_DURATION.scale(switch (type) {
            case AETHER_FORGE -> 4;
            case AETHER_BURNER -> 8;
            case BATTERY -> 1200;
            case NODE_TAP -> 240;
            case PURIFIER -> 60;
            case FUEL_ENGINE -> 100;
            default -> 16;
        });
    }

    /** How long that many uses last, in the machine's own terms. */
    public static Component describe(MachineType type, int uses) {
        return switch (type.kind) {
            case RECIPE -> Component.translatable("gui.aetherworks.essence.jobs", uses);
            case GENERATOR -> Component.translatable("gui.aetherworks.essence.fuel", uses);
            case BATTERY -> Component.translatable("gui.aetherworks.essence.seconds", Math.ceilDiv(uses, 20));
            case TAP -> Component.translatable("gui.aetherworks.essence.seconds", Math.ceilDiv(uses, 4));
            case PURIFIER -> Component.translatable("gui.aetherworks.essence.seconds", uses);
            case ENGINE -> Component.translatable("gui.aetherworks.essence.units", uses);
        };
    }

    public Component text() {
        return Component.translatable(effect.translationKey());
    }

    public Component name() {
        return Component.translatable("essence.aetherworks." + essence.id);
    }
}
