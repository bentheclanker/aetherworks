package com.aetherworks.research;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * One entry of the journal.
 *
 * @param side      nothing on the way to the Everwell needs it
 * @param milestone in an old world, only its own proof or its own goals can credit it
 * @param unlocks   ids of the recipes and rituals that need this entry
 * @param proofs    names of the advancements aetherworks:progress/(name) that credit it in an old world
 */
public record Entry(String id, Chapter chapter, boolean side, boolean milestone, ItemStack icon, List<String> parents,
                    List<Goal> goals, Reward reward, List<ResourceLocation> unlocks, @Nullable Perk perk, List<String> proofs) {
    public Entry {
        parents = List.copyOf(parents);
        goals = List.copyOf(goals);
        unlocks = List.copyOf(unlocks);
        proofs = List.copyOf(proofs);
    }

    private String key(String part) {
        return "journal.aetherworks." + id + "." + part;
    }

    public MutableComponent title() {
        return Component.translatable(key("title"));
    }

    /** What to do. Always visible. */
    public MutableComponent text() {
        return Component.translatable(key("text"), JournalNumbers.text(id));
    }

    /** Shown once the entry is finished. */
    public MutableComponent notes() {
        return Component.translatable(key("notes"), JournalNumbers.notes(id));
    }
}
