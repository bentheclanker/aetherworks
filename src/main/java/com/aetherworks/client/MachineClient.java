package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.registry.ModContent;
import com.aetherworks.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredItem;

/** Registers the machine screen, the settings screen and hints on machine parts. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class MachineClient {
    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ModContent.MACHINE_MENU.get(), MachineScreen::new);
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        ModList.get().getModContainerById(Aetherworks.MODID)
                .ifPresent(mod -> mod.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new));
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        for (var item : new DeferredItem<?>[]{ModItems.SPEED_UPGRADE, ModItems.EFFICIENCY_UPGRADE, ModItems.CONDUIT_UPGRADE,
                ModItems.PLATE_DIE, ModItems.GEAR_DIE, ModItems.ROD_DIE, ModItems.WIRE_DIE, ModItems.WRENCH, ModItems.PIPE_FILTER, ModItems.HOLLOW_CORE})
            if (event.getItemStack().is(item.get()))
                event.getToolTip().add(Component.translatable(item.get().getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private MachineClient() {}
}
