package com.aetherworks.client;

import com.aetherworks.Aetherworks;
import com.aetherworks.corruption.Corruption;
import com.aetherworks.corruption.CorruptionPayload;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Purple haze that thickens with the corruption of the player's chunk. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class CorruptionClient {
    /** How far the player can see, in blocks, at full corruption. */
    private static final float THICKEST = 36f;
    private static final float RED = 0.46f, GREEN = 0.26f, BLUE = 0.58f;

    /** Strength from 0 to 1, eased towards the latest value so that crossing a chunk border is not a jump. */
    private static float haze, previousHaze;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        previousHaze = haze;
        float target = Mth.clampedMap(CorruptionPayload.received, Corruption.HAZE, Corruption.MAX, 0f, 1f);
        haze += (target - haze) * 0.04f;
        if (Math.abs(target - haze) < 0.001f) haze = target;
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        CorruptionPayload.received = haze = previousHaze = 0;
    }

    @SubscribeEvent
    static void fogDistance(ViewportEvent.RenderFog event) {
        float strength = strength(event.getCamera(), event.getPartialTick());
        float far = event.getFarPlaneDistance();
        if (strength <= 0 || far <= THICKEST) return;
        // Shrinking by a ratio makes each step look equally strong at any render distance.
        float newFar = far * (float) Math.pow(THICKEST / far, strength);
        event.setNearPlaneDistance(event.getNearPlaneDistance() / far * newFar * (1 - strength));
        event.setFarPlaneDistance(newFar);
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void fogColour(ViewportEvent.ComputeFogColor event) {
        float strength = strength(event.getCamera(), event.getPartialTick());
        if (strength <= 0) return;
        // Follows the brightness of the sky, so the haze does not glow at night.
        float light = Math.max(0.12f, Math.max(event.getRed(), Math.max(event.getGreen(), event.getBlue())));
        float tint = Math.min(1, strength * 2) * 0.85f;
        event.setRed(Mth.lerp(tint, event.getRed(), RED * light));
        event.setGreen(Mth.lerp(tint, event.getGreen(), GREEN * light));
        event.setBlue(Mth.lerp(tint, event.getBlue(), BLUE * light));
    }

    /** Zero when something stronger, such as water or Blindness, already controls the fog. */
    private static float strength(Camera camera, double partialTick) {
        if (haze <= 0 && previousHaze <= 0 || camera.getFluidInCamera() != FogType.NONE) return 0;
        if (camera.getEntity() instanceof LivingEntity living && (living.hasEffect(MobEffects.BLINDNESS) || living.hasEffect(MobEffects.DARKNESS))) return 0;
        return Mth.lerp((float) partialTick, previousHaze, haze);
    }

    private CorruptionClient() {}
}
