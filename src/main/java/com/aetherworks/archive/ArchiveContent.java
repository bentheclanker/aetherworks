package com.aetherworks.archive;

import com.aetherworks.archive.block.AnnexBlockEntity;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import com.aetherworks.archive.block.ConnectorBlock;
import com.aetherworks.archive.block.ConnectorMenu;
import com.aetherworks.archive.block.DispatcherBlockEntity;
import com.aetherworks.archive.block.FilterMenu;
import com.aetherworks.archive.block.FilterPayload;
import com.aetherworks.archive.block.HeartBlock;
import com.aetherworks.archive.block.HeartBlockEntity;
import com.aetherworks.archive.block.HeartItem;
import com.aetherworks.archive.block.HeartMenu;
import com.aetherworks.archive.block.IntakeBlockEntity;
import com.aetherworks.archive.block.ShelfBlock;
import com.aetherworks.archive.block.ShelfBlockEntity;
import com.aetherworks.archive.block.ShelfMenu;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** Registers the parts of an archive that store things: Heart, Shelf, memory crystals, Intake, Dispatcher and Annex. Called from the mod constructor, before the shared registers are attached. */
public final class ArchiveContent {
    /** It carries the jobs of its archive, so any tool gets it back and no common explosion breaks it. */
    public static final DeferredBlock<HeartBlock> HEART = ModBlocks.BLOCKS.registerBlock("archive_heart", HeartBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
            .strength(4f, 1200f).sound(SoundType.METAL).lightLevel(s -> s.getValue(HeartBlock.LIT) ? 10 : 0));
    public static final DeferredItem<HeartItem> HEART_ITEM = ModItems.ITEMS.registerItem("archive_heart", p -> new HeartItem(HEART.get(), p), new Item.Properties().fireResistant());
    public static final DeferredBlock<ShelfBlock> SHELF = ModBlocks.withItem("archive_shelf", ShelfBlock::new, ModBlocks.metal());

    public static final DeferredItem<CellItem> CRYSTAL_4K = items("memory_crystal_4k", 4_096, 64, 1), CRYSTAL_32K = items("memory_crystal_32k", 32_768, 64, 2),
            CRYSTAL_262K = items("memory_crystal_262k", 262_144, 96, 3), CRYSTAL_2M = items("memory_crystal_2m", 2_097_152, 128, 4);
    /** Kinds of fluid that fit one crystal. */
    private static final int FLUIDS = 8;
    public static final DeferredItem<CellItem> FLUID_64 = fluids("fluid_crystal_64", 64, 1), FLUID_512 = fluids("fluid_crystal_512", 512, 2),
            FLUID_4K = fluids("fluid_crystal_4k", 4_096, 3), FLUID_32K = fluids("fluid_crystal_32k", 32_768, 4);
    /** Smallest first. */
    public static final List<DeferredItem<CellItem>> ITEM_CRYSTALS = List.of(CRYSTAL_4K, CRYSTAL_32K, CRYSTAL_262K, CRYSTAL_2M), FLUID_CRYSTALS = List.of(FLUID_64, FLUID_512, FLUID_4K, FLUID_32K);

    public static final DeferredBlock<ConnectorBlock> INTAKE = connector("archive_intake", () -> ArchiveContent.INTAKE_BE.get()),
            DISPATCHER = connector("archive_dispatcher", () -> ArchiveContent.DISPATCHER_BE.get()), ANNEX = connector("archive_annex", () -> ArchiveContent.ANNEX_BE.get());

    public static final Supplier<BlockEntityType<HeartBlockEntity>> HEART_BE = ModContent.BLOCK_ENTITIES.register("archive_heart",
            () -> BlockEntityType.Builder.of(HeartBlockEntity::new, HEART.get()).build(null));
    public static final Supplier<BlockEntityType<ShelfBlockEntity>> SHELF_BE = ModContent.BLOCK_ENTITIES.register("archive_shelf",
            () -> BlockEntityType.Builder.of(ShelfBlockEntity::new, SHELF.get()).build(null));
    public static final Supplier<BlockEntityType<IntakeBlockEntity>> INTAKE_BE = ModContent.BLOCK_ENTITIES.register("archive_intake",
            () -> BlockEntityType.Builder.of(IntakeBlockEntity::new, INTAKE.get()).build(null));
    public static final Supplier<BlockEntityType<DispatcherBlockEntity>> DISPATCHER_BE = ModContent.BLOCK_ENTITIES.register("archive_dispatcher",
            () -> BlockEntityType.Builder.of(DispatcherBlockEntity::new, DISPATCHER.get()).build(null));
    public static final Supplier<BlockEntityType<AnnexBlockEntity>> ANNEX_BE = ModContent.BLOCK_ENTITIES.register("archive_annex",
            () -> BlockEntityType.Builder.of(AnnexBlockEntity::new, ANNEX.get()).build(null));

    public static final Supplier<MenuType<HeartMenu>> HEART_MENU = ModContent.MENUS.register("archive_heart", () -> IMenuTypeExtension.create(HeartMenu::fromNetwork));
    public static final Supplier<MenuType<ShelfMenu>> SHELF_MENU = ModContent.MENUS.register("archive_shelf", () -> IMenuTypeExtension.create(ShelfMenu::fromNetwork));
    public static final Supplier<MenuType<ConnectorMenu>> CONNECTOR_MENU = ModContent.MENUS.register("archive_connector", () -> IMenuTypeExtension.create(ConnectorMenu::fromNetwork));

    /** On memory crystals that were used. */
    public static final Supplier<DataComponentType<CellLink>> CELL_LINK = ModContent.COMPONENTS.registerComponentType("memory_crystal",
            b -> b.persistent(CellLink.CODEC).networkSynchronized(CellLink.STREAM_CODEC));
    /** On the item of a Heart that stood somewhere. */
    public static final Supplier<DataComponentType<UUID>> HEART_ID = ModContent.COMPONENTS.registerComponentType("archive",
            b -> b.persistent(UUIDUtil.CODEC).networkSynchronized(UUIDUtil.STREAM_CODEC));

    private static DeferredItem<CellItem> items(String id, long items, int kinds, int upkeep) {
        return ModItems.ITEMS.registerItem(id, p -> new CellItem(false, items, kinds, upkeep, p), new Item.Properties().fireResistant());
    }

    private static DeferredItem<CellItem> fluids(String id, long buckets, int upkeep) {
        return ModItems.ITEMS.registerItem(id, p -> new CellItem(true, buckets * FluidType.BUCKET_VOLUME, FLUIDS, upkeep, p), new Item.Properties().fireResistant());
    }

    private static DeferredBlock<ConnectorBlock> connector(String id, Supplier<? extends BlockEntityType<? extends com.aetherworks.archive.block.ConnectorBlockEntity>> type) {
        return ModBlocks.withItem(id, p -> new ConnectorBlock(type, p), ModBlocks.metal());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ArchiveContent::capabilities);
        modBus.addListener(ArchiveContent::payloads);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, HEART_BE.get(), (heart, side) -> heart.energy());
        for (var type : List.of(SHELF_BE, INTAKE_BE, DISPATCHER_BE, ANNEX_BE))
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type.get(), (device, side) -> ArchiveBlockEntity.NO_ENERGY);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(FilterPayload.TYPE, FilterPayload.CODEC, FilterMenu::handle);
    }

    private ArchiveContent() {}
}
