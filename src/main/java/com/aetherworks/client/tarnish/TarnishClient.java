package com.aetherworks.client.tarnish;

import com.aetherworks.Aetherworks;
import com.aetherworks.tarnish.HomewardBellItem;
import com.aetherworks.tarnish.QuietLanternBlockEntity;
import com.aetherworks.tarnish.RiftCompassItem;
import com.aetherworks.tarnish.StormPayload;
import com.aetherworks.tarnish.TarnishContent;
import com.aetherworks.tarnish.TarnishKeys;
import com.aetherworks.tarnish.Updraught;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Sky, fog, sounds and air of the Tarnish. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class TarnishClient {
    private static final float STORM_SIGHT = 22, SLUDGE_SIGHT = 3;
    /** How much of a sound is left in the Quiet Wood. */
    private static final float MUFFLED = 0.25f;
    /** Share of the land's own colour in the fog. Corruption's purple gets the rest. */
    private static final float OWN_FOG = 0.75f;
    private static final int UPDRAUGHT_SIGHT = 48;

    private static int stormTicks;
    /** From 0 to 1, eased. */
    private static float storm, previousStorm;
    /** The fog's colour before the haze of corruption is laid over it. */
    private static float red, green, blue;

    // ---- Registration ----

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        StormPayload.show = ticks -> stormTicks = ticks;
        event.enqueueWork(() -> ItemProperties.register(TarnishContent.RIFT_COMPASS.get(), ResourceLocation.withDefaultNamespace("angle"),
                new CompassItemPropertyFunction((level, stack, entity) -> RiftCompassItem.target(stack))));
    }

    @SubscribeEvent
    static void effects(RegisterDimensionSpecialEffectsEvent event) {
        event.register(TarnishKeys.TARNISH, new TarnishEffects());
    }

    @SubscribeEvent
    static void tooltips(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        Object number = stack.is(TarnishContent.QUIET_LANTERN.asItem()) ? QuietLanternBlockEntity.RANGE : stack.is(TarnishContent.HOMEWARD_BELL) ? HomewardBellItem.TIME / 20 : "";
        if (number != "" || stack.is(TarnishContent.RIFT_ANCHOR) || stack.is(TarnishContent.RIFT_COMPASS) || stack.is(TarnishContent.DEAD_CONDUIT.asItem()))
            event.getToolTip().add(Component.translatable(stack.getDescriptionId() + ".tooltip", number).withStyle(ChatFormatting.GRAY));
    }

    // ---- Each tick ----

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft game = Minecraft.getInstance();
        previousStorm = storm;
        if (game.isPaused()) return;
        if (stormTicks > 0) stormTicks--;
        LocalPlayer player = game.player;
        boolean here = player != null && player.level().dimension() == TarnishKeys.LEVEL;
        if (!here) stormTicks = 0;
        boolean stormy = here && stormTicks > 0 && isIn(player, TarnishKeys.RUST_FLATS);
        storm = Mth.approach(storm, stormy ? 1 : 0, 0.02f);
        if (!here) return;
        ClientLevel level = player.clientLevel;
        if (storm > 0) blow(level, player);
        if (isIn(player, TarnishKeys.WEEPING_SPIRES)) updraughts(level, player);
    }

    /** Flakes of rust that fly past, all in one direction. */
    private static void blow(ClientLevel level, LocalPlayer player) {
        RandomSource random = level.random;
        var flake = new BlockParticleOption(ParticleTypes.BLOCK, TarnishContent.RUST_PLATE.get().defaultBlockState());
        for (int i = 0; i < storm * 14; i++) {
            double x = player.getX() - 6 + random.nextGaussian() * 8, y = player.getY() + random.nextDouble() * 7, z = player.getZ() + random.nextGaussian() * 8;
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z)) <= y) level.addParticle(flake, x, y, z, 0.7, 0.05, 0.15);
        }
        if (level.getGameTime() % 25 == 0)
            level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), SoundEvents.BREEZE_IDLE_AIR, SoundSource.WEATHER, storm, 0.4f + random.nextFloat() * 0.2f, false);
    }

    /** Pale wisps show where the air rises. */
    private static void updraughts(ClientLevel level, LocalPlayer player) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos column = Updraught.column(player.getBlockX() + dx * Updraught.CELL, player.getBlockZ() + dz * Updraught.CELL);
            if (level.random.nextInt(3) == 0 || player.blockPosition().atY(0).distSqr(column) > UPDRAUGHT_SIGHT * UPDRAUGHT_SIGHT || !level.isLoaded(column)) continue;
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
            if (!level.getBiome(column.atY(ground)).is(TarnishKeys.WEEPING_SPIRES)) continue;
            double x = column.getX() + 0.5 + (level.random.nextDouble() - 0.5) * Updraught.RADIUS * 2, z = column.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * Updraught.RADIUS * 2;
            level.addParticle(ParticleTypes.CLOUD, x, ground + level.random.nextDouble() * Updraught.HEIGHT * 0.6, z, 0, 0.45, 0);
        }
    }

    private static boolean isIn(LocalPlayer player, ResourceKey<Biome> biome) {
        return player.level().getBiome(player.blockPosition()).is(biome);
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        stormTicks = 0;
        storm = previousStorm = 0;
    }

    // ---- Fog ----

    private static boolean isHere(Camera camera) {
        return camera.getEntity() != null && camera.getEntity().level().dimension() == TarnishKeys.LEVEL;
    }

    private static boolean isInSludge(Camera camera) {
        return camera.getEntity() != null && camera.getEntity().level().getBlockState(camera.getBlockPosition()).is(TarnishContent.TARN_SLUDGE.get());
    }

    /** After the haze of corruption, which ends the event. */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    static void distance(ViewportEvent.RenderFog event) {
        float far = event.getFarPlaneDistance();
        if (isInSludge(event.getCamera())) {
            event.setNearPlaneDistance(0);
            event.setFarPlaneDistance(Math.min(far, SLUDGE_SIGHT));
        } else {
            float strength = isHere(event.getCamera()) ? Mth.lerp((float) event.getPartialTick(), previousStorm, storm) : 0;
            if (strength <= 0 || far <= STORM_SIGHT) return;
            float newFar = far * (float) Math.pow(STORM_SIGHT / far, strength);
            event.setNearPlaneDistance(Math.min(event.getNearPlaneDistance(), newFar) * (1 - strength));
            event.setFarPlaneDistance(newFar);
        }
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void before(ViewportEvent.ComputeFogColor event) {
        red = event.getRed();
        green = event.getGreen();
        blue = event.getBlue();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void colour(ViewportEvent.ComputeFogColor event) {
        if (isInSludge(event.getCamera())) set(event, 0.16f, 0.18f, 0.07f, 1);
        else if (isHere(event.getCamera())) {
            set(event, red, green, blue, OWN_FOG);
            set(event, 0.42f, 0.2f, 0.1f, Mth.lerp((float) event.getPartialTick(), previousStorm, storm) * 0.9f);
        }
    }

    private static void set(ViewportEvent.ComputeFogColor event, float r, float g, float b, float share) {
        event.setRed(Mth.lerp(share, event.getRed(), r));
        event.setGreen(Mth.lerp(share, event.getGreen(), g));
        event.setBlue(Mth.lerp(share, event.getBlue(), b));
    }

    // ---- Sounds ----

    /** Sounds that change while they play are left alone, because the game looks at their own class. */
    @SubscribeEvent
    static void sound(PlaySoundEvent event) {
        var sound = event.getSound();
        LocalPlayer player = Minecraft.getInstance().player;
        if (sound == null || sound instanceof TickableSoundInstance || player == null || player.level().dimension() != TarnishKeys.LEVEL || !isIn(player, TarnishKeys.QUIET_WOOD)) return;
        SoundSource source = sound.getSource();
        if (source != SoundSource.MASTER && source != SoundSource.MUSIC && source != SoundSource.RECORDS && source != SoundSource.VOICE) event.setSound(new MuffledSound(sound, MUFFLED));
    }

    private TarnishClient() {}
}
