package com.aetherworks.entity.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Unfinished and its helpers. */
public final class FinaleMobContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Aetherworks.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Unfinished>> UNFINISHED = register("unfinished",
            EntityType.Builder.of(Unfinished::new, MobCategory.MONSTER).sized(4.4f, 9f).eyeHeight(7.2f).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<UnfinishedHand>> UNFINISHED_HAND = register("godhand",
            EntityType.Builder.of(UnfinishedHand::new, MobCategory.MONSTER).sized(2.2f, 2.2f).eyeHeight(1.1f).clientTrackingRange(10).updateInterval(1).fireImmune());
    /** Never saved: it falls within a second or two. */
    public static final DeferredHolder<EntityType<?>, EntityType<FallingPlate>> FALLING_PLATE = register("falling_plate",
            EntityType.Builder.<FallingPlate>of(FallingPlate::new, MobCategory.MISC).sized(3f, 0.5f).clientTrackingRange(10).updateInterval(20).noSave().noSummon().fireImmune());

    public static final DeferredItem<DeferredSpawnEggItem> UNFINISHED_EGG = ModItems.ITEMS.registerItem("unfinished_spawn_egg", p -> new DeferredSpawnEggItem(UNFINISHED, 0xE4DCCB, 0x4FE3D0, p));

    /** Called by the FinaleContent class. */
    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        FinaleSounds.SOUNDS.register(modBus);
        modBus.addListener(FinaleMobContent::attributes);
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String id, EntityType.Builder<T> builder) {
        return ENTITIES.register(id, () -> builder.build(Aetherworks.id(id).toString()));
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(UNFINISHED.get(), Unfinished.createAttributes().build());
        event.put(UNFINISHED_HAND.get(), UnfinishedHand.createAttributes().build());
    }

    private FinaleMobContent() {}
}
