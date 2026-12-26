package com.aetherworks.client.ascendant;

import com.aetherworks.Aetherworks;
import com.aetherworks.equipment.ascendant.AreaMining;
import com.aetherworks.equipment.ascendant.AscendantArmorItem;
import com.aetherworks.equipment.ascendant.AscendantContent;
import com.aetherworks.equipment.ascendant.AscendantEffects;
import com.aetherworks.equipment.ascendant.AscendantToolItem;
import com.aetherworks.equipment.ascendant.GearPayload;
import com.aetherworks.equipment.ascendant.Power;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** Keys, displays and movement of the ascendant gear. */
@EventBusSubscriber(modid = Aetherworks.MODID, value = Dist.CLIENT)
public final class AscendantClient {
    /** With Alt, because Curios and voice chats use G and V alone. */
    static final KeyMapping POWERS = key("ascendant_powers", KeyModifier.ALT, GLFW.GLFW_KEY_G), MODE = key("ascendant_mode", KeyModifier.ALT, GLFW.GLFW_KEY_V),
            /** Has no key until the player chooses one. */
            FLIGHT = key("ascendant_flight", KeyModifier.NONE, GLFW.GLFW_KEY_UNKNOWN);
    /** Push in lava and other thick fluids, which the game's own attributes for swimming do not reach. */
    private static final float TIDE_PUSH = 0.03f;

    /** Flying speed from before it was halved for this tick, or below 0. */
    private static float fullSpeed = -1;

    private static KeyMapping key(String id, KeyModifier modifier, int key) {
        return new KeyMapping("key.aetherworks." + id, KeyConflictContext.IN_GAME, modifier, InputConstants.Type.KEYSYM, key, "itemGroup.aetherworks");
    }

    @SubscribeEvent
    static void keys(RegisterKeyMappingsEvent event) {
        event.register(POWERS);
        event.register(MODE);
        event.register(FLIGHT);
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, Aetherworks.id("ascendant"), AscendantHud::render);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) return;
        while (MODE.consumeClick()) send(GearPayload.MODE);
        while (FLIGHT.consumeClick()) if (Power.FLIGHT.isOn(player.getItemBySlot(Power.FLIGHT.slot))) send(Power.FLIGHT.ordinal());
        while (POWERS.consumeClick()) if (minecraft.screen == null && AscendantArmorItem.worn(player) > 0) minecraft.setScreen(new PowersScreen());
        OreSight.tick(player);
    }

    static void send(int what) {
        PacketDistributor.sendToServer(new GearPayload(what));
    }

    @SubscribeEvent
    static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        OreSight.clear();
    }

    // ---- Movement. The client decides how its own player moves, so this is not done on the server. ----

    /** Whether this player flies on the armour's own aether, and there is little left. */
    static boolean isSlowed(LocalPlayer player) {
        return player.getAbilities().flying && !AscendantEffects.fliesOtherwise(player) && player.mayFly() && AscendantArmorItem.lowestShare(player) < AscendantEffects.LOW;
    }

    /** Halved for this tick only. The game saves this speed with the player, and it must never stay that way. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void before(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LocalPlayer player)) return;
        if (isSlowed(player)) {
            fullSpeed = player.getAbilities().getFlyingSpeed();
            player.getAbilities().setFlyingSpeed(fullSpeed / 2);
        }
        boolean thick = player.isInLava() || player.isInFluidType() && !player.isInWater();
        if (thick && !player.getAbilities().flying && Power.TIDE.isActive(player)) player.moveRelative(TIDE_PUSH, new Vec3(player.xxa, 0, player.zza));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void after(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || fullSpeed < 0) return;
        player.getAbilities().setFlyingSpeed(fullSpeed);
        fullSpeed = -1;
    }

    // ---- Outlines ----

    @SubscribeEvent
    static void highlight(RenderHighlightEvent.Block event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(player.getMainHandItem().getItem() instanceof AscendantToolItem) || player.isCreative() || event.getCamera().getEntity() != player) return;
        ItemStack tool = player.getMainHandItem();
        BlockPos middle = event.getTarget().getBlockPos();
        Vec3 camera = event.getCamera().getPosition();
        var lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (BlockPos pos : AreaMining.targets(player, tool, player.level().getBlockState(middle), middle, event.getTarget().getDirection())) {
            var shape = player.level().getBlockState(pos).getShape(player.level(), pos);
            if (!shape.isEmpty()) LevelRenderer.renderLineBox(event.getPoseStack(), lines, shape.bounds().move(pos).move(camera.reverse()), 0, 0, 0, 0.3f);
        }
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) OreSight.render(event);
    }

    private AscendantClient() {}
}
