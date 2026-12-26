package com.aetherworks.client.finale;

import com.aetherworks.Aetherworks;
import com.aetherworks.entity.finale.FinaleMobContent;
import com.aetherworks.finale.CrucibleKeys;
import com.aetherworks.finale.CruciblePayloads;
import com.aetherworks.finale.FinaleContent;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/** Screens, renderers and hints of the Crucible and the Unfinished. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class FinaleClient {
    /** A question that waits until no other screen is open. */
    @Nullable private static CruciblePayloads.Ask asked;
    private static int left;

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        CruciblePayloads.show = ask -> {
            asked = ask;
            left = ask.ticks();
        };
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        if (asked == null || game.player == null || game.isPaused()) return;
        if (--left <= 0) asked = null;
        else if (game.screen == null) {
            game.setScreen(new CrucibleScreen(asked, left));
            asked = null;
        }
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        asked = null;
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        if (event.getItemStack().is(FinaleContent.CRUCIBLE_KEY)) event.getToolTip().add(Component.translatable(event.getItemStack().getDescriptionId() + ".tooltip").withStyle(ChatFormatting.GRAY));
    }

    // ---- What it looks like ----

    /** Darkness on all sides. */
    @SubscribeEvent
    static void effects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(CrucibleKeys.CRUCIBLE, new DimensionSpecialEffects(Float.NaN, false, DimensionSpecialEffects.SkyType.NONE, false, false) {
            @Override
            public Vec3 getBrightnessDependentFogColor(Vec3 fog, float daylight) {
                return fog;
            }

            @Override
            public boolean isFoggyAt(int x, int y) {
                return false;
            }

            @Override
            public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelView, net.minecraft.client.Camera camera, Matrix4f projection, boolean foggy, Runnable setupFog) {
                setupFog.run();
                return true;
            }
        });
    }

    @SubscribeEvent
    static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(UnfinishedModel.LAYER, UnfinishedModel::createLayer);
        event.registerLayerDefinition(UnfinishedHandModel.LAYER, () -> UnfinishedHandModel.createLayer(false));
        event.registerLayerDefinition(UnfinishedHandModel.LEFT_LAYER, () -> UnfinishedHandModel.createLayer(true));
        event.registerLayerDefinition(FallingPlateModel.LAYER, FallingPlateModel::createLayer);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(FinaleMobContent.UNFINISHED.get(), UnfinishedRenderer::new);
        event.registerEntityRenderer(FinaleMobContent.UNFINISHED_HAND.get(), UnfinishedHandRenderer::new);
        event.registerEntityRenderer(FinaleMobContent.FALLING_PLATE.get(), FallingPlateRenderer::new);
    }

    private FinaleClient() {}
}
