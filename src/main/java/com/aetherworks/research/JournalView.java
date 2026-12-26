package com.aetherworks.research;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/** What a book says about the entries, as the journal shows it. No client classes. */
public final class JournalView {
    public enum Mark {
        /** Finished, and its reward waits. */
        GIFT,
        DONE,
        /** Not finished, but nothing stands before it. */
        OPEN,
        /** Another entry comes first. */
        LOCKED
    }

    public static Mark mark(Book book, Entry entry) {
        if (book.done().contains(entry.id())) return waits(book, entry) ? Mark.GIFT : Mark.DONE;
        return book.isOpen(entry) ? Mark.OPEN : Mark.LOCKED;
    }

    /** Whether the player can take the reward now. */
    public static boolean waits(Book book, Entry entry) {
        return book.done().contains(entry.id()) && !book.claimed().contains(entry.id()) && (entry.reward().experience() > 0 || !entry.reward().item().isEmpty());
    }

    public static List<Entry> of(Chapter chapter) {
        return Journal.entries().stream().filter(entry -> entry.chapter() == chapter).toList();
    }

    /** The first open entry on the way to the Everwell, or else the first open one beside it. Null once all are finished. */
    @Nullable
    public static Entry next(Book book) {
        Entry beside = null;
        for (Entry entry : Journal.entries()) {
            if (mark(book, entry) != Mark.OPEN) continue;
            if (!entry.side()) return entry;
            if (beside == null) beside = entry;
        }
        return beside;
    }

    /** Where to begin reading a chapter: at a reward, else at something to do, else at its first entry. Null if it is empty. */
    @Nullable
    public static Entry start(Book book, List<Entry> chapter) {
        for (Mark wanted : new Mark[]{Mark.GIFT, Mark.OPEN})
            for (Entry entry : chapter) if (mark(book, entry) == wanted) return entry;
        return chapter.isEmpty() ? null : chapter.getFirst();
    }

    private JournalView() {}
}
