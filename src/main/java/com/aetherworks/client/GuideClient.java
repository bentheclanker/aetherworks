package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.guide.GuideItem;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
final class GuideClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        GuideItem.openScreen = () -> Minecraft.getInstance().setScreen(new GuideScreen());
        GuideItem.openJournal = () -> Minecraft.getInstance().setScreen(new JournalScreen());
    }

    private GuideClient() {}
}
