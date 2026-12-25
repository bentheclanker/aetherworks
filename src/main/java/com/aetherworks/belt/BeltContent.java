package com.aetherworks.belt;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

/** Conveyor belts, loaders, splitters and sorters. */
public final class BeltContent {
    /** What the surface of a simple belt can be made of. */
    public static final TagKey<Item> BELT_MATERIAL = TagKey.create(Registries.ITEM, Aetherworks.id("belt_material"));

    public static final DeferredBlock<BeltBlock> BELT = belt("conveyor_belt", BeltBlock.SPEED), FAST_BELT = belt("fast_conveyor_belt", BeltBlock.FAST);
    public static final DeferredBlock<LoaderBlock> LOADER = ModBlocks.withItem("belt_loader", LoaderBlock::new, ModBlocks.metal());
    public static final DeferredBlock<BeltDeviceBlock> SPLITTER = ModBlocks.withItem("belt_splitter", p -> new BeltDeviceBlock(false, p), low());
    public static final DeferredBlock<BeltDeviceBlock> SORTER = ModBlocks.withItem("belt_sorter", p -> new BeltDeviceBlock(true, p), low());

    public static final Supplier<BlockEntityType<BeltBlockEntity>> BELT_BE = ModContent.BLOCK_ENTITIES.register("conveyor_belt",
            () -> BlockEntityType.Builder.<BeltBlockEntity>of(BeltBlockEntity::new, BELT.get(), FAST_BELT.get()).build(null));
    public static final Supplier<BlockEntityType<DeviceBlockEntity>> DEVICE_BE = ModContent.BLOCK_ENTITIES.register("belt_device",
            () -> BlockEntityType.Builder.of(DeviceBlockEntity::new, SPLITTER.get(), SORTER.get()).build(null));
    public static final Supplier<BlockEntityType<LoaderBlockEntity>> LOADER_BE = ModContent.BLOCK_ENTITIES.register("belt_loader",
            () -> BlockEntityType.Builder.of(LoaderBlockEntity::new, LOADER.get()).build(null));

    public static final Supplier<MenuType<LoaderMenu>> LOADER_MENU = ModContent.MENUS.register("belt_loader", () -> IMenuTypeExtension.create(LoaderMenu::fromNetwork));
    public static final Supplier<MenuType<SorterMenu>> SORTER_MENU = ModContent.MENUS.register("belt_sorter", () -> IMenuTypeExtension.create(SorterMenu::fromNetwork));

    private static BlockBehaviour.Properties low() {
        // Solid, or water would wash it away.
        return ModBlocks.metal().strength(1.5f, 4f).noOcclusion().forceSolidOn();
    }

    private static DeferredBlock<BeltBlock> belt(String id, int speed) {
        DeferredBlock<BeltBlock> block = ModBlocks.BLOCKS.registerBlock(id, p -> new BeltBlock(speed, p), low());
        ModItems.ITEMS.registerItem(id, p -> new BeltItem(block.get(), p));
        return block;
    }

    /** Called once, before the registers are attached. */
    public static void register(IEventBus modBus) {
        modBus.addListener(BeltContent::capabilities);
        modBus.addListener(BeltContent::payloads);
    }

    /** Only loaders take items from pipes. A pipe laid along a belt would otherwise join every piece of it and pour its items there. */
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LOADER_BE.get(), LoaderBlockEntity::itemView);
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(BeltEventsPayload.TYPE, BeltEventsPayload.CODEC, BeltEventsPayload::handle)
                .playToServer(GhostSlotPayload.TYPE, GhostSlotPayload.CODEC, GhostMenu::handle);
    }

    private BeltContent() {}
}
