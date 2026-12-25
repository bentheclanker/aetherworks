package com.aetherworks.client.belt;

import com.aetherworks.Aetherworks;
import com.aetherworks.belt.BeltBlock;
import com.aetherworks.belt.BeltContent;
import com.aetherworks.belt.BeltDeviceBlock;
import com.aetherworks.belt.BeltPath;
import com.aetherworks.belt.LoaderBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Screens and tooltips of belts and their devices. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class BeltClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(BeltContent.LOADER_MENU.get(), LoaderScreen::new);
        event.register(BeltContent.SORTER_MENU.get(), SorterScreen::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        if (!(event.getItemStack().getItem() instanceof BlockItem item)) return;
        if (item.getBlock() instanceof BeltBlock belt) {
            add(event, "belt_speed", 20f * belt.speed / BeltPath.LENGTH);
            add(event, "belt");
        } else if (item.getBlock() instanceof LoaderBlock) add(event, "belt_loader");
        else if (item.getBlock() instanceof BeltDeviceBlock device) add(event, device.sorts ? "belt_sorter" : "belt_splitter");
    }

    private static void add(ItemTooltipEvent event, String key, Object... args) {
        event.getToolTip().add(Component.translatable("tooltip.aetherworks." + key, args).withStyle(ChatFormatting.GRAY));
    }

    private BeltClient() {}
}
