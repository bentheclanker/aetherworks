package com.aetherworks.structure;

import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

/** Blocks shared by all structures except the Aether Forge, which has its own. */
public final class StructureContent {
    public static final DeferredBlock<StructureBlock> PLANT_CASING = ModBlocks.withItem("plant_casing", StructureBlock::new, plating());
    public static final DeferredBlock<PortBlock> PLANT_PORT = ModBlocks.withItem("plant_port", PortBlock::new, litPlating());
    public static final DeferredBlock<AetherglassBlock> AETHERGLASS = ModBlocks.withItem("aetherglass", AetherglassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN).strength(1.5f, 12f).sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 3)
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false).isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));

    /** All ports of all structures. Other blocks join it in a BlockEntityTypeAddBlocksEvent. */
    public static final Supplier<BlockEntityType<PortBlockEntity>> PORT_BE = ModContent.BLOCK_ENTITIES.register("structure_port",
            () -> BlockEntityType.Builder.of(PortBlockEntity::new, PLANT_PORT.get()).build(null));

    public static BlockBehaviour.Properties plating() {
        return ModBlocks.metal().strength(4f, 12f).sound(SoundType.NETHERITE_BLOCK);
    }

    /** For ports and controllers, which glow while they are lit. */
    public static BlockBehaviour.Properties litPlating() {
        return plating().lightLevel(s -> s.getValue(PortBlock.LIT) ? 6 : 0);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(StructureContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PORT_BE.get(), PortBlockEntity::items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PORT_BE.get(), PortBlockEntity::fluids);
        event.registerBlockEntity(CoreEnergy.BLOCK, PORT_BE.get(), PortBlockEntity::energy);
    }

    private StructureContent() {}
}
