package com.aetherworks.guide;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.ArchiveNet;
import com.aetherworks.archive.CellItem;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.block.AnnexBlockEntity;
import com.aetherworks.archive.block.ConnectorBlockEntity;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.menu.DeskBlockEntity;
import com.aetherworks.archive.menu.DeskContent;
import com.aetherworks.archive.menu.PocketArchiveItem;
import com.aetherworks.config.Knob;
import com.aetherworks.machine.Upgrades;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

import static com.aetherworks.guide.GuideBook.number;

/** Storing things in an archive, and the desks. */
final class ArchiveChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("archive", recipes);
        w.text("intro")
                .heading("building").entry(ArchiveContent.HEART, "heart", number(HeartBlockEntity.CAPACITY), cost(HeartBlockEntity.UPKEEP))
                .craft(ArchiveContent.HEART).text("joining").text("colours").text("two").text("power", number(ArchiveNet.MAX_DEVICES))
                .heading("crystals").entry(ArchiveContent.SHELF, "shelf", ShelfBlockEntity.SLOTS, cost(ShelfBlockEntity.UPKEEP)).craft(ArchiveContent.SHELF);
        crystals(w, ArchiveContent.ITEM_CRYSTALS, "crystal", 1);
        crystals(w, ArchiveContent.FLUID_CRYSTALS, "fluid_crystal", FluidType.BUCKET_VOLUME);
        return w.text("moving").text("safety")
                .heading("connecting").text("front")
                .entry(ArchiveContent.INTAKE, "intake", ConnectorBlockEntity.ITEMS, number(ConnectorBlockEntity.FLUID), ConnectorBlockEntity.INTERVAL, cost(ConnectorBlockEntity.UPKEEP))
                .entry(ArchiveContent.DISPATCHER, "dispatcher", cost(ConnectorBlockEntity.UPKEEP)).text("ordering").text("upgrades", Upgrades.PER_SLOT)
                .entry(ArchiveContent.ANNEX, "annex", cost(AnnexBlockEntity.UPKEEP)).text("annex_one")
                .craft(ArchiveContent.INTAKE, ArchiveContent.DISPATCHER, ArchiveContent.ANNEX)
                .heading("desks").entry(DeskContent.DESK, "desk", cost(DeskBlockEntity.UPKEEP)).craft(DeskContent.DESK).text("desk.clicks").text("desk.search").text("desk.orders", JobBoard.MAX_STOCK)
                .entry(DeskContent.CRAFTING_DESK, "desk.crafting", cost(DeskBlockEntity.UPKEEP)).craft(DeskContent.CRAFTING_DESK).text("desk.sheet")
                .entry(DeskContent.POCKET_ARCHIVE, "desk.pocket", PocketArchiveItem.RANGE, number(PocketArchiveItem.CAPACITY), PocketArchiveItem.cost())
                .entry(DeskContent.BROADCAST_UPGRADE, "desk.broadcast").craft(DeskContent.POCKET_ARCHIVE, DeskContent.BROADCAST_UPGRADE)
                .bind(ArchiveContent.HEART);
    }

    private static void crystals(GuideBook.Writer w, List<DeferredItem<CellItem>> sizes, String text, int unit) {
        for (var size : sizes) {
            CellItem crystal = size.get();
            w.entry(crystal, text, number((int) (crystal.capacity / unit)), crystal.kinds, cost(crystal.upkeep));
        }
        w.craft(sizes.toArray(DeferredItem[]::new));
    }

    private static String cost(int upkeep) {
        return MachineFigures.decimal(upkeep * Knob.ARCHIVE_POWER.get());
    }

    private ArchiveChapter() {}
}
