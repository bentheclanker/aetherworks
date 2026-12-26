package com.aetherworks.entity.tarnish;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Supplier;

/** Registers the creatures of the Tarnish and the Wellmaw. Called from the mod constructor, before the shared registers are attached. */
public final class TarnishMobContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Aetherworks.MODID);

    /** What rustlings eat when the settings let them, and what lampbacks are bred with. */
    public static final TagKey<Item> RUSTLING_FOOD = ItemTags.create(Aetherworks.id("rustling_food")), LAMPBACK_FOOD = ItemTags.create(Aetherworks.id("lampback_food"));

    public static final DeferredHolder<EntityType<?>, EntityType<Rustling>> RUSTLING = register("rustling",
            EntityType.Builder.of(Rustling::new, MobCategory.MONSTER).sized(0.65f, 0.5f).eyeHeight(0.3f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Slagwalker>> SLAGWALKER = register("slagwalker",
            EntityType.Builder.of(Slagwalker::new, MobCategory.MONSTER).sized(1.3f, 2.3f).eyeHeight(1.8f).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<Weeper>> WEEPER = register("weeper",
            EntityType.Builder.of(Weeper::new, MobCategory.MONSTER).sized(0.8f, 1.6f).eyeHeight(1.2f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Hushling>> HUSHLING = register("hushling",
            EntityType.Builder.of(Hushling::new, MobCategory.MONSTER).sized(0.9f, 2.3f).eyeHeight(1.9f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Lampback>> LAMPBACK = register("lampback",
            EntityType.Builder.of(Lampback::new, MobCategory.CREATURE).sized(1.2f, 1.4f).eyeHeight(0.9f).clientTrackingRange(10));
    public static final DeferredHolder<EntityType<?>, EntityType<Wellmaw>> WELLMAW = register("wellmaw",
            EntityType.Builder.of(Wellmaw::new, MobCategory.MONSTER).sized(4.2f, 5f).eyeHeight(3.1f).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<WellAnchor>> WELL_ANCHOR = register("well_anchor",
            EntityType.Builder.of(WellAnchor::new, MobCategory.MONSTER).sized(1.2f, 1.9f).eyeHeight(1f).clientTrackingRange(10).fireImmune());
    public static final DeferredHolder<EntityType<?>, EntityType<TarnBolt>> TARN_BOLT = register("tarn_bolt",
            EntityType.Builder.<TarnBolt>of(TarnBolt::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(6).updateInterval(2));

    public static final DeferredItem<DeferredSpawnEggItem> RUSTLING_EGG = egg(RUSTLING, 0x8A4B2E, 0xD9C27A), SLAGWALKER_EGG = egg(SLAGWALKER, 0x2E2A2C, 0xFF7A2A),
            WEEPER_EGG = egg(WEEPER, 0xE4DCE8, 0xB03AE0), HUSHLING_EGG = egg(HUSHLING, 0xCFC9C0, 0x3A343E), LAMPBACK_EGG = egg(LAMPBACK, 0x5B6B5A, 0xFFE38A),
            WELLMAW_EGG = egg(WELLMAW, 0x5A2A5A, 0xC9A69C);

    /** Dropped by the Wellmaw. The largest memory crystals are made with it. */
    public static final DeferredItem<Item> WELLBONE = ModItems.ITEMS.registerSimpleItem("wellbone");
    public static final DeferredItem<Item> WELL_OFFERING = ModItems.ITEMS.registerSimpleItem("well_offering", new Item.Properties().stacksTo(16).rarity(Rarity.RARE).fireResistant());

    /** Has no item: it belongs to its well. */
    public static final DeferredBlock<WellSealBlock> WELL_SEAL = ModBlocks.BLOCKS.registerBlock("well_seal", WellSealBlock::new,
            Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(-1f, 3_600_000f).noLootTable().noOcclusion().sound(SoundType.BONE_BLOCK).pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((s, l, p, t) -> false).lightLevel(s -> switch (s.getValue(WellSealBlock.STATE)) { case READY -> 7; case OFFERED -> 12; case AWAKE -> 10; case SPENT -> 0; }));
    public static final Supplier<BlockEntityType<WellSealBlockEntity>> WELL_SEAL_BE = ModContent.BLOCK_ENTITIES.register("well_seal",
            () -> BlockEntityType.Builder.of(WellSealBlockEntity::new, WELL_SEAL.get()).build(null));
    public static final DeferredBlock<TrophyBlock> WELLMAW_TROPHY = ModBlocks.withItem("wellmaw_trophy", TrophyBlock::new,
            Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(1.5f, 6f).noOcclusion().sound(SoundType.BONE_BLOCK).lightLevel(s -> 6).pushReaction(PushReaction.DESTROY));

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        TarnishSounds.SOUNDS.register(modBus);
        modBus.addListener(TarnishMobContent::attributes);
        modBus.addListener(TarnishMobContent::spawnPlacements);
        // After whoever may forbid it.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Hushling::blockBroken);
    }

    /** The hostile ones, without the boss and its anchors. */
    public static List<EntityType<? extends Monster>> hostile() {
        return List.of(RUSTLING.get(), SLAGWALKER.get(), WEEPER.get(), HUSHLING.get());
    }

    private static <T extends Entity> DeferredHolder<EntityType<?>, EntityType<T>> register(String id, EntityType.Builder<T> builder) {
        return ENTITIES.register(id, () -> builder.build(Aetherworks.id(id).toString()));
    }

    private static <T extends Mob> DeferredItem<DeferredSpawnEggItem> egg(DeferredHolder<EntityType<?>, EntityType<T>> type, int shell, int spots) {
        Supplier<EntityType<T>> supplier = type;
        return ModItems.ITEMS.registerItem(type.getId().getPath() + "_spawn_egg", p -> new DeferredSpawnEggItem(supplier, shell, spots, p));
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(RUSTLING.get(), Rustling.createAttributes().build());
        event.put(SLAGWALKER.get(), Slagwalker.createAttributes().build());
        event.put(WEEPER.get(), Weeper.createAttributes().build());
        event.put(HUSHLING.get(), Hushling.createAttributes().build());
        event.put(LAMPBACK.get(), Lampback.createAttributes().build());
        event.put(WELLMAW.get(), Wellmaw.createAttributes().build());
        event.put(WELL_ANCHOR.get(), WellAnchor.createAttributes().build());
    }

    /** Lamps keep the hostile ones off. */
    private static void spawnPlacements(RegisterSpawnPlacementsEvent event) {
        var ground = SpawnPlacementTypes.ON_GROUND;
        var surface = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        var replace = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        event.register(RUSTLING.get(), ground, surface, Rustling::canSpawn, replace);
        event.register(SLAGWALKER.get(), ground, surface, Monster::checkMonsterSpawnRules, replace);
        event.register(WEEPER.get(), ground, surface, Monster::checkMonsterSpawnRules, replace);
        event.register(HUSHLING.get(), ground, surface, Monster::checkMonsterSpawnRules, replace);
        event.register(LAMPBACK.get(), ground, surface, Lampback::canSpawn, replace);
    }

    private TarnishMobContent() {}
}
