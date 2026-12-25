package com.aetherworks.guide;

import com.aetherworks.config.AetherConfig;
import com.aetherworks.structure.Cuboid;
import com.aetherworks.structure.StructureContent;
import com.aetherworks.vault.TankVaultBlockEntity;
import com.aetherworks.vault.VaultContent;
import com.aetherworks.vault.VaultPortBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.List;

import static com.aetherworks.guide.GuideBook.number;

/** Giant tanks and batteries. */
final class VaultChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        GuideBook.Writer w = new GuideBook.Writer("vaults", recipes);
        return w.text("intro")
                .heading("box").text("box_text", Cuboid.MIN, AetherConfig.MAX_VAULT_SIZE.get()).text("walls").text("controller")
                .layers(new GuideBook.Layers(List.of(layer(w, 1, "CCCCCCCCC"), layer(w, 2, "CGCV GCTC"), layer(w, 3, "CCCCGCCCC"))))
                .text("help").craft(VaultContent.VAULT_CASING, StructureContent.AETHERGLASS)
                .heading("tank").entry(VaultContent.TANK_CONTROLLER, "tank_text", number(TankVaultBlockEntity.PER_BLOCK))
                .entry(VaultContent.VAULT_VALVE, "valve").entry(StructureContent.AETHERGLASS, "windows")
                .craft(VaultContent.TANK_CONTROLLER, VaultContent.VAULT_VALVE)
                .heading("battery").entry(VaultContent.BATTERY_CONTROLLER, "battery_text")
                .entry(VaultContent.CHARGE_CELL, "cell", number(VaultContent.CHARGE_CELL.get().capacity))
                .entry(VaultContent.DENSE_CHARGE_CELL, "dense_cell", number(VaultContent.DENSE_CHARGE_CELL.get().capacity))
                .entry(VaultContent.BATTERY_TERMINAL, "terminal", number(VaultPortBlockEntity.TERMINAL_LIMIT))
                .craft(VaultContent.BATTERY_CONTROLLER, VaultContent.BATTERY_TERMINAL, VaultContent.CHARGE_CELL, VaultContent.DENSE_CHARGE_CELL)
                .heading("breaking").text("breaking_text").text("moving").text("smaller").text("merging").text("comparator")
                .bind(VaultContent.TANK_CONTROLLER);
    }

    private static GuideBook.Layer layer(GuideBook.Writer w, int number, String cells) {
        return new GuideBook.Layer(w.say("layer", number), cells.chars().mapToObj(c -> switch (c) {
            case 'C' -> new ItemStack(VaultContent.VAULT_CASING);
            case 'G' -> new ItemStack(StructureContent.AETHERGLASS);
            case 'V' -> new ItemStack(VaultContent.VAULT_VALVE);
            case 'T' -> new ItemStack(VaultContent.TANK_CONTROLLER);
            default -> ItemStack.EMPTY;
        }).toList());
    }

    private VaultChapter() {}
}
