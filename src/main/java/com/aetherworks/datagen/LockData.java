package com.aetherworks.datagen;

import java.util.function.BiConsumer;

/** Texts for recipes that need research. */
final class LockData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("message.aetherworks.research_needed", "This needs research: %s");
        add.accept("message.aetherworks.desk.needs_research", "A blueprint of this needs research: %s");
        add.accept("tooltip.aetherworks.research_needed", "Making this needs research: %s");
        add.accept("tooltip.aetherworks.research_first", "Research '%s' first (%s)");
    }
}
