package com.aetherworks.archive.craft;

import com.aetherworks.archive.Archive;
import com.aetherworks.archive.JobBoard;
import com.aetherworks.archive.block.ArchiveBlockEntity;
import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler;
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;
import java.util.function.Supplier;

/** Registers autocrafting: blueprints, Foreman, Assembler and Planning Core. Called from the mod constructor, before the shared registers are attached. */
public final class CraftContent {
    /** The step that is given for the first finished order. */
    public static final String DELEGATION = "delegation";

    /** What a blueprint tells. Absent on a blank one. */
    public static final Supplier<DataComponentType<BlueprintData>> BLUEPRINT_DATA = ModContent.COMPONENTS.registerComponentType("blueprint",
            b -> b.persistent(BlueprintData.CODEC).networkSynchronized(BlueprintData.STREAM_CODEC));

    public static final DeferredItem<BlueprintItem> BLUEPRINT = ModItems.ITEMS.registerItem("blueprint", BlueprintItem::new, new Item.Properties());

    public static final DeferredBlock<MakerBlock> FOREMAN = maker("archive_foreman", () -> CraftContent.FOREMAN_BE.get()), ASSEMBLER = maker("archive_assembler", () -> CraftContent.ASSEMBLER_BE.get());
    public static final DeferredBlock<PlanningCoreBlock> PLANNING_CORE = ModBlocks.withItem("planning_core", PlanningCoreBlock::new, ModBlocks.metal().lightLevel(s -> 5));

    public static final Supplier<BlockEntityType<ForemanBlockEntity>> FOREMAN_BE = ModContent.BLOCK_ENTITIES.register("archive_foreman",
            () -> BlockEntityType.Builder.of(ForemanBlockEntity::new, FOREMAN.get()).build(null));
    public static final Supplier<BlockEntityType<AssemblerBlockEntity>> ASSEMBLER_BE = ModContent.BLOCK_ENTITIES.register("archive_assembler",
            () -> BlockEntityType.Builder.of(AssemblerBlockEntity::new, ASSEMBLER.get()).build(null));
    public static final Supplier<BlockEntityType<PlanningCoreBlockEntity>> PLANNING_CORE_BE = ModContent.BLOCK_ENTITIES.register("planning_core",
            () -> BlockEntityType.Builder.of(PlanningCoreBlockEntity::new, PLANNING_CORE.get()).build(null));

    public static final Supplier<MenuType<MakerMenu>> MAKER_MENU = ModContent.MENUS.register("archive_maker", () -> IMenuTypeExtension.create(MakerMenu::fromNetwork));

    private static DeferredBlock<MakerBlock> maker(String id, Supplier<? extends BlockEntityType<? extends MakerBlockEntity>> type) {
        return ModBlocks.withItem(id, p -> new MakerBlock(type, p), ModBlocks.metal().lightLevel(s -> s.getValue(MakerBlock.LIT) ? 8 : 0));
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(CraftContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (var type : List.of(FOREMAN_BE, ASSEMBLER_BE, PLANNING_CORE_BE)) event.registerBlockEntity(CoreEnergy.BLOCK, type.get(), (device, side) -> ArchiveBlockEntity.NO_ENERGY);
        // Holds nothing, but conduits for items and fluids show that they are joined to it.
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FOREMAN_BE.get(), (foreman, side) -> EmptyItemHandler.INSTANCE);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, FOREMAN_BE.get(), (foreman, side) -> EmptyFluidHandler.INSTANCE);
    }

    /** The jobs of an archive, loaded by its id. A Heart asks for this once when it starts, and then ticks it. */
    public static JobBoard board(Archive archive) {
        return JobData.of(archive);
    }

    private CraftContent() {}
}
