package com.aetherworks.ritual;

import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

public final class RitualContent {
    public static final DeferredBlock<AltarBlock> ALTAR = ModBlocks.withItem("ritual_altar", AltarBlock::new, stone().lightLevel(s -> 7));
    public static final DeferredBlock<PedestalBlock> PEDESTAL = ModBlocks.withItem("ritual_pedestal", PedestalBlock::new, stone());

    public static final Supplier<BlockEntityType<AltarBlockEntity>> ALTAR_BE = ModContent.BLOCK_ENTITIES.register("ritual_altar",
            () -> BlockEntityType.Builder.of(AltarBlockEntity::new, ALTAR.get()).build(null));
    public static final Supplier<BlockEntityType<PedestalBlockEntity>> PEDESTAL_BE = ModContent.BLOCK_ENTITIES.register("ritual_pedestal",
            () -> BlockEntityType.Builder.of(PedestalBlockEntity::new, PEDESTAL.get()).build(null));

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(3f, 12f).sound(SoundType.POLISHED_DEEPSLATE)
                .requiresCorrectToolForDrops().noOcclusion();
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(RitualContent::capabilities);
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ALTAR_BE.get(), (altar, side) -> altar.items);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PEDESTAL_BE.get(), (pedestal, side) -> pedestal.items);
    }

    /** Display name of a ritual recipe, from the key ritual.aetherworks.(recipe path). */
    public static Component ritualName(ResourceLocation recipe) {
        return Component.translatable(recipe.toLanguageKey("ritual"));
    }

    private RitualContent() {}
}
