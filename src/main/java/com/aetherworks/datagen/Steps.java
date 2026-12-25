package com.aetherworks.datagen;

import com.aetherworks.Aetherworks;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.AdvancementRewards;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.KilledTrigger;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ItemLike;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/** Builds the steps of the advancement tree. Names are without the folder: "steel" is aetherworks:progress/steel. */
final class Steps {
    /** A step that another class makes, to hang the next one from. */
    static AdvancementHolder step(String name) {
        return AdvancementSubProvider.createPlaceholder(id(name));
    }

    static Criterion<?> killed(EntityType<?> type) {
        return KilledTrigger.TriggerInstance.playerKilledEntity(EntityPredicate.Builder.entity().of(type));
    }

    /** Asks for one item. */
    static AdvancementHolder item(Consumer<AdvancementHolder> save, AdvancementHolder parent, String name, ItemLike item, AdvancementType type) {
        return all(save, parent, name, item, type, 0, item);
    }

    /** Asks for all of the items, and gives experience if that is above 0. */
    static AdvancementHolder all(Consumer<AdvancementHolder> save, AdvancementHolder parent, String name, ItemLike icon, AdvancementType type, int experience, ItemLike... items) {
        var builder = display(parent, name, icon, type);
        if (experience > 0) builder.rewards(AdvancementRewards.Builder.experience(experience));
        return criteria(builder, items).save(save, id(name));
    }

    /** Asks for one of the items. */
    static AdvancementHolder any(Consumer<AdvancementHolder> save, AdvancementHolder parent, String name, ItemLike icon, AdvancementType type, ItemLike... items) {
        return criteria(display(parent, name, icon, type).requirements(AdvancementRequirements.Strategy.OR), items).save(save, id(name));
    }

    static Advancement.Builder criteria(Advancement.Builder builder, ItemLike... items) {
        for (ItemLike item : items) builder.addCriterion(DataGen.name(item), DataGen.has(item));
        return builder;
    }

    static Advancement.Builder display(AdvancementHolder parent, String name, ItemLike icon, AdvancementType type) {
        return Advancement.Builder.advancement().parent(parent).display(icon, title(name), description(name), null, type, true, true, false);
    }

    static String id(String name) {
        return Aetherworks.id("progress/" + name).toString();
    }

    static Component title(String name) {
        return Component.translatable("advancement.aetherworks." + name);
    }

    static Component description(String name) {
        return Component.translatable("advancement.aetherworks." + name + ".description");
    }

    /** Text of one step. */
    static void advancement(BiConsumer<String, String> add, String name, String title, String description) {
        add.accept("advancement.aetherworks." + name, title);
        add.accept("advancement.aetherworks." + name + ".description", description);
    }

    private Steps() {}
}
