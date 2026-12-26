package com.aetherworks.research;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * One player's research as the server keeps it, and the rules by which it grows. Needs no game. Whoever changes one must
 * go through {@link Research}, which also saves it and tells the player.
 */
public final class PlayerBook {
    public final UUID id;
    /** The last known name, because teams list names. Empty once somebody else has it. */
    public String name = "";
    /** The team that this book was last united with, or empty. */
    public String team = "";
    /** Whether what the player did before there was a journal has been read. */
    public boolean credited;
    /** May also hold strings of a later version, which are kept as they are. */
    public final Set<String> facts = new LinkedHashSet<>(), done = new LinkedHashSet<>(), claimed = new LinkedHashSet<>();
    /** Entries that were credited, so that nobody gets a reward for them. */
    public final Set<String> old = new LinkedHashSet<>();

    /** Not saved: whether the player has yet to be told, and whether open windows must be worked out again since the last tick. */
    boolean unsent = true, unlocked;
    private Book view;

    public PlayerBook(UUID id) {
        this.id = id;
    }

    /** The same object for as long as nothing changes. */
    public Book view() {
        if (view == null) view = new Book(facts, done, claimed);
        return view;
    }

    void changed() {
        view = null;
        unsent = true;
    }

    /** Finishes every entry whose parents are finished and whose goals are met, until there are no more. Returns them in the order they were finished. */
    public List<Entry> complete() {
        List<Entry> finished = new ArrayList<>();
        int before;
        do {
            before = finished.size();
            for (Entry entry : Journal.entries()) {
                if (done.contains(entry.id()) || !done.containsAll(entry.parents()) || !entry.goals().stream().allMatch(goal -> goal.met(facts))) continue;
                done.add(entry.id());
                finished.add(entry);
            }
        } while (finished.size() > before);
        return finished;
    }

    /** Marks these as done long ago: nothing can be claimed for them. */
    void credit(Collection<String> entries) {
        done.addAll(entries);
        old.addAll(entries);
        claimed.addAll(entries);
    }

    void clear() {
        for (Set<String> part : List.of(facts, done, claimed, old)) part.clear();
    }

    /**
     * Afterwards all of them know and have finished the same. What each has claimed stays their own, but an entry that is
     * credited in one book is credited in every book that gets it from there. Returns the books that have changed.
     */
    public static Set<PlayerBook> unite(Collection<PlayerBook> books) {
        Set<String> facts = new LinkedHashSet<>(), done = new LinkedHashSet<>(), old = new HashSet<>();
        for (PlayerBook book : books) {
            facts.addAll(book.facts);
            done.addAll(book.done);
            old.addAll(book.old);
        }
        Set<PlayerBook> changed = new LinkedHashSet<>();
        for (PlayerBook book : books) {
            if (book.facts.addAll(facts)) changed.add(book);
            for (String entry : done) {
                if (!book.done.add(entry)) continue;
                changed.add(book);
                if (old.contains(entry)) book.credit(Set.of(entry));
            }
        }
        return changed;
    }
}
