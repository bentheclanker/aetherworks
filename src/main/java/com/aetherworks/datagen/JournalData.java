package com.aetherworks.datagen;

import com.aetherworks.research.Chapter;
import com.aetherworks.research.Perk;

import java.util.function.BiConsumer;

/**
 * Texts of the journal: chapters, entries and lasting bonuses. The entries are in JournalTextsA (first steps, nodes, forge and
 * chemistry), JournalTextsB (oil and archive) and JournalTextsC (all later chapters). The gaps in them are filled by JournalNumbers.
 */
final class JournalData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        for (Chapter chapter : Chapter.values()) add.accept("journal.aetherworks.chapter." + chapter.id, name(chapter));
        for (Perk perk : Perk.values()) add.accept("perk.aetherworks." + perk.id, effect(perk));
        JournalTextsA.lang(add);
        JournalTextsB.lang(add);
        JournalTextsC.lang(add);
    }

    /**
     * Adds one entry.
     *
     * @param text  what to do, always visible
     * @param notes lore and useful facts, shown once the entry is finished
     */
    static void entry(BiConsumer<String, String> add, String id, String title, String text, String notes) {
        add.accept("journal.aetherworks." + id + ".title", title);
        add.accept("journal.aetherworks." + id + ".text", text);
        add.accept("journal.aetherworks." + id + ".notes", notes);
    }

    private static String name(Chapter chapter) {
        return switch (chapter) {
            case FIRST_STEPS -> "First Steps";
            case NODES -> "Nodes and Aetherium";
            case FORGE -> "The Aether Forge";
            case CHEMISTRY -> "Acids and Gases";
            case OIL -> "Black Gold";
            case ARCHIVE -> "The Archive";
            case TARNISH -> "The Tarnish";
            case CHAMBER -> "Node Engineering";
            case FAR_ORES -> "Beyond the Dragon";
            case REACTOR -> "The Aether Reactor";
            case UNFINISHED -> "The Unfinished";
            case ASCENDANT -> "Ascendant Gear";
            case EVERWELL -> "The Everwell";
            case FIELD_NOTES -> "Field Notes";
        };
    }

    /** Each has one gap, for the number that {@link Perk#text} gives. */
    private static String effect(Perk perk) {
        return switch (perk) {
            case DEFT_HANDS -> "You break blocks %s%% faster.";
            case LONG_ARM -> "You reach blocks that are %s blocks further away.";
            case SURE_FOOT -> "You can fall %s block further without harm.";
            case GENTLE_HANDS -> "Moving a node in a Node Jar normally costs it only %s%% of its capacity.";
            case FAR_SIGHT -> "Your Aether Lens points to nodes up to %s blocks away.";
            case QUICK_STUDY -> "You study things in %s seconds.";
            case THICK_SKIN -> "The harmful effects of troubled nodes are %s%% weaker for you.";
            case CLEAN_LUNGS -> "Corruption hurts you %s%% less.";
            case SOFT_STEP -> "Creatures notice you from %s%% less far, except bosses.";
        };
    }
}
