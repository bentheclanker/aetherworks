package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/** The chapters of the journal, in order. */
public enum Chapter {
    FIRST_STEPS("aether_wrench"), NODES("aether_lens"), FORGE("aether_forge"), CHEMISTRY("chemical_reactor"), OIL("pumpjack"),
    ARCHIVE("archive_heart"), TARNISH("rift_anchor"), CHAMBER("node_chamber"), FAR_ORES("iridium_ingot"), REACTOR("aether_reactor"),
    UNFINISHED("unfinished_plate"), ASCENDANT("ascendant_core"), EVERWELL("everwell"), FIELD_NOTES("corruption_gauge");

    public final String id = name().toLowerCase(java.util.Locale.ROOT);
    private final String icon;

    Chapter(String icon) {
        this.icon = icon;
    }

    public ItemStack icon() {
        return new ItemStack(BuiltInRegistries.ITEM.getOptional(Aetherworks.id(icon)).orElseThrow());
    }

    public MutableComponent title() {
        return Component.translatable("journal.aetherworks.chapter." + id);
    }
}
