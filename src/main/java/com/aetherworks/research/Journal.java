package com.aetherworks.research;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All entries of the journal. They never change while the game runs, and both sides have the same. */
public final class Journal {
    /** Old entry id to new entry id, applied when a world is loaded. */
    public static final Map<String, String> RENAMED = Map.of();

    /** Made on first use, because the entries hold items, which do not exist before registration. */
    private static final class Index {
        static final List<Entry> ENTRIES = List.copyOf(build());
        static final Map<String, Entry> BY_ID = new LinkedHashMap<>();
        static final Map<ResourceLocation, Entry> LOCKS = new HashMap<>();
        static final Map<Perk, Entry> PERKS = new EnumMap<>(Perk.class);
        static final Set<String> WANTED = new HashSet<>();

        static {
            for (Entry entry : ENTRIES) {
                if (BY_ID.put(entry.id(), entry) != null) throw new IllegalStateException("two entries " + entry.id());
                for (ResourceLocation recipe : entry.unlocks())
                    if (LOCKS.put(recipe, entry) != null) throw new IllegalStateException("two entries unlock " + recipe);
                if (entry.perk() != null && PERKS.put(entry.perk(), entry) != null) throw new IllegalStateException("two entries give " + entry.perk());
                for (Goal goal : entry.goals()) {
                    switch (goal) {
                        case Goal.Fact fact -> WANTED.add(fact.fact());
                        case Goal.Some some -> some.facts().forEach(f -> WANTED.add(f.fact()));
                    }
                }
            }
        }
    }

    private static List<Entry> build() {
        return JournalEntries.all();
    }

    /** In the order of the chapters, and parents before their children within a chapter. */
    public static List<Entry> entries() {
        return Index.ENTRIES;
    }

    @Nullable
    public static Entry get(String id) {
        return Index.BY_ID.get(id);
    }

    /** The entry that unlocks this recipe or ritual, or null if it is always free. */
    @Nullable
    public static Entry lockOf(ResourceLocation recipe) {
        return Index.LOCKS.get(recipe);
    }

    /** The entry that gives this bonus. */
    @Nullable
    public static Entry giving(Perk perk) {
        return Index.PERKS.get(perk);
    }

    /** Whether any entry asks for this fact. No other facts are kept. */
    public static boolean wants(String fact) {
        return Index.WANTED.contains(fact);
    }

    /** The entry itself and everything before it. Empty if there is no such entry. */
    public static Set<String> withParents(String id) {
        Set<String> all = new LinkedHashSet<>();
        collect(id, all);
        return all;
    }

    private static void collect(String id, Set<String> all) {
        Entry entry = get(id);
        if (entry != null && all.add(id)) entry.parents().forEach(parent -> collect(parent, all));
    }

    private Journal() {}
}
