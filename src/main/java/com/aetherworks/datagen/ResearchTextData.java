package com.aetherworks.datagen;

import java.util.function.BiConsumer;

/** Texts of the research commands and messages, and the goals of the journal. */
final class ResearchTextData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        message(add, "credited", "Your journal already knows %s things.");
        message(add, "list", "%s has finished %s of %s entries.");
        message(add, "done", "Finished: %s");
        message(add, "open", "Open now: %s");
        message(add, "no_entry", "There is no such entry in the journal");
        message(add, "granted", "Finished %s and everything before it for %s players");
        message(add, "granted_all", "Finished the whole journal for %s players");
        message(add, "reset", "Emptied the journal of %s players and of everyone in a team with them. To reset only one member, take that player out of the team first.");

        goal(add, "study", "Study: %s");
        goal(add, "node", "Study any aether node");
        goal(add, "great_node", "Study a %s node with a capacity of %s or more");
        goal(add, "type", "Study a %s node");
        goal(add, "essence", "Study a node that holds mostly %s");
        goal(add, "ritual", "Lay out the offerings for %s and use the wrench on the altar");
        goal(add, "crucible", "Enter the Crucible");
        goal(add, "either", "%s, or: %s");

        goal(add, "some.essences", "Study nodes of %s different essences");
        goal(add, "some.types", "Study nodes of %s different types");
        goal(add, "some.troubled", "Study %s of the three dangerous types of node");
        goal(add, "some.creatures", "Study %s different creatures of the Tarnish");
        goal(add, "some.ores", "Study %s different ores");

        goal(add, "event.stabilised", "Calm a troubled node with a ritual");
        goal(add, "event.cleansed", "Cleanse the land with a ritual");
        goal(add, "event.everfull", "Make a piece of ascendant gear everfull");

        goal(add, "advancement.hollow_engineer", "Defeat the Hollow Engineer");
        goal(add, "advancement.voidsteel_armour", "Get a full set of voidsteel armour");
        goal(add, "advancement.delegation", "Let your archive finish an order for you");
        goal(add, "advancement.other_side", "Go through a rift to the Tarnish");
        goal(add, "advancement.wellmaw", "Defeat the Wellmaw");
        goal(add, "advancement.safe_hands", "Merge two nodes in a Node Engineering Chamber without a mishap");
        goal(add, "advancement.controlled_burn", "Run an Aether Reactor steadily at 100%% or more");
        goal(add, "advancement.unfinished", "Defeat the Unfinished");
        goal(add, "advancement.off_the_ground", "Fly with a full set of ascendant armour");
        goal(add, "advancement.nothing_left_to_prove", "Hold an Everwell");
    }

    private static void message(BiConsumer<String, String> add, String key, String text) {
        add.accept("message.aetherworks.research." + key, text);
    }

    private static void goal(BiConsumer<String, String> add, String key, String text) {
        add.accept("journal.aetherworks.goal." + key, text);
    }
}
