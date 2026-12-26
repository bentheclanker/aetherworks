package com.aetherworks.research;

import com.aetherworks.archive.ArchiveContent;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.craft.JobData;
import com.aetherworks.archive.craft.MakerBlockEntity;
import com.aetherworks.archive.menu.PocketArchiveItem;
import com.aetherworks.equipment.AetherStaffItem;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.guide.GuideBook;
import com.aetherworks.machine.MachineBlockEntity;
import com.aetherworks.machine.MachineType;
import com.aetherworks.multiblock.ForgeContent;
import com.aetherworks.multiblock.ForgePattern;
import com.aetherworks.node.AetherLensItem;
import com.aetherworks.node.NodeContents;
import com.aetherworks.node.NodeIndex;
import com.aetherworks.oil.PumpjackBlockEntity;
import com.aetherworks.oil.refinery.RefineryBlockEntity;
import com.aetherworks.plant.OrePlantBlockEntity;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.FixedPattern;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.vault.TankVaultBlockEntity;
import com.aetherworks.vault.VaultContent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;

import java.util.List;

/** The numbers in the texts of the journal, taken from the code that uses them, so that no text can be wrong. Clients call this too. */
public final class JournalNumbers {
    static final Object[] NONE = {};

    /** What fills the gaps in journal.aetherworks.(entry).text, in order. */
    static Object[] text(String entry) {
        return switch (entry) {
            case "battery" -> of(number(MachineType.BATTERY.energy));
            case "lens" -> of((int) AetherLensItem.SEARCH_RANGE);
            case "first_node", "aetherium", "rubber", "salt_water", "titanium", "tungsten", "memory" -> of(studyKey());
            case "tap" -> of(MachineBlockEntity.TAP_RANGE);
            case "altar" -> of(AltarBlockEntity.PEDESTAL_RANGE, AltarBlockEntity.NODE_RANGE, AltarBlockEntity.MAX_PEDESTALS);
            case "jar" -> of((int) NodeIndex.LINK_RANGE);
            case "forge_plan" -> of(forgeCasings(), forgeCasings() / 2, forgeCasings() / 2, forgeCasings(), forgeCasings() / 4, studyKey());
            case "steel" -> of(forgeCasings(), ForgePattern.MAX_PORTS);
            case "staff" -> of((int) AetherStaffItem.DAMAGE, AetherStaffItem.CAPACITY / AetherStaffItem.COST);
            case "catalyst" -> of(number(NodeContents.CATALYST_MAX));
            case "crude_oil" -> of(count(PumpjackBlockEntity.PATTERN, 0, StructureContent.PLANT_CASING.get()), PumpjackBlockEntity.METRES_PER_PIPE, studyKey());
            case "refinery" -> of(RefineryBlockEntity.MIN_TRAYS, refineryCasings(RefineryBlockEntity.MIN_TRAYS),
                    refineryCasings(RefineryBlockEntity.MIN_TRAYS + 1) - refineryCasings(RefineryBlockEntity.MIN_TRAYS));
            case "bulk_plan" -> of(studyKey());
            case "ore_plant" -> of(count(OrePlantBlockEntity.PATTERN, 0, StructureContent.PLANT_CASING.get()), OrePlantBlockEntity.MAX_PORTS);
            case "giant_tank" -> of(smallestBox(), number(TankVaultBlockEntity.PER_BLOCK));
            case "cells" -> of(number(VaultContent.CHARGE_CELL.get().capacity));
            case "giant_battery" -> of(smallestBox());
            case "archive" -> of(ShelfBlockEntity.SLOTS, number((int) ArchiveContent.CRYSTAL_4K.get().capacity), ArchiveContent.CRYSTAL_4K.get().kinds);
            case "busy_hands" -> of(MakerBlockEntity.SLOTS);
            case "pocket" -> of(PocketArchiveItem.RANGE);
            default -> JournalNumbersC.text(entry);
        };
    }

    /** What fills the gaps in journal.aetherworks.(entry).notes, in order. */
    static Object[] notes(String entry) {
        return switch (entry) {
            case "jar" -> of(NodeIndex.MAX_LINKS);
            case "voidsteel_armour" -> of(Math.round(100 * (1 - EquipmentContent.VOIDSTEEL_WARD)));
            case "refinery" -> of(RefineryBlockEntity.MAX_TRAYS);
            case "giant_battery" -> of(number(VaultContent.DENSE_CHARGE_CELL.get().capacity));
            case "delegation" -> of(JobData.MAX_JOBS);
            default -> JournalNumbersC.notes(entry);
        };
    }

    // ---- Helpers, also for JournalNumbersC ----

    static Object[] of(Object... values) {
        return values;
    }

    static String number(int value) {
        return "%,d".formatted(value);
    }

    /** The key for studying as the player has set it. By name, because the key itself is a client class. */
    static Component studyKey() {
        return Component.keybind("key.aetherworks.study");
    }

    /** How often a block is needed in a structure, as the guide draws it. */
    static int count(FixedPattern pattern, int repeats, Block block) {
        return (int) pattern.drawing(repeats).stream().flatMap(List::stream).filter(state -> state != null && state.is(block)).count();
    }

    // ---- Structures ----

    /** With the ports, which take the place of casings. */
    private static int forgeCasings() {
        return (int) GuideBook.forgeLayers().stream().flatMap(layer -> layer.cells().stream()).filter(stack -> stack.is(ForgeContent.CASING.get().asItem())).count();
    }

    /** With the ports, and with one more casing in place of the Flare Stack. */
    private static int refineryCasings(int trays) {
        return count(RefineryBlockEntity.PATTERN, trays, StructureContent.PLANT_CASING.get()) + 1;
    }

    /** Vault Casings of the smallest box: all of the shell but the controller and one valve or terminal. */
    private static int smallestBox() {
        int inside = Cuboid.MIN - 2;
        return Cuboid.MIN * Cuboid.MIN * Cuboid.MIN - inside * inside * inside - 2;
    }

    private JournalNumbers() {}
}
