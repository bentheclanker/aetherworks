package com.aetherworks.datagen;

import com.aetherworks.compat.modulararms.ModularArmsHooks;

import java.util.function.BiConsumer;

/** Text only. The JSON for Modular Arms is written by tools/generate_modular_arms.py. */
final class ModularArmsData implements FeatureData {
    @Override
    public void lang(BiConsumer<String, String> add) {
        ModularArmsHooks.PART_MATERIALS.forEach(m -> add.accept("material.aetherworks." + m.id, m.displayName));

        add.accept("trait.aetherworks.aetheric", "Aetheric");
        add.accept("trait.aetherworks.aetheric.desc", "Repairs %s durability per level every %s seconds while within %s blocks of an aether node.");
        add.accept("trait.aetherworks.voidbound", "Voidbound");
        add.accept("trait.aetherworks.voidbound.desc", "+%s damage, plus %s of the hit's damage, per level against corrupted creatures.");

        add.accept("pack.aetherworks.modulararms.cast_only", "Aetherworks: cast Tier 2 parts");
        add.accept("pack.aetherworks.modulararms.part_builder", "Aetherworks: Tier 2 parts");
        add.accept("pack.aetherworks.modulararms.armour", "Aetherworks: armour traits");
        add.accept("pack.aetherworks.modulararms.power", "Aetherworks: battery traits");
        add.accept("pack.aetherworks.modulararms.arcana", "Aetherworks: arcane traits");
        add.accept("pack.aetherworks.modulararms.trinkets", "Aetherworks: trinket traits");

        add.accept("manual.aetherworks.metals.title", "Aetherworks Metals");
        add.accept("manual.aetherworks.metals.1", "Lead, bronze, nickel, brass, silver, invar and electrum make early parts. Bronze lasts longer than iron, and electrum mines very quickly but wears out soon.");
        add.accept("manual.aetherworks.metals.2", "Aetherium sits between iron and diamond. Steel is a match for diamond, and voidsteel for netherite.");
        add.accept("manual.aetherworks.metals.3", "Titanium is light and quick, tungsten hits hard but slowly, and stainless steel and hushsteel last longer than steel. Starbrass mines faster than any of them, and emberbronze sits between iron and steel.");
        add.accept("manual.aetherworks.metals.4", "Cobalt mines as quickly as electrum and lasts far longer. Hallowbrass is almost as quick. Murkite, dusksilver, hallowbrass and murksteel can mine whatever netherite can, and murksteel lasts longest.");
        add.accept("manual.aetherworks.metals.5", "Iridium and superalloy last longer than murksteel, and dawnsteel longer still. Empyrium and ascendium mine fastest of all. Ascendium hits hardest and lasts longest, but empyrium takes enchantments better.");
        add.accept("manual.aetherworks.metals.6", "Tin, zinc and aluminium are too soft for parts. Use them in alloys.");
        add.accept("manual.aetherworks.traits.title", "Aether Traits");
        add.accept("manual.aetherworks.traits.1", "Aetheric (aetherium, starbrass and empyrium): repairs itself while you carry it near an aether node.");
        add.accept("manual.aetherworks.traits.2", "Voidbound (voidsteel, murksteel and ascendium): hits corrupted creatures harder.");
        add.accept("manual.aetherworks.smeltery.title", "Aetherworks and the Smeltery");
        add.accept("manual.aetherworks.smeltery.1", "Every metal that makes parts can be melted and cast. Raw ore gives two ingots, like the Crusher. Slurry and acid still give more.");
        add.accept("manual.aetherworks.smeltery.2", "Alloys: 3 copper + 1 tin makes bronze, 3 copper + 1 zinc makes brass, 2 iron + 1 nickel makes invar, and 1 gold + 1 silver makes electrum.");
        add.accept("manual.aetherworks.smeltery.3", "Steel, voidsteel, hushsteel, murksteel, dawnsteel and ascendium can be melted here, but only the Aether Forge can make them. Titanium, tungsten, murkite, iridium and empyrium melt as ingots, not as ore or dust.");
        add.accept("manual.aetherworks.smeltery.4", "Liquid Aether is a fuel. It lasts twice as long as lava. Fluid pipes connect to Seared Tanks and Drains; use a wrench to set a pipe to extract.");
        add.accept("manual.aetherworks.smeltery.cast_only", "Parts of aetherium, steel, voidsteel and the newer metals must be cast. The Part Builder cannot shape them.");
        add.accept("manual.aetherworks.power.title", "Sharing Power");
        add.accept("manual.aetherworks.power.1", "Aether and FE are the same thing. Put an Aether Conduit against a Fuel Generator or Solar Panel to carry its power to your machines.");
        add.accept("manual.aetherworks.power.2", "Conduits feed anything else that runs on FE too, such as the Vault and the Void Miner.");
    }
}
