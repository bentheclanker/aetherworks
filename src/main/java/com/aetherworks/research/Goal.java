package com.aetherworks.research;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/** One line on the page of an entry. */
public sealed interface Goal {
    /** @param fact as {@link Facts} spells it */
    record Fact(String fact, ItemStack icon, Component text) implements Goal {
        @Override
        public boolean met(Set<String> facts) {
            return facts.contains(fact);
        }
    }

    /** At least that many of them. "a or b" is 1 of 2. */
    record Some(int needed, List<Fact> facts, Component text) implements Goal {
        public Some {
            facts = List.copyOf(facts);
        }

        /** How many of the list are known, for the counter. */
        public int count(Set<String> known) {
            return (int) facts.stream().filter(f -> f.met(known)).count();
        }

        @Override
        public boolean met(Set<String> known) {
            return count(known) >= needed;
        }
    }

    boolean met(Set<String> facts);
}
