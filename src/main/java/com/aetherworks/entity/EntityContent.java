package com.aetherworks.entity;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Registers the mutated mobs, the boss and the aether bolt. */
public final class EntityContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Aetherworks.MODID);

    /** Creatures made by corruption. Aether bolts fired by one never hit another. */
    public static final TagKey<EntityType<?>> CORRUPTED = TagKey.create(Registries.ENTITY_TYPE, Aetherworks.id("corrupted"));
    public static final ResourceKey<DamageType> AETHER_BOLT_DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Aetherworks.id("aether_bolt"));

    public static final DeferredHolder<EntityType<?>, EntityType<AetherThrall>> THRALL = register("aether_thrall",
            EntityType.Builder.of(AetherThrall::new, MobCategory.MONSTER).sized(0.6f, 1.95f).eyeHeight(1.74f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Shardling>> SHARDLING = register("shardling",
            EntityType.Builder.of(Shardling::new, MobCategory.MONSTER).sized(0.7f, 0.5f).eyeHeight(0.3f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<HollowEngineer>> HOLLOW_ENGINEER = register("hollow_engineer",
            EntityType.Builder.of(HollowEngineer::new, MobCategory.MONSTER).sized(1.4f, 3.3f).eyeHeight(2.8f).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<AetherBolt>> AETHER_BOLT = register("aether_bolt",
            EntityType.Builder.<AetherBolt>of(AetherBolt::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(6).updateInterval(2));

    public static final DeferredItem<DeferredSpawnEggItem> THRALL_EGG = egg(THRALL, 0x3B3550, 0x4FE3D0);
    public static final DeferredItem<DeferredSpawnEggItem> SHARDLING_EGG = egg(SHARDLING, 0x2C7F86, 0xBFFFF2);
    public static final DeferredItem<DeferredSpawnEggItem> ENGINEER_EGG = egg(HOLLOW_ENGINEER, 0xC9973B, 0x2B2F38);

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener(EntityContent::attributes);
        modBus.addListener(EntityContent::spawnPlacements);
    }

    private static <T extends net.minecraft.world.entity.Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String id, EntityType.Builder<T> builder) {
        return ENTITIES.register(id, () -> builder.build(Aetherworks.id(id).toString()));
    }

    private static <T extends Mob> DeferredItem<DeferredSpawnEggItem> egg(DeferredHolder<EntityType<?>, EntityType<T>> type, int shell, int spots) {
        Supplier<EntityType<T>> supplier = type;
        return ModItems.ITEMS.registerItem(type.getId().getPath() + "_spawn_egg", p -> new DeferredSpawnEggItem(supplier, shell, spots, p));
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(THRALL.get(), AetherThrall.createAttributes().build());
        event.put(SHARDLING.get(), Shardling.createAttributes().build());
        event.put(HOLLOW_ENGINEER.get(), HollowEngineer.createAttributes().build());
    }

    /** No biome spawns these. Corruption places them, by day as well as night, so light is not checked. */
    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        for (EntityType<? extends Monster> type : java.util.List.of(THRALL.get(), SHARDLING.get(), HOLLOW_ENGINEER.get())) placement(event, type);
    }

    private static <T extends Monster> void placement(RegisterSpawnPlacementsEvent event, EntityType<T> type) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkAnyLightMonsterSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private EntityContent() {}
}
