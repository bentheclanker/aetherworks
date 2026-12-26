package com.aetherworks.research;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.ascendant.Charge;
import com.aetherworks.finale.CrucibleKeys;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.StatType;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Finds out what a player had already done when the journal came, once for each player. */
public final class Crediting {
    /**
     * Every entry that is finished by what the player did counts as done long ago, so there is no flood of rewards. Entries
     * that an operator granted before the first login keep theirs, unless the player had really done them.
     */
    public static void credit(ServerPlayer player, PlayerBook book) {
        Set<String> granted = Set.copyOf(book.done);
        book.done.clear();
        Set<Item> held = held(player);
        book.facts.addAll(advancements(player));
        book.facts.addAll(facts(player, held));

        Set<String> proven = new HashSet<>();
        for (Entry entry : Journal.entries()) if (isProven(player, entry, book.facts, held)) proven.add(entry.id());
        for (String id : proven) {
            book.done.add(id);
            // What comes before is credited as well, or the player could be held up by something to study.
            for (String parent : Journal.withParents(id)) if (!isBehindUnproven(parent, proven)) book.done.add(parent);
        }
        book.complete();
        book.credit(Set.copyOf(book.done));
        book.done.addAll(granted);
        book.credit(book.complete().stream().map(Entry::id).toList());
    }

    /** Facts from the advancements that the player has now, and from where they are. */
    static Set<String> advancements(ServerPlayer player) {
        Set<String> facts = new HashSet<>();
        for (var advancement : player.server.getAdvancements().getAllAdvancements()) {
            String fact = fact(advancement.id());
            if (fact != null && Journal.wants(fact) && player.getAdvancements().getOrStartProgress(advancement).isDone()) facts.add(fact);
        }
        if (player.level().dimension().equals(CrucibleKeys.LEVEL)) facts.add(Facts.CRUCIBLE);
        return facts;
    }

    /** Null for an advancement that is none of ours. */
    @Nullable
    static String fact(ResourceLocation advancement) {
        String folder = "progress/";
        return advancement.getNamespace().equals(Aetherworks.MODID) && advancement.getPath().startsWith(folder) ? Facts.advancement(advancement.getPath().substring(folder.length())) : null;
    }

    private static boolean has(ServerPlayer player, String advancement) {
        var holder = player.server.getAdvancements().get(Aetherworks.id("progress/" + advancement));
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    /** Items, ores and creatures. Only this once does having mined an ore or killed a creature count as having studied it. */
    private static Set<String> facts(ServerPlayer player, Set<Item> held) {
        Set<String> facts = new HashSet<>();
        ResearchTicker.wantedItems().forEach((item, fact) -> {
            if (hadOnce(player, item, held)) facts.add(fact);
        });
        for (AetherMaterial material : AetherMaterial.values()) {
            if (!material.hasOreBlock()) continue;
            boolean found = hadOnce(player, MaterialItems.item(material, material.oreDrop()), held);
            for (Form form : Form.values()) {
                if (found || !form.isOreBlock() || !material.has(form)) continue;
                Item ore = MaterialItems.item(material, form);
                found = hadOnce(player, ore, held) || ore instanceof BlockItem block && has(player, Stats.BLOCK_MINED, block.getBlock());
            }
            if (found) facts.add(Facts.ore(material.id));
        }
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id.getNamespace().equals(Aetherworks.MODID) && has(player, Stats.ENTITY_KILLED, type)) facts.add(Facts.entity(id.getPath()));
        }
        for (Container container : List.of(player.getInventory(), player.getEnderChestInventory()))
            for (int i = 0; i < container.getContainerSize(); i++) if (Charge.isEverfull(container.getItem(i))) facts.add(Facts.EVERFULL);
        facts.removeIf(fact -> !Journal.wants(fact));
        return facts;
    }

    /**
     * Whether the player must have done this entry, whatever came before it. Things that were only picked up prove nothing,
     * because they can lie in a chest.
     */
    private static boolean isProven(ServerPlayer player, Entry entry, Set<String> facts, Set<Item> held) {
        if (entry.proofs().stream().anyMatch(advancement -> has(player, advancement))) return true;
        if (entry.milestone()) return entry.goals().stream().allMatch(goal -> goal.met(facts));
        for (ResourceLocation recipe : entry.unlocks()) {
            ItemStack result = player.server.getRecipeManager().byKey(recipe).map(r -> r.value().getResultItem(player.registryAccess())).orElse(ItemStack.EMPTY);
            if (!result.isEmpty() && (held.contains(result.getItem()) || wasMadeOrUsed(player, result.getItem()))) return true;
        }
        return false;
    }

    /** Whether this is a milestone without proof, or can only be reached by one. */
    private static boolean isBehindUnproven(String id, Set<String> proven) {
        return Journal.withParents(id).stream().anyMatch(before -> Journal.get(before).milestone() && !proven.contains(before));
    }

    private static Set<Item> held(ServerPlayer player) {
        Set<Item> held = new HashSet<>();
        for (Container container : List.of(player.getInventory(), player.getEnderChestInventory()))
            for (int i = 0; i < container.getContainerSize(); i++) if (!container.getItem(i).isEmpty()) held.add(container.getItem(i).getItem());
        return held;
    }

    private static boolean hadOnce(ServerPlayer player, Item item, Set<Item> held) {
        return held.contains(item) || wasMadeOrUsed(player, item) || has(player, Stats.ITEM_PICKED_UP, item);
    }

    private static boolean wasMadeOrUsed(ServerPlayer player, Item item) {
        return has(player, Stats.ITEM_CRAFTED, item) || has(player, Stats.ITEM_USED, item);
    }

    private static <T> boolean has(ServerPlayer player, StatType<T> type, T what) {
        return player.getStats().getValue(type, what) > 0;
    }

    private Crediting() {}
}
