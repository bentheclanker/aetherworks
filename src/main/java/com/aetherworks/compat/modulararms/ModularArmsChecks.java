package com.aetherworks.compat.modulararms;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.registry.MaterialItems;
import dev.modulararms.effect.Params;
import dev.modulararms.effect.Trait;
import dev.modulararms.effect.Traits;
import dev.modulararms.material.Materials;
import dev.modulararms.material.MiningTier;
import dev.modulararms.material.WeaponMaterial;
import dev.modulararms.weapon.ModularWeaponItem;
import dev.modulararms.weapon.WeaponType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.Map;

/**
 * Bodies of the game tests that need Modular Arms classes. They are not in the test class itself,
 * because the test runner inspects that class even when Modular Arms is missing.
 */
public final class ModularArmsChecks {
    public static void materials(GameTestHelper helper) {
        for (AetherMaterial metal : ModularArmsHooks.PART_MATERIALS) {
            helper.assertTrue(Materials.exists(id(metal)), metal + " is not a tool material");
            WeaponMaterial material = Materials.get(id(metal));
            helper.assertTrue(material.matches(new ItemStack(MaterialItems.item(metal, Form.INGOT))), metal + " parts cannot be made from its ingot");
            helper.assertTrue(material.trait().trait() != Traits.NONE, metal + " has no trait");
            helper.assertValueEqual(material.color(), metal.color, metal + " colour");
            helper.assertValueEqual(material.partBuilder(), metal.tier < 2 || !ModularArmsHooks.castOnly(), metal + " in the Part Builder");
        }
        long ours = Materials.all().stream().filter(m -> m.id().getNamespace().equals(Aetherworks.MODID)).count();
        helper.assertValueEqual(ours, (long) ModularArmsHooks.PART_MATERIALS.size(), "number of Aetherworks tool materials");

        WeaponMaterial steel = Materials.get("aetherworks:steel");
        helper.assertValueEqual(steel.durability(), 950, "steel durability");
        helper.assertValueEqual(steel.attack(), 4f, "steel attack");
        helper.assertValueEqual(steel.harvestTier(), MiningTier.DIAMOND, "steel harvest tier");
        // Each later metal is best at something: the lightest, the hardest, the toughest and the fastest.
        WeaponMaterial tungsten = Materials.get("aetherworks:tungsten");
        helper.assertTrue(tungsten.attack() > steel.attack() && tungsten.attack() < Materials.get("aetherworks:voidsteel").attack(), "tungsten should hit harder than steel, but not than voidsteel");
        for (String tougher : List.of("tungsten", "stainless_steel", "hushsteel"))
            helper.assertTrue(Materials.get("aetherworks:" + tougher).durability() > steel.durability(), tougher + " should last longer than steel");
        for (String softer : List.of("titanium", "starbrass", "emberbronze"))
            helper.assertTrue(Materials.get("aetherworks:" + softer).durability() < steel.durability(), softer + " should not last as long as steel");
        WeaponMaterial ascendium = Materials.get("aetherworks:ascendium");
        for (AetherMaterial metal : ModularArmsHooks.PART_MATERIALS) {
            WeaponMaterial other = Materials.get(id(metal));
            helper.assertTrue(other == ascendium || other.durability() < ascendium.durability() && other.attack() < ascendium.attack(), metal + " is as strong as ascendium");
            if (metal.isAscendanceAge()) helper.assertValueEqual(other.harvestTier(), MiningTier.NETHERITE, metal + " harvest tier");
        }
        for (String tougher : List.of("iridium", "superalloy", "dawnsteel"))
            helper.assertTrue(Materials.get("aetherworks:" + tougher).durability() > Materials.get("aetherworks:murksteel").durability(), tougher + " should last longer than murksteel");
        int aetherium = Materials.get("aetherworks:aetherium").durability();
        helper.assertTrue(aetherium > Materials.get("iron").durability() && aetherium < Materials.get("diamond").durability(),
                "aetherium should last longer than iron but not as long as diamond");
        helper.succeed();
    }

