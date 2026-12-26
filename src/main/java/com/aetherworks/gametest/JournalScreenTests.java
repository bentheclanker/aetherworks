package com.aetherworks.gametest;

import com.aetherworks.Aetherworks;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.guide.GuideLinks;
import com.aetherworks.research.Book;
import com.aetherworks.research.Chapter;
import com.aetherworks.research.Entry;
import com.aetherworks.research.Journal;
import com.aetherworks.research.JournalView;
import com.aetherworks.research.JournalView.Mark;
import com.aetherworks.research.Reward;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** What the journal's screen shows, as far as it can be tested without drawing. */
@GameTestHolder(Aetherworks.MODID)
@PrefixGameTestTemplate(false)
public final class JournalScreenTests {
    private static final String TEMPLATE = "arena";

    @GameTest(template = TEMPLATE)
    public static void everyEntryLeadsToAGuideChapter(GameTestHelper helper) {
        Set<String> chapters = GuideBook.chapters(helper.getLevel().getRecipeManager()).stream().map(GuideBook.Chapter::id).collect(Collectors.toSet());
        for (Entry entry : Journal.entries())
            helper.assertTrue(chapters.contains(GuideLinks.chapter(entry)), entry.id() + " leads to the missing guide chapter " + GuideLinks.chapter(entry));
        helper.succeed();
    }

    @GameTest(template = TEMPLATE)
    public static void marksFollowTheBook(GameTestHelper helper) {
        Entry first = entry("first", List.of(), 10), second = entry("second", List.of("first"), 0);
        Book half = new Book(Set.of(), Set.of("first"), Set.of()), all = new Book(Set.of(), Set.of("first", "second"), Set.of("first"));
        helper.assertValueEqual(JournalView.mark(Book.EMPTY, first), Mark.OPEN, "mark at the start");
        helper.assertValueEqual(JournalView.mark(Book.EMPTY, second), Mark.LOCKED, "mark behind an open entry");
        helper.assertValueEqual(JournalView.mark(half, first), Mark.GIFT, "mark with a reward");
        helper.assertValueEqual(JournalView.mark(half, second), Mark.OPEN, "mark behind a finished entry");
        helper.assertValueEqual(JournalView.mark(all, first), Mark.DONE, "mark after claiming");
        helper.assertValueEqual(JournalView.mark(all, second), Mark.DONE, "mark without any reward");
        helper.assertValueEqual(JournalView.start(half, List.of(second, first)).id(), "first", "start of a chapter with a reward");
        helper.succeed();
    }

    /** Following "next step" again and again finishes the whole journal, the way to the Everwell first. */
    @GameTest(template = TEMPLATE)
    public static void nextStepLeadsThroughTheJournal(GameTestHelper helper) {
        Set<String> done = new HashSet<>();
        boolean beside = false;
        for (Entry next; (next = JournalView.next(new Book(Set.of(), done, Set.of()))) != null; ) {
            helper.assertTrue(done.add(next.id()), next.id() + " comes twice");
            helper.assertTrue(next.side() || !beside, next.id() + " comes after a side entry");
            beside |= next.side();
        }
        helper.assertValueEqual(done.size(), Journal.entries().size(), "entries reached");
        helper.succeed();
    }

    private static Entry entry(String id, List<String> parents, int experience) {
        return new Entry(id, Chapter.FIRST_STEPS, false, false, ItemStack.EMPTY, parents, List.of(), new Reward(ItemStack.EMPTY, experience), List.of(), null, List.of());
    }

    private JournalScreenTests() {}
}
