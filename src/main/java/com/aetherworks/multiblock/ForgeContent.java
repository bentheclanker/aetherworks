package com.aetherworks.multiblock;

import com.aetherworks.energy.CoreEnergy;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

/** Blocks of the Aether Forge. Its controller is an ordinary machine block. */
public final class ForgeContent {
    public static final DeferredBlock<ForgeCasingBlock> CASING = ModBlocks.withItem("forge_casing", ForgeCasingBlock::new, plating());
    public static final DeferredBlock<ForgePartBlock> PORT = ModBlocks.withItem("forge_port", ForgePartBlock::new,
            plating().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 4 : 0));
    public static final DeferredBlock<ForgeVentBlock> VENT = ModBlocks.withItem("forge_vent", ForgeVentBlock::new,
            plating().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? 14 : 0));

    public static final Supplier<BlockEntityType<ForgePartBlockEntity>> PART_BE = ModContent.BLOCK_ENTITIES.register("forge_part",
            () -> BlockEntityType.Builder.of(ForgePartBlockEntity::new, PORT.get(), VENT.get()).build(null));

    private static BlockBehaviour.Properties plating() {
        return ModBlocks.metal().strength(4f, 30f).sound(SoundType.NETHERITE_BLOCK);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ForgeContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PART_BE.get(), (part, side) -> part.view(m -> m.itemView(null)));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PART_BE.get(), (part, side) -> part.view(m -> m.fluidView(null)));
        event.registerBlockEntity(CoreEnergy.BLOCK, PART_BE.get(), (part, side) -> part.view(m -> m.energyView(null)));
    }

    private ForgeContent() {}
}
