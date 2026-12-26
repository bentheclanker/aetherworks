package com.aetherworks.guide;

import com.aetherworks.compat.curios.CuriosHooks;
import com.aetherworks.equipment.ascendant.AetherRingItem;
import com.aetherworks.equipment.ascendant.AscendantArmorItem;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.AscendantEffects;
import com.aetherworks.equipment.ascendant.AscendantStaffItem;
import com.aetherworks.equipment.ascendant.AscendantToolItem;
import com.aetherworks.equipment.ascendant.Blink;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import net.minecraft.world.item.crafting.RecipeManager;

/** The chapter about the ascendant gear. */
final class AscendantChapter {
    static GuideBook.Chapter build(RecipeManager recipes) {
        double cost = AscendantEffects.share() * 4;
        GuideBook.Writer w = new GuideBook.Writer("ascendant", recipes);
        w.text("intro").heading("armour").text("charge", GuideBook.number(AscendantArmorItem.CAPACITY))
                .entry(AscendantContent.CROWN, "crown", AscendantEffects.SIGHT_RANGE)
                .entry(AscendantContent.PLATE, "plate", Math.round(AscendantEffects.HEART_LIMIT), Math.round(AscendantEffects.HEART_HEALING), GuideBook.number(AscendantEffects.HEART_COST), AscendantEffects.HEART_PAUSE / 20)
                .entry(AscendantContent.GREAVES, "greaves")
                .entry(AscendantContent.BOOTS, "boots", Math.round(100 * AscendantEffects.FLEET_SPEED))
                .craft(AscendantContent.CROWN, AscendantContent.PLATE, AscendantContent.GREAVES, AscendantContent.BOOTS)
                .heading("flight").text("fly", MachineFigures.decimal(cost), Math.round(AscendantArmorItem.CAPACITY / AscendantEffects.share() / 1200))
                .text("empty", Math.round(100 * AscendantEffects.LOW))
                .heading("tools")
                .entry(AscendantContent.STAFF, "staff", GuideBook.number(AscendantStaffItem.CAPACITY), Math.round(AscendantStaffItem.BOLT_DAMAGE), GuideBook.number(AscendantStaffItem.BOLT_COST),
                        Math.round(AscendantStaffItem.BEAM_RANGE), Math.round(AscendantStaffItem.BEAM_DAMAGE), MachineFigures.decimal(AscendantStaffItem.BEAM_INTERVAL / 20.0), AscendantStaffItem.BEAM_COST)
                .text("blink", Math.round(Blink.RANGE), GuideBook.number(AscendantStaffItem.BLINK_COST)).craft(AscendantContent.STAFF)
                .entry(AscendantContent.TOOL, "tool", GuideBook.number(AscendantToolItem.CAPACITY), AscendantToolItem.COST).craft(AscendantContent.TOOL)
                .entry(AscendantContent.RING, "ring", Math.round(AetherRingItem.RANGE));
        if (CuriosHooks.isLoaded()) w.text("curios");
        w.craft(AscendantContent.RING).heading("endless").entry(GuideBook.metal(AetherMaterial.AXIOMITE, Form.CRYSTAL), "everfull");
        return w.bind(AscendantContent.PLATE);
    }

    private AscendantChapter() {}
}
