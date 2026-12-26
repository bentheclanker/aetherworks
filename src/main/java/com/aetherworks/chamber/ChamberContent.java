package com.aetherworks.chamber;

import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.structure.AetherglassBlock;
import com.aetherworks.structure.PlantControllerBlock;
import com.aetherworks.structure.PortBlock;
import com.aetherworks.structure.StructureBlock;
import com.aetherworks.structure.StructureContent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

/** The Node Engineering Chamber and its parts. */
public final class ChamberContent {
    public static final DeferredBlock<PlantControllerBlock> CHAMBER = ModBlocks.withItem("node_chamber",
            p -> new PlantControllerBlock(() -> ChamberContent.CHAMBER_BE.get(), p), StructureContent.litPlating());
    public static final DeferredBlock<StructureBlock> CASING = ModBlocks.withItem("chamber_casing", StructureBlock::new, StructureContent.plating());
    public static final DeferredBlock<StructureBlock> FOCUS = ModBlocks.withItem("chamber_focus", StructureBlock::new, StructureContent.plating().lightLevel(s -> 7));
    public static final DeferredBlock<AetherglassBlock> WINDOW = ModBlocks.withItem("chamber_window", AetherglassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2f, 12f).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 3)
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<PortBlock> PORT = ModBlocks.withItem("chamber_port", PortBlock::new, StructureContent.litPlating());

    public static final Supplier<BlockEntityType<NodeChamberBlockEntity>> CHAMBER_BE = ModContent.BLOCK_ENTITIES.register("node_chamber",
            () -> BlockEntityType.Builder.of(NodeChamberBlockEntity::new, CHAMBER.get()).build(null));
    public static final Supplier<MenuType<NodeChamberMenu>> CHAMBER_MENU = ModContent.MENUS.register("node_chamber", () -> IMenuTypeExtension.create(NodeChamberMenu::fromNetwork));

    /** The advancement for a merge that went well, and its only criterion. */
    public static final String SAFE_HANDS = "safe_hands";

    /** Called from the mod constructor, before the shared registers are attached. */
    public static void register(IEventBus modBus) {
        modBus.addListener(ChamberContent::ports);
    }

    private static void ports(BlockEntityTypeAddBlocksEvent event) {
        event.modify(StructureContent.PORT_BE.get(), PORT.get());
    }

    private ChamberContent() {}
}
