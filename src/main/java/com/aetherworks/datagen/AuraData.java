package com.aetherworks.datagen;

import com.aetherworks.node.Essence;

import java.util.function.BiConsumer;

/** Texts of the node effects. Their numbers come from {@link com.aetherworks.node.aura.NodeAuras#describe}. */
final class AuraData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        effect(add, Essence.EMBER, "Fire cannot hurt you", "You burn for %s%% less time", "You burn %1$s%% longer, and fire hurts %2$s%% more");
        effect(add, Essence.TIDE, "You can breathe under water and swim %s%% faster", "Your air lasts %s times as long",
                "Your air runs out %1$s%% faster, and you swim %2$s%% slower");
        effect(add, Essence.TERRA, "Crops grow %s%% faster", "Crops grow %s%% faster", "You break blocks %s%% slower");
        effect(add, Essence.GALE, "You walk %1$s%% faster and can fall %2$s blocks farther", "You walk %s%% faster", "You walk %s%% slower");
        effect(add, Essence.LUMEN, "You heal %s%% more, and no monsters appear under open sky", "You heal %1$s%% more, and %2$s%% fewer monsters appear under open sky",
                "You heal %s%% less");
        effect(add, Essence.UMBRA, "Creatures notice you from %s%% less far", "Creatures notice you from %s%% less far", "Creatures notice and hunt you from %s%% farther");
        add.accept("message.aetherworks.node_effect.harm", "%1$s %2$s node: %3$s");
        // Short enough for one line on a window 320 wide. The lens gives the numbers.
        String[][] warnings = {{"ember", "fire hurts you more"}, {"tide", "you swim slower, with less air"}, {"terra", "you dig slower"},
                {"gale", "you walk slower"}, {"lumen", "you heal less"}, {"umbra", "creatures hunt you sooner"}};
        for (String[] warning : warnings) add.accept("node_effect.aetherworks." + warning[0] + ".warning", warning[1]);
    }

    private static void effect(BiConsumer<String, String> add, Essence essence, String help, String weak, String harm) {
        String key = "node_effect.aetherworks." + essence.id + ".";
        add.accept(key + "help", help);
        add.accept(key + "weak", weak);
        add.accept(key + "harm", harm);
    }
}