    public static void traits(GameTestHelper helper) {
        helper.assertTrue(Materials.get("aetherworks:aetherium").trait().trait() == ModularArmsTraits.AETHERIC, "aetherium is not Aetheric");
        helper.assertTrue(Materials.get("aetherworks:voidsteel").trait().trait() == ModularArmsTraits.VOIDBOUND, "voidsteel is not Voidbound");
        helper.assertTrue(Materials.get("aetherworks:starbrass").trait().trait() == ModularArmsTraits.AETHERIC, "starbrass is not Aetheric");
        Map.of("modulararms_armour", "armor", ModularArmsHooks.POWER, "energy", "modulararms_arcana", "arcane", "modulararms_trinkets", "trinket").forEach((module, group) -> {
            boolean loaded = ModList.get().isLoaded(module);
            for (AetherMaterial metal : ModularArmsHooks.PART_MATERIALS)
                helper.assertValueEqual(Materials.get(id(metal)).traitFor(group).trait() != Traits.NONE, loaded, metal + " has a trait for " + module);
        });
        helper.succeed();
    }

    /** A carried aetherium dagger next to a node repairs itself; the same trait does nothing when the node is out of range. */
    public static void aethericRepairsNearNode(GameTestHelper helper) {
        BlockPos node = new BlockPos(4, 2, 4);
        helper.setBlock(node, BuiltInRegistries.BLOCK.get(Aetherworks.id("aether_node")));
        // An armour stand is a holder that a badly behaved node cannot hurt or drag away.
        Entity near = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(6, 1, 4)), far = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(0, 1, 0));
        String aetherium = id(AetherMaterial.AETHERIUM);
        ItemStack dagger = ModularWeaponItem.build(WeaponType.DAGGER, List.of(aetherium, aetherium));
        ItemStack unused = dagger.copy();
        dagger.setDamageValue(50);
        unused.setDamageValue(50);
        Trait trait = ModularArmsTraits.AETHERIC;
        Params shortRange = new Params(Map.of("repair", 1f, "seconds", 0.05f, "range", 2f));
        helper.onEachTick(() -> {
            dagger.getItem().inventoryTick(dagger, helper.getLevel(), near, 0, true);
            trait.inventoryTick(unused, 1, shortRange, helper.getLevel(), far);
        });
        helper.runAfterDelay(100, () -> {
            int repaired = 50 - dagger.getDamageValue();
            helper.assertTrue(repaired > 0, "the dagger was not repaired near a node");
            helper.assertTrue(repaired <= 6, "the dagger repaired " + repaired + " in 5 seconds, which is not slow");
            helper.assertValueEqual(unused.getDamageValue(), 50, "damage of an item with no node in range");
            helper.succeed();
        });
    }

    public static void voidboundHurtsOnlyCorrupted(GameTestHelper helper) {
        Trait trait = ModularArmsTraits.VOIDBOUND;
        var source = helper.getLevel().damageSources().generic();
        Entity cow = EntityType.COW.create(helper.getLevel());
        helper.assertValueEqual(trait.bonusDamage(ItemStack.EMPTY, 1, trait.defaultParams(), cow, 10, source), 0f, "bonus against a cow");

        EntityType<?> thrallType = BuiltInRegistries.ENTITY_TYPE.get(Aetherworks.id("aether_thrall"));
        helper.assertTrue(thrallType.is(ModularArmsTraits.CORRUPTED), "aether thralls are not tagged as corrupted");
        Entity thrall = thrallType.create(helper.getLevel());
        helper.assertValueEqual(trait.bonusDamage(ItemStack.EMPTY, 1, trait.defaultParams(), thrall, 10, source), 3f, "bonus at level 1");
        helper.assertValueEqual(trait.bonusDamage(ItemStack.EMPTY, 2, trait.defaultParams(), thrall, 10, source), 6f, "bonus at level 2");
        helper.succeed();
    }

    static String id(AetherMaterial metal) {
        return Aetherworks.MODID + ":" + metal.id;
    }

    private ModularArmsChecks() {}
}
