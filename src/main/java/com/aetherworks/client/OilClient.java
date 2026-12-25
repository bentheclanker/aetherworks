package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.client.oil.PumpjackRenderer;
import com.aetherworks.client.oil.PumpjackScreen;
import com.aetherworks.client.oil.RefineryScreen;
import com.aetherworks.client.oil.SurveyScreen;
import com.aetherworks.oil.OilContent;
import com.aetherworks.oil.SurveyPayload;
import com.aetherworks.oil.refinery.FlareBlock;
import com.aetherworks.oil.refinery.TrayBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Screens and renderers for surveying, pumping and refining oil. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class OilClient {
    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> SurveyPayload.show = SurveyScreen::open);
    }

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(OilContent.PUMPJACK_MENU.get(), PumpjackScreen::new);
        event.register(OilContent.REFINERY_MENU.get(), RefineryScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(OilContent.PUMPJACK_BE.get(), PumpjackRenderer::new);
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        boolean described = stack.is(OilContent.WELL_PIPE) || stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof TrayBlock
                || item.getBlock() instanceof FlareBlock || item.getBlock() == OilContent.EMBER_COIL.get() || item.getBlock() == OilContent.TAR_SAND.get());
        if (described) event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    private OilClient() {}
}
