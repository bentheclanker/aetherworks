package com.aetherworks.datagen;

import java.util.function.BiConsumer;

/** Texts of the journal's screen and toasts. */
final class JournalScreenData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("key.aetherworks.journal", "Journal");
        add.accept("gui.aetherworks.journal", "Journal");
        add.accept("tooltip.aetherworks.aether_guide.journal", "Sneak and use to open the journal");
        text(add, "to_journal", "Open the journal");
        text(add, "to_guide", "Open the guide");
        text(add, "empty", "There is nothing in the journal.");
        text(add, "finished", "  %s of %s");
        text(add, "page", "%s/%s");

        text(add, "next", "Next step");
        text(add, "contents", "All entries");
        text(add, "claim", "Claim");
        text(add, "claim_all", "Claim all");
        text(add, "guide", "More in the guide");

        text(add, "done", "Finished");
        text(add, "open", "You can do this now");
        text(add, "first", "Needs first: %s");
        text(add, "needs", "Needs research: %s");
        text(add, "goals", "Goals");
        // A goal, then how many were found and how many are needed.
        text(add, "count", "%s (%s of %s)");
        text(add, "reward", "Reward");
        text(add, "reward_item", "%s x %s");
        text(add, "reward_experience", "%s experience points");
        text(add, "claimed", "Nothing left to claim");
        text(add, "bonus", "Lasting bonus");
        text(add, "unlocks", "Unlocks");
        text(add, "recipes", "Recipes");
        text(add, "notes", "Notes");

        // Read aloud after the title of an entry.
        text(add, "mark.gift", "Finished, with a reward to claim");
        text(add, "mark.done", "Finished");
        text(add, "mark.open", "Open");
        text(add, "mark.locked", "Not open yet");

        text(add, "toast", "Journal entry finished");
        text(add, "toast.many", "%s entries finished");
        text(add, "toast.unlocks", "You can now make");
    }

    private static void text(BiConsumer<String, String> add, String key, String text) {
        add.accept("gui.aetherworks.journal." + key, text);
    }
}
