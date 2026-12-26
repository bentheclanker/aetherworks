package com.aetherworks.research;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.HashSet;
import java.util.Set;

/**
 * What one player knows. An unchanging view, the same on server and client.
 *
 * @param claimed entries whose reward was taken, or never will be because the entry was credited
 */
public record Book(Set<String> facts, Set<String> done, Set<String> claimed) {
    public static final Book EMPTY = new Book(Set.of(), Set.of(), Set.of());
    private static final StreamCodec<ByteBuf, Set<String>> STRINGS = ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.<ByteBuf, String, Set<String>>collection(HashSet::new));
    public static final StreamCodec<ByteBuf, Book> STREAM_CODEC = StreamCodec.composite(STRINGS, Book::facts, STRINGS, Book::done, STRINGS, Book::claimed, Book::new);

    public Book {
        facts = Set.copyOf(facts);
        done = Set.copyOf(done);
        claimed = Set.copyOf(claimed);
    }

    /** Whether the entry can be finished now, apart from its goals. */
    public boolean isOpen(Entry entry) {
        return done.containsAll(entry.parents());
    }

    public boolean has(Perk perk) {
        Entry entry = Journal.giving(perk);
        return entry != null && done.contains(entry.id());
    }
}
