package com.aetherworks.archive.menu;

import com.aetherworks.Aetherworks;
import com.aetherworks.archive.Amount;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import com.aetherworks.equipment.EquipmentContent;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.energy.ComponentEnergyStorage;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/** Registers both desks, the Pocket Archive, and their menus and packets. Called from the mod constructor, before the shared registers are attached. */
public final class DeskContent {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Aetherworks.MODID);

    public static final DeferredBlock<DeskBlock> DESK = desk("archive_desk", () -> DeskContent.DESK_BE.get()),
            CRAFTING_DESK = desk("crafting_archive_desk", () -> DeskContent.CRAFTING_DESK_BE.get());
    public static final DeferredItem<PocketArchiveItem> POCKET_ARCHIVE = ModItems.ITEMS.registerItem("pocket_archive", PocketArchiveItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> BROADCAST_UPGRADE = ModItems.ITEMS.registerSimpleItem("broadcast_upgrade");

    public static final Supplier<BlockEntityType<DeskBlockEntity>> DESK_BE = ModContent.BLOCK_ENTITIES.register("archive_desk",
            () -> BlockEntityType.Builder.<DeskBlockEntity>of(DeskBlockEntity::new, DESK.get()).build(null));
    public static final Supplier<BlockEntityType<CraftingDeskBlockEntity>> CRAFTING_DESK_BE = ModContent.BLOCK_ENTITIES.register("crafting_archive_desk",
            () -> BlockEntityType.Builder.of(CraftingDeskBlockEntity::new, CRAFTING_DESK.get()).build(null));

    public static final Supplier<MenuType<TerminalMenu>> DESK_MENU = terminal("archive_desk", () -> DeskContent.DESK_MENU.get()),
            POCKET_MENU = terminal("pocket_archive", () -> DeskContent.POCKET_MENU.get());
    public static final Supplier<MenuType<CraftingDeskMenu>> CRAFTING_DESK_MENU = ModContent.MENUS.register("crafting_archive_desk", () -> IMenuTypeExtension.create(CraftingDeskMenu::fromNetwork));

    /** The archive that a Pocket Archive belongs to. */
    public static final Supplier<DataComponentType<ArchiveLink>> LINK = ModContent.COMPONENTS.registerComponentType("archive_link",
            b -> b.persistent(ArchiveLink.CODEC).networkSynchronized(ArchiveLink.STREAM_CODEC));
    /** On a Pocket Archive with a Broadcast Upgrade. */
    public static final Supplier<DataComponentType<Boolean>> BROADCAST = ModContent.COMPONENTS.registerComponentType("broadcasting",
            b -> b.persistent(Codec.BOOL).networkSynchronized(ByteBufCodecs.BOOL));

    /** How a player likes the list. */
    public static final Supplier<AttachmentType<DeskSettings>> SETTINGS = ATTACHMENTS.register("desk_settings",
            () -> AttachmentType.builder(() -> DeskSettings.DEFAULT).serialize(DeskSettings.CODEC).copyOnDeath().build());
    /** Fluids that came out of an archive and fitted nowhere. They go back as soon as there is room. */
    static final Supplier<AttachmentType<List<Amount>>> OWED = ATTACHMENTS.register("desk_rest",
            () -> AttachmentType.<List<Amount>>builder(() -> List.of()).serialize(Amount.CODEC.listOf()).copyOnDeath().build());

    private static DeferredBlock<DeskBlock> desk(String id, Supplier<BlockEntityType<? extends DeskBlockEntity>> type) {
        return ModBlocks.withItem(id, p -> new DeskBlock(type, p), ModBlocks.metal().lightLevel(s -> s.getValue(DeskBlock.LIT) ? 7 : 0));
    }

    private static Supplier<MenuType<TerminalMenu>> terminal(String id, Supplier<MenuType<TerminalMenu>> self) {
        return ModContent.MENUS.register(id, () -> IMenuTypeExtension.create((window, inventory, buffer) -> TerminalMenu.fromNetwork(self.get(), window, inventory, buffer)));
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        modBus.addListener(DeskContent::capabilities);
        modBus.addListener(DeskContent::payloads);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (var type : List.of(DESK_BE.get(), CRAFTING_DESK_BE.get()))
            event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, type, (desk, side) -> ArchiveBlockEntity.NO_ENERGY);
        event.registerItem(Capabilities.EnergyStorage.ITEM, (stack, context) -> new ComponentEnergyStorage(stack, EquipmentContent.STORED_AETHER.get(),
                PocketArchiveItem.CAPACITY, PocketArchiveItem.CHARGE_RATE, PocketArchiveItem.CAPACITY), POCKET_ARCHIVE.get());
    }

    private static void payloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(DeskUpdate.TYPE, DeskUpdate.CODEC, DeskUpdate::handle)
                .playToServer(DeskAction.TYPE, DeskAction.CODEC, DeskAction::handle)
                .playToServer(DeskSettings.TYPE, DeskSettings.STREAM_CODEC, DeskSettings::handle)
                .playToServer(RecipePayload.TYPE, RecipePayload.CODEC, RecipePayload::handle)
                .playToServer(WritePayload.TYPE, WritePayload.CODEC, WritePayload::handle)
                .playToServer(OpenPocketPayload.TYPE, OpenPocketPayload.CODEC, OpenPocketPayload::handle);
    }

    private DeskContent() {}
}
