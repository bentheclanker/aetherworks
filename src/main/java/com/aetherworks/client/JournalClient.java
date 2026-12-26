package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.research.ClientResearch;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/** The key of the journal, the notes on finished entries, and forgetting the book on leaving a world. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class JournalClient {
    public static final KeyMapping JOURNAL = new KeyMapping("key.aetherworks.journal", KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "itemGroup.aetherworks");

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        ClientResearch.onFinished = JournalToast::show;
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(JOURNAL);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        while (JOURNAL.consumeClick()) if (minecraft.player != null && minecraft.screen == null) minecraft.setScreen(new JournalScreen());
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientResearch.clear();
        JournalScreen.forget();
    }

    private JournalClient() {}
}
