package com.aetherworks.client.reactor;

import com.aetherworks.Aetherworks;
import com.aetherworks.material.PartItems;
import com.aetherworks.reactor.FuelCells;
import com.aetherworks.reactor.ReactorBlockEntity;
import com.aetherworks.reactor.ReactorContent;
import com.aetherworks.reactor.ReactorModel;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.stream.Stream;

/** Screens, renderers and hints of the Aether Reactor. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class ReactorClient {
    /** The ground shakes this far from a critical reactor, and this much beside it, in degrees. */
    private static final double SHAKE_RANGE = 32, SHAKE = 0.9;
    private static double shake, lastShake;

    @SubscribeEvent
    static void screens(RegisterMenuScreensEvent event) {
        event.register(ReactorContent.REACTOR_MENU.get(), ReactorScreen::new);
    }

    @SubscribeEvent
    static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ReactorContent.REACTOR_BE.get(), ReactorRenderer::new);
    }

    /** A cell that was used has the bar of a worn tool. */
    @SubscribeEvent
    static void decorations(RegisterItemDecorationsEvent event) {
        event.register(PartItems.FUEL_CELL, ReactorClient::cellBar);
    }

    private static boolean cellBar(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
        if (FuelCells.used(stack) <= 0) return false;
        float left = FuelCells.left(stack);
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
        g.fill(x + 2, y + 13, x + 2 + Math.max(1, Math.round(13 * left)), y + 14, 0xFF000000 | Mth.hsvToRgb(0.35f + 0.15f * left, 0.75f, 1));
        g.pose().popPose();
        return false;
    }

    /** The controller and the port have the hints of all structures. */
    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (FuelCells.isCell(stack)) event.getToolTip().add(grey(Component.translatable("tooltip.aetherworks.fuel_cell", Math.round(1000 * FuelCells.left(stack)) / 10.0)));
        else if (Stream.<ItemLike>of(ReactorContent.CASING, ReactorContent.WINDOW, ReactorContent.CORE, ReactorContent.COIL, ReactorContent.VENT, ReactorContent.RUINED_CORE, ReactorContent.QUENCH_CHARGE,
                ReactorContent.CORE_REPAIR).anyMatch(i -> stack.is(i.asItem()))) event.getToolTip().add(grey(Component.translatable(stack.getDescriptionId() + ".tooltip")));
    }

    private static Component grey(Component text) {
        return text.copy().withStyle(ChatFormatting.GRAY);
    }

    // ---- Shaking ----

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        lastShake = shake;
        double wanted = 0;
        if (mc.level != null && mc.player != null && !mc.isPaused()) for (ReactorBlockEntity reactor : ReactorBlockEntity.SHOWN) {
            if (reactor.getLevel() != mc.level || reactor.isRemoved() || reactor.shownHeat() < ReactorModel.CRITICAL) continue;
            double near = 1 - Math.sqrt(mc.player.distanceToSqr(Vec3.atCenterOf(reactor.core()))) / SHAKE_RANGE;
            wanted = Math.max(wanted, near * Mth.clampedMap(reactor.shownHeat(), ReactorModel.CRITICAL, ReactorModel.MAX_HEAT, 0.35, 1));
        }
        shake += (wanted - shake) * 0.2;
    }

    /** Follows the player's setting for distortion effects. */
    @SubscribeEvent
    static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || shake < 0.005 && lastShake < 0.005) return;
        double part = event.getPartialTick(), time = mc.level.getGameTime() % 24000 + part, much = Mth.lerp(part, lastShake, shake) * SHAKE * mc.options.screenEffectScale().get();
        event.setYaw((float) (event.getYaw() + much * 0.6 * Math.sin(time * 2.3)));
        event.setPitch((float) (event.getPitch() + much * 0.6 * Math.sin(time * 2.9 + 1)));
        event.setRoll((float) (event.getRoll() + much * Math.sin(time * 1.7 + 2)));
    }

    /** From teal over yellow to red. */
    static int heatColor(double heat) {
        return heat >= ReactorModel.CRITICAL ? 0xFFE0402C : heat >= ReactorModel.ALARM ? 0xFFF08A2A : heat >= ReactorModel.WARM ? 0xFFF0D048 : 0xFF4FE3D0;
    }

    /** Edge of a gauge, as everywhere else. */
    static void well(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w, y + h, 0xFF373737);
        g.fill(x, y, x + w + 1, y + h + 1, 0xFFFFFFFF);
        g.fill(x, y, x + w, y + h, 0xFF1B2126);
    }

    private ReactorClient() {}
}
