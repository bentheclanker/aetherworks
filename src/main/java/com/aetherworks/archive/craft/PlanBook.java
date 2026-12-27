package com.aetherworks.archive.craft;

import com.aetherworks.archive.ArchiveKey;
import com.aetherworks.archive.ArchiveKey.ItemKey;
import com.aetherworks.archive.craft.BlueprintData.Crafting;
import com.corecrafting.Planner;
import com.corecrafting.Work;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ToLongFunction;

/**
 * What the planner of Core Crafting has to know about an archive.
 *
 * @param known   the blueprints that make a thing, best first
 * @param storage how much of a thing there is
 */
record PlanBook(Level level, Map<ArchiveKey, List<BlueprintData>> known, ToLongFunction<ArchiveKey> storage) implements Planner.Book<ArchiveKey, BlueprintData> {
    @Override
    public List<BlueprintData> ways(ArchiveKey key) {
        return known.getOrDefault(key, List.of());
    }

    @Override
    public long stored(ArchiveKey key) {
        return storage.applyAsLong(key);
    }

    @Override
    public Work<ArchiveKey> work(BlueprintData data) {
        Blueprints.Work work = Blueprints.work(level, data);
        return work == null ? null : work.run();
    }

    @Override
    public List<ArchiveKey> grid(BlueprintData data) {
        return data instanceof Crafting crafting && crafting.substitutes() ? crafting.grid().stream().map(place -> (ArchiveKey) place.orElse(null)).toList() : null;
    }

    @Override
    public List<ArchiveKey> substitutes(BlueprintData data, ArchiveKey key) {
        return List.copyOf(Blueprints.substitutes(level, (Crafting) data, (ItemKey) key));
    }

    @Override
    public BlueprintData with(BlueprintData data, List<ArchiveKey> grid) {
        Crafting crafting = (Crafting) data;
        return new Crafting(crafting.recipe(), grid.stream().map(key -> Optional.ofNullable((ItemKey) key)).toList(), crafting.result(), crafting.substitutes());
    }
}
