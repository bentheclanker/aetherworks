package com.aetherworks.datagen;

import java.util.function.BiConsumer;

/** Texts of the node effects on the screen and in the lens. */
final class AuraHudData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        add.accept("hud.aetherworks.node_effect", "%s: %s");
        add.accept("hud.aetherworks.node_effect.nearby", "Nearby: %1$s (%2$s blocks)");
    }
}
