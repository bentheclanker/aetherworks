package com.aetherworks.datagen;

import com.aetherworks.entity.EntityContent;
import com.aetherworks.material.AetherMaterial;
import com.aetherworks.material.Form;
import com.aetherworks.node.Essence;
import com.aetherworks.registry.MaterialItems;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.Tags;

import java.util.List;
import java.util.function.BiConsumer;

final class EntityData implements FeatureData {
    @Override
    public void itemModels(ItemModelProvider p) {
        p.spawnEggItem(EntityContent.THRALL_EGG.get());
        p.spawnEggItem(EntityContent.SHARDLING_EGG.get());
        p.spawnEggItem(EntityContent.ENGINEER_EGG.get());
    }

    @Override
    public void lang(BiConsumer<String, String> add) {
        String[][] mobs = {{"aether_thrall", "Aether Thrall"}, {"shardling", "Shardling"}, {"hollow_engineer", "The Hollow Engineer"}};
        for (String[] mob : mobs) {
            add.accept("entity.aetherworks." + mob[0], mob[1]);
            add.accept("item.aetherworks." + mob[0] + "_spawn_egg", mob[1].replace("The ", "") + " Spawn Egg");
        }
        add.accept("entity.aetherworks.aether_bolt", "Aether Bolt");
        add.accept("death.attack.aetherworks.aether_bolt", "%1$s was blasted by %2$s");
        add.accept("death.attack.aetherworks.aether_bolt.player", "%1$s was blasted by an aether bolt while fighting %2$s");
        add.accept("death.attack.aetherworks.aether_bolt.item", "%1$s was blasted by %2$s using %3$s");
    }

    @Override
    public void tags(TagSink tags) {
        // Lets Projectile Protection work.
        tags.damageType(DamageTypeTags.IS_PROJECTILE, List.of(EntityContent.AETHER_BOLT_DAMAGE));
        EntityType<?> thrall = EntityContent.THRALL.get(), shardling = EntityContent.SHARDLING.get(), engineer = EntityContent.HOLLOW_ENGINEER.get();
        tags.entity(EntityContent.CORRUPTED, thrall, shardling, engineer);
        tags.entity(EntityTypeTags.CAN_BREATHE_UNDER_WATER, thrall, shardling, engineer);
        tags.entity(EntityTypeTags.FREEZE_IMMUNE_ENTITY_TYPES, engineer);
        tags.entity(Tags.EntityTypes.BOSSES, engineer);
    }

    @Override
    public void damageTypes(BootstrapContext<DamageType> c) {
        c.register(EntityContent.AETHER_BOLT_DAMAGE, new DamageType("aetherworks.aether_bolt", 0.1f));
    }

    @Override
    public void entityLoot(BiConsumer<EntityType<?>, LootTable.Builder> add, HolderLookup.Provider registries) {
        Item nugget = MaterialItems.item(AetherMaterial.AETHERIUM, Form.NUGGET);
        var looting = UniformGenerator.between(0, 1);
        add.accept(EntityContent.THRALL.get(), LootTable.lootTable()
                .withPool(shards(1).when(LootItemRandomChanceCondition.randomChance(0.6f)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(nugget)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 2)))
                        .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, looting)))));
        add.accept(EntityContent.SHARDLING.get(), LootTable.lootTable()
                .withPool(shards(1).when(LootItemRandomChanceCondition.randomChance(0.4f)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(nugget)
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(0, 1)))
                        .apply(EnchantedCountIncreaseFunction.lootingMultiplier(registries, looting)))));
        // Exactly one core, whatever the weapon or killer.
        add.accept(EntityContent.HOLLOW_ENGINEER.get(), LootTable.lootTable()
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(ModItems.HOLLOW_CORE)))
                .withPool(LootPool.lootPool().add(LootItem.lootTableItem(MaterialItems.item(AetherMaterial.VOIDSTEEL, Form.INGOT))
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(3, 5)))))
                .withPool(shards(8)));
    }

    /** Each roll gives one shard of a random essence. */
    private static LootPool.Builder shards(int rolls) {
        var pool = LootPool.lootPool().setRolls(ConstantValue.exactly(rolls));
        for (Essence essence : Essence.values()) pool.add(LootItem.lootTableItem(ModItems.essenceShard(essence)));
        return pool;
    }
}
