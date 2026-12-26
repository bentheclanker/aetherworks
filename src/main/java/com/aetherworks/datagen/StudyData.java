package com.aetherworks.datagen;

import java.util.function.BiConsumer;

/** Texts for studying with the lens. */
final class StudyData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("key.aetherworks.study", "Study");
        add.accept("hud.aetherworks.study", "Hold %s to study");
    }
}
