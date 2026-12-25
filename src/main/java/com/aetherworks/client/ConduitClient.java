package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.network.ConduitTier;
import com.aetherworks.network.PipeBlock;
import com.aetherworks.network.PipeBlockEntity;
import com.aetherworks.network.PipeKind;
import com.aetherworks.registry.ModBlocks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/** How conduits look and describe themselves. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class ConduitClient {
    @SubscribeEvent
    static void models(ModelEvent.RegisterGeometryLoaders event) {
        IGeometryLoader<ConduitModel.Geometry> loader = (json, context) -> new ConduitModel.Geometry();
        event.register(ConduitModel.LOADER, loader);
    }

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ModContent.CONDUIT_MENU.get(), ConduitScreen::new);
    }

    /** A facade of grass, for example, has the colour of the grass around it. */
    @SubscribeEvent
    static void colours(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tint) -> level != null && pos != null && level.getBlockEntity(pos) instanceof PipeBlockEntity bundle && bundle.facade() != null
                ? event.getBlockColors().getColor(bundle.facade(), level, pos, tint) : -1, ModBlocks.allConduits().toArray(Block[]::new));
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        List<Component> lines = event.getToolTip();
        if (event.getItemStack().is(ModItems.FACADE.get())) lines.add(grey(ModItems.FACADE.get().getDescriptionId() + ".tooltip"));
        if (!(event.getItemStack().getItem() instanceof BlockItem item) || !(item.getBlock() instanceof PipeBlock block)) return;
        lines.add(grey(block.kind.translationKey() + ".tooltip"));
        if (block.kind.hasTiers() && block.tier != ConduitTier.BASIC) lines.add(grey("tooltip.aetherworks.conduit.speed", block.tier.speed));
        lines.add(grey("tooltip.aetherworks.conduit.share"));
        lines.add(grey("tooltip.aetherworks.conduit.wrench"));
        if (block.kind == PipeKind.REDSTONE) lines.add(grey("tooltip.aetherworks.conduit.redstone"));
    }

    private static Component grey(String key, Object... args) {
        return Component.translatable(key, args).withStyle(ChatFormatting.GRAY);
    }

    private ConduitClient() {}
}
