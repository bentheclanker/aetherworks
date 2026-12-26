package com.aetherworks.research;

/**
 * The names of facts: short permanent strings, saved with each player's book. Every fact is spelled here and nowhere else.
 * Plain Java. Ids are whole ("aetherworks:steel_ingot"), paths are of this mod.
 */
public final class Facts {
    /** Any node was studied. */
    public static final String NODE = "scan:node";
    /** A Bright node large enough for the Everwell was studied. */
    public static final String GREAT_NODE = "scan:great_node";
    public static final String STABILISED = "event:stabilised", CLEANSED = "event:cleansed", EVERFULL = "event:everfull";
    /** The dimension of the last fight was entered. */
    public static final String CRUCIBLE = "adv:dim/crucible";

    /** The item was once held or crafted. */
    public static String item(String id) {
        return "item:" + id;
    }

    /** The item was studied in the hand. */
    public static String study(String id) {
        return "study:" + id;
    }

    /** By {@link com.aetherworks.node.NodeType#id}. */
    public static String nodeType(String type) {
        return "scan:type/" + type;
    }

    /** By {@link com.aetherworks.node.Essence#id}. */
    public static String essence(String essence) {
        return "scan:essence/" + essence;
    }

    /** By the name in the tag c:ores/(name). */
    public static String ore(String name) {
        return "scan:ore/" + name;
    }

    public static String block(String path) {
        return "scan:block/" + path;
    }

    public static String entity(String path) {
        return "scan:entity/" + path;
    }

    /** The advancement aetherworks:progress/(name). */
    public static String advancement(String name) {
        return "adv:" + name;
    }

    /** The offerings of this ritual were laid out right. */
    public static String ritual(String path) {
        return "ritual:" + path;
    }

    private Facts() {}
}
