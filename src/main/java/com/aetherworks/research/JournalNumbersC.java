package com.aetherworks.research;

import com.aetherworks.chamber.ChamberContent;
import com.aetherworks.chamber.NodeChamberBlockEntity;
import com.aetherworks.chamber.Operation;
import com.aetherworks.chamber.Order;
import com.aetherworks.corruption.CleansingSaltItem;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.entity.finale.Unfinished;
import com.aetherworks.entity.tarnish.Wellmaw;
import com.aetherworks.equipment.ascendant.AetherRingItem;
import com.aetherworks.everwell.EverwellContent;
import com.aetherworks.finale.AscendRitual;
import com.aetherworks.finale.Crucible;
import com.aetherworks.reactor.ReactorAccess;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.reactor.ReactorModel;
import com.aetherworks.ritual.AltarBlockEntity;
import com.aetherworks.tarnish.HomewardBellItem;
import com.aetherworks.tarnish.RiftBlockEntity;
import com.aetherworks.tarnish.RiftCompassItem;

import static com.aetherworks.research.JournalNumbers.count;
import static com.aetherworks.research.JournalNumbers.number;
import static com.aetherworks.research.JournalNumbers.of;

/** The part of {@link JournalNumbers} for the chapters from the Tarnish on, and the field notes. */
final class JournalNumbersC {
    static Object[] text(String entry) {
        return switch (entry) {
            case "other_side", "calmed" -> of(AltarBlockEntity.NODE_RANGE);
            case "last_well" -> of(number(RiftCompassItem.RANGE * 16), RiftCompassItem.COOLDOWN / 20);
            case "wellmaw" -> of(Wellmaw.ANCHORS);
            case "chamber" -> of(count(NodeChamberBlockEntity.PATTERN, 0, ChamberContent.CASING.get()), NodeChamberBlockEntity.MAX_PORTS,
                    count(NodeChamberBlockEntity.PATTERN, 0, ChamberContent.WINDOW.get()));
            case "safe_hands" -> of(Order.CAPACITY_PER_PLATE, Order.MERGE_PERCENT);
            case "walls" -> of(count(ReactorBlockEntity.PATTERN, 0, ReactorContent.CASING.get()), ReactorBlockEntity.MAX_PORTS,
                    count(ReactorBlockEntity.PATTERN, 0, ReactorContent.WINDOW.get()));
            case "reactor" -> of(count(ReactorBlockEntity.PATTERN, 0, ReactorContent.COIL.get()));
            case "burn" -> of(ReactorModel.PLASMA_ROD, ReactorAccess.STEADY_TICKS / 20);
            case "ascendium" -> of(ReactorModel.PLASMA_ROD);
            case "ring" -> of(Math.round(AetherRingItem.RANGE));
            case "quench" -> of(number((int) ReactorModel.WARM), number((int) ReactorModel.QUENCHED));
            case "crucible_offerings" -> of(AscendRitual.REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20, number(AscendRitual.ENERGY));
            case "crucible" -> of(Crucible.ASK_RANGE, Crucible.ASK_TICKS / 20);
            case "unfinished" -> of(Math.round(100 * Unfinished.SECOND));
            case "great_node" -> of(number(EverwellContent.NODE_CAPACITY), Order.MERGE_PERCENT, Order.GROWTH, number(Operation.RESHAPE.radiance));
            case "everwell_offerings" -> of(EverwellContent.REACTOR_RANGE, ReactorAccess.STEADY_TICKS / 20);
            case "gauge" -> of(number((int) Corruption.MAX), (int) CleansingSaltItem.AMOUNT);
            case "side_effects" -> of((int) Corruption.MUTATION);
            default -> JournalNumbers.NONE;
        };
    }

    static Object[] notes(String entry) {
        return switch (entry) {
            case "other_side" -> of(RiftBlockEntity.NODE_RANGE);
            case "treasures" -> of(HomewardBellItem.TIME / 20);
            case "walls" -> of(AscendRitual.REACTOR_RANGE);
            case "heavy_fuel" -> of(ReactorModel.CELLS);
            case "gauge" -> of((int) Corruption.HAZE, (int) Corruption.CROPS, (int) Corruption.MUTATION, (int) Corruption.DAMAGE);
            default -> JournalNumbers.NONE;
        };
    }

    private JournalNumbersC() {}
}
