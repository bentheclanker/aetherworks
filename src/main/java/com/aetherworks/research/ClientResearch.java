package com.aetherworks.research;

import java.util.List;
import java.util.function.Consumer;

/** What the server has told this client about its player's research. No client classes, so that the packet handlers can use it. */
public final class ClientResearch {
    public static Book book = Book.EMPTY;
    /** The recipe that the open window refuses, or {@link LockNoticePayload#NONE}. */
    public static LockNoticePayload notice = LockNoticePayload.NONE;
    /** Called with the entries that were finished just now, in journal order. Not for the book that arrives at login. */
    public static Consumer<List<Entry>> onFinished = entries -> {};
    private static boolean known;

    static void receive(Book next) {
        Book before = book;
        book = next;
        List<Entry> finished = known ? Journal.entries().stream().filter(e -> next.done().contains(e.id()) && !before.done().contains(e.id())).toList() : List.of();
        known = true;
        if (!finished.isEmpty()) onFinished.accept(finished);
    }

    public static boolean hasPerk(Perk perk) {
        return book.has(perk);
    }

    /** On leaving a world. */
    public static void clear() {
        book = Book.EMPTY;
        notice = LockNoticePayload.NONE;
        known = false;
    }

    private ClientResearch() {}
}
